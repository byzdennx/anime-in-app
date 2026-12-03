package com.epannxd.animein.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.epannxd.animein.domain.model.AnimeCard
import com.epannxd.animein.domain.model.WatchHistoryItem
import com.epannxd.animein.ui.theme.LocalAnimeInTokens
import com.example.R

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val tokens = LocalAnimeInTokens.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.inkPrimary,
                modifier = Modifier.weight(1f)
            )
            if (actionText != null && onActionClick != null) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = tokens.accentPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(2.5.dp)
                    .background(tokens.accentPrimary, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(tokens.inkPrimary.copy(alpha = 0.16f))
            )
        }
    }
}

@Composable
fun AnimePosterCard(
    anime: AnimeCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rankNumber: Int? = null,
    width: Dp = Dp.Unspecified
) {
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 450f),
        label = "poster_scale"
    )
    val shape = RoundedCornerShape(20.dp)

    val sizeModifier = if (width != Dp.Unspecified) Modifier.width(width) else Modifier.fillMaxWidth()

    Column(
        modifier = modifier
            .then(sizeModifier)
            .scale(scale)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .testTag("anime_card_${anime.slug}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(tokens.shimmerBase)
        ) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(context)
                    .data(anime.posterUrl)
                    .size(Size.ORIGINAL)
                    .allowHardware(true)
                    .crossfade(true)
                    .build(),
                contentDescription = anime.title,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    VintageShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 20.dp)
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(tokens.backgroundSecondary),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BrokenImage,
                                contentDescription = null,
                                tint = tokens.inkSecondary.copy(alpha = 0.65f),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Poster kosong",
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.inkSecondary
                            )
                        }
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.45f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC1C1611))
                        )
                    )
            )

            if (rankNumber != null) {
                Surface(
                    shape = RoundedCornerShape(bottomEnd = 14.dp),
                    color = tokens.accentPrimary,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        text = "#$rankNumber",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFFBF2),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (!anime.score.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xB31C1611),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = tokens.accentHighlight,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = anime.score,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFFBF2)
                        )
                    }
                }
            }

            if (!anime.latestEpisode.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = tokens.glassSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, tokens.glassBorder),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = anime.latestEpisode,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.inkPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = anime.title,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!anime.type.isNullOrBlank()) {
            Text(
                text = anime.type,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.inkSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun HeroContinueCard(
    item: WatchHistoryItem,
    onContinueClick: () -> Unit,
    onDetailClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    val context = LocalContext.current
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_continue_card"),
        contentPadding = PaddingValues(14.dp),
        onClick = onContinueClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.posterUrl)
                    .size(Size.ORIGINAL)
                    .allowHardware(true)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .width(92.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onDetailClick)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_continue_watching),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.accentPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.episodeTitle.ifBlank { "Episode ${item.episodeNumber}" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tokens.inkPrimary.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progressFraction.coerceAtLeast(0.06f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(tokens.accentPrimary)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                VintageButton(
                    text = stringResource(R.string.home_continue_ep, item.episodeNumber),
                    onClick = onContinueClick,
                    icon = Icons.Filled.PlayArrow
                )
            }
        }
    }
}

@Composable
fun ChipGenre(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAnimeInTokens.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(tokens.chipRadius),
        color = if (selected) tokens.accentPrimary else tokens.glassSurface,
        contentColor = if (selected) Color(0xFFFFFBF2) else tokens.inkPrimary,
        border = BorderStroke(
            width = if (tokens.useHardComicShadow) 2.dp else 1.dp,
            color = if (selected) tokens.accentPrimary else tokens.glassBorder
        ),
        modifier = modifier.height(38.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VintageShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp
) {
    val tokens = LocalAnimeInTokens.current
    val transition = rememberInfiniteTransition(label = "vintage_shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val brush = Brush.linearGradient(
        colors = listOf(tokens.shimmerBase, tokens.shimmerHighlight, tokens.shimmerBase),
        start = Offset(shift, 0f),
        end = Offset(shift + 320f, 320f)
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}
