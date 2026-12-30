package com.quantavil.aniarc.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.designsystem.components.heroBannerHeight
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.theme.LocalOledBlack

/**
 * Subtle tonal glow behind the hero that interpolates smoothly across slides and fades
 * quickly below the hero so OLED dark surfaces stay pure black.
 */
@Composable
internal fun rememberHeroGlow(
    items: List<HeroBannerItem>,
    pager: PagerState,
    scrolled: () -> Float,
): DrawScope.() -> Unit {
    val background = MaterialTheme.colorScheme.background
    val isOled = LocalOledBlack.current
    val strength = if (isOled) 0.18f else 0.56f
    val fadeBelow = if (isOled) 160.dp else 260.dp
    val glows = items.map { item ->
        key(item.malId, item.mediaType) {
            val scheme = rememberArtworkScheme(item.coverAccentHex)
            animateColorAsState(
                targetValue = if (item.coverAccentHex != null) {
                    lerp(background, scheme.primaryContainer, strength)
                } else {
                    background
                },
                animationSpec = ExpressiveMotion.effectsSpec(),
                label = "heroGlowColor",
            )
        }
    }
    val height = heroBannerHeight
    return glow@{
        if (glows.isEmpty()) return@glow
        val heroPx = height.toPx()
        val endPx = heroPx + fadeBelow.toPx()
        val topPx = -scrolled()
        if (topPx + endPx <= 0f) return@glow
        val at = (pager.currentPage + pager.currentPageOffsetFraction)
            .coerceIn(0f, glows.lastIndex.toFloat())
        val from = at.toInt()
        val to = (from + 1).coerceAtMost(glows.lastIndex)
        val color = lerp(glows[from].value, glows[to].value, at - from)
        drawRect(
            brush = Brush.verticalGradient(
                0f to color,
                (heroPx / endPx).coerceIn(0f, 1f) to color,
                1f to color.copy(alpha = 0f),
                startY = topPx,
                endY = topPx + endPx,
            ),
        )
    }
}
