package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Smooth diagonal shimmer sweep using Material 3 surface container roles via [Modifier.Node]
 * to avoid `Modifier.composed` allocation overhead.
 * Hidden from accessibility services via [SkeletonBox].
 */
fun Modifier.shimmer(
    baseColor: Color,
    highlightColor: Color,
): Modifier = this then ShimmerModifierElement(
    baseColor = baseColor,
    highlightColor = highlightColor,
)

private data class ShimmerModifierElement(
    val baseColor: Color,
    val highlightColor: Color,
) : ModifierNodeElement<ShimmerModifierNode>() {
    override fun create(): ShimmerModifierNode = ShimmerModifierNode(baseColor, highlightColor)

    override fun update(node: ShimmerModifierNode) {
        node.baseColor = baseColor
        node.highlightColor = highlightColor
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shimmer"
        properties["baseColor"] = baseColor
        properties["highlightColor"] = highlightColor
    }
}

private class ShimmerModifierNode(
    var baseColor: Color,
    var highlightColor: Color,
) : Modifier.Node(),
    DrawModifierNode {
    private val progress = Animatable(-1f)
    private var animationJob: Job? = null

    override fun onAttach() {
        animationJob?.cancel()
        animationJob = coroutineScope.launch {
            progress.snapTo(-1f)
            progress.animateTo(
                targetValue = 2f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1_300, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            ) {
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        animationJob?.cancel()
        animationJob = null
    }

    override fun ContentDrawScope.draw() {
        val span = 520.dp.toPx()
        val p = progress.value
        val brush = Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset(p * span, 0f),
            end = Offset(p * span + span * 0.6f, span * 0.6f),
        )
        drawRect(brush = brush)
        drawContent()
    }
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = AniArcShapeTokens.PosterCard,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .shimmer(
                baseColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                highlightColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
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
