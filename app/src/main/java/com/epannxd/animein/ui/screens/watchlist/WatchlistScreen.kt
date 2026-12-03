package com.epannxd.animein.ui.screens.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.domain.model.WatchlistItem
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.ChipGenre
import com.epannxd.animein.ui.components.EmptyArchiveState
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WatchlistViewModel @Inject constructor(
    private val repository: AnimeRepository
) : ViewModel() {

    val watchlist: StateFlow<List<WatchlistItem>> = repository.watchlist
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<WatchHistoryItem>> = repository.watchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun removeFromWatchlist(slug: String) {
        viewModelScope.launch { repository.removeFromWatchlist(slug) }
    }

    fun removeHistory(slug: String) {
        viewModelScope.launch { repository.deleteHistoryItem(slug) }
    }
}

@Composable
fun WatchlistScreen(
    onAnimeClick: (AnimeCard) -> Unit,
    onContinueClick: (WatchHistoryItem) -> Unit,
    viewModel: WatchlistViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.nav_watchlist),
            style = MaterialTheme.typography.displayMedium,
            color = tokens.inkPrimary,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChipGenre(
                label = "${stringResource(R.string.watchlist_tab_saved)} (${watchlist.size})",
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("watchlist_tab_saved")
            )
            ChipGenre(
                label = "${stringResource(R.string.watchlist_tab_history)} (${history.size})",
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("watchlist_tab_history")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedTab == 0) {
            if (watchlist.isEmpty()) {
                EmptyArchiveState(
                    title = stringResource(R.string.watchlist_empty_title),
                    description = stringResource(R.string.watchlist_empty_desc)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(watchlist, key = { it.slug }) { item ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp),
                            onClick = {
                                onAnimeClick(
                                    AnimeCard(
                                        slug = item.slug,
                                        title = item.title,
                                        posterUrl = item.posterUrl,
                                        type = item.type,
                                        score = item.score,
                                        sourceId = item.sourceId
                                    )
                                )
                            }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = item.posterUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = listOfNotNull(item.type, item.score?.let { "Skor $it" }, item.sourceId.displayName)
                                            .joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.inkSecondary
                                    )
                                }
                                IconButton(onClick = { viewModel.removeFromWatchlist(item.slug) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Hapus dari arsip",
                                        tint = tokens.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (history.isEmpty()) {
                EmptyArchiveState(
                    title = stringResource(R.string.history_empty_title),
                    description = stringResource(R.string.history_empty_desc)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(history, key = { it.slug }) { item ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp),
                            onClick = { onContinueClick(item) }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = item.posterUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tokens.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Ep ${item.episodeNumber} · ${item.episodeTitle}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.accentPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(tokens.inkPrimary.copy(alpha = 0.12f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(item.progressFraction.coerceAtLeast(0.05f))
                                                .fillMaxHeight()
                                                .background(tokens.accentPrimary)
                                        )
                                    }
                                }
                                IconButton(onClick = { onContinueClick(item) }) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.detail_watch_now),
                                        tint = tokens.accentPrimary
                                    )
                                }
                                IconButton(onClick = { viewModel.removeHistory(item.slug) }) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Hapus riwayat",
                                        tint = tokens.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
