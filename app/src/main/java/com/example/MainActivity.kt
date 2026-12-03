package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.navigation.AnimeInApp
import com.epannxd.animein.ui.navigation.PendingDeepLink
import com.epannxd.animein.ui.player.PlaybackManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var playbackManager: PlaybackManager

    @Inject
    lateinit var animeRepository: AnimeRepository

    private val isInPipState = MutableStateFlow(false)
    private val pendingDeepLinkState = MutableStateFlow<PendingDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseDeepLinkIntent(intent)

        lifecycleScope.launch {
            animeRepository.preferences.collect { prefs ->
                val secureActive = prefs.playerFlagSecure || prefs.activeSource.isAdultOnly
                if (secureActive) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            lifecycleScope.launch {
                combine(
                    playbackManager.isPlayerScreenVisible,
                    playbackManager.isPlaying
                ) { inPlayer, playing -> inPlayer && playing }
                    .collect { autoEnter ->
                        runCatching {
                            setPictureInPictureParams(
                                PictureInPictureParams.Builder()
                                    .setAspectRatio(Rational(16, 9))
                                    .setAutoEnterEnabled(autoEnter)
                                    .build()
                            )
                        }
                    }
            }
        }

        setContent {
            val isInPip by isInPipState.collectAsState()
            val pendingDeepLink by pendingDeepLinkState.collectAsState()
            AnimeInApp(
                isInPictureInPicture = isInPip,
                pendingDeepLink = pendingDeepLink,
                onDeepLinkConsumed = { pendingDeepLinkState.value = null },
                onEnterPipRequested = { enterPipIfPossible() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDeepLinkIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            if (playbackManager.isPlayerScreenVisible.value && playbackManager.isPlaying.value) {
                enterPipIfPossible()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState.value = isInPictureInPictureMode
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(
                    playbackManager.isPlayerScreenVisible.value && playbackManager.isPlaying.value
                )
            }
            runCatching { enterPictureInPictureMode(builder.build()) }
        }
    }

    private fun parseDeepLinkIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        val parsed = parseAnimeInDeepLink(uri) ?: return
        pendingDeepLinkState.value = parsed
    }

    companion object {
        fun parseAnimeInDeepLink(uri: Uri): PendingDeepLink? {
            if (uri.scheme != "animein") return null
            val host = uri.host.orEmpty()
            val segs = uri.pathSegments.orEmpty()
            return when (host) {
                "watch" -> {
                    val source = segs.getOrNull(0) ?: return null
                    val slug = segs.getOrNull(1) ?: return null
                    val ep = segs.getOrNull(2) ?: "1"
                    PendingDeepLink.Watch(source, slug, ep)
                }
                "anime" -> {
                    val source = segs.getOrNull(0) ?: return null
                    val slug = segs.getOrNull(1) ?: return null
                    PendingDeepLink.Anime(source, slug)
                }
                "dm" -> {
                    val threadId = segs.getOrNull(0) ?: return null
                    PendingDeepLink.Dm(threadId)
                }
                "profile" -> {
                    val uid = segs.getOrNull(0) ?: return null
                    PendingDeepLink.Profile(uid)
                }
                "chat" -> PendingDeepLink.PublicChat
                else -> null
            }
        }
    }
}
