package com.epannxd.animein.ui.screens.dm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.DmMessage
import com.epannxd.animein.domain.model.DmThread
import com.epannxd.animein.domain.model.UiState
import com.epannxd.animein.domain.model.UserProfile
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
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
class DmViewModel @Inject constructor(
    val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    val currentUser: StateFlow<FirebaseUser?> = authRepository.currentUser

    private val activeThreadId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val myProfile: StateFlow<UserProfile?> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(null)
            else authRepository.observeCurrentUserProfile(user.uid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val threadsState: StateFlow<UiState<List<DmThread>>> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(UiState.Loading)
            else socialRepository.observeDmThreads()
                .map<List<DmThread>, UiState<List<DmThread>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Gagal memuat pesan pribadi."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeThread: StateFlow<DmThread?> = activeThreadId
        .flatMapLatest { tid ->
            if (tid.isNullOrBlank() || authRepository.currentUser.value == null) flowOf(null)
            else socialRepository.observeDmThread(tid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<DmMessage>>> = activeThreadId
        .flatMapLatest { tid ->
            if (tid.isNullOrBlank() || authRepository.currentUser.value == null) flowOf(UiState.Loading)
            else socialRepository.observeDmMessages(tid)
                .map<List<DmMessage>, UiState<List<DmMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val fsErr = extractFirestoreException(error)
                    if (fsErr == null && error is CancellationException) throw error
                    emit(UiState.Error((fsErr ?: error).message ?: "Gagal memuat chat."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    fun setActiveThread(threadId: String) {
        if (activeThreadId.value != threadId) {
            activeThreadId.value = threadId
        }
        viewModelScope.launch { socialRepository.markDmThreadRead(threadId) }
    }

    fun toggleGlobalPrivateMute(muted: Boolean) {
        viewModelScope.launch { socialRepository.setGlobalPrivateMute(muted) }
    }

    fun toggleMuteThread(threadId: String, currentlyMuted: Boolean) {
        viewModelScope.launch { socialRepository.toggleMuteDmThread(threadId, !currentlyMuted) }
    }

    fun onTypingChanged(threadId: String, text: String) {
        viewModelScope.launch {
            socialRepository.setTypingIndicator(threadId, text.isNotBlank())
            if (text.isNotBlank()) {
                delay(2500)
                socialRepository.setTypingIndicator(threadId, false)
            }
        }
    }

    fun sendMessage(threadId: String, members: List<String>, text: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val senderName = myProfile.value?.displayName
                ?: currentUser.value?.displayName
                ?: "Penonton"
            socialRepository.sendDmMessage(threadId, members, senderName, text)
            onDone()
        }
    }

    private fun extractFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
}

@Composable
fun DmListScreen(
    onBackClick: () -> Unit,
    onOpenThread: (String) -> Unit,
    viewModel: DmViewModel = hiltViewModel()
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (user == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { GlassTopBar(title = "Pesan Pribadi", onBackClick = onBackClick) }
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Filled.MailOutline, contentDescription = null, tint = tokens.accentPrimary, modifier = Modifier.size(42.dp))
                        Text("Masuk dulu untuk buka DM", style = MaterialTheme.typography.headlineSmall, color = tokens.inkPrimary)
                        Text("DM terbuka otomatis setelah kamu dan temanmu saling follow.", style = MaterialTheme.typography.bodyMedium, color = tokens.inkSecondary)
                        VintageButton(
                            text = "Masuk pakai Google",
                            icon = Icons.AutoMirrored.Filled.Login,
                            onClick = { scope.launch { viewModel.authRepository.signInWithGoogle(context) } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        return
    }

    val uid = user!!.uid
    key(uid) {
        val state by viewModel.threadsState.collectAsStateWithLifecycle()
        val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(
                    title = "Pesan Pribadi",
                    subtitle = "Khusus teman saling follow",
                    onBackClick = onBackClick
                )
            }
        ) { inner ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Senyapkan semua notifikasi DM", style = MaterialTheme.typography.titleMedium, color = tokens.inkPrimary)
                                Text("Pesan tetap masuk, tanpa bunyi notifikasi.", style = MaterialTheme.typography.bodySmall, color = tokens.inkSecondary)
                            }
                            Switch(
                                checked = myProfile?.mutedPrivate == true,
                                onCheckedChange = { viewModel.toggleGlobalPrivateMute(it) }
                            )
                        }
                    }
                }

                when (val s = state) {
                    is UiState.Loading -> item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = tokens.accentPrimary)
                        }
                    }
                    is UiState.Error -> item {
                        Text(s.message, color = tokens.inkSecondary, modifier = Modifier.padding(16.dp))
                    }
                    is UiState.Success -> {
                        if (s.data.isEmpty()) {
                            item {
                                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                                    Text(
                                        text = "Belum ada DM nih. Buka profil teman dari Ruang Publik lalu saling follow untuk mulai DM!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.inkSecondary
                                    )
                                }
                            }
                        } else {
                            items(s.data, key = { it.id }) { thread ->
                                val partnerName = thread.partnerName(uid)
                                val unread = thread.lastMessage.isNotBlank() && !thread.readBy.contains(uid)
                                val isMuted = thread.mutedBy.contains(uid)
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dm_thread_${thread.id}"),
                                    contentPadding = PaddingValues(14.dp),
                                    onClick = { onOpenThread(thread.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(tokens.accentPrimary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = partnerName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.accentPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = partnerName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = tokens.inkPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = thread.lastMessage.ifBlank { "Obrolan baru terbuka — sapa sekarang!" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (unread) tokens.inkPrimary else tokens.inkSecondary,
                                                fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isMuted) {
                                            Icon(
                                                imageVector = Icons.Outlined.NotificationsOff,
                                                contentDescription = "Disenyapkan",
                                                tint = tokens.inkSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (unread) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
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

@Composable
fun DmChatScreen(
    threadId: String,
    onBackClick: () -> Unit,
    onOpenPartnerProfile: (String) -> Unit,
    viewModel: DmViewModel = hiltViewModel()
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val tokens = LocalAnimeInTokens.current
    if (user == null) {
        DmListScreen(onBackClick = onBackClick, onOpenThread = {}, viewModel = viewModel)
        return
    }

    val uid = user!!.uid
    key(uid, threadId) {
        LaunchedEffect(threadId) { viewModel.setActiveThread(threadId) }
        val thread by viewModel.activeThread.collectAsStateWithLifecycle()
        val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
        val listState = rememberLazyListState()
        var textInput by remember { mutableStateOf("") }

        val partnerUid = thread?.partnerUid(uid).orEmpty()
        val partnerName = thread?.partnerName(uid) ?: "Teman Arsip"
        val isMuted = thread?.mutedBy?.contains(uid) == true
        val partnerTyping = thread?.typingUids?.any { it != uid } == true

        val messages = (messagesState as? UiState.Success)?.data.orEmpty()
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
                viewModel.setActiveThread(threadId)
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(
                    title = partnerName,
                    subtitle = if (partnerTyping) "Sedang mengetik..." else "Pesan pribadi",
                    onBackClick = onBackClick,
                    actions = {
                        Surface(
                            shape = CircleShape,
                            color = tokens.glassSurface,
                            border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(onClick = { viewModel.toggleMuteThread(threadId, isMuted) }) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Outlined.NotificationsOff else Icons.Outlined.NotificationsActive,
                                    contentDescription = if (isMuted) "Bunyikan DM" else "Senyapkan DM",
                                    tint = tokens.inkPrimary
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = {
                            if (it.length <= 1000) {
                                textInput = it
                                viewModel.onTypingChanged(threadId, it)
                            }
                        },
                        placeholder = { Text("Tulis pesan pribadi...") },
                        maxLines = 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dm_input")
                    )
                    Surface(
                        shape = CircleShape,
                        color = tokens.accentPrimary,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("dm_send_button")
                    ) {
                        IconButton(
                            enabled = textInput.isNotBlank() && thread != null,
                            onClick = {
                                val members = thread?.memberUids ?: listOf(uid, partnerUid).sorted()
                                val draft = textInput
                                textInput = ""
                                viewModel.sendMessage(threadId, members, draft) {}
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Kirim DM",
                                tint = Color(0xFFFFFBF2)
                            )
                        }
                    }
                }
            }
        ) { inner ->
            when (val s = messagesState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize().padding(inner),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = tokens.accentPrimary)
                }
                is UiState.Error -> Box(
                    modifier = Modifier.fillMaxSize().padding(inner).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(s.message, color = tokens.inkSecondary)
                }
                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(inner),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(s.data, key = { it.id }) { msg ->
                            val isMine = msg.senderUid == uid
                            val isReadByPartner = partnerUid.isNotBlank() && msg.readBy.contains(partnerUid)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isMine) tokens.accentPrimary else tokens.glassSurface,
                                    border = if (isMine) null else BorderStroke(1.dp, tokens.glassBorder),
                                    modifier = Modifier.widthIn(max = 290.dp)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (isMine) Color(0xFFFFFBF2) else tokens.inkPrimary
                                        )
                                        if (isMine) {
                                            Row(
                                                modifier = Modifier.align(Alignment.End),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DoneAll,
                                                    contentDescription = if (isReadByPartner) "Dibaca" else "Terkirim",
                                                    tint = if (isReadByPartner) tokens.accentHighlight else Color(0xBBFFFBF2),
                                                    modifier = Modifier.size(14.dp)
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
}
