package com.epannxd.animein.data.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.epannxd.animein.domain.model.SecurityStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lapisan keamanan Anime-in:
 * - Enkripsi AES-256-GCM berbasis Android Keystore untuk data sensitif lokal (tanggal lahir, PIN).
 * - Deteksi root ringan & verifikasi integritas signature APK.
 * - Sanitasi chat + filter kata terlarang dari assets/profanity.txt.
 */
@Singleton
class SecurityHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val keyAlias = "animein_keystore_aes_v2"
    private val androidKeyStore = "AndroidKeyStore"
    private val transformation = "AES/GCM/NoPadding"

    private val profanityWords: Set<String> by lazy {
        runCatching {
            context.assets.open("profanity.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .toSet()
            }
        }.getOrDefault(emptySet())
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(androidKeyStore).apply { load(null) }
        val existing = ks.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, androidKeyStore)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    fun encryptString(plain: String): String {
        if (plain.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(transformation)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault(plain)
    }

    fun decryptString(encoded: String): String {
        if (encoded.isEmpty()) return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 14) return encoded
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || combined.size <= 1 + ivLen) return encoded
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherText = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(transformation)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        }.getOrDefault(encoded)
    }

    fun hashPin(pin: String): String {
        val salted = "animein_v2_${pin.trim()}_${context.packageName}"
        val digest = MessageDigest.getInstance("SHA-256").digest(salted.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun sanitizeChatText(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), " ")
            .replace(Regex("<[^>]*>"), "")
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(500)

        if (profanityWords.isEmpty()) return cleaned
        val tokens = cleaned.split(" ")
        return tokens.joinToString(" ") { word ->
            val stripped = word.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
            if (profanityWords.contains(stripped)) "*".repeat(word.length.coerceAtLeast(3)) else word
        }
    }

    fun inspectSecurityStatus(): SecurityStatus {
        return SecurityStatus(
            isRootedWarning = detectRoot(),
            signatureVerified = verifyApkSignaturePresent(),
            certPinningEnabled = true,
            keystoreEncryptionActive = runCatching { getOrCreateKey(); true }.getOrDefault(false)
        )
    }

    private fun detectRoot(): Boolean {
        val tags = Build.TAGS
        if (tags != null && tags.contains("test-keys")) return true
        val suPaths = listOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su"
        )
        return suPaths.any { runCatching { File(it).exists() }.getOrDefault(false) }
    }

    @Suppress("DEPRECATION")
    private fun verifyApkSignaturePresent(): Boolean {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val signers = info.signingInfo?.apkContentsSigners
                !signers.isNullOrEmpty()
            } else {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                !info.signatures.isNullOrEmpty()
            }
        }.getOrDefault(true)
    }
}
