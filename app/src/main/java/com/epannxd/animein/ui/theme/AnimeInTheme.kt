package com.epannxd.animein.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.epannxd.animein.domain.model.AppThemeMode
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Membangun Typography dengan kontras tegas: Display 34-38sp serif/karakter vs Body 13-14sp geometris.
 */
fun buildAnimeInTypography(tokens: AnimeInTokens): Typography {
    return Typography(
        displayLarge = TextStyle(
            fontFamily = tokens.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 38.sp,
            lineHeight = 44.sp,
            letterSpacing = (-0.5).sp,
            color = tokens.inkPrimary
        ),
        displayMedium = TextStyle(
            fontFamily = tokens.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.25).sp,
            color = tokens.inkPrimary
        ),
        headlineMedium = TextStyle(
            fontFamily = tokens.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            color = tokens.inkPrimary
        ),
        titleLarge = TextStyle(
            fontFamily = tokens.displayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            color = tokens.inkPrimary
        ),
        titleMedium = TextStyle(
            fontFamily = tokens.bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            color = tokens.inkPrimary
        ),
        bodyLarge = TextStyle(
            fontFamily = tokens.bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = tokens.inkPrimary
        ),
        bodyMedium = TextStyle(
            fontFamily = tokens.bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = tokens.inkSecondary
        ),
        labelLarge = TextStyle(
            fontFamily = tokens.bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.2.sp,
            color = tokens.inkPrimary
        ),
        labelSmall = TextStyle(
            fontFamily = tokens.bodyFont,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.3.sp,
            color = tokens.inkSecondary
        )
    )
}

@Composable
fun AnimeInTheme(
    themeMode: AppThemeMode = AppThemeMode.VINTAGE_GLASS,
    content: @Composable () -> Unit
) {
    val rawTokens = tokensFor(themeMode)
    val bgBase by animateColorAsState(rawTokens.backgroundBase, tween(450), label = "bgBase")
    val bgSec by animateColorAsState(rawTokens.backgroundSecondary, tween(450), label = "bgSec")
    val accent by animateColorAsState(rawTokens.accentPrimary, tween(450), label = "accent")
    val accentSec by animateColorAsState(rawTokens.accentSecondary, tween(450), label = "accentSec")

    val tokens = rawTokens.copy(
        backgroundBase = bgBase,
        backgroundSecondary = bgSec,
        accentPrimary = accent,
        accentSecondary = accentSec
    )

    val colorScheme = lightColorScheme(
        primary = tokens.accentPrimary,
        onPrimary = Color(0xFFFFFBF2),
        secondary = tokens.accentSecondary,
        onSecondary = Color(0xFFFFFBF2),
        tertiary = tokens.accentHighlight,
        background = tokens.backgroundBase,
        onBackground = tokens.inkPrimary,
        surface = tokens.glassSurface,
        onSurface = tokens.inkPrimary,
        surfaceVariant = tokens.backgroundSecondary,
        onSurfaceVariant = tokens.inkSecondary,
        outline = tokens.glassBorder
    )

    val shapes = Shapes(
        small = RoundedCornerShape(tokens.chipRadius),
        medium = RoundedCornerShape(tokens.cardRadius),
        large = RoundedCornerShape(28.dp)
    )

    CompositionLocalProvider(LocalAnimeInTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildAnimeInTypography(tokens),
            shapes = shapes,
            content = content
        )
    }
}

/**
 * Kanvas atmosferik di belakang layar:
 * - Vintage Glass: kertas krem dengan gradien hangat & tekstur grain cetak 5%
 * - Liquid Glass: mesh blob teal-biru mengalir lembut + refraksi cahaya
 * - Comic Style: halftone dots klasik ala komik cetak
 * - Mono Ink: kertas manga putih bersih bertekstur tinta halus
 */
@Composable
fun ThemedBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    val infinite = rememberInfiniteTransition(label = "liquid_mesh")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mesh_phase"
    )

    val grainPoints = remember {
        val rng = Random(2026)
        List(420) {
            Triple(rng.nextFloat(), rng.nextFloat(), rng.nextFloat() * 1.4f + 0.6f)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.backgroundBase, tokens.backgroundSecondary)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (tokens.useLiquidMesh) {
                val c1 = Offset(
                    x = w * (0.28f + 0.16f * cos(phase)),
                    y = h * (0.22f + 0.10f * sin(phase))
                )
                val c2 = Offset(
                    x = w * (0.76f + 0.14f * sin(phase * 0.8f)),
                    y = h * (0.58f + 0.14f * cos(phase * 0.9f))
                )
                val c3 = Offset(
                    x = w * (0.42f + 0.18f * cos(phase * 1.1f)),
                    y = h * (0.85f + 0.08f * sin(phase))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x662A9D8F), Color.Transparent),
                        center = c1,
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = c1
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x553B82F6), Color.Transparent),
                        center = c2,
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = c2
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x4D0E7C86), Color.Transparent),
                        center = c3,
                        radius = w * 0.6f
                    ),
                    radius = w * 0.6f,
                    center = c3
                )
            } else if (tokens.useHalftonePattern) {
                val step = 28.dp.toPx()
                var y = step / 2f
                while (y < h) {
                    var x = step / 2f
                    while (x < w) {
                        drawCircle(
                            color = tokens.inkPrimary.copy(alpha = 0.06f),
                            radius = 2.2.dp.toPx(),
                            center = Offset(x, y)
                        )
                        x += step
                    }
                    y += step
                }
            } else {
                // Sentuhan cahaya hangat vintage di sudut kiri atas
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tokens.accentHighlight.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.15f, h * 0.08f),
                        radius = w * 0.85f
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.15f, h * 0.08f)
                )
            }

            // Tekstur grain halus 4-6% opacity ala kertas cetak vintage
            val grainColor = tokens.inkPrimary.copy(alpha = tokens.grainAlpha)
            grainPoints.forEach { (nx, ny, radius) ->
                drawCircle(
                    color = grainColor,
                    radius = radius,
                    center = Offset(nx * w, ny * h)
                )
            }
        }

        content()
    }
}
