package com.epannxd.animein.ui.screens.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.AppNotification
import com.epannxd.animein.domain.model.ChangelogEntry
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.BuildConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val notificationsState: StateFlow<UiState<List<AppNotification>>> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(UiState.Success(emptyList()))
            else socialRepository.observeNotifications()
                .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Gagal memuat notifikasi."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val changelogs: StateFlow<List<ChangelogEntry>> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(emptyList())
            else socialRepository.observeChangelogs().catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun markRead(nid: String) {
        viewModelScope.launch { socialRepository.markNotificationRead(nid) }
    }
}

@Composable
fun NotificationCenterScreen(
    onBackClick: () -> Unit,
    onDeepLink: (String) -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val user by viewModel.authRepository.currentUser.collectAsStateWithLifecycle()
    val tokens = LocalAnimeInTokens.current

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            GlassTopBar(
                title = "Pusat Notifikasi",
                subtitle = "Episode baru, DM & pembaruan app",
                onBackClick = onBackClick
            )
        }
    ) { inner ->
        if (user == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(inner).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Masuk pakai Google agar notifikasi tersinkron antar perangkat.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.inkSecondary
                )
            }
            return@Scaffold
        }

        key(user!!.uid) {
            val state by viewModel.notificationsState.collectAsStateWithLifecycle()
            when (val s = state) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize().padding(inner),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = tokens.accentPrimary) }

                is UiState.Error -> Box(
                    modifier = Modifier.fillMaxSize().padding(inner).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) { Text(s.message, color = tokens.inkSecondary) }

                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(inner).padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.NotificationsNone, contentDescription = null, tint = tokens.inkSecondary, modifier = Modifier.size(44.dp))
                                Text("Belum ada notifikasi nih.", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(inner),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(s.data, key = { it.id }) { notif ->
                                val icon = when (notif.channel) {
                                    "episode" -> Icons.Filled.PlayCircleOutline
                                    "dm" -> Icons.Filled.MailOutline
                                    "anime" -> Icons.Filled.NewReleases
                                    else -> Icons.Filled.Campaign
                                }
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(14.dp),
                                    onClick = {
                                        viewModel.markRead(notif.id)
                                        notif.deepLink?.takeIf { it.isNotBlank() }?.let(onDeepLink)
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = tokens.accentPrimary)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = notif.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tokens.inkPrimary,
                                                fontWeight = if (!notif.read) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = notif.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = tokens.inkSecondary
                                            )
                                        }
                                        if (!notif.read) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(tokens.accentPrimary)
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogSheet(
    remoteEntries: List<ChangelogEntry>,
    onDismiss: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    val items = remoteEntries.ifEmpty {
        listOf(
            ChangelogEntry(
                id = "local_v2",
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                title = "Anime-in v2: Ruang Publik, DM, PiP & Keamanan",
                notes = "• Google Sign-In + Mode Tamu opsional\n" +
                    "• Ruang Publik real-time & Share Anime langsung\n" +
                    "• Follow mutual & DM dengan indikator mengetik\n" +
                    "• Picture-in-Picture & Miniplayer mengambang\n" +
                    "• Gerbang Usia 17+, NekoPoi, Admin Mono Ink & Updater GitHub"
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = tokens.backgroundBase
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Apa yang Baru di Anime-in",
                style = MaterialTheme.typography.headlineSmall,
                color = tokens.inkPrimary
            )
            items.forEach { entry ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.glassSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "v${entry.versionName} · ${entry.title}",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.accentPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = entry.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
