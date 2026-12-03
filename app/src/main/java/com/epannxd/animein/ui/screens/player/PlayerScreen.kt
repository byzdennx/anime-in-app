package com.epannxd.animein.ui.screens.player

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.StreamSource
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.ShareAnimeSheet
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    slug: String,
    episodeId: String,
    episodeNumber: String,
    episodeTitle: String,
    animeTitle: String,
    posterUrl: String,
    sourceName: String,
    initialPositionMs: Long,
    isInPictureInPicture: Boolean = false,
    onEnterPipClick: () -> Unit = {},
    onBackClick: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val tokens = LocalAnimeInTokens.current
    val sourceId = remember(sourceName) { AnimeSourceId.fromName(sourceName) }
    val playbackManager = viewModel.playbackManager
    val exoPlayer = playbackManager.exoPlayer

    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val activeTrack by playbackManager.activeTrack.collectAsStateWithLifecycle()
    val isPlaying by playbackManager.isPlaying.collectAsStateWithLifecycle()
    val isBuffering by playbackManager.isBuffering.collectAsStateWithLifecycle()
    val positionMs by playbackManager.positionMs.collectAsStateWithLifecycle()
    val durationMs by playbackManager.durationMs.collectAsStateWithLifecycle()
    val playbackSpeed by playbackManager.playbackSpeed.collectAsStateWithLifecycle()
    val playerError by playbackManager.playerError.collectAsStateWithLifecycle()

    val currentEp by viewModel.currentEpisode.collectAsStateWithLifecycle()
    val episodes by viewModel.episodes.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()

    val selectedSource = activeTrack?.selectedSource
    var showControls by remember { mutableStateOf(true) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        playbackManager.setPlayerScreenVisible(true)
        onDispose {
            playbackManager.setPlayerScreenVisible(false)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(slug, episodeId, sourceId) {
        viewModel.loadEpisode(
            slug = slug,
            episodeId = episodeId,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            animeTitle = animeTitle,
            posterUrl = posterUrl,
            sourceId = sourceId,
            initialPositionMs = initialPositionMs
        )
    }

    LaunchedEffect(showControls, isPlaying) {
        if (showControls && isPlaying) {
            delay(4000)
            showControls = false
        }
    }

    if (isInPictureInPicture) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = exoPlayer
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    Scaffold(
        containerColor = Color(0xFF14100D),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.aspectRatio(16f / 9f))
                    .background(Color.Black)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showControls = !showControls }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (isBuffering || streamState is UiState.Loading) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = tokens.accentPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.player_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFFF8EB)
                        )
                    }
                }

                if (streamState is UiState.Error || playerError != null) {
                    GlassCard(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(18.dp),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.player_error_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = playerError ?: (streamState as? UiState.Error)?.message.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.inkSecondary
                            )
                            VintageButton(
                                text = stringResource(R.string.player_retry),
                                onClick = {
                                    if (playerError != null && activeTrack != null) {
                                        playbackManager.retryCurrent()
                                    } else {
                                        val ep = currentEp
                                        viewModel.loadEpisode(
                                            slug = slug,
                                            episodeId = ep?.id ?: episodeId,
                                            episodeNumber = ep?.number ?: episodeNumber,
                                            episodeTitle = ep?.title ?: episodeTitle,
                                            animeTitle = animeTitle,
                                            posterUrl = posterUrl,
                                            sourceId = sourceId,
                                            forceReload = true
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xB314100D), Color(0x3314100D), Color(0xCC14100D))
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBackClick) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back),
                                    tint = Color(0xFFFFF8EB)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = animeTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFFFF8EB),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Ep ${currentEp?.number ?: episodeNumber} · ${selectedSource?.quality ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD8CCB8),
                                    maxLines = 1
                                )
                            }
                            IconButton(
                                onClick = { showShareSheet = true },
                                modifier = Modifier.testTag("player_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Bagikan episode",
                                    tint = Color(0xFFFFF8EB)
                                )
                            }
                            IconButton(
                                onClick = onEnterPipClick,
                                modifier = Modifier.testTag("player_pip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureInPictureAlt,
                                    contentDescription = "Picture in Picture",
                                    tint = Color(0xFFFFF8EB)
                                )
                            }
                            selectedSource?.url?.let { streamUrl ->
                                IconButton(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(Uri.parse(streamUrl), "video/*")
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.player_open_external),
                                        tint = Color(0xFFFFF8EB)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                enabled = viewModel.hasPreviousEpisode(),
                                onClick = {
                                    viewModel.getAdjacentEpisode(-1)?.let { prev ->
                                        viewModel.loadEpisode(
                                            slug, prev.id, prev.number, prev.title, animeTitle, posterUrl, sourceId, forceReload = true
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipPrevious,
                                    contentDescription = stringResource(R.string.player_prev_ep),
                                    tint = if (viewModel.hasPreviousEpisode()) Color(0xFFFFF8EB) else Color.Gray,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            IconButton(onClick = { playbackManager.seekTo(positionMs - 10_000L) }) {
                                Icon(
                                    imageVector = Icons.Filled.Replay10,
                                    contentDescription = "Mundur 10 detik",
                                    tint = Color(0xFFFFF8EB),
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = tokens.accentPrimary,
                                modifier = Modifier
                                    .size(56.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                IconButton(onClick = { playbackManager.togglePlayPause() }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                                        tint = Color(0xFFFFFBF2),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            IconButton(onClick = { playbackManager.seekTo(positionMs + 10_000L) }) {
                                Icon(
                                    imageVector = Icons.Filled.Forward10,
                                    contentDescription = "Maju 10 detik",
                                    tint = Color(0xFFFFF8EB),
                                    modifier = Modifier.size(32.dp)
                                )
                            }

                            IconButton(
                                enabled = viewModel.hasNextEpisode(),
                                onClick = {
                                    viewModel.getAdjacentEpisode(1)?.let { next ->
                                        viewModel.loadEpisode(
                                            slug, next.id, next.number, next.title, animeTitle, posterUrl, sourceId, forceReload = true
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = stringResource(R.string.player_next_ep),
                                    tint = if (viewModel.hasNextEpisode()) Color(0xFFFFF8EB) else Color.Gray,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            val safeDuration = durationMs.coerceAtLeast(1L)
                            Slider(
                                value = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                                onValueChange = { frac -> playbackManager.seekTo((frac * safeDuration).toLong()) },
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accentHighlight,
                                    activeTrackColor = tokens.accentPrimary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.height(28.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFF8EB)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        onClick = { showSpeedSheet = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Speed,
                                                contentDescription = stringResource(R.string.player_speed),
                                                tint = Color(0xFFFFF8EB),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "${playbackSpeed}x",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFFF8EB)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        onClick = { showQualitySheet = true },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.HighQuality,
                                                contentDescription = stringResource(R.string.player_quality),
                                                tint = Color(0xFFFFF8EB),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = selectedSource?.quality ?: "HD",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFFFF8EB)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            isFullscreen = !isFullscreen
                                            activity?.requestedOrientation = if (isFullscreen) {
                                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                            } else {
                                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Layar Penuh",
                                            tint = Color(0xFFFFF8EB)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isFullscreen) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(tokens.backgroundBase)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    (streamState as? UiState.Success)?.data?.let { result ->
                        if (result.fallbackUsed) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = tokens.accentHighlight.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, tokens.accentHighlight)
                                ) {
                                    Text(
                                        text = stringResource(R.string.player_fallback_trying, result.usedSource.displayName),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.inkPrimary,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = animeTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.inkPrimary
                        )
                        Text(
                            text = currentEp?.title ?: episodeTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkSecondary
                        )
                    }

                    if (episodes.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.detail_episodes, episodes.size),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.inkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(episodes, key = { it.id }) { ep ->
                            val active = ep.id == currentEp?.id || ep.number == currentEp?.number
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                onClick = {
                                    viewModel.loadEpisode(
                                        slug, ep.id, ep.number, ep.title, animeTitle, posterUrl, sourceId, forceReload = true
                                    )
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Ep ${ep.number}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) tokens.accentPrimary else tokens.inkPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = ep.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (active) tokens.accentPrimary else tokens.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        QualityPickerSheet(
            sources = (streamState as? UiState.Success)?.data?.sources.orEmpty()
                .ifEmpty { activeTrack?.availableSources.orEmpty() },
            selected = selectedSource,
            onSelect = {
                viewModel.selectStreamSource(it)
                showQualitySheet = false
            },
            onDismiss = { showQualitySheet = false }
        )
    }

    if (showSpeedSheet) {
        SpeedPickerSheet(
            currentSpeed = playbackSpeed,
            onSelect = { spd ->
                playbackManager.setPlaybackSpeed(spd)
                showSpeedSheet = false
            },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showShareSheet) {
        ShareAnimeSheet(
            detail = AnimeDetail(
                slug = slug,
                title = animeTitle,
                posterUrl = posterUrl,
                synopsis = "",
                sourceId = sourceId
            ),
            episodeNumber = currentEp?.number ?: episodeNumber,
            isSignedIn = currentUser != null,
            onShareToPublicChat = { note ->
                viewModel.shareToPublicChat(
                    slug = slug,
                    animeTitle = animeTitle,
                    posterUrl = posterUrl,
                    sourceId = sourceId,
                    episodeNumber = currentEp?.number ?: episodeNumber,
                    note = note
                ) { msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            },
            onMessageCopied = {
                scope.launch { snackbarHostState.showSnackbar("Tautan animein:// disalin!") }
            },
            onDismiss = { showShareSheet = false }
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QualityPickerSheet(
    sources: List<StreamSource>,
    selected: StreamSource?,
    onSelect: (StreamSource) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = tokens.backgroundBase) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${stringResource(R.string.player_server)} & ${stringResource(R.string.player_quality)}",
                style = MaterialTheme.typography.titleLarge,
                color = tokens.inkPrimary
            )
            sources.forEach { src ->
                val isSelected = src.url == selected?.url
                Surface(
                    onClick = { onSelect(src) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) tokens.accentPrimary else tokens.glassSurface,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = src.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Color(0xFFFFFBF2) else tokens.inkPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeedPickerSheet(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = tokens.backgroundBase) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.player_speed),
                style = MaterialTheme.typography.titleLarge,
                color = tokens.inkPrimary
            )
            speeds.forEach { spd ->
                val isSelected = spd == currentSpeed
                Surface(
                    onClick = { onSelect(spd) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) tokens.accentPrimary else tokens.glassSurface,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${spd}x",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Color(0xFFFFFBF2) else tokens.inkPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}
