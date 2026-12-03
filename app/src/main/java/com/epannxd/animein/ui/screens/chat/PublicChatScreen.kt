package com.epannxd.animein.ui.screens.chat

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.epannxd.animein.domain.model.PublicChatMessage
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
class PublicChatViewModel @Inject constructor(
    val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    val currentUser: StateFlow<FirebaseUser?> = authRepository.currentUser

    @OptIn(ExperimentalCoroutinesApi::class)
    val myProfile: StateFlow<UserProfile?> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) flowOf(null)
            else authRepository.observeCurrentUserProfile(user.uid).catch { emit(null) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val chatState: StateFlow<UiState<List<PublicChatMessage>>> = authRepository.currentUser
        .flatMapLatest { user ->
            if (user == null) {
                flowOf(UiState.Loading)
            } else {
                socialRepository.observePublicChat(40L)
                    .map<List<PublicChatMessage>, UiState<List<PublicChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).message ?: "Ruang Publik gagal dimuat."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    fun sendMessage(text: String, replyTo: PublicChatMessage?, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.sendPublicChatMessage(
                rawText = text,
                senderProfile = myProfile.value,
                replyTo = replyTo
            )
            onResult(res.exceptionOrNull()?.message)
        }
    }

    fun react(msgId: String, key: String) {
        viewModelScope.launch {
            socialRepository.togglePublicReaction(msgId, key)
        }
    }

    fun deleteMessage(msgId: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            socialRepository.deletePublicChatMessage(msgId).onFailure {
                onError(it.message ?: "Gagal menghapus pesan.")
            }
        }
    }

    fun reportMessage(msg: PublicChatMessage, reason: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            socialRepository.reportContent("chat", msg.id, msg.authorUid, reason)
                .onSuccess { onDone("Laporan terkirim ke moderator.") }
                .onFailure { onDone(it.message ?: "Gagal mengirim laporan.") }
        }
    }
}

