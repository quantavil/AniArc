package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing

/**
 * Smooth diagonal shimmer sweep using Material 3 surface container roles.
 * Hidden from accessibility services via [SkeletonBox].
 */
fun Modifier.shimmer(): Modifier = composed {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val highlight = MaterialTheme.colorScheme.surfaceContainerHigh
    val span = with(LocalDensity.current) { 520.dp.toPx() }
    val progress by rememberInfiniteTransition(label = "aniarcShimmer").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "aniarcShimmerProgress",
    )
    background(
        brush = Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(progress * span, 0f),
            end = Offset(progress * span + span * 0.6f, span * 0.6f),
        ),
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier,
    shape: Shape = AniArcShapeTokens.PosterCard,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .shimmer()
            .clearAndSetSemantics { },
    )
}

@Composable
fun HeroBannerSkeleton(
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 10f,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AniArcSpacing.ScreenHorizontal)
            .clearAndSetSemantics { },
    ) {
        SkeletonBox(
            shape = AniArcShapeTokens.HeroCard,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBox(
                shape = AniArcShapeTokens.Pill,
                modifier = Modifier
                    .width(24.dp)
                    .height(7.dp),
            )
            repeat(3) {
                SkeletonBox(
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier.size(7.dp),
                )
            }
        }
    }
}

@Composable
fun MediaPosterCardSkeleton(
    modifier: Modifier = Modifier,
) {
    SkeletonBox(
        shape = AniArcShapeTokens.PosterCard,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f),
    )
}

@Composable
fun ContinueTrackingCardSkeleton(
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .width(260.dp)
            .clearAndSetSemantics { },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp),
        ) {
            SkeletonBox(
                shape = AniArcShapeTokens.Chip,
                modifier = Modifier
                    .width(74.dp)
                    .aspectRatio(2f / 3f),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBox(
                    shape = AniArcShapeTokens.Chip,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(14.dp),
                )
                SkeletonBox(
                    shape = AniArcShapeTokens.Chip,
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(12.dp),
                )
                SkeletonBox(
                    shape = AniArcShapeTokens.Pill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SkeletonBox(
                        shape = AniArcShapeTokens.Pill,
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ContinueTrackingRailSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 2,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
        userScrollEnabled = false,
        modifier = modifier,
    ) {
        items(itemCount) {
            ContinueTrackingCardSkeleton()
        }
    }
}

@Composable
fun MediaRailSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 4,
    cardWidth: Dp = 128.dp,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
        userScrollEnabled = false,
        modifier = modifier,
    ) {
        items(itemCount) {
            MediaPosterCardSkeleton(modifier = Modifier.width(cardWidth))
        }
    }
}
