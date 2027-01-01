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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.quantavil.aniarc.core.designsystem.theme.LocalReducedMotion
import com.quantavil.aniarc.core.designsystem.theme.LocalTabActive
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
    reducedMotion: Boolean = false,
    active: Boolean = true,
): Modifier = this then ShimmerModifierElement(
    baseColor = baseColor,
    highlightColor = highlightColor,
    reducedMotion = reducedMotion,
    active = active,
)

private data class ShimmerModifierElement(
    val baseColor: Color,
    val highlightColor: Color,
    val reducedMotion: Boolean,
    val active: Boolean,
) : ModifierNodeElement<ShimmerModifierNode>() {
    override fun create(): ShimmerModifierNode = ShimmerModifierNode(
        baseColor = baseColor,
        highlightColor = highlightColor,
        reducedMotion = reducedMotion,
        active = active,
    )

    override fun update(node: ShimmerModifierNode) {
        val shouldRestart = node.reducedMotion != reducedMotion || node.active != active
        node.baseColor = baseColor
        node.highlightColor = highlightColor
        node.reducedMotion = reducedMotion
        node.active = active
        if (shouldRestart) node.syncAnimation()
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shimmer"
        properties["baseColor"] = baseColor
        properties["highlightColor"] = highlightColor
        properties["reducedMotion"] = reducedMotion
        properties["active"] = active
    }
}

private class ShimmerModifierNode(
    var baseColor: Color,
    var highlightColor: Color,
    var reducedMotion: Boolean,
    var active: Boolean,
) : Modifier.Node(),
    DrawModifierNode {
    private val progress = Animatable(-1f)
    private var animationJob: Job? = null
    private var attached = false

    override fun onAttach() {
        attached = true
        syncAnimation()
    }

    override fun onDetach() {
        attached = false
        stopAnimation()
    }

    fun syncAnimation() {
        if (!attached) return
        if (!active || reducedMotion) {
            stopAnimation()
            return
        }
        if (animationJob?.isActive == true) return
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

    private fun stopAnimation() {
        animationJob?.cancel()
        animationJob = null
    }

    override fun ContentDrawScope.draw() {
        if (reducedMotion || !active) {
            drawRect(color = baseColor)
            drawContent()
            return
        }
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
private fun Modifier.adaptiveShimmer(
    baseColor: Color,
    highlightColor: Color,
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    val active = LocalTabActive.current
    return shimmer(
        baseColor = baseColor,
        highlightColor = highlightColor,
        reducedMotion = reducedMotion,
        active = active,
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = AniArcShapeTokens.PosterCard,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .adaptiveShimmer(
                baseColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                highlightColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            .clearAndSetSemantics { },
    )
}

private val HERO_SKELETON_SHAPE = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)

/**
 * Full-bleed hero placeholder matching [HeroBannerCarousel]'s exact height and bottom CTA layout.
 */
@Composable
fun HeroBannerSkeleton(
    modifier: Modifier = Modifier,
) {
    val cutoutColor = MaterialTheme.colorScheme.background.copy(alpha = 0.78f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroBannerHeight)
            .clip(HERO_SKELETON_SHAPE)
            .adaptiveShimmer(
                baseColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                highlightColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            .clearAndSetSemantics { },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 34.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cutoutColor,
                modifier = Modifier
                    .width(230.dp)
                    .height(48.dp),
            ) {}
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = cutoutColor,
                    modifier = Modifier
                        .width(148.dp)
                        .height(50.dp),
                ) {}
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = cutoutColor,
                    modifier = Modifier
                        .width(126.dp)
                        .height(50.dp),
                ) {}
            }
        }
    }
}

@Composable
fun SectionHeaderSkeleton(
    modifier: Modifier = Modifier,
    width: Dp = 180.dp,
) {
    SkeletonBox(
        shape = AniArcShapeTokens.Pill,
        modifier = modifier
            .padding(horizontal = AniArcSpacing.ScreenHorizontal)
            .width(width)
            .height(22.dp),
    )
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
