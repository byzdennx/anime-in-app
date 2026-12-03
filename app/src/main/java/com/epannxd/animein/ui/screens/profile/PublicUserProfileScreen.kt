package com.epannxd.animein.ui.screens.profile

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.FollowState
import com.epannxd.animein.domain.model.RankTier
import com.epannxd.animein.domain.model.UserProfile
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
import com.epannxd.animein.ui.components.RankSeal
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PublicUserProfileViewModel @Inject constructor(
    val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    private val targetUidFlow = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val myProfile: StateFlow<UserProfile?> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(null)
            else authRepository.observeCurrentUserProfile(user.uid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val targetProfile: StateFlow<UserProfile?> = targetUidFlow
        .flatMapLatest { uid ->
            if (uid.isBlank() || authRepository.currentUser.value == null) flowOf(null)
            else socialRepository.observeUserProfile(uid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val followState: StateFlow<FollowState> = targetUidFlow
        .flatMapLatest { uid ->
            if (uid.isBlank() || authRepository.currentUser.value == null) flowOf(FollowState())
            else socialRepository.observeFollowState(uid).catch { emit(FollowState()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FollowState())

    fun load(targetUid: String) {
        targetUidFlow.value = targetUid
    }

    fun toggleFollow(onResult: (String) -> Unit) {
        val target = targetProfile.value ?: return
        viewModelScope.launch {
            socialRepository.toggleFollow(target, myProfile.value)
                .onSuccess { nowFollowing ->
                    onResult(if (nowFollowing) "Berhasil follow ${target.displayName}" else "Berhenti follow ${target.displayName}")
                }
                .onFailure {
                    onResult(it.message ?: "Gagal memperbarui follow.")
                }
        }
    }

    fun openDm(onThreadReady: (String) -> Unit, onError: (String) -> Unit) {
        val target = targetProfile.value ?: return
        val myName = myProfile.value?.displayName ?: authRepository.currentUser.value?.displayName ?: "Penonton"
        viewModelScope.launch {
            socialRepository.ensureDmThread(target.userId, target.displayName, myName)
                .onSuccess { tid -> onThreadReady(tid) }
                .onFailure { onError(it.message ?: "Belum bisa membuka DM.") }
        }
    }
}

@Composable
fun PublicUserProfileScreen(
    targetUid: String,
    onBackClick: () -> Unit,
    onOpenDmThread: (String) -> Unit,
    viewModel: PublicUserProfileViewModel = hiltViewModel()
) {
    val currentUser by viewModel.authRepository.currentUser.collectAsStateWithLifecycle()
    val tokens = LocalAnimeInTokens.current

    if (currentUser == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { GlassTopBar(title = "Profil Penonton", onBackClick = onBackClick) }
        ) { inner ->
            Box(modifier = Modifier.fillMaxSize().padding(inner).padding(24.dp), contentAlignment = Alignment.Center) {
                Text("Masuk pakai Google untuk melihat profil penonton lain.", color = tokens.inkSecondary)
            }
        }
        return
    }

    key(currentUser!!.uid, targetUid) {
        LaunchedEffect(targetUid) { viewModel.load(targetUid) }
        val profile by viewModel.targetProfile.collectAsStateWithLifecycle()
        val follow by viewModel.followState.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                GlassTopBar(
                    title = profile?.displayName ?: "Profil Penonton",
                    onBackClick = onBackClick
                )
            }
        ) { inner ->
            val p = profile
            if (p == null) {
                Box(modifier = Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = tokens.accentPrimary)
                }
            } else {
                val tier = RankTier.entries.getOrNull(p.rankLevel.toInt()) ?: RankTier.MURID
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (!p.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = p.photoUrl,
                                    contentDescription = p.displayName,
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.High,
                                    modifier = Modifier.size(64.dp).clip(CircleShape)
                                )
                            } else {
                                RankSeal(tier = tier, size = 64.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.displayName, style = MaterialTheme.typography.headlineSmall, color = tokens.inkPrimary)
                                Text("Rank: ${p.rankTitle}", style = MaterialTheme.typography.labelLarge, color = tokens.accentPrimary)
                                Text("Streak ${p.streakDays} hari · ${p.xp} XP", style = MaterialTheme.typography.bodyMedium, color = tokens.inkSecondary)
                            }
                        }
                    }

                    if (p.userId != currentUser!!.uid) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                VintageButton(
                                    text = if (follow.following) "Berhenti Follow" else "Follow",
                                    icon = if (follow.following) Icons.Filled.PersonRemove else Icons.Filled.PersonAdd,
                                    style = if (follow.following) VintageButtonStyle.SECONDARY else VintageButtonStyle.PRIMARY,
                                    onClick = {
                                        viewModel.toggleFollow { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("follow_toggle_button")
                                )

                                if (follow.isMutual) {
                                    VintageButton(
                                        text = "Kirim DM",
                                        icon = Icons.Filled.MailOutline,
                                        onClick = {
                                            viewModel.openDm(
                                                onThreadReady = onOpenDmThread,
                                                onError = { err -> scope.launch { snackbarHostState.showSnackbar(err) } }
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("mutual_dm_button")
                                    )
                                } else {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = tokens.inkPrimary.copy(alpha = 0.06f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = tokens.inkSecondary, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "Saling follow dulu buat DM ya.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = tokens.inkSecondary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
