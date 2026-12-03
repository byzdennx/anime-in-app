package com.epannxd.animein.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.Genre
import com.epannxd.animein.domain.model.HomeFeed
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.ui.components.AnimePosterCard
import com.epannxd.animein.ui.components.ChipGenre
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.HeroContinueCard
import com.epannxd.animein.ui.components.RankSeal
import com.epannxd.animein.ui.components.SectionHeader
import com.epannxd.animein.ui.components.StreakBadge
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.components.VintageShimmerBox
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R

@Composable
fun HomeScreen(
    onAnimeClick: (AnimeCard) -> Unit,
    onContinueClick: (WatchHistoryItem) -> Unit,
    onGenreClick: (Genre) -> Unit,
    onOpenBrowse: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPublicChat: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    unreadNotificationCount: Int = 0,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val continueItem by viewModel.latestContinueItem.collectAsStateWithLifecycle()
    val streak by viewModel.streakStatus.collectAsStateWithLifecycle()
    val rank by viewModel.rankProgress.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Glass Header dengan Streak, Rank Seal, Chat, Notif, dan Settings
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.displayMedium,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = stringResource(R.string.home_source_badge, prefs.activeSource.displayName),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accentPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        StreakBadge(
                            streakDays = streak.currentStreak,
                            isActiveToday = streak.isTodayCompleted,
                            isBroken = streak.streakWasBrokenRecently && !streak.isTodayCompleted,
                            onClick = onOpenProfile
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = tokens.glassSurface,
                            border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("home_chat_button")
                        ) {
                            IconButton(onClick = onOpenPublicChat) {
                                Icon(
                                    imageVector = Icons.Filled.Forum,
                                    contentDescription = "Ruang Publik",
                                    tint = tokens.accentPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = tokens.glassSurface,
                                border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("home_notifications_button")
                            ) {
                                IconButton(onClick = onOpenNotifications) {
                                    Icon(
                                        imageVector = Icons.Filled.Notifications,
                                        contentDescription = "Notifikasi",
                                        tint = tokens.inkPrimary
                                    )
                                }
                            }
                            if (unreadNotificationCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.accentPrimary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(16.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (unreadNotificationCount > 9) "9+" else "$unreadNotificationCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = androidx.compose.ui.graphics.Color(0xFFFFFBF2)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = tokens.glassSurface,
                            border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("home_settings_button")
                        ) {
                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.settings_title),
                                    tint = tokens.inkPrimary
                                )
                            }
                        }
                    }

                    if (streak.streakWasBrokenRecently && !streak.isTodayCompleted) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.accentPrimary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = stringResource(R.string.home_streak_broken),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.accentPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // Hero Lanjut Nonton jika ada riwayat
        continueItem?.let { item ->
            item {
                HeroContinueCard(
                    item = item,
                    onContinueClick = { onContinueClick(item) },
                    onDetailClick = {
                        onAnimeClick(
                            AnimeCard(
                                slug = item.slug,
                                title = item.title,
                                posterUrl = item.posterUrl,
                                sourceId = item.sourceId
                            )
                        )
                    }
                )
            }
        }

        when (val state = feedState) {
            is UiState.Loading -> {
                item { HomeShimmerSkeleton() }
            }

            is UiState.Error -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.error_server_ngambek),
                                style = MaterialTheme.typography.titleLarge,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.inkSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                VintageButton(
                                    text = stringResource(R.string.error_retry),
                                    icon = Icons.Filled.Refresh,
                                    onClick = { viewModel.loadHome(forceRefresh = true) }
                                )
                                val altSource = AnimeSourceId.publicSources().first { it != prefs.activeSource }
                                VintageButton(
                                    text = "Coba ${altSource.displayName}",
                                    style = VintageButtonStyle.SECONDARY,
                                    onClick = { viewModel.switchSourceQuick(altSource) }
                                )
                            }
                        }
                    }
                }
            }

            is UiState.Success -> {
                val feed: HomeFeed = state.data

                if (feed.topTen.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_top_10),
                            actionText = stringResource(R.string.browse_title),
                            onActionClick = onOpenBrowse
                        )
                    }
                    // Kartu #1 besar asimetris + sisanya carousel
                    item {
                        val spotlight = feed.topTen.first()
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(12.dp),
                            onClick = { onAnimeClick(spotlight) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(106.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(18.dp))
                                ) {
                                    AsyncImage(
                                        model = spotlight.posterUrl,
                                        contentDescription = spotlight.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = tokens.accentPrimary,
                                        shape = RoundedCornerShape(bottomEnd = 12.dp)
                                    ) {
                                        Text(
                                            text = "#1",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color(0xFFFFFBF2),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "PILIHAN REDAKSI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.accentPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = spotlight.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = tokens.inkPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        spotlight.score?.let {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Filled.Star,
                                                    contentDescription = null,
                                                    tint = tokens.accentHighlight,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(it, style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                        spotlight.latestEpisode?.let {
                                            Text(
                                                text = it,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = tokens.inkSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (feed.topTen.size > 1) {
                        item {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                itemsIndexed(feed.topTen.drop(1)) { idx, anime ->
                                    AnimePosterCard(
                                        anime = anime,
                                        rankNumber = idx + 2,
                                        width = 142.dp,
                                        onClick = { onAnimeClick(anime) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (feed.latestEpisodes.isNotEmpty()) {
                    item {
                        SectionHeader(title = stringResource(R.string.home_latest_episodes))
                    }
                    // Grid 2 kolom seragam seimbang
                    val pairs = feed.latestEpisodes.take(12).chunked(2)
                    items(pairs) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowItems.forEach { card ->
                                AnimePosterCard(
                                    anime = card,
                                    onClick = { onAnimeClick(card) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (feed.movies.isNotEmpty()) {
                    item {
                        SectionHeader(title = stringResource(R.string.home_movies))
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(feed.movies) { movie ->
                                AnimePosterCard(
                                    anime = movie,
                                    width = 156.dp,
                                    onClick = { onAnimeClick(movie) }
                                )
                            }
                        }
                    }
                }

                if (feed.genres.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.home_browse_genres),
                            actionText = stringResource(R.string.browse_title),
                            onActionClick = onOpenBrowse
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(feed.genres) { genre ->
                                ChipGenre(
                                    label = genre.name,
                                    onClick = { onGenreClick(genre) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeShimmerSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        VintageShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp),
            cornerRadius = 24.dp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(3) {
                VintageShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(190.dp),
                    cornerRadius = 20.dp
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(2) {
                VintageShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(220.dp),
                    cornerRadius = 20.dp
                )
            }
        }
    }
}
