package com.epannxd.animein.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.domain.model.AnimeSourceId
import com.epannxd.animein.domain.model.AppThemeMode
import com.epannxd.animein.domain.model.UserPreferences
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.SectionHeader
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repository: AnimeRepository
) : ViewModel() {
    val preferences = repository.preferences.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserPreferences()
    )

    private val _calculatedAge = MutableStateFlow<Int?>(null)
    val calculatedAge: StateFlow<Int?> = _calculatedAge.asStateFlow()

    fun selectTheme(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun selectSource(source: AnimeSourceId) {
        viewModelScope.launch { repository.setActiveSource(source) }
    }

    fun saveBirthDateMillis(utcMillis: Long) {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val iso = formatter.format(Date(utcMillis))
        viewModelScope.launch {
            val age = repository.saveBirthDateAndVerify(iso)
            _calculatedAge.value = age
        }
    }

    fun finishOnboarding(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.completeOnboarding()
            onDone()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val age by viewModel.calculatedAge.collectAsStateWithLifecycle()
    val tokens = LocalAnimeInTokens.current
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_onboarding_cinema_1796295573454),
            contentDescription = stringResource(R.string.onboarding_title),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 28.dp,
                        topEnd = 16.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 30.dp
                    )
                )
        )

        Column {
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.displayMedium,
                color = tokens.inkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = tokens.inkSecondary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppThemeMode.entries.forEach { mode ->
                val selected = prefs.themeMode == mode
                val desc = when (mode) {
                    AppThemeMode.VINTAGE_GLASS -> stringResource(R.string.theme_vintage_desc)
                    AppThemeMode.LIQUID_GLASS -> stringResource(R.string.theme_liquid_desc)
                    AppThemeMode.COMIC_STYLE -> stringResource(R.string.theme_comic_desc)
                    AppThemeMode.MONO_INK -> stringResource(R.string.theme_mono_desc)
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_theme_${mode.id}"),
                    contentPadding = PaddingValues(14.dp),
                    onClick = { viewModel.selectTheme(mode) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) tokens.accentPrimary else tokens.inkPrimary,
                                fontWeight = FontWeight.Bold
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

        SectionHeader(title = stringResource(R.string.onboarding_source_title))
        Text(
            text = stringResource(R.string.onboarding_source_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.inkSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimeSourceId.publicSources().forEach { source ->
                val selected = prefs.activeSource == source
                Surface(
                    onClick = { viewModel.selectSource(source) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) tokens.accentPrimary.copy(alpha = 0.14f) else tokens.glassSurface,
                    border = BorderStroke(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) tokens.accentPrimary else tokens.glassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_source_${source.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.inkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = source.tagline,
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

        // Gerbang Usia (Age Verification 17+)
        SectionHeader(title = "Verifikasi Usia Penonton")
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tanggal lahirmu disimpan terenkripsi untuk mengatur akses sumber katalog aman & fitur gerbang 17+.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = when {
                            prefs.birthDateIso == null -> Icons.Filled.Cake
                            prefs.verifiedAge17 -> Icons.Outlined.VerifiedUser
                            else -> Icons.Outlined.Lock
                        },
                        contentDescription = null,
                        tint = if (prefs.verifiedAge17) tokens.accentSecondary else tokens.accentPrimary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prefs.birthDateIso ?: "Belum dipilih (opsional)",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.inkPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        val note = when {
                            prefs.birthDateIso == null -> "Sumber aman untuk semua usia aktif secara default."
                            prefs.verifiedAge17 -> "Terverifikasi 17+${age?.let { " ($it tahun)" } ?: ""}. Katalog 17+ tetap terkunci hingga kamu buka di Pengaturan."
                            else -> "Usia di bawah 17 tahun — sumber dewasa terkunci otomatis."
                        }
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.inkSecondary
                        )
                    }
                }
                VintageButton(
                    text = if (prefs.birthDateIso == null) "Pilih Tanggal Lahir" else "Ganti Tanggal Lahir",
                    icon = Icons.Filled.Cake,
                    style = VintageButtonStyle.SECONDARY,
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_dob_button")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        VintageButton(
            text = stringResource(R.string.onboarding_start),
            icon = Icons.Filled.PlayArrow,
            onClick = { viewModel.finishOnboarding(onFinished) },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_start_button")
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { viewModel.saveBirthDateMillis(it) }
                        showDatePicker = false
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
