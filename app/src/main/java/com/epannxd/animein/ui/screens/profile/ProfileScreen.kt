package com.epannxd.animein.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.RankTier
import com.epannxd.animein.domain.model.StreakStatus
import com.epannxd.animein.domain.model.UserRankProgress
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.RankSeal
import com.epannxd.animein.ui.components.SectionHeader
import com.epannxd.animein.ui.components.StreakBadge
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.components.VintageRibbonXpBar
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    val currentUser = authRepository.currentUser

    val streakStatus: StateFlow<StreakStatus> = repository.streakStatus
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StreakStatus())

    val rankProgress: StateFlow<UserRankProgress> = repository.rankProgress
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            UserRankProgress(RankTier.MURID, RankTier.PEMBACA, 0, 0, 0.05f, listOf(RankTier.MURID))
        )

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    fun refreshAdminStatus() {
        viewModelScope.launch {
            _isAdmin.value = authRepository.checkIsAdmin(authRepository.currentUser.value)
        }
    }

    fun activateWeeklyFreeze() {
        viewModelScope.launch { repository.useWeeklyStreakFreeze() }
    }

    fun syncCloudStats() {
        viewModelScope.launch {
            val streak = streakStatus.value
            val rank = rankProgress.value
            val res = socialRepository.syncWatchStatsServerSide(
                streakDays = streak.currentStreak,
                bestStreak = streak.bestStreak,
                xpDelta = 0L,
                rankTitle = rank.currentTier.title,
                rankLevel = rank.currentTier.ordinal
            )
            _syncMessage.value = res.fold(
                onSuccess = { "Streak & rank tersinkron ke cloud." },
                onFailure = { "Sync cloud ditunda: ${it.message ?: "cek koneksi"}" }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenPublicChat: () -> Unit,
    onOpenDmList: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenAdminDashboard: () -> Unit,
    unreadNotificationCount: Int = 0,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val streak by viewModel.streakStatus.collectAsStateWithLifecycle()
    val rank by viewModel.rankProgress.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

    LaunchedEffect(currentUser?.uid) {
        viewModel.refreshAdminStatus()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = tokens.inkPrimary
                )
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("profile_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = stringResource(R.string.settings_title),
                        tint = tokens.inkPrimary
                    )
                }
            }
        }

        // Kartu Akun Google / Mode Tamu
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val user = currentUser
                if (user != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (user.photoUrl != null) {
                                AsyncImage(
                                    model = user.photoUrl,
                                    contentDescription = user.displayName ?: "Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = tokens.accentPrimary.copy(alpha = 0.16f),
                                    modifier = Modifier.size(56.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = tokens.accentPrimary,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName ?: "Penonton Anime-in",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = tokens.inkPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = user.email ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.inkSecondary
                                )
                            }
                            IconButton(
                                onClick = { viewModel.syncCloudStats() },
                                modifier = Modifier.testTag("profile_sync_cloud_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = "Sinkronkan ke Cloud",
                                    tint = tokens.accentPrimary
                                )
                            }
                        }
                        syncMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accentSecondary
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Sedang di Mode Tamu",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Masuk pakai Google untuk buka Ruang Publik, DM teman sesama follow, notifikasi cloud, dan backup streak.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkSecondary
                        )
                        VintageButton(
                            text = "Masuk pakai Google",
                            icon = Icons.Filled.Login,
                            onClick = onOpenLogin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_login_cta")
                        )
                    }
                }
            }
        }

        // Hub Sosial & Komunitas
        item {
            SectionHeader(title = "Komunitas & Pembaruan")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VintageButton(
                        text = "Ruang Publik",
                        icon = Icons.Filled.Forum,
                        style = VintageButtonStyle.SECONDARY,
                        onClick = onOpenPublicChat,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_public_chat_button")
                    )
                    VintageButton(
                        text = "Pesan Pribadi",
                        icon = Icons.Filled.ChatBubbleOutline,
                        style = VintageButtonStyle.SECONDARY,
                        onClick = onOpenDmList,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_dm_button")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val notifLabel = if (unreadNotificationCount > 0) "Notifikasi ($unreadNotificationCount)" else "Notifikasi"
                    VintageButton(
                        text = notifLabel,
                        icon = Icons.Filled.Notifications,
                        style = VintageButtonStyle.SECONDARY,
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_notifications_button")
                    )
                    VintageButton(
                        text = "What's New",
                        icon = Icons.Filled.HistoryEdu,
                        style = VintageButtonStyle.SECONDARY,
                        onClick = onOpenChangelog,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_changelog_button")
                    )
                }

                // Admin Panel (Mono Ink) HANYA tampil bagi admin terverifikasi
                if (isAdmin) {
                    VintageButton(
                        text = "Dashboard Admin (Mono Ink)",
                        icon = Icons.Filled.AdminPanelSettings,
                        onClick = onOpenAdminDashboard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_admin_dashboard_button")
                    )
                }
            }
        }

        // Kartu Rank & XP Ribbon
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RankSeal(tier = rank.currentTier, size = 72.dp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rank.currentTier.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = rank.currentTier.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.inkSecondary
                            )
                        }
                    }

                    VintageRibbonXpBar(progress = rank.xpProgress)

                    val nextText = rank.nextTier?.let {
                        "Menuju ${it.title} (${it.minMinutes} menit · ${it.minEpisodes} ep)"
                    } ?: "Rank puncak arsip telah terbuka!"
                    Text(
                        text = nextText,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accentPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Kartu Streak & Freeze Mingguan
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.profile_streak_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = tokens.inkPrimary
                        )
                        StreakBadge(
                            streakDays = streak.currentStreak,
                            isActiveToday = streak.isTodayCompleted,
                            isBroken = streak.streakWasBrokenRecently && !streak.isTodayCompleted
                        )
                    }
                    Text(
                        text = stringResource(R.string.profile_streak_rule),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary
                    )
                    Text(
                        text = "Progres hari ini: ${streak.todayWatchedSeconds}/60 detik",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (streak.isTodayCompleted) tokens.accentSecondary else tokens.accentPrimary
                    )
                    VintageButton(
                        text = if (streak.freezeAvailableThisWeek) {
                            stringResource(R.string.profile_freeze_use)
                        } else {
                            stringResource(R.string.profile_freeze_used)
                        },
                        style = VintageButtonStyle.SECONDARY,
                        icon = Icons.Filled.AcUnit,
                        enabled = streak.freezeAvailableThisWeek,
                        onClick = { viewModel.activateWeeklyFreeze() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Statistik grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatBox(
                    value = "${rank.totalEpisodes}",
                    label = stringResource(R.string.profile_stats_episodes),
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    value = String.format("%.1f", rank.totalMinutes / 60f),
                    label = stringResource(R.string.profile_stats_hours),
                    modifier = Modifier.weight(1f)
                )
                StatBox(
                    value = "${streak.bestStreak}",
                    label = stringResource(R.string.profile_stats_best_streak),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Galeri Segel Rank Terbuka
        item {
            SectionHeader(title = stringResource(R.string.profile_badges_title))
        }
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RankTier.entries.forEach { tier ->
                    val unlocked = rank.unlockedTiers.contains(tier)
                    GlassCard(
                        modifier = Modifier
                            .width(156.dp)
                            .alpha(if (unlocked) 1f else 0.45f),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RankSeal(tier = tier, size = 54.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = tier.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.inkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${tier.minMinutes}m · ${tier.minEpisodes} ep",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    GlassCard(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.accentPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary
            )
        }
    }
}
