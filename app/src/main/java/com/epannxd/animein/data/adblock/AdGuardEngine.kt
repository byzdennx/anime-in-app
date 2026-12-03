package com.epannxd.animein.data.adblock

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayInputStream
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mesin AdGuard bawaan Anime-in:
 * Membaca daftar host dari assets/adblock_hosts.txt, memblokir request iklan/tracker
 * pada level OkHttp & WebView, dan menghitung jumlah blokir sesi berjalan.
 */
@Singleton
class AdGuardEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val blockedHosts: Set<String> by lazy { loadBlocklist() }

    private val _isEnabled = MutableStateFlow(true)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    private val _blockedCount = MutableStateFlow(0)
    val blockedCount: StateFlow<Int> = _blockedCount.asStateFlow()

    fun setEnabled(enabled: Boolean) {
        _isEnabled.value = enabled
    }

    fun shouldBlockHost(host: String?): Boolean {
        if (!_isEnabled.value || host.isNullOrBlank()) return false
        val normalized = host.lowercase(Locale.ROOT).trim().removeSuffix(".")
        if (blockedHosts.contains(normalized)) return true

        // Cek subdomain (misal sub.doubleclick.net -> doubleclick.net)
        var idx = normalized.indexOf('.')
        while (idx != -1 && idx + 1 < normalized.length) {
            val parent = normalized.substring(idx + 1)
            if (blockedHosts.contains(parent)) return true
            idx = normalized.indexOf('.', idx + 1)
        }
        return false
    }

    fun shouldBlockUrl(url: String?): Boolean {
        if (!_isEnabled.value || url.isNullOrBlank()) return false
        val parsedHost = runCatching { Uri.parse(url).host }.getOrNull()
        if (shouldBlockHost(parsedHost)) return true
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("/pagead/") ||
            lower.contains("popunder") ||
            lower.contains("adserver") ||
            lower.contains("vast.xml")
    }

    fun recordBlocked() {
        _blockedCount.update { it + 1 }
    }

    private fun loadBlocklist(): Set<String> {
        return runCatching {
            context.assets.open("adblock_hosts.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim().lowercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .toSet()
            }
        }.getOrDefault(emptySet())
    }
}

/**
 * Interceptor OkHttp yang memutus request iklan/tracker sebelum menyentuh jaringan.
 */
@Singleton
class AdBlockInterceptor @Inject constructor(
    private val adGuardEngine: AdGuardEngine
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val host = request.url.host
        val fullUrl = request.url.toString()

        if (adGuardEngine.shouldBlockHost(host) || adGuardEngine.shouldBlockUrl(fullUrl)) {
            adGuardEngine.recordBlocked()
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(204)
                .message("Blocked by Anime-in AdGuard")
                .body("".toResponseBody("text/plain".toMediaType()))
                .build()
        }
        return chain.proceed(request)
    }
}

/**
 * WebViewClient pelindung untuk fallback konten web jika dibutuhkan:
 * memblokir resource iklan dan mencegah popup/window.open.
 */
class AdGuardWebViewClient(
    private val adGuardEngine: AdGuardEngine
) : WebViewClient() {

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url?.toString()
        if (adGuardEngine.shouldBlockUrl(url)) {
            adGuardEngine.recordBlocked()
            return WebResourceResponse(
                "text/plain",
                "utf-8",
                ByteArrayInputStream(ByteArray(0))
            )
        }
        return super.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString()
        if (adGuardEngine.shouldBlockUrl(url)) {
            adGuardEngine.recordBlocked()
            return true
        }
        return false
    }
}
