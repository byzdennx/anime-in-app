package com.epannxd.animein.ui.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.StreamSource
import com.epannxd.animein.domain.repository.AnimeRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

data class ActivePlaybackTrack(
    val slug: String,
    val animeTitle: String,
    val posterUrl: String,
    val sourceId: AnimeSourceId,
    val episode: Episode,
    val selectedSource: StreamSource,
    val availableSources: List<StreamSource>
)

@OptIn(UnstableApi::class)
@Singleton
class PlaybackManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val repository: AnimeRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exoPlayer: ExoPlayer by lazy {
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .also { player ->
                player.addListener(playerListener)
            }
    }

    val mediaSession: MediaSession by lazy {
        MediaSession.Builder(context, exoPlayer).build()
    }

    private val _activeTrack = MutableStateFlow<ActivePlaybackTrack?>(null)
    val activeTrack: StateFlow<ActivePlaybackTrack?> = _activeTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    private val _isPlayerScreenVisible = MutableStateFlow(false)
    val isPlayerScreenVisible: StateFlow<Boolean> = _isPlayerScreenVisible.asStateFlow()

    private var episodeMarkedCompleted = false
    private var retryAttempts = 0
    private var accumulatedWatchSec = 0

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            _isPlaying.value = playing
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isBuffering.value = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                _durationMs.value = exoPlayer.duration.coerceAtLeast(0L)
                _playerError.value = null
                retryAttempts = 0
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (retryAttempts < 2) {
                retryAttempts++
                val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                scope.launch {
                    delay(900L * retryAttempts)
                    exoPlayer.seekTo(resumePos)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                }
            } else {
                _playerError.value = error.localizedMessage ?: "Stream gagal diputar, coba kualitas/server lain ya."
            }
        }
    }

    init {
        mediaSession
        scope.launch {
            while (isActive) {
                delay(1000L)
                val track = _activeTrack.value ?: continue
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                _positionMs.value = pos
                _durationMs.value = dur

                if (exoPlayer.isPlaying) {
                    accumulatedWatchSec++
                    if (accumulatedWatchSec >= 5) {
                        val delta = accumulatedWatchSec
                        accumulatedWatchSec = 0
                        val completedNow = !episodeMarkedCompleted && dur > 0L && pos >= (dur * 0.85f)
                        if (completedNow) episodeMarkedCompleted = true
                        scope.launch(Dispatchers.IO) {
                            repository.saveWatchProgress(
                                slug = track.slug,
                                title = track.animeTitle,
                                posterUrl = track.posterUrl,
                                episodeId = track.episode.id,
                                episodeNumber = track.episode.number,
                                episodeTitle = track.episode.title,
                                positionMs = pos,
                                durationMs = dur,
                                sourceId = track.sourceId
                            )
                            repository.recordWatchSeconds(delta, completedNow)
                        }
                    }
                }
            }
        }
    }

    fun setPlayerScreenVisible(visible: Boolean) {
        _isPlayerScreenVisible.value = visible
    }

    fun loadAndPlay(
        slug: String,
        animeTitle: String,
        posterUrl: String,
        sourceId: AnimeSourceId,
        episode: Episode,
        selectedSource: StreamSource,
        availableSources: List<StreamSource>,
        initialPositionMs: Long
    ) {
        val current = _activeTrack.value
        if (current != null &&
            current.slug == slug &&
            current.episode.id == episode.id &&
            current.selectedSource.url == selectedSource.url
        ) {
            if (!exoPlayer.isPlaying && exoPlayer.playbackState == Player.STATE_READY) {
                exoPlayer.play()
            }
            return
        }

        episodeMarkedCompleted = false
        retryAttempts = 0
        _playerError.value = null

        _activeTrack.value = ActivePlaybackTrack(
            slug = slug,
            animeTitle = animeTitle,
            posterUrl = posterUrl,
            sourceId = sourceId,
            episode = episode,
            selectedSource = selectedSource,
            availableSources = availableSources
        )

        prepareMediaItem(
            animeTitle = animeTitle,
            episodeTitle = "Ep ${episode.number} · ${episode.title}",
            posterUrl = posterUrl,
            stream = selectedSource,
            seekToMs = initialPositionMs
        )
    }

    fun switchStreamSourcePreservingPosition(newSource: StreamSource) {
        val track = _activeTrack.value ?: return
        val currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
        retryAttempts = 0
        _playerError.value = null
        _activeTrack.value = track.copy(selectedSource = newSource)
        prepareMediaItem(
            animeTitle = track.animeTitle,
            episodeTitle = "Ep ${track.episode.number} · ${track.episode.title}",
            posterUrl = track.posterUrl,
            stream = newSource,
            seekToMs = currentPos
        )
    }

    private fun prepareMediaItem(
        animeTitle: String,
        episodeTitle: String,
        posterUrl: String,
        stream: StreamSource,
        seekToMs: Long
    ) {
        val metadata = MediaMetadata.Builder()
            .setTitle(animeTitle)
            .setSubtitle(episodeTitle)
            .apply {
                if (posterUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(posterUrl))
                }
            }
            .build()

        val builder = MediaItem.Builder()
            .setUri(stream.url)
            .setMediaMetadata(metadata)
        if (stream.isHls || stream.url.contains(".m3u8", ignoreCase = true)) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        exoPlayer.setMediaItem(builder.build())
        if (seekToMs > 0L) {
            exoPlayer.seekTo(seekToMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        exoPlayer.seekTo(clamped)
        _positionMs.value = clamped
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
        exoPlayer.setPlaybackSpeed(speed)
    }

    fun retryCurrent() {
        val track = _activeTrack.value ?: return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        retryAttempts = 0
        _playerError.value = null
        prepareMediaItem(
            animeTitle = track.animeTitle,
            episodeTitle = "Ep ${track.episode.number} · ${track.episode.title}",
            posterUrl = track.posterUrl,
            stream = track.selectedSource,
            seekToMs = pos
        )
    }

    fun stopAndDismiss() {
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _activeTrack.value = null
        _isPlaying.value = false
        _positionMs.value = 0L
        _durationMs.value = 0L
        _playerError.value = null
    }
}
