package com.epannxd.animein.ui.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.epannxd.animein.data.repository.AuthRepository
import com.epannxd.animein.ui.components.GlassCard
import com.epannxd.animein.ui.components.VintageButton
import com.epannxd.animein.ui.components.VintageButtonStyle
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    val authRepository: AuthRepository
) : ViewModel() {
    fun chooseGuest(onDone: () -> Unit) {
        viewModelScope.launch {
            authRepository.continueAsGuest()
            onDone()
        }
    }
}

@Composable
fun LoginScreen(
    onAuthenticated: () -> Unit,
    onContinueGuest: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_onboarding_cinema_1796295573454),
                contentDescription = "Anime-in Cinema Archive",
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

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Masuk ke Ruang Arsip",
                        style = MaterialTheme.typography.displaySmall,
                        color = tokens.inkPrimary
                    )
                    Text(
                        text = "Sinkronkan streak, rank penonton, Ruang Publik, serta pesan pribadi dengan akun Google-mu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.inkSecondary
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    VintageButton(
                        text = "Masuk pakai Google",
                        icon = Icons.AutoMirrored.Filled.Login,
                        isLoading = isLoading,
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                val res = viewModel.authRepository.signInWithGoogle(context)
                                isLoading = false
                                res.onSuccess {
                                    onAuthenticated()
                                }.onFailure { err ->
                                    if (err !is GetCredentialCancellationException) {
                                        errorMessage = err.message ?: "Login gagal, cek koneksi ya."
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_button")
                    )

                    VintageButton(
                        text = "Lanjut sebagai Tamu",
                        icon = Icons.Outlined.Explore,
                        style = VintageButtonStyle.SECONDARY,
                        enabled = !isLoading,
                        onClick = { viewModel.chooseGuest(onContinueGuest) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_mode_button")
                    )

                    Text(
                        text = "Mode tamu tetap bisa nonton & cari anime, tapi fitur chat & follow butuh login Google.",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                text = "Anime-in · oleh EpannXD",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.inkSecondary
            )
        }
    }
}
