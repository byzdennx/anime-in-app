package com.epannxd.animein.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.data.repository.SocialRepository
import com.epannxd.animein.data.security.SecurityHelper
import com.epannxd.animein.data.update.GitHubUpdateManager
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.AppThemeMode
import com.epannxd.animein.domain.model.SecurityStatus
import com.epannxd.animein.domain.model.UpdateCheckResult
import com.epannxd.animein.domain.model.UserPreferences
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.GlassTopBar
import com.epannxd.animein.ui.components.SectionHeader
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.BuildConfig
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: AnimeRepository,
    val authRepository: AuthRepository,
    private val socialRepository: SocialRepository,
    private val updateManager: GitHubUpdateManager,
    securityHelper: SecurityHelper
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val adGuardBlockedCount: StateFlow<Int> = repository.adGuardBlockedCount
    val currentUser = authRepository.currentUser
    val updateState: StateFlow<UpdateCheckResult> = updateManager.state
    val securityStatus: SecurityStatus = securityHelper.inspectSecurityStatus()

    fun setTheme(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setSource(source: AnimeSourceId) {
        viewModelScope.launch { repository.setActiveSource(source) }
    }

    fun setAutoFallback(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoFallback(enabled) }
    }

    fun setAdGuard(enabled: Boolean) {
        viewModelScope.launch { repository.setAdGuardEnabled(enabled) }
    }

    fun setPlayerFlagSecure(enabled: Boolean) {
        viewModelScope.launch { repository.setPlayerFlagSecure(enabled) }
    }

    fun verifyBirthDateMillis(utcMillis: Long, onResult: (Int) -> Unit) {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val iso = formatter.format(Date(utcMillis))
        viewModelScope.launch {
            val age = repository.saveBirthDateAndVerify(iso)
            if (authRepository.currentUser.value != null && age >= 17) {
                socialRepository.verifyAgeServerSide(iso)
            }
            onResult(age)
        }
    }

    fun setAdultContentEnabled(enabled: Boolean, pin: String?, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (enabled) {
                val ok = repository.unlockAdultGate(pin)
                onResult(ok)
            } else {
                repository.setAdultContentEnabled(false)
                onResult(true)
            }
        }
    }

    fun saveAdultPin(pin: String?) {
        viewModelScope.launch { repository.setAdultPin(pin) }
    }

    fun checkForUpdates() {
        viewModelScope.launch { updateManager.checkForUpdates(force = true) }
    }

    fun downloadUpdate(release: com.epannxd.animein.domain.model.GithubReleaseInfo) {
        viewModelScope.launch { updateManager.downloadAndVerify(release) }
    }

    fun installDownloadedApk(apkPath: String): Boolean = updateManager.installApk(apkPath)

    fun signOut(context: android.content.Context, onDone: () -> Unit) {
        viewModelScope.launch {
            authRepository.signOut(context)
            onDone()
        }
    }

    fun clearCache(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.clearCaches()
            onDone()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onAboutClick: () -> Unit,
    onOpenLogin: () -> Unit = {},
    onOpenChangelog: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val blockedCount by viewModel.adGuardBlockedCount.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clearedMessage = stringResource(R.string.settings_cache_cleared)

    var showDobPicker by remember { mutableStateOf(false) }
    var showPinUnlockDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    val datePickerState = rememberDatePickerState()

    val availableSources = remember(prefs.isAdultGateActive) {
        if (prefs.isAdultGateActive) AnimeSourceId.entries else AnimeSourceId.publicSources()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopBar(
            title = stringResource(R.string.settings_title),
            onBackClick = onBackClick
        )

        SnackbarHost(hostState = snackbarHostState)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Akun Google
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val user = currentUser
                        if (user != null) {
                            Text(
                                text = "Akun Google Terhubung",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = "${user.displayName ?: "Penonton"} (${user.email ?: "-"})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.inkSecondary
                            )
                            VintageButton(
                                text = "Keluar dari Akun",
                                style = VintageButtonStyle.SECONDARY,
                                icon = Icons.AutoMirrored.Filled.Logout,
                                onClick = {
                                    viewModel.signOut(context) {
                                        scope.launch { snackbarHostState.showSnackbar("Berhasil keluar dari akun Google.") }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_logout_button")
                            )
                        } else {
                            Text(
                                text = "Mode Tamu Aktif",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = "Masuk pakai Google untuk sinkronisasi streak, Ruang Publik, follow, dan DM.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.inkSecondary
                            )
                            VintageButton(
                                text = "Masuk pakai Google",
                                icon = Icons.AutoMirrored.Filled.Login,
                                onClick = onOpenLogin,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_login_button")
                            )
                        }
                    }
                }
            }

            // AdGuard Bawaan + Counter
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = tokens.accentSecondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_adguard_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = tokens.inkPrimary
                            )
                            Text(
                                text = if (prefs.adGuardEnabled) {
                                    stringResource(R.string.settings_adguard_active, blockedCount)
                                } else {
                                    stringResource(R.string.settings_adguard_inactive)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (prefs.adGuardEnabled) tokens.accentSecondary else tokens.inkSecondary
                            )
                        }
                        Switch(
                            checked = prefs.adGuardEnabled,
                            onCheckedChange = viewModel::setAdGuard,
                            colors = SwitchDefaults.colors(checkedTrackColor = tokens.accentPrimary),
                            modifier = Modifier.testTag("settings_adguard_switch")
                        )
                    }
                }
            }

            // Gerbang Usia 17+ & Konten Dewasa (NekoPoi)
            item {
                SectionHeader(title = "Gerbang Usia 17+ & Privasi")
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cake,
                                contentDescription = null,
                                tint = tokens.accentPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Verifikasi Usia 17+",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.inkPrimary
                                )
                                val statusText = when {
                                    prefs.verifiedAge17 -> "Terverifikasi >= 17 tahun (${prefs.birthDateIso ?: "disimpan terenkripsi"})"
                                    prefs.birthDateIso != null -> "Usia di bawah 17 tahun — sumber dewasa terkunci permanen."
                                    else -> "Belum verifikasi tanggal lahir."
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.inkSecondary
                                )
                            }
                            TextButton(onClick = { showDobPicker = true }) {
                                Text("Atur")
                            }
                        }

                        if (prefs.verifiedAge17) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Tampilkan Konten 17+ (NekoPoi)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.inkPrimary
                                    )
                                    Text(
                                        text = if (prefs.isAdultGateActive) {
                                            "Aktif selama 7 hari sejak dibuka."
                                        } else {
                                            "Terkunci. Aktifkan untuk membuka katalog NekoPoi."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.inkSecondary
                                    )
                                }
                                Switch(
                                    checked = prefs.isAdultGateActive,
                                    onCheckedChange = { enable ->
                                        if (enable && prefs.adultPinHash != null) {
                                            pinInput = ""
                                            showPinUnlockDialog = true
                                        } else {
                                            viewModel.setAdultContentEnabled(enable, null) { ok ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        if (ok && enable) "Sumber 17+ NekoPoi dibuka untuk 7 hari."
                                                        else if (!enable) "Konten 17+ disembunyikan kembali."
                                                        else "Verifikasi usia gagal."
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(checkedTrackColor = tokens.accentPrimary),
                                    modifier = Modifier.testTag("settings_adult_gate_switch")
                                )
                            }

                            VintageButton(
                                text = if (prefs.adultPinHash != null) "Ubah / Hapus PIN Kunci 17+" else "Pasang PIN Kunci 17+",
                                style = VintageButtonStyle.SECONDARY,
                                icon = Icons.Filled.Lock,
                                onClick = {
                                    newPinInput = ""
                                    showSetPinDialog = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Pilih Tema Runtime (4 tema)
            item {
                SectionHeader(title = stringResource(R.string.settings_theme_section))
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = prefs.themeMode == mode
                        val desc = when (mode) {
                            AppThemeMode.VINTAGE_GLASS -> stringResource(R.string.theme_vintage_desc)
                            AppThemeMode.LIQUID_GLASS -> stringResource(R.string.theme_liquid_desc)
                            AppThemeMode.COMIC_STYLE -> stringResource(R.string.theme_comic_desc)
                            AppThemeMode.MONO_INK -> stringResource(R.string.theme_mono_desc)
                        }
                        Surface(
                            onClick = { viewModel.setTheme(mode) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) tokens.accentPrimary.copy(alpha = 0.14f) else tokens.glassSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) tokens.accentPrimary else tokens.glassBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_theme_${mode.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.inkPrimary
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.inkSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.accentPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pilih Sumber API Default + Auto Fallback
            item {
                SectionHeader(title = stringResource(R.string.settings_source_section))
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    availableSources.forEach { src ->
                        val selected = prefs.activeSource == src
                        Surface(
                            onClick = { viewModel.setSource(src) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) tokens.accentPrimary.copy(alpha = 0.14f) else tokens.glassSurface,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) tokens.accentPrimary else tokens.glassBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_source_${src.name}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = src.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = tokens.inkPrimary
                                    )
                                    Text(
                                        text = src.tagline,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.inkSecondary
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = tokens.accentPrimary
                                    )
                                }
                            }
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_auto_fallback),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.settings_auto_fallback_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.inkSecondary
                                )
                            }
                            Switch(
                                checked = prefs.autoFallback,
                                onCheckedChange = viewModel::setAutoFallback,
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.accentPrimary)
                            )
                        }
                    }
                }
            }

            // Keamanan & Diagnostik
            item {
                SectionHeader(title = "Keamanan Perangkat & Player")
            }
            item {
                val sec = viewModel.securityStatus
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenLockPortrait,
                                contentDescription = null,
                                tint = tokens.accentPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode Anti-Screenshot Player (FLAG_SECURE)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.inkPrimary
                                )
                                Text(
                                    text = "Blokir tangkapan layar saat pemutar aktif.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.inkSecondary
                                )
                            }
                            Switch(
                                checked = prefs.playerFlagSecure,
                                onCheckedChange = viewModel::setPlayerFlagSecure,
                                colors = SwitchDefaults.colors(checkedTrackColor = tokens.accentPrimary),
                                modifier = Modifier.testTag("settings_flag_secure_switch")
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = tokens.accentSecondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Diagnostik Integritas",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.inkPrimary
                                )
                                Text(
                                    text = "Keystore AES-256-GCM: ${if (sec.keystoreEncryptionActive) "Aktif" else "Fallback"} · " +
                                        "Cert Pinning: ${if (sec.certPinningEnabled) "Aktif" else "Off"} · " +
                                        "Signature: ${if (sec.signatureVerified) "Terverifikasi" else "Tidak Valid"} · " +
                                        "Lingkungan: ${if (sec.isRootedWarning) "Terdeteksi Root (Waspada)" else "Bersih"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (sec.isRootedWarning) tokens.accentPrimary else tokens.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Pembaruan GitHub Releases + What's New
            item {
                SectionHeader(title = "Pembaruan & Rilis (GitHub)")
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Versi terpasang: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.inkPrimary
                        )

                        when (val u = updateState) {
                            is UpdateCheckResult.Idle -> Unit
                            is UpdateCheckResult.Checking -> {
                                Text("Memeriksa rilis terbaru di byzdennx/anime-in-app...", style = MaterialTheme.typography.bodySmall, color = tokens.inkSecondary)
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            is UpdateCheckResult.UpToDate -> {
                                Text("Anime-in sudah memakai versi paling baru.", style = MaterialTheme.typography.bodyMedium, color = tokens.accentSecondary)
                            }
                            is UpdateCheckResult.UpdateAvailable -> {
                                Text(
                                    text = "Tersedia v${u.release.versionName}!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.accentPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = u.release.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.inkSecondary,
                                    maxLines = 4
                                )
                                VintageButton(
                                    text = "Unduh APK & Cek SHA-256",
                                    icon = Icons.Filled.Download,
                                    onClick = { viewModel.downloadUpdate(u.release) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is UpdateCheckResult.Downloading -> {
                                Text("Mengunduh rilis... ${u.progressPercent}%", style = MaterialTheme.typography.bodySmall, color = tokens.inkPrimary)
                                LinearProgressIndicator(
                                    progress = { u.progressPercent / 100f },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is UpdateCheckResult.ReadyToInstall -> {
                                Text(
                                    text = "Checksum SHA-256 cocok! Siap pasang v${u.versionName}.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.accentSecondary
                                )
                                VintageButton(
                                    text = "Pasang Sekarang",
                                    icon = Icons.Filled.SystemUpdate,
                                    onClick = { viewModel.installDownloadedApk(u.apkPath) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            is UpdateCheckResult.Error -> {
                                Text(u.message, style = MaterialTheme.typography.bodySmall, color = tokens.accentPrimary)
                                u.fallbackUrl?.let { url ->
                                    TextButton(onClick = {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                    }) {
                                        Text("Buka Halaman Rilis di Browser")
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            VintageButton(
                                text = "Cek Update",
                                icon = Icons.Filled.SystemUpdate,
                                style = VintageButtonStyle.SECONDARY,
                                onClick = { viewModel.checkForUpdates() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_check_update_button")
                            )
                            VintageButton(
                                text = "What's New",
                                icon = Icons.Filled.HistoryEdu,
                                style = VintageButtonStyle.SECONDARY,
                                onClick = onOpenChangelog,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_changelog_button")
                            )
                        }
                    }
                }
            }

            // Cache & About EpannXD
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VintageButton(
                        text = stringResource(R.string.settings_clear_cache),
                        style = VintageButtonStyle.SECONDARY,
                        icon = Icons.Filled.CleaningServices,
                        onClick = {
                            viewModel.clearCache {
                                scope.launch { snackbarHostState.showSnackbar(clearedMessage) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    VintageButton(
                        text = stringResource(R.string.settings_about),
                        icon = Icons.Filled.Info,
                        onClick = onAboutClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_about_button")
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.made_by_epannxd),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkSecondary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }

    if (showDobPicker) {
        DatePickerDialog(
            onDismissRequest = { showDobPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        showDobPicker = false
                        if (millis != null) {
                            viewModel.verifyBirthDateMillis(millis) { age ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (age >= 17) "Usia terverifikasi ($age tahun)." else "Usia $age tahun — fitur 17+ tetap terkunci."
                                    )
                                }
                            }
                        }
                    }
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showDobPicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showPinUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showPinUnlockDialog = false },
            title = { Text("Masukkan PIN 17+") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 8) pinInput = it },
                    label = { Text("PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val attempt = pinInput
                    showPinUnlockDialog = false
                    viewModel.setAdultContentEnabled(true, attempt) { ok ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (ok) "Katalog 17+ NekoPoi terbuka selama 7 hari." else "PIN tidak cocok."
                            )
                        }
                    }
                }) { Text("Buka") }
            },
            dismissButton = {
                TextButton(onClick = { showPinUnlockDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showSetPinDialog) {
        AlertDialog(
            onDismissRequest = { showSetPinDialog = false },
            title = { Text("Atur PIN Kunci 17+") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Masukkan 4-8 digit PIN, atau kosongkan untuk menghapus kunci PIN.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 8) newPinInput = it },
                        label = { Text("PIN Baru") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleaned = newPinInput.trim().takeIf { it.isNotEmpty() }
                    viewModel.saveAdultPin(cleaned)
                    showSetPinDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (cleaned != null) "PIN 17+ disimpan terenkripsi." else "PIN 17+ dihapus."
                        )
                    }
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showSetPinDialog = false }) { Text("Batal") }
            }
        )
    }
}
