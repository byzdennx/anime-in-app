package com.epannxd.animein.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.domain.model.AdminAuditEntry
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.AppThemeMode
import com.epannxd.animein.domain.model.ModerationReport
import com.epannxd.animein.domain.model.SystemConfig
import com.epannxd.animein.domain.model.UserProfile
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.theme.AnimeInTheme
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository
) : ViewModel() {

    private val _isVerifiedAdmin = MutableStateFlow<Boolean?>(null)
    val isVerifiedAdmin: StateFlow<Boolean?> = _isVerifiedAdmin.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val users: StateFlow<List<UserProfile>> = isVerifiedAdmin
        .flatMapLatest { ok ->
            if (ok == true) socialRepository.observeAllUsersAdmin().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val reports: StateFlow<List<ModerationReport>> = isVerifiedAdmin
        .flatMapLatest { ok ->
            if (ok == true) socialRepository.observeAdminReports().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val audits: StateFlow<List<AdminAuditEntry>> = isVerifiedAdmin
        .flatMapLatest { ok ->
            if (ok == true) socialRepository.observeAdminAudits().catch { emit(emptyList()) }
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _systemConfig = MutableStateFlow(SystemConfig())
    val systemConfig: StateFlow<SystemConfig> = _systemConfig.asStateFlow()

    fun verifyAccess() {
        viewModelScope.launch {
            val ok = authRepository.checkIsAdmin(authRepository.currentUser.value)
            _isVerifiedAdmin.value = ok
            if (ok) {
                _systemConfig.value = socialRepository.getSystemConfig()
            }
        }
    }

    fun muteUser(targetUid: String, minutes: Long, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.invokeAdminAction(
                "muteUser",
                mapOf("targetUid" to targetUid, "minutes" to minutes)
            )
            onDone(res.fold({ if (minutes > 0) "User di-mute $minutes menit." else "Mute dicabut." }, { it.message ?: "Gagal." }))
        }
    }

    fun grantBonusXp(targetUid: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.invokeAdminAction(
                "grantStreakFreeze",
                mapOf("targetUid" to targetUid, "xp" to 50L)
            )
            onDone(res.fold({ "+50 XP diberikan." }, { it.message ?: "Gagal." }))
        }
    }

    fun hideChatAndResolve(report: ModerationReport, onDone: (String) -> Unit) {
        viewModelScope.launch {
            if (report.targetType == "chat" && report.targetId.isNotBlank()) {
                socialRepository.invokeAdminAction("hideChat", mapOf("msgId" to report.targetId, "hidden" to true))
            }
            val res = socialRepository.invokeAdminAction(
                "resolveReport",
                mapOf("reportId" to report.id, "status" to "resolved")
            )
            onDone(res.fold({ "Konten disembunyikan & laporan selesai." }, { it.message ?: "Gagal." }))
        }
    }

    fun updateReportStatus(reportId: String, status: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.invokeAdminAction(
                "resolveReport",
                mapOf("reportId" to reportId, "status" to status)
            )
            onDone(res.fold({ "Status laporan: $status" }, { it.message ?: "Gagal." }))
        }
    }

    fun publishChangelog(versionName: String, title: String, notes: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.invokeAdminAction(
                "publishChangelog",
                mapOf(
                    "versionName" to versionName.ifBlank { BuildConfig.VERSION_NAME },
                    "versionCode" to BuildConfig.VERSION_CODE,
                    "title" to title,
                    "notes" to notes
                )
            )
            onDone(res.fold({ "Changelog dipublikasikan." }, { it.message ?: "Gagal publish changelog." }))
        }
    }

    fun saveSystemConfig(
        publicChatEnabled: Boolean,
        maintenanceMessage: String,
        enabledSources: List<String>,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            val payload = buildMap<String, Any> {
                put("publicChatEnabled", publicChatEnabled)
                put("enabledSources", enabledSources)
                if (maintenanceMessage.isNotBlank()) put("maintenanceMessage", maintenanceMessage)
            }
            val res = socialRepository.invokeAdminAction("updateSystemConfig", payload)
            if (res.isSuccess) {
                _systemConfig.value = socialRepository.getSystemConfig()
            }
            onDone(res.fold({ "Konfigurasi sistem disimpan." }, { it.message ?: "Gagal menyimpan konfigurasi." }))
        }
    }
}

