package com.epannxd.animein.ui.screens.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.AnimeDetail
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Episode
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.ChipGenre
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.SectionHeader
import com.epannxd.animein.ui.components.ShareAnimeSheet
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.components.VintageShimmerBox
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DetailViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    val currentUser = authRepository.currentUser

    private val _detailState = MutableStateFlow<UiState<AnimeDetail>>(UiState.Loading)
    val detailState: StateFlow<UiState<AnimeDetail>> = _detailState.asStateFlow()

    private val _reverseEpisodes = MutableStateFlow(false)
    val reverseEpisodes: StateFlow<Boolean> = _reverseEpisodes.asStateFlow()

    fun isInWatchlist(slug: String): Flow<Boolean> = repository.isInWatchlist(slug)

    fun historyForSlug(slug: String): StateFlow<WatchHistoryItem?> =
        repository.watchHistory
            .map { list -> list.firstOrNull { it.slug == slug } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun load(slug: String, fallbackTitle: String, fallbackPoster: String, sourceId: AnimeSourceId) {
        viewModelScope.launch {
            _detailState.value = UiState.Loading
            val res = repository.getDetail(slug, sourceId)
            _detailState.value = res.fold(
                onSuccess = { detail ->
                    UiState.Success(
                        detail.copy(
                            title = detail.title.ifBlank { fallbackTitle },
                            posterUrl = detail.posterUrl.ifBlank { fallbackPoster }
                        )
                    )
                },
                onFailure = {
                    UiState.Error(it.message ?: "Server lagi ngambek, coba lagi bentar ya.")
                }
            )
        }
    }

    fun toggleWatchlist(detail: AnimeDetail) {
        viewModelScope.launch {
            repository.toggleWatchlist(detail)
        }
    }

    fun toggleEpisodeOrder() {
        _reverseEpisodes.value = !_reverseEpisodes.value
    }

    fun shareToPublicChat(detail: AnimeDetail, note: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.sendPublicChatMessage(
                rawText = note,
                senderProfile = null,
                sharedAnime = detail
            )
            onDone(
                res.fold(
                    onSuccess = { "Dibagikan ke Ruang Publik!" },
                    onFailure = { it.message ?: "Gagal membagikan anime." }
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    slug: String,
    fallbackTitle: String,
    fallbackPoster: String,
    sourceName: String,
    onBackClick: () -> Unit,
    onPlayEpisode: (AnimeDetail, Episode, Long) -> Unit,
    onGenreClick: (Genre) -> Unit,
    viewModel: DetailViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val sourceId = remember(sourceName) { AnimeSourceId.fromName(sourceName) }
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val inWatchlist by viewModel.isInWatchlist(slug).collectAsStateWithLifecycle(initialValue = false)
    val history by remember(slug) { viewModel.historyForSlug(slug) }.collectAsStateWithLifecycle()
    val reversed by viewModel.reverseEpisodes.collectAsStateWithLifecycle()
    var synopsisExpanded by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(slug, sourceId) {
        viewModel.load(slug, fallbackTitle, fallbackPoster, sourceId)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        when (val state = detailState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    VintageShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp),
                        cornerRadius = 24.dp
                    )
                    VintageShimmerBox(modifier = Modifier.fillMaxWidth().height(90.dp))
                    VintageShimmerBox(modifier = Modifier.fillMaxWidth().height(220.dp))
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.error_server_ngambek),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                VintageButton(
                                    text = stringResource(R.string.error_retry),
                                    onClick = { viewModel.load(slug, fallbackTitle, fallbackPoster, sourceId) }
                                )
                                VintageButton(
                                    text = stringResource(R.string.back),
                                    style = VintageButtonStyle.SECONDARY,
                                    onClick = onBackClick
                                )
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                val detail = state.data
                val episodes = remember(detail.episodes, reversed) {
                    if (reversed) detail.episodes.reversed() else detail.episodes
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Hero cover + glass overlay info
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                        ) {
                            AsyncImage(
                                model = detail.posterUrl,
                                contentDescription = detail.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0x551C1611),
                                                Color(0x221C1611),
                                                tokens.backgroundBase
                                            )
                                        )
                                    )
                            )

                            // Glass overlay bar di atas cover
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.glassSurface.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, tokens.glassBorder),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    IconButton(onClick = onBackClick) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(R.string.back),
                                            tint = tokens.inkPrimary
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = tokens.glassSurface.copy(alpha = 0.88f),
                                        border = BorderStroke(1.dp, tokens.glassBorder),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("detail_share_button")
                                    ) {
                                        IconButton(onClick = { showShareSheet = true }) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = "Bagikan anime",
                                                tint = tokens.inkPrimary
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = tokens.glassSurface.copy(alpha = 0.88f),
                                        border = BorderStroke(1.dp, tokens.glassBorder),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("detail_watchlist_icon_button")
                                    ) {
                                        IconButton(onClick = { viewModel.toggleWatchlist(detail) }) {
                                            Icon(
                                                imageVector = if (inWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                                contentDescription = stringResource(R.string.detail_watchlist_add),
                                                tint = if (inWatchlist) tokens.accentPrimary else tokens.inkPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            // Kartu glass menumpuk di bawah hero cover
                            GlassCard(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = detail.posterUrl,
                                        contentDescription = detail.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(84.dp)
                                            .aspectRatio(2f / 3f)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = detail.title,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = tokens.inkPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        detail.alternativeTitle?.let {
                                            Text(
                                                text = it,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = tokens.inkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            detail.score?.let { sc ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = tokens.accentHighlight.copy(alpha = 0.22f)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Star,
                                                            contentDescription = null,
                                                            tint = tokens.accentHighlight,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(sc, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            listOfNotNull(detail.type, detail.status, detail.studio).forEach { meta ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = tokens.inkPrimary.copy(alpha = 0.08f)
                                                ) {
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = tokens.inkPrimary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tombol aksi utama: Putar + Watchlist
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val targetEp = history?.let { h ->
                                detail.episodes.firstOrNull { it.id == h.episodeId || it.number == h.episodeNumber }
                            } ?: detail.episodes.firstOrNull()

                            VintageButton(
                                text = if (history != null) {
                                    stringResource(R.string.detail_continue_ep, history!!.episodeNumber)
                                } else {
                                    stringResource(R.string.detail_watch_now)
                                },
                                icon = Icons.Filled.PlayArrow,
                                enabled = targetEp != null,
                                onClick = {
                                    targetEp?.let { ep ->
                                        val startPos = if (history?.episodeId == ep.id) history?.positionMs ?: 0L else 0L
                                        onPlayEpisode(detail, ep, startPos)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("detail_play_button")
                            )

                            VintageButton(
                                text = if (inWatchlist) {
                                    stringResource(R.string.detail_watchlist_saved)
                                } else {
                                    stringResource(R.string.detail_watchlist_add)
                                },
                                style = VintageButtonStyle.SECONDARY,
                                icon = if (inWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                onClick = { viewModel.toggleWatchlist(detail) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Sinopsis expandable
                    item {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .animateContentSize(),
                            onClick = { synopsisExpanded = !synopsisExpanded }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.detail_synopsis),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.inkPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = detail.synopsis,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = tokens.inkSecondary,
                                    maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(
                                        if (synopsisExpanded) R.string.detail_read_less else R.string.detail_read_more
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tokens.accentPrimary
                                )
                            }
                        }
                    }

                    // Chip genre
                    if (detail.genres.isNotEmpty()) {
                        item {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                detail.genres.forEach { genre ->
                                    ChipGenre(
                                        label = genre.name,
                                        onClick = { onGenreClick(genre) }
                                    )
                                }
                            }
                        }
                    }

                    // Header daftar episode
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SectionHeader(title = stringResource(R.string.detail_episodes, episodes.size))
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = { viewModel.toggleEpisodeOrder() }) {
                                Icon(
                                    imageVector = Icons.Filled.SwapVert,
                                    contentDescription = "Urutkan episode",
                                    tint = tokens.accentPrimary
                                )
                            }
                        }
                    }

                    items(episodes, key = { it.id }) { ep ->
                        val isLastWatched = history?.episodeId == ep.id || history?.episodeNumber == ep.number
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp)
                                .testTag("episode_item_${ep.number}"),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = {
                                val startPos = if (isLastWatched) history?.positionMs ?: 0L else 0L
                                onPlayEpisode(detail, ep, startPos)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isLastWatched) tokens.accentPrimary else tokens.inkPrimary.copy(alpha = 0.08f)
                                ) {
                                    Text(
                                        text = "Ep ${ep.number}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isLastWatched) Color(0xFFFFFBF2) else tokens.inkPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ep.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    ep.releaseDate?.let {
                                        Text(
                                            text = it,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.inkSecondary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.detail_watch_now),
                                    tint = tokens.accentPrimary
                                )
                            }
                        }
                    }
                }

                if (showShareSheet) {
                    ShareAnimeSheet(
                        detail = detail,
                        isSignedIn = currentUser != null,
                        onShareToPublicChat = { note ->
                            viewModel.shareToPublicChat(detail, note) { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        onMessageCopied = {
                            scope.launch { snackbarHostState.showSnackbar("Tautan animein:// disalin.") }
                        },
                        onDismiss = { showShareSheet = false }
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}
