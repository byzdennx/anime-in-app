package com.epannxd.animein.data.repository

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.epannxd.animein.data.local.prefs.UserPreferencesDataStore
import com.epannxd.animein.data.remote.OperationType
import com.epannxd.animein.data.remote.handleFirestoreError
import com.epannxd.animein.domain.model.UserProfile
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val messaging: FirebaseMessaging,
    private val prefsDataStore: UserPreferencesDataStore
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentUser = MutableStateFlow(auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUser.value = user
        if (user != null) {
            repoScope.launch {
                prefsDataStore.setGuestMode(false)
                ensureUserDocument(user)
            }
        }
    }

    init {
        auth.addAuthStateListener(authListener)
    }

    suspend fun attemptAutoSignIn(context: Context): Result<FirebaseUser?> {
        val existing = auth.currentUser
        if (existing != null) {
            ensureUserDocument(existing)
            return Result.success(existing)
        }
        val clientId = runCatching {
            appContext.getString(R.string.default_web_client_id)
        }.getOrNull() ?: return Result.success(null)

        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                authResult.user?.let { ensureUserDocument(it) }
                Result.success(authResult.user)
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("Auth", "Silent sign-in unavailable: ${e.message}")
            Result.success(null)
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            return Result.failure(IllegalStateException("Konfigurasi Google Sign-In belum lengkap."))
        }

        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(
                activityContext as? Activity ?: activityContext,
                request
            ).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Akun Google tidak terbaca."))
                prefsDataStore.setGuestMode(false)
                ensureUserDocument(user)
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Tipe kredensial tidak dikenali."))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            Result.failure(IllegalStateException("Login gagal, cek koneksi ya."))
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun continueAsGuest() {
        prefsDataStore.setGuestMode(true)
    }

    suspend fun ensureUserDocument(user: FirebaseUser) {
        val uid = user.uid
        if (uid.isBlank()) return
        val userDocPath = "users/$uid"
        val userRef = db.collection("users").document(uid)

        try {
            val snap = userRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Penonton").take(50)
            val safePhoto = user.photoUrl?.toString()?.take(500)

            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (!safePhoto.isNullOrBlank()) put("photoUrl", safePhoto)
                    put("rankTitle", "Murid")
                    put("rankLevel", 0L)
                    put("streakDays", 0L)
                    put("bestStreak", 0L)
                    put("xp", 0L)
                    put("verifiedAge", false)
                    put("mutedPrivate", false)
                    put("mutedUntilMs", 0L)
                    put("role", "user")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    put("displayName", safeName)
                    if (!safePhoto.isNullOrBlank()) put("photoUrl", safePhoto)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.update(updates).await()
            }

            syncPrivateAccount(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
        }
    }

    suspend fun syncFcmToken(token: String? = null) {
        val user = auth.currentUser ?: return
        syncPrivateAccount(user, explicitToken = token)
    }

    private suspend fun syncPrivateAccount(user: FirebaseUser, explicitToken: String? = null) {
        val uid = user.uid
        if (uid.isBlank()) return
        val privatePath = "users/$uid/private/account"
        try {
            val token = explicitToken ?: runCatching { messaging.token.await() }.getOrNull()
            val payload = buildMap<String, Any> {
                put("userId", uid)
                user.email?.takeIf { it.isNotBlank() }?.let { put("email", it.take(160)) }
                token?.takeIf { it.isNotBlank() }?.let { put("fcmToken", it.take(512)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users")
                .document(uid)
                .collection("private")
                .document("account")
                .set(payload, SetOptions.merge())
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, privatePath)
        }
    }

    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun checkIsAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        if (user.email.equals(ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            val snap = db.collection("admins").document(user.uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            false
        }
    }

    companion object {
        const val ADMIN_EMAIL = "deandrisiburian@gmail.com"
    }
}