@Composable
fun AdminDashboardScreen(
    onBackClick: () -> Unit,
    viewModel: AdminDashboardViewModel = hiltViewModel()
) {
    // Panel Admin wajib menggunakan tema Mono Ink
    AnimeInTheme(themeMode = AppThemeMode.MONO_INK) {
        val tokens = LocalAnimeInTokens.current
        val isVerified by viewModel.isVerifiedAdmin.collectAsStateWithLifecycle()
        val users by viewModel.users.collectAsStateWithLifecycle()
        val reports by viewModel.reports.collectAsStateWithLifecycle()
        val audits by viewModel.audits.collectAsStateWithLifecycle()
        val systemConfig by viewModel.systemConfig.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        var selectedTab by remember { mutableIntStateOf(0) }

        LaunchedEffect(Unit) {
            viewModel.verifyAccess()
        }

        Scaffold(
            containerColor = tokens.backgroundBase,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                GlassTopBar(
                    title = "Admin Mono Ink",
                    subtitle = "Panel kontrol EpannXD",
                    onBackClick = onBackClick
                )
            }
        ) { inner ->
            when (isVerified) {
                null -> Box(
                    modifier = Modifier.fillMaxSize().padding(inner),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = tokens.accentPrimary)
                }

                false -> Box(
                    modifier = Modifier.fillMaxSize().padding(inner).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                tint = tokens.accentPrimary
                            )
                            Text(
                                text = "Akses Ditolak",
                                style = MaterialTheme.typography.headlineSmall,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = "Hanya akun admin terverifikasi yang dapat membuka panel ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.inkSecondary
                            )
                            VintageButton(text = "Kembali", onClick = onBackClick, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                true -> {
                    val tabs = listOf("Pengguna", "Moderasi", "Sistem", "Audit")
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(inner)
                            .navigationBarsPadding()
                    ) {
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = tokens.backgroundBase,
                            contentColor = tokens.accentPrimary
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                Tab(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    text = { Text(label, maxLines = 1) }
                                )
                            }
                        }

                        when (selectedTab) {
                            0 -> AdminUsersTab(
                                users = users,
                                onMute = { uid, min ->
                                    viewModel.muteUser(uid, min) { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onBonusXp = { uid ->
                                    viewModel.grantBonusXp(uid) { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            )

                            1 -> AdminModerationTab(
                                reports = reports,
                                onHideAndResolve = { report ->
                                    viewModel.hideChatAndResolve(report) { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onResolve = { id, status ->
                                    viewModel.updateReportStatus(id, status) { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            )

                            2 -> AdminSystemTab(
                                currentConfig = systemConfig,
                                onPublishChangelog = { ver, title, notes ->
                                    viewModel.publishChangelog(ver, title, notes) { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onSaveConfig = { chatOn, maint, sources ->
                                    viewModel.saveSystemConfig(chatOn, maint, sources) { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            )

                            3 -> AdminAuditTab(
                                userCount = users.size,
                                openReportCount = reports.count { it.status == "open" },
                                audits = audits
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUsersTab(
    users: List<UserProfile>,
    onMute: (String, Long) -> Unit,
    onBonusXp: (String) -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(users, query) {
        if (query.isBlank()) users else users.filter {
            it.displayName.contains(query, ignoreCase = true) || it.userId.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Cari nama atau UID pengguna") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(filtered, key = { it.userId.ifBlank { it.id } }) { u ->
            val uid = u.userId.ifBlank { u.id }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${u.displayName} (${u.rankTitle})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.inkPrimary
                    )
                    Text(
                        text = "UID: $uid · Streak ${u.streakDays} · XP ${u.xp} · Role: ${u.role}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.inkSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VintageButton(
                            text = if (u.isCurrentlyMuted) "Unmute" else "Mute 60m",
                            style = VintageButtonStyle.SECONDARY,
                            onClick = { onMute(uid, if (u.isCurrentlyMuted) 0L else 60L) },
                            modifier = Modifier.weight(1f)
                        )
                        VintageButton(
                            text = "+50 XP",
                            onClick = { onBonusXp(uid) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminModerationTab(
    reports: List<ModerationReport>,
    onHideAndResolve: (ModerationReport) -> Unit,
    onResolve: (String, String) -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (reports.isEmpty()) {
            item {
                Text(
                    "Antrean moderasi bersih. Belum ada laporan baru.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = tokens.inkSecondary
                )
            }
        }
        items(reports, key = { it.id }) { report ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${report.targetType.uppercase()} · Status: ${report.status}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.accentPrimary
                    )
                    Text(
                        text = "Alasan: ${report.reason}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkPrimary
                    )
                    Text(
                        text = "Target ID: ${report.targetId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.inkSecondary
                    )
                    if (report.status == "open") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VintageButton(
                                text = "Sembunyikan",
                                icon = Icons.Filled.VisibilityOff,
                                onClick = { onHideAndResolve(report) },
                                modifier = Modifier.weight(1f)
                            )
                            VintageButton(
                                text = "Selesai",
                                icon = Icons.Filled.Check,
                                style = VintageButtonStyle.SECONDARY,
                                onClick = { onResolve(report.id, "resolved") },
                                modifier = Modifier.weight(1f)
                            )
                            VintageButton(
                                text = "Tolak",
                                icon = Icons.Filled.Close,
                                style = VintageButtonStyle.SECONDARY,
                                onClick = { onResolve(report.id, "dismissed") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSystemTab(
    currentConfig: SystemConfig,
    onPublishChangelog: (String, String, String) -> Unit,
    onSaveConfig: (Boolean, String, List<String>) -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    var verName by remember { mutableStateOf(BuildConfig.VERSION_NAME) }
    var chTitle by remember { mutableStateOf("") }
    var chNotes by remember { mutableStateOf("") }

    var chatEnabled by remember(currentConfig) { mutableStateOf(currentConfig.publicChatEnabled) }
    var maintenanceMsg by remember(currentConfig) { mutableStateOf(currentConfig.maintenanceMessage.orEmpty()) }
    var selectedSources by remember(currentConfig) { mutableStateOf(currentConfig.enabledSources.toSet()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Terbitkan Changelog Baru",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.inkPrimary
                    )
                    OutlinedTextField(
                        value = verName,
                        onValueChange = { verName = it },
                        label = { Text("Versi (cth 2.0.1)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = chTitle,
                        onValueChange = { chTitle = it },
                        label = { Text("Judul Rilis") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = chNotes,
                        onValueChange = { chNotes = it },
                        label = { Text("Catatan Pembaruan") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VintageButton(
                        text = "Publikasikan Changelog",
                        icon = Icons.Filled.Publish,
                        enabled = chTitle.isNotBlank() && chNotes.isNotBlank(),
                        onClick = {
                            onPublishChangelog(verName, chTitle, chNotes)
                            chTitle = ""
                            chNotes = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_publish_changelog")
                    )
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Konfigurasi Sistem Global",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.inkPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ruang Publik Aktif", modifier = Modifier.weight(1f), color = tokens.inkPrimary)
                        Switch(checked = chatEnabled, onCheckedChange = { chatEnabled = it })
                    }
                    OutlinedTextField(
                        value = maintenanceMsg,
                        onValueChange = { maintenanceMsg = it },
                        label = { Text("Pesan Maintenance (opsional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Sumber API Aktif:", style = MaterialTheme.typography.labelLarge, color = tokens.inkSecondary)
                    AnimeSourceId.entries.forEach { src ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = selectedSources.contains(src.name),
                                onCheckedChange = { checked ->
                                    selectedSources = if (checked) selectedSources + src.name else selectedSources - src.name
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(src.displayName, color = tokens.inkPrimary)
                        }
                    }
                    VintageButton(
                        text = "Simpan Konfigurasi",
                        icon = Icons.Filled.Save,
                        onClick = { onSaveConfig(chatEnabled, maintenanceMsg, selectedSources.toList()) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminAuditTab(
    userCount: Int,
    openReportCount: Int,
    audits: List<AdminAuditEntry>
) {
    val tokens = LocalAnimeInTokens.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(modifier = Modifier.weight(1f)) {
                    Column {
                        Text("$userCount", style = MaterialTheme.typography.headlineMedium, color = tokens.accentPrimary)
                        Text("Pengguna Terdaftar", style = MaterialTheme.typography.labelSmall, color = tokens.inkSecondary)
                    }
                }
                GlassCard(modifier = Modifier.weight(1f)) {
                    Column {
                        Text("$openReportCount", style = MaterialTheme.typography.headlineMedium, color = tokens.accentPrimary)
                        Text("Laporan Terbuka", style = MaterialTheme.typography.labelSmall, color = tokens.inkSecondary)
                    }
                }
            }
        }
        items(audits, key = { it.id }) { audit ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${audit.action} · ${audit.targetPath}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = tokens.inkPrimary
                    )
                    Text(
                        text = audit.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.inkSecondary
                    )
                }
            }
        }
    }
}
