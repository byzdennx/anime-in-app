package com.epannxd.animein.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.epannxd.animein.domain.model.GithubReleaseInfo
import com.epannxd.animein.domain.model.UpdateCheckResult
import com.example.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient
) {
    private val prefs = context.getSharedPreferences("animein_update_cache", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
    val state: StateFlow<UpdateCheckResult> = _state.asStateFlow()

    suspend fun checkForUpdates(force: Boolean = false) {
        _state.value = UpdateCheckResult.Checking
        withContext(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val cachedAt = prefs.getLong(KEY_CACHED_AT, 0L)
                val cachedJson = prefs.getString(KEY_CACHED_JSON, null)

                val body = if (!force && cachedJson != null && (now - cachedAt) < CACHE_TTL_MS) {
                    cachedJson
                } else {
                    val req = Request.Builder()
                        .url(LATEST_RELEASE_API)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "Anime-in-Android/${BuildConfig.VERSION_NAME}")
                        .build()
                    okHttpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            throw IllegalStateException("GitHub merespons ${resp.code}")
                        }
                        val raw = resp.body?.string().orEmpty()
                        if (raw.isBlank()) throw IllegalStateException("Respons rilis kosong.")
                        prefs.edit()
                            .putLong(KEY_CACHED_AT, now)
                            .putString(KEY_CACHED_JSON, raw)
                            .apply()
                        raw
                    }
                }

                val release = parseReleaseJson(body)
                if (compareSemVer(release.versionName, BuildConfig.VERSION_NAME) > 0 &&
                    release.apkDownloadUrl.isNotBlank()
                ) {
                    _state.value = UpdateCheckResult.UpdateAvailable(release)
                } else {
                    _state.value = UpdateCheckResult.UpToDate
                }
            } catch (e: Exception) {
                _state.value = UpdateCheckResult.Error(
                    message = "Gagal cek pembaruan: ${e.message ?: "periksa koneksi"}",
                    fallbackUrl = RELEASES_HTML_URL
                )
            }
        }
    }

    suspend fun downloadAndVerify(release: GithubReleaseInfo) {
        if (release.apkDownloadUrl.isBlank()) {
            _state.value = UpdateCheckResult.Error(
                message = "Berkas APK rilis belum tersedia.",
                fallbackUrl = release.htmlUrl
            )
            return
        }

        _state.value = UpdateCheckResult.Downloading(0)
        withContext(Dispatchers.IO) {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val apkFile = File(updatesDir, "Anime-in-${release.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk")
            try {
                // 1. Wajib verifikasi SHA-256 dari aset .sha256 rilis GitHub
                val shaUrl = release.sha256DownloadUrl
                if (shaUrl.isNullOrBlank()) {
                    _state.value = UpdateCheckResult.Error(
                        message = "Checksum SHA-256 tidak ditemukan pada rilis ini. Demi keamanan, unduh manual lewat GitHub.",
                        fallbackUrl = release.htmlUrl
                    )
                    return@withContext
                }

                val expectedSha256 = fetchTextUrl(shaUrl)
                    .trim()
                    .split(Regex("\\s+"))
                    .firstOrNull { it.matches(Regex("^[a-fA-F0-9]{64}$")) }
                    ?.lowercase()
                    ?: throw IllegalStateException("Format berkas .sha256 tidak valid.")

                // 2. Unduh APK dengan progress
                val request = Request.Builder()
                    .url(release.apkDownloadUrl)
                    .header("User-Agent", "Anime-in-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                okHttpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Gagal mengunduh APK (${resp.code})")
                    }
                    val body = resp.body ?: throw IllegalStateException("Body unduhan kosong.")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(apkFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var lastPercent = -1
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0) {
                                    val percent = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                    if (percent != lastPercent) {
                                        lastPercent = percent
                                        _state.value = UpdateCheckResult.Downloading(percent)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Hitung SHA-256 APK yang terunduh dan cocokkan secara ketat
                val actualSha256 = computeSha256(apkFile)
                if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    apkFile.delete()
                    _state.value = UpdateCheckResult.Error(
                        message = "Checksum SHA-256 tidak cocok! Berkas dihapus demi keamanan.",
                        fallbackUrl = release.htmlUrl
                    )
                    return@withContext
                }

                _state.value = UpdateCheckResult.ReadyToInstall(apkFile.absolutePath, release.versionName)
            } catch (e: Exception) {
                apkFile.delete()
                _state.value = UpdateCheckResult.Error(
                    message = "Unduhan dibatalkan: ${e.message ?: "kesalahan jaringan"}",
                    fallbackUrl = release.htmlUrl
                )
            }
        }
    }

    fun installApk(apkPath: String): Boolean {
        val file = File(apkPath)
        if (!file.exists()) {
            _state.value = UpdateCheckResult.Error("Berkas APK tidak ditemukan.", RELEASES_HTML_URL)
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(permIntent) }
            return false
        }

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrElse {
            _state.value = UpdateCheckResult.Error("Gagal membuka installer Android.", RELEASES_HTML_URL)
            false
        }
    }

    fun resetState() {
        _state.value = UpdateCheckResult.Idle
    }

    private fun fetchTextUrl(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Anime-in-Android/${BuildConfig.VERSION_NAME}")
            .build()
        return okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Gagal ambil checksum (${resp.code})")
            resp.body?.string().orEmpty()
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun parseReleaseJson(raw: String): GithubReleaseInfo {
        val json = JSONObject(raw)
        val tagName = json.optString("tag_name", BuildConfig.VERSION_NAME)
        val versionName = tagName.removePrefix("v").removePrefix("V").trim()
        val notes = json.optString("body", "Pembaruan performa dan perbaikan bug.")
        val htmlUrl = json.optString("html_url", RELEASES_HTML_URL)

        var apkUrl = ""
        var shaUrl: String? = null
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && apkUrl.isBlank()) {
                    apkUrl = downloadUrl
                } else if (
                    (name.endsWith(".sha256", ignoreCase = true) || name.contains("sha256", ignoreCase = true)) &&
                    shaUrl == null
                ) {
                    shaUrl = downloadUrl
                }
            }
        }

        return GithubReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseNotes = notes,
            apkDownloadUrl = apkUrl,
            sha256DownloadUrl = shaUrl,
            htmlUrl = htmlUrl
        )
    }

    companion object {
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/byzdennx/anime-in-app/releases/latest"
        private const val RELEASES_HTML_URL = "https://github.com/byzdennx/anime-in-app/releases/latest"
        private const val CACHE_TTL_MS = 60L * 60L * 1000L
        private const val KEY_CACHED_AT = "cached_at_ms"
        private const val KEY_CACHED_JSON = "cached_json"

        fun compareSemVer(a: String, b: String): Int {
            val partsA = a.removePrefix("v").removePrefix("V").substringBefore("-").split(".")
                .map { it.toIntOrNull() ?: 0 }
            val partsB = b.removePrefix("v").removePrefix("V").substringBefore("-").split(".")
                .map { it.toIntOrNull() ?: 0 }
            val len = maxOf(partsA.size, partsB.size)
            for (i in 0 until len) {
                val va = partsA.getOrElse(i) { 0 }
                val vb = partsB.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }
    }
}