@Composable
fun PublicChatScreen(
    onBackClick: () -> Unit,
    onOpenDmInbox: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenAnimeDetail: (slug: String, title: String, poster: String, source: String) -> Unit,
    viewModel: PublicChatViewModel = hiltViewModel()
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (user == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                GlassTopBar(
                    title = "Ruang Publik",
                    subtitle = "Khusus penonton terdaftar",
                    onBackClick = onBackClick
                )
            }
        ) { inner ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Forum,
                            contentDescription = null,
                            tint = tokens.accentPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Masuk dulu buat ngobrol",
                            style = MaterialTheme.typography.headlineSmall,
                            color = tokens.inkPrimary
                        )
                        Text(
                            text = "Di Mode Tamu kamu bebas eksplor & nonton anime. Untuk Ruang Publik, follow, dan DM, silakan masuk pakai Google.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.inkSecondary
                        )
                        VintageButton(
                            text = "Masuk pakai Google",
                            icon = Icons.AutoMirrored.Filled.Login,
                            onClick = {
                                scope.launch { viewModel.authRepository.signInWithGoogle(context) }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("public_chat_login_button")
                        )
                    }
                }
            }
        }
        return
    }

    val uid = user!!.uid
    key(uid) {
        val state by viewModel.chatState.collectAsStateWithLifecycle()
        val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val listState = rememberLazyListState()

        var messageInput by remember { mutableStateOf("") }
        var replyTarget by remember { mutableStateOf<PublicChatMessage?>(null) }
        var reportTarget by remember { mutableStateOf<PublicChatMessage?>(null) }
        var reportReason by remember { mutableStateOf("") }
        var sending by remember { mutableStateOf(false) }

        val messages = (state as? UiState.Success)?.data.orEmpty()
        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) {
                listState.animateScrollToItem(messages.lastIndex)
            }
        }

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                GlassTopBar(
                    title = "Ruang Publik",
                    subtitle = "Media upload dinonaktifkan · teks & share anime",
                    onBackClick = onBackClick,
                    actions = {
                        Surface(
                            shape = CircleShape,
                            color = tokens.glassSurface,
                            border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("open_dm_inbox_button")
                        ) {
                            IconButton(onClick = onOpenDmInbox) {
                                Icon(
                                    imageVector = Icons.Filled.MailOutline,
                                    contentDescription = "Pesan Pribadi",
                                    tint = tokens.inkPrimary
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (replyTarget != null) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = tokens.accentPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Membalas ${replyTarget!!.authorName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = tokens.accentPrimary
                                    )
                                    Text(
                                        text = replyTarget!!.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyTarget = null },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Batal balas")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { if (it.length <= 500) messageInput = it },
                            placeholder = { Text("Tulis obrolan anime atau @mention...") },
                            singleLine = false,
                            maxLines = 3,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("public_chat_input")
                        )
                        Surface(
                            shape = CircleShape,
                            color = tokens.accentPrimary,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("public_chat_send_button")
                        ) {
                            IconButton(
                                enabled = !sending && messageInput.isNotBlank(),
                                onClick = {
                                    sending = true
                                    val draft = messageInput
                                    val reply = replyTarget
                                    viewModel.sendMessage(draft, reply) { err ->
                                        sending = false
                                        if (err == null) {
                                            messageInput = ""
                                            replyTarget = null
                                        } else {
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Kirim pesan",
                                    tint = Color(0xFFFFFBF2)
                                )
                            }
                        }
                    }
                }
            }
        ) { inner ->
            when (val s = state) {
                is UiState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = tokens.accentPrimary)
                }

                is UiState.Error -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(inner)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = s.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.inkSecondary
                    )
                }

                is UiState.Success -> {
                    if (s.data.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(inner)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Ruang Publik masih sepi nih. Mulai obrolan duluan yuk!",
                                style = MaterialTheme.typography.bodyLarge,
                                color = tokens.inkSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(inner),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(s.data, key = { it.id }) { msg ->
                                PublicChatBubble(
                                    msg = msg,
                                    isMine = msg.authorUid == uid,
                                    isAdmin = myProfile?.isAdminRole == true,
                                    onAuthorClick = {
                                        if (msg.authorUid != uid) {
                                            onOpenUserProfile(msg.authorUid)
                                        }
                                    },
                                    onReplyClick = {
                                        replyTarget = msg
                                        if (!messageInput.contains("@${msg.authorName}")) {
                                            messageInput = "@${msg.authorName} $messageInput"
                                        }
                                    },
                                    onReact = { key -> viewModel.react(msg.id, key) },
                                    onDelete = {
                                        viewModel.deleteMessage(msg.id) { err ->
                                            scope.launch { snackbarHostState.showSnackbar(err) }
                                        }
                                    },
                                    onReport = {
                                        reportReason = ""
                                        reportTarget = msg
                                    },
                                    onOpenSharedAnime = {
                                        if (!msg.animeSlug.isNullOrBlank() && !msg.animeSource.isNullOrBlank()) {
                                            onOpenAnimeDetail(
                                                msg.animeSlug,
                                                msg.animeTitle ?: msg.animeSlug,
                                                msg.animePoster ?: "",
                                                msg.animeSource
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (reportTarget != null) {
            AlertDialog(
                onDismissRequest = { reportTarget = null },
                title = { Text("Laporkan Pesan") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Laporkan pesan dari ${reportTarget!!.authorName} ke moderator.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedTextField(
                            value = reportReason,
                            onValueChange = { if (it.length <= 250) reportReason = it },
                            label = { Text("Alasan (misal: spam / kata kasar)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val target = reportTarget!!
                            val reason = reportReason.ifBlank { "Konten tidak pantas" }
                            reportTarget = null
                            viewModel.reportMessage(target, reason) { note ->
                                scope.launch { snackbarHostState.showSnackbar(note) }
                            }
                        }
                    ) { Text("Kirim") }
                },
                dismissButton = {
                    TextButton(onClick = { reportTarget = null }) { Text("Batal") }
                }
            )
        }
    }
}

@Composable
private fun PublicChatBubble(
    msg: PublicChatMessage,
    isMine: Boolean,
    isAdmin: Boolean,
    onAuthorClick: () -> Unit,
    onReplyClick: () -> Unit,
    onReact: (String) -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onOpenSharedAnime: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isMine, onClick = onAuthorClick)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(tokens.accentPrimary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!msg.animePoster.isNullOrBlank() && !msg.authorAvatar.isNullOrBlank()) {
                        AsyncImage(
                            model = msg.authorAvatar,
                            contentDescription = msg.authorName,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!msg.authorAvatar.isNullOrBlank()) {
                        AsyncImage(
                            model = msg.authorAvatar,
                            contentDescription = msg.authorName,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = msg.authorName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.accentPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isMine) "${msg.authorName} (Kamu)" else msg.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tokens.accentPrimary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = msg.authorRank,
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accentPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                IconButton(onClick = onReplyClick, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "Balas",
                        tint = tokens.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (isMine || isAdmin) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Hapus",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    IconButton(onClick = onReport, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = "Laporkan",
                            tint = tokens.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (!msg.replyToAuthor.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.inkPrimary.copy(alpha = 0.06f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(
                            text = "Balas ${msg.replyToAuthor}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accentPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = msg.replyToPreview.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = msg.text,
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.inkPrimary
            )

            if (!msg.animeTitle.isNullOrBlank()) {
                Surface(
                    onClick = onOpenSharedAnime,
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.glassSurface,
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!msg.animePoster.isNullOrBlank()) {
                            AsyncImage(
                                model = msg.animePoster,
                                contentDescription = msg.animeTitle,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier
                                    .width(44.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = msg.animeTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(msg.animeSource ?: "ARSIP")
                                    if (!msg.animeEpisode.isNullOrBlank()) append(" · Ep ${msg.animeEpisode}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.accentPrimary
                            )
                        }
                    }
                }
            }

            // Reaksi tanpa emoji (pakai Vector Icon + counter)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReactionChip(
                    icon = Icons.Filled.ThumbUp,
                    label = "Suka",
                    count = msg.reactions["like"] ?: 0L,
                    onClick = { onReact("like") }
                )
                ReactionChip(
                    icon = Icons.Filled.LocalFireDepartment,
                    label = "Api",
                    count = msg.reactions["fire"] ?: 0L,
                    onClick = { onReact("fire") }
                )
                ReactionChip(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "Keren",
                    count = msg.reactions["star"] ?: 0L,
                    onClick = { onReact("star") }
                )
            }
        }
    }
}

@Composable
private fun ReactionChip(
    icon: ImageVector,
    label: String,
    count: Long,
    onClick: () -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = tokens.inkPrimary.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, tokens.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tokens.accentPrimary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (count > 0L) "$count" else label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary
            )
        }
    }
}
