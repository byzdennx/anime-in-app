package com.epannxd.animein.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.epannxd.animein.domain.repository.AnimeRepository
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.sin

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val authRepository: com.epannxd.animein.data.repository.AuthRepository
) : ViewModel() {
    val preferences = repository.preferences

    suspend fun resolveNextDestination(context: android.content.Context): String {
        val prefs = repository.preferences.first()
        if (!prefs.onboardingCompleted) return "onboarding"
        if (authRepository.currentUser.value == null && !prefs.guestMode) {
            authRepository.attemptAutoSignIn(context)
        }
        return if (authRepository.currentUser.value != null || prefs.guestMode) "home" else "login"
    }
}

@Composable
fun SplashScreen(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToHome: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val tokens = LocalAnimeInTokens.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val stampScale = remember { Animatable(2.1f) }
    val stampAlpha = remember { Animatable(0f) }
    val stampRotation = remember { Animatable(-18f) }
    val textAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        stampAlpha.animateTo(1f, tween(280))
        stampScale.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        )
        stampRotation.animateTo(-4f, tween(320, easing = FastOutSlowInEasing))
        textAlpha.animateTo(1f, tween(400))
        delay(850)
        when (viewModel.resolveNextDestination(context)) {
            "onboarding" -> onNavigateToOnboarding()
            "login" -> onNavigateToLogin()
            else -> onNavigateToHome()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Segel lilin stempel vintage animasi
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .scale(stampScale.value)
                    .alpha(stampAlpha.value)
                    .rotate(stampRotation.value),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val path = Path()
                    val notches = 16
                    for (i in 0 until notches * 2) {
                        val angle = (i * Math.PI / notches).toFloat()
                        val rad = if (i % 2 == 0) r * 0.96f else r * 0.87f
                        val x = center.x + rad * cos(angle)
                        val y = center.y + rad * sin(angle)
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = tokens.accentPrimary)
                    drawCircle(
                        color = Color(0x66FFF8EB),
                        radius = r * 0.72f,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    // Ikon play vintage di dalam segel
                    val tri = Path().apply {
                        moveTo(center.x - r * 0.16f, center.y - r * 0.24f)
                        lineTo(center.x + r * 0.28f, center.y)
                        lineTo(center.x - r * 0.16f, center.y + r * 0.24f)
                        close()
                    }
                    drawPath(tri, color = Color(0xFFFFF8EB))
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier.alpha(textAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge,
                    color = tokens.inkPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.splash_by),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.brand_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkSecondary
                )
            }
        }
    }
}
