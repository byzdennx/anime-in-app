package com.epannxd.animein.data.repository

import com.epannxd.animein.data.remote.OperationType
import com.epannxd.animein.data.remote.handleFirestoreError
import com.epannxd.animein.data.security.SecurityHelper
import com.epannxd.animein.domain.model.AdminAuditEntry
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AppNotification
import com.epannxd.animein.domain.model.ChangelogEntry
import com.epannxd.animein.domain.model.DmMessage
import com.epannxd.animein.domain.model.DmThread
import com.epannxd.animein.domain.model.FollowEdge
import com.epannxd.animein.domain.model.FollowState
import com.epannxd.animein.domain.model.ModerationReport
import com.epannxd.animein.domain.model.PublicChatMessage
import com.epannxd.animein.domain.model.SystemConfig
import com.epannxd.animein.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SocialRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    private val securityHelper: SecurityHelper
) {
    private var lastPublicMsgSentAtMs = 0L

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Silakan masuk pakai Google dulu untuk fitur sosial.")
        }
        return uid
    }

    // --- PUBLIC CHAT ---

    fun observePublicChat(limitCount: Long = 30L): Flow<List<PublicChatMessage>> = flow {
        val uid = requireUserId()
        val path = "publicChat"
        emitAll(
            db.collection("publicChat")
                .whereEqualTo("hidden", false)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PublicChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .reversed()
                }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendPublicChatMessage(
        rawText: String,
        senderProfile: UserProfile?,
        replyTo: PublicChatMessage? = null,
        sharedAnime: AnimeDetail? = null,
        sharedEpisode: String? = null
    ): Result<Unit> {
        var docPath = "publicChat"
        return try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            if (now - lastPublicMsgSentAtMs < 2000L) {
                return Result.failure(IllegalStateException("Tunggu sebentar sebelum kirim pesan lagi ya."))
            }

            if (senderProfile != null && senderProfile.isCurrentlyMuted) {
                return Result.failure(IllegalStateException("Akun kamu sedang di-mute sementara di Ruang Publik."))
            }

            val cleanText = securityHelper.sanitizeChatText(rawText)
            if (cleanText.isBlank()) {
                return Result.failure(IllegalStateException("Pesan tidak boleh kosong."))
            }

            val docRef = db.collection("publicChat").document()
            docPath = docRef.path
            val user = auth.currentUser
            val authorName = (senderProfile?.displayName ?: user?.displayName ?: "Penonton")
                .take(50).ifBlank { "Penonton" }
            val authorAvatar = senderProfile?.photoUrl ?: user?.photoUrl?.toString()
            val authorRank = (senderProfile?.rankTitle ?: "Murid").take(40).ifBlank { "Murid" }

            val payload = buildMap<String, Any> {
                put("authorUid", uid)
                put("authorName", authorName)
                authorAvatar?.takeIf { it.isNotBlank() }?.let { put("authorAvatar", it.take(500)) }
                put("authorRank", authorRank)
                put("text", cleanText.take(500))
                replyTo?.let {
                    put("replyToId", it.id.take(128))
                    put("replyToAuthor", it.authorName.take(50))
                    put("replyToPreview", it.text.take(160))
                }
                sharedAnime?.let {
                    put("animeSlug", it.slug.take(180))
                    put("animeTitle", it.title.take(200))
                    put("animePoster", it.posterUrl.take(500))
                    put("animeSource", it.sourceId.name.take(40))
                }
                sharedEpisode?.takeIf { it.isNotBlank() }?.let {
                    put("animeEpisode", it.take(40))
                }
                put("reactions", emptyMap<String, Long>())
                put("hidden", false)
                put("reportCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            lastPublicMsgSentAtMs = now
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePublicReaction(msgId: String, reactionKey: String): Result<Unit> {
        val docPath = "publicChat/$msgId"
        return try {
            requireUserId()
            require(msgId.isNotBlank())
            val docRef = db.collection("publicChat").document(msgId)
            val snap = docRef.get().await()
            val rawMap = snap.get("reactions") as? Map<*, *> ?: emptyMap<Any, Any>()
            val updatedMap = mutableMapOf<String, Long>()
            rawMap.forEach { (k, v) ->
                val ks = k as? String ?: return@forEach
                val count = (v as? Number)?.toLong() ?: 0L
                updatedMap[ks] = count
            }
            val current = updatedMap[reactionKey] ?: 0L
            updatedMap[reactionKey] = (current + 1L).coerceAtMost(99999L)
            docRef.update(
                mapOf(
                    "reactions" to updatedMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePublicChatMessage(msgId: String): Result<Unit> {
        val docPath = "publicChat/$msgId"
        return try {
            requireUserId()
            db.collection("publicChat").document(msgId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun reportContent(
        targetType: String,
        targetId: String,
        targetAuthorUid: String?,
        reason: String
    ): Result<Unit> {
        var docPath = "reports"
        return try {
            val uid = requireUserId()
            val cleanReason = securityHelper.sanitizeChatText(reason)
            if (cleanReason.length < 3) {
                return Result.failure(IllegalStateException("Alasan laporan minimal 3 karakter ya."))
            }
            val docRef = db.collection("reports").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("reporterUid", uid)
                put("targetType", targetType)
                put("targetId", targetId.take(128))
                targetAuthorUid?.takeIf { it.isNotBlank() }?.let { put("targetAuthorUid", it.take(128)) }
                put("reason", cleanReason.take(300))
                put("status", "open")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- PUBLIC USER PROFILE & FOLLOW + MUTUAL DM ---

    fun observeUserProfile(targetUid: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$targetUid"
        emitAll(
            db.collection("users").document(targetUid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeFollowState(targetUid: String): Flow<FollowState> = flow {
        val myUid = requireUserId()
        if (targetUid.isBlank() || targetUid == myUid) {
            emit(FollowState())
            return@flow
        }

        val iFollowFlow = db.collection("follows")
            .whereEqualTo("followerUid", myUid)
            .whereEqualTo("followingUid", targetUid)
            .snapshots()
            .map { !it.isEmpty }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == myUid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "follows")
                }
                emit(false)
            }

        val theyFollowFlow = db.collection("follows")
            .whereEqualTo("followerUid", targetUid)
            .whereEqualTo("followingUid", myUid)
            .snapshots()
            .map { !it.isEmpty }
            .catch { error ->
                val fsErr = extractFirestoreException(error)
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == myUid) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "follows")
                }
                emit(false)
            }

        emitAll(
            combine(iFollowFlow, theyFollowFlow) { following, followedBy ->
                FollowState(following = following, followedBy = followedBy)
            }
        )
    }

    fun observeMyFollowEdges(): Flow<List<FollowEdge>> = flow {
        val myUid = requireUserId()
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerUid", myUid)
                .snapshots()
                .map { it.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == myUid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "follows")
                    }
                    throw error
                }
        )
    }

    suspend fun toggleFollow(targetProfile: UserProfile, myProfile: UserProfile?): Result<Boolean> {
        val uid = requireUserId()
        val followId = "${uid}_${targetProfile.userId}"
        val docPath = "follows/$followId"
        return try {
            if (targetProfile.userId == uid) {
                return Result.failure(IllegalStateException("Nggak bisa follow akun sendiri."))
            }
            val existing = db.collection("follows")
                .whereEqualTo("followerUid", uid)
                .whereEqualTo("followingUid", targetProfile.userId)
                .get()
                .await()

            if (!existing.isEmpty) {
                db.collection("follows").document(followId).delete().await()
                Result.success(false)
            } else {
                val user = auth.currentUser
                val myName = (myProfile?.displayName ?: user?.displayName ?: "Penonton").take(50)
                val myPhoto = myProfile?.photoUrl ?: user?.photoUrl?.toString()
                val payload = buildMap<String, Any> {
                    put("followerUid", uid)
                    put("followingUid", targetProfile.userId)
                    put("followerName", myName)
                    put("followingName", targetProfile.displayName.take(50).ifBlank { "Penonton" })
                    myPhoto?.takeIf { it.isNotBlank() }?.let { put("followerPhoto", it.take(500)) }
                    targetProfile.photoUrl?.takeIf { it.isNotBlank() }?.let { put("followingPhoto", it.take(500)) }
                    put("createdAt", FieldValue.serverTimestamp())
                }
                db.collection("follows").document(followId).set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun deterministicThreadId(uidA: String, uidB: String): String =
        if (uidA <= uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"

    suspend fun ensureDmThread(
        partnerUid: String,
        partnerName: String,
        myName: String
    ): Result<String> {
        val myUid = requireUserId()
        val threadId = deterministicThreadId(myUid, partnerUid)
        val docPath = "dmThreads/$threadId"
        return try {
            val existing = db.collection("dmThreads")
                .whereArrayContains("memberUids", myUid)
                .get()
                .await()
                .documents
                .firstOrNull { it.id == threadId }

            if (existing == null) {
                val members = listOf(myUid, partnerUid).sorted()
                val payload = mapOf(
                    "memberUids" to members,
                    "memberNames" to mapOf(myUid to myName.take(50), partnerUid to partnerName.take(50)),
                    "lastMessage" to "",
                    "mutedBy" to emptyList<String>(),
                    "typingUids" to emptyList<String>(),
                    "readBy" to listOf(myUid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("dmThreads").document(threadId).set(payload).await()
            }
            Result.success(threadId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeDmThreads(): Flow<List<DmThread>> = flow {
        val uid = requireUserId()
        val path = "dmThreads"
        emitAll(
            db.collection("dmThreads")
                .whereArrayContains("memberUids", uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(DmThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDmThread(threadId: String): Flow<DmThread?> = flow {
        val uid = requireUserId()
        val path = "dmThreads/$threadId"
        emitAll(
            db.collection("dmThreads").document(threadId)
                .snapshots()
                .map { it.toObject(DmThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDmMessages(threadId: String): Flow<List<DmMessage>> = flow {
        val uid = requireUserId()
        val path = "dmThreads/$threadId/messages"
        emitAll(
            db.collection("dmThreads").document(threadId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(DmMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendDmMessage(
        threadId: String,
        memberUids: List<String>,
        senderName: String,
        rawText: String
    ): Result<Unit> {
        var docPath = "dmThreads/$threadId/messages"
        return try {
            val uid = requireUserId()
            val clean = securityHelper.sanitizeChatText(rawText)
            if (clean.isBlank()) return Result.failure(IllegalStateException("Pesan kosong."))

            val msgRef = db.collection("dmThreads").document(threadId).collection("messages").document()
            docPath = msgRef.path
            val msgPayload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.take(50).ifBlank { "Penonton" },
                "memberUids" to memberUids,
                "text" to clean.take(1000),
                "readBy" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(msgPayload).await()

            db.collection("dmThreads").document(threadId).update(
                mapOf(
                    "lastMessage" to clean.take(500),
                    "lastSenderUid" to uid,
                    "readBy" to listOf(uid),
                    "typingUids" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setTypingIndicator(threadId: String, isTyping: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("dmThreads").document(threadId).update(
                mapOf(
                    "typingUids" to if (isTyping) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun markDmThreadRead(threadId: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("dmThreads").document(threadId).update(
                mapOf(
                    "readBy" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun toggleMuteDmThread(threadId: String, mute: Boolean): Result<Unit> {
        val path = "dmThreads/$threadId"
        return try {
            val uid = requireUserId()
            db.collection("dmThreads").document(threadId).update(
                mapOf(
                    "mutedBy" to if (mute) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setGlobalPrivateMute(muted: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "mutedPrivate" to muted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS & CHANGELOG ---

    fun observeNotifications(): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        val path = "notifications/$uid/items"
        emitAll(
            db.collection("notifications").document(uid).collection("items")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun markNotificationRead(nid: String): Result<Unit> {
        val uid = requireUserId()
        val path = "notifications/$uid/items/$nid"
        return try {
            db.collection("notifications").document(uid).collection("items").document(nid)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createLocalSyncedNotification(
        channel: String,
        title: String,
        body: String,
        deepLink: String? = null
    ) {
        val uid = auth.currentUser?.uid ?: return
        val path = "notifications/$uid/items"
        try {
            val ref = db.collection("notifications").document(uid).collection("items").document()
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("channel", channel)
                put("title", title.take(120))
                put("body", body.take(400))
                deepLink?.let { put("deepLink", it.take(300)) }
                put("read", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    fun observeChangelogs(): Flow<List<ChangelogEntry>> = flow {
        val uid = requireUserId()
        val path = "changelog"
        emitAll(
            db.collection("changelog")
                .whereEqualTo("published", true)
                .orderBy("versionCode", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { it.toObjects(ChangelogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- CLOUD FUNCTIONS CALLABLES (AGE, STATS, ADMIN) ---

    suspend fun verifyAgeServerSide(birthDateIso: String): Result<Boolean> {
        return try {
            requireUserId()
            val res = functions.getHttpsCallable("verifyAge")
                .call(mapOf("birthDateIso" to birthDateIso))
                .await()
            val data = res.getData() as? Map<*, *>
            val verified = data?.get("verifiedAge") as? Boolean ?: false
            Result.success(verified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncWatchStatsServerSide(
        streakDays: Int,
        bestStreak: Int,
        xpDelta: Long,
        rankTitle: String,
        rankLevel: Int
    ): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("syncWatchStats")
                .call(
                    mapOf(
                        "streakDays" to streakDays,
                        "bestStreak" to bestStreak,
                        "xpDelta" to xpDelta,
                        "rankTitle" to rankTitle,
                        "rankLevel" to rankLevel
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ADMIN PANEL REPOSITORY CALLS ---

    fun observeAdminReports(): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("reports")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { it.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "reports")
                    }
                    throw error
                }
        )
    }

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .limit(100)
                .snapshots()
                .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    fun observeAdminAudits(): Flow<List<AdminAuditEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("adminAudit")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { it.toObjects(AdminAuditEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "adminAudit")
                    }
                    throw error
                }
        )
    }

    suspend fun getSystemConfig(): SystemConfig {
        val uid = auth.currentUser?.uid ?: return SystemConfig()
        return try {
            val snap = db.collection("systemConfig").document("global").get().await()
            snap.toObject(SystemConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: SystemConfig()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(e, OperationType.GET, "systemConfig/global")
            }
            SystemConfig()
        }
    }

    suspend fun invokeAdminAction(action: String, payload: Map<String, Any>): Result<Unit> {
        return try {
            requireUserId()
            functions.getHttpsCallable("adminAction")
                .call(mapOf("action" to action, "payload" to payload))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Direct admin write fallback when local emulator / client rule allows verified admin
            executeDirectAdminFallback(action, payload)
        }
    }

    private suspend fun executeDirectAdminFallback(action: String, payload: Map<String, Any>): Result<Unit> {
        val uid = requireUserId()
        return try {
            when (action) {
                "muteUser" -> {
                    val targetUid = payload["targetUid"] as? String ?: return Result.failure(IllegalArgumentException("targetUid kosong"))
                    val minutes = (payload["minutes"] as? Number)?.toLong() ?: 60L
                    val until = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
                    db.collection("users").document(targetUid).update(
                        mapOf("mutedUntilMs" to until, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    writeAdminAudit(uid, action, "users/$targetUid", "Mute $minutes menit")
                }
                "grantStreakFreeze" -> {
                    val targetUid = payload["targetUid"] as? String ?: return Result.failure(IllegalArgumentException("targetUid kosong"))
                    val addXp = (payload["xp"] as? Number)?.toLong() ?: 50L
                    db.collection("users").document(targetUid).update(
                        mapOf("xp" to FieldValue.increment(addXp), "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    writeAdminAudit(uid, action, "users/$targetUid", "Bonus XP +$addXp")
                }
                "hideChat" -> {
                    val msgId = payload["msgId"] as? String ?: return Result.failure(IllegalArgumentException("msgId kosong"))
                    val hidden = payload["hidden"] as? Boolean ?: true
                    db.collection("publicChat").document(msgId).update(
                        mapOf("hidden" to hidden, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    writeAdminAudit(uid, action, "publicChat/$msgId", "hidden=$hidden")
                }
                "resolveReport" -> {
                    val reportId = payload["reportId"] as? String ?: return Result.failure(IllegalArgumentException("reportId kosong"))
                    val status = payload["status"] as? String ?: "resolved"
                    db.collection("reports").document(reportId).update(
                        mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
                    ).await()
                    writeAdminAudit(uid, action, "reports/$reportId", "status=$status")
                }
                "publishChangelog" -> {
                    val versionName = payload["versionName"] as? String ?: "2.0.0"
                    val versionCode = (payload["versionCode"] as? Number)?.toLong() ?: 5L
                    val title = payload["title"] as? String ?: "Pembaruan Anime-in"
                    val notes = payload["notes"] as? String ?: "-"
                    val ref = db.collection("changelog").document()
                    ref.set(
                        mapOf(
                            "versionName" to versionName,
                            "versionCode" to versionCode,
                            "title" to title,
                            "notes" to notes,
                            "published" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    writeAdminAudit(uid, action, ref.path, "$versionName · $title")
                }
                "updateSystemConfig" -> {
                    val publicChatEnabled = payload["publicChatEnabled"] as? Boolean ?: true
                    val maintenanceMessage = payload["maintenanceMessage"] as? String
                    val enabledSources = (payload["enabledSources"] as? List<*>)?.mapNotNull { it as? String }
                        ?: listOf("SAMEHADAKU", "KURONIME", "MIRAINIME", "OTAKUDESU")
                    val map = buildMap<String, Any> {
                        put("enabledSources", enabledSources)
                        put("publicChatEnabled", publicChatEnabled)
                        maintenanceMessage?.takeIf { it.isNotBlank() }?.let { put("maintenanceMessage", it.take(300)) }
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    db.collection("systemConfig").document("global").set(map, SetOptions.merge()).await()
                    writeAdminAudit(uid, action, "systemConfig/global", "chat=$publicChatEnabled")
                }
                else -> return Result.failure(IllegalArgumentException("Aksi admin tidak dikenal: $action"))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "adminAction/$action")
            Result.failure(e)
        }
    }

    private suspend fun writeAdminAudit(actorUid: String, action: String, targetPath: String, detail: String) {
        runCatching {
            db.collection("adminAudit").document().set(
                mapOf(
                    "actorUid" to actorUid,
                    "action" to action.take(80),
                    "targetPath" to targetPath.take(200),
                    "detail" to detail.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
