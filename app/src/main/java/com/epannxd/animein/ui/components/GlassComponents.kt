package com.epannxd.animein.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R

/**
 * Kartu kaca berlapis dengan double drop shadow ala cetak vintage (hangat + netral),
 * inner highlight halus, serta fallback otomatis untuk API < 31 dan mode Comic Style.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalAnimeInTokens.current
    val radius = cornerRadius ?: tokens.cardRadius
    val shape = RoundedCornerShape(radius)
    var touchSpot by remember { mutableStateOf(Offset.Zero) }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "glass_card_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .drawBehind {
                val rPx = radius.toPx()
                if (tokens.useHardComicShadow) {
                    // Bayangan komik keras 4dp offset
                    drawRoundRect(
                        color = tokens.inkPrimary,
                        topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                } else {
                    // Double drop shadow: hangat kecoklatan + netral
                    drawRoundRect(
                        color = tokens.warmShadow,
                        topLeft = Offset(0f, 6.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                    drawRoundRect(
                        color = tokens.neutralShadow,
                        topLeft = Offset(2.dp.toPx(), 10.dp.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                }
            }
            .clip(shape)
            .then(
                if (tokens.useLiquidMesh) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pos = event.changes.firstOrNull()?.position
                                if (pos != null) touchSpot = pos
                            }
                        }
                    }
                } else Modifier
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        // Lapisan kaca buram di bawah konten agar teks tetap tajam (anti-blur-text)
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !tokens.useHardComicShadow) {
                        Modifier.blur(20.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    } else Modifier
                )
                .background(tokens.glassSurface)
        )

        // Inner glow & specular highlight untuk Liquid Glass / Vintage Glass
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    if (tokens.useLiquidMesh) {
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.Transparent
                            ),
                            center = if (touchSpot == Offset.Zero) Offset(120f, 80f) else touchSpot,
                            radius = 380f
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    }
                )
                .border(
                    width = tokens.borderWidth,
                    color = tokens.glassBorder,
                    shape = shape
                )
        )

        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun GlassTopBar(
    title: String,
    subtitle: String? = null,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val tokens = LocalAnimeInTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBackClick != null) {
            Surface(
                shape = CircleShape,
                color = tokens.glassSurface,
                border = BorderStroke(tokens.borderWidth, tokens.glassBorder),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("topbar_back_button")
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = tokens.inkPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions
        )
    }
}

data class BottomNavItem(
    val routeKey: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
)

@Composable
fun GlassBottomBar(
    items: List<BottomNavItem>,
    selectedRouteKey: String,
    onItemSelected: (BottomNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.routeKey == selectedRouteKey
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) tokens.accentPrimary else Color.Transparent,
                        label = "nav_pill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) Color(0xFFFFFBF2) else tokens.inkSecondary,
                        label = "nav_content"
                    )
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pillColor)
                            .clickable(onClick = { onItemSelected(item) })
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("bottom_nav_${item.routeKey}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.icon,
                            contentDescription = item.label,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

enum class VintageButtonStyle {
    PRIMARY,
    SECONDARY
}

@Composable
fun VintageButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: VintageButtonStyle = VintageButtonStyle.PRIMARY,
    icon: ImageVector? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    val tokens = LocalAnimeInTokens.current
    val shape = RoundedCornerShape(16.dp)
    val bgColor = when (style) {
        VintageButtonStyle.PRIMARY -> tokens.accentPrimary
        VintageButtonStyle.SECONDARY -> tokens.glassSurface
    }
    val fgColor = when (style) {
        VintageButtonStyle.PRIMARY -> Color(0xFFFFFBF2)
        VintageButtonStyle.SECONDARY -> tokens.inkPrimary
    }
    val border = when (style) {
        VintageButtonStyle.PRIMARY -> if (tokens.useHardComicShadow) BorderStroke(2.5.dp, tokens.inkPrimary) else null
        VintageButtonStyle.SECONDARY -> BorderStroke(tokens.borderWidth.coerceAtLeast(1.2.dp), tokens.inkPrimary.copy(alpha = 0.35f))
    }

    Surface(
        onClick = { if (!isLoading && enabled) onClick() },
        enabled = enabled && !isLoading,
        shape = shape,
        color = if (enabled) bgColor else bgColor.copy(alpha = 0.5f),
        contentColor = fgColor,
        border = border,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(
                if (tokens.useHardComicShadow) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = tokens.inkPrimary,
                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                        )
                    }
                } else Modifier
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = fgColor
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = fgColor
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
