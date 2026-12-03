package com.epannxd.animein.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.epannxd.animein.domain.model.RankTier
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R
import kotlin.math.cos
import kotlin.math.sin

/**
 * Badge Streak kustom dengan gambar api vektor Canvas (tanpa emoji!).
 */
@Composable
fun StreakBadge(
    streakDays: Int,
    isActiveToday: Boolean,
    isBroken: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    val pulseTransition = rememberInfiniteTransition(label = "flame_pulse")
    val flameScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flame_scale"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isBroken) tokens.inkPrimary.copy(alpha = 0.1f) else tokens.glassSurface,
        border = BorderStroke(
            tokens.borderWidth,
            if (isActiveToday) tokens.accentPrimary else tokens.glassBorder
        ),
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val w = size.width
                val h = size.height
                val s = if (isActiveToday && !isBroken) flameScale else 1f
                val cx = w / 2f
                val flamePath = Path().apply {
                    moveTo(cx, h * (1f - 0.92f * s))
                    cubicTo(w * 0.85f, h * 0.38f, w * 0.88f, h * 0.72f, cx, h * 0.94f)
                    cubicTo(w * 0.12f, h * 0.72f, w * 0.15f, h * 0.38f, cx, h * (1f - 0.92f * s))
                    close()
                }
                val outerColor = when {
                    isBroken -> tokens.inkSecondary.copy(alpha = 0.45f)
                    isActiveToday -> tokens.accentPrimary
                    else -> tokens.accentHighlight
                }
                drawPath(flamePath, color = outerColor)

                val innerPath = Path().apply {
                    moveTo(cx, h * 0.42f)
                    cubicTo(w * 0.66f, h * 0.58f, w * 0.66f, h * 0.82f, cx, h * 0.90f)
                    cubicTo(w * 0.34f, h * 0.82f, w * 0.34f, h * 0.58f, cx, h * 0.42f)
                    close()
                }
                drawPath(innerPath, color = tokens.accentHighlight)

                if (isBroken) {
                    // Garis retak vintage saat streak sempat putus
                    drawLine(
                        color = tokens.inkPrimary,
                        start = Offset(w * 0.25f, h * 0.25f),
                        end = Offset(w * 0.75f, h * 0.80f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.home_streak_days, streakDays),
                style = MaterialTheme.typography.labelLarge,
                color = tokens.inkPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Segel lilin (Wax Seal) kustom yang digambar lewat Canvas untuk Rank Penonton.
 */
@Composable
fun RankSeal(
    tier: RankTier,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    val sealColor = when (tier) {
        RankTier.MURID -> tokens.inkSecondary
        RankTier.PEMBACA -> tokens.accentSecondary
        RankTier.PENJAGA_ARSIP -> tokens.accentPrimary
        RankTier.MASTER_ARSIP -> tokens.accentHighlight
        RankTier.DEWA_ARSIP -> tokens.accentPrimary
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val lobes = 14
            val path = Path()
            for (i in 0 until lobes * 2) {
                val angle = (i * Math.PI / lobes).toFloat()
                val r = if (i % 2 == 0) radius * 0.96f else radius * 0.84f
                val x = center.x + r * cos(angle)
                val y = center.y + r * sin(angle)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = sealColor)
            drawCircle(
                color = Color(0x55FFF8EB),
                radius = radius * 0.68f,
                center = center,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
        Text(
            text = tier.sealCode,
            style = MaterialTheme.typography.titleLarge,
            color = Color(0xFFFFFBF2),
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Progress bar pita/segel lilin kustom untuk XP Rank (bukan LinearProgressIndicator bawaan).
 */
@Composable
fun VintageRibbonXpBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "xp_progress"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val barH = 12.dp.toPx()
        val cy = size.height / 2f
        val top = cy - barH / 2f
        // Jalur pita dasar
        drawRoundRect(
            color = tokens.inkPrimary.copy(alpha = 0.12f),
            topLeft = Offset(0f, top),
            size = androidx.compose.ui.geometry.Size(size.width, barH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f)
        )
        // Isi pita rust-gold
        val fillW = (size.width * animatedProgress).coerceAtLeast(barH)
        drawRoundRect(
            color = tokens.accentPrimary,
            topLeft = Offset(0f, top),
            size = androidx.compose.ui.geometry.Size(fillW, barH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barH / 2f, barH / 2f)
        )
        // Segel kecil di ujung progress
        drawCircle(
            color = tokens.accentHighlight,
            radius = 9.dp.toPx(),
            center = Offset(fillW.coerceAtMost(size.width - 9.dp.toPx()), cy)
        )
        drawCircle(
            color = Color(0xFFFFFBF2),
            radius = 4.dp.toPx(),
            center = Offset(fillW.coerceAtMost(size.width - 9.dp.toPx()), cy)
        )
    }
}

@Composable
fun EmptyArchiveState(
    title: String,
    description: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Sedikit miring/asimetris pada ilustrasi cetak agar berkarakter manusiawi
        Image(
            painter = painterResource(id = R.drawable.img_empty_archive_1796295574131),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(180.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 28.dp,
                        topEnd = 16.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 30.dp
                    )
                )
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = tokens.inkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.inkSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            VintageButton(
                text = actionLabel,
                onClick = onActionClick
            )
        }
    }
}
