package com.quantavil.aniarc.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.designsystem.components.heroBannerHeight
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.theme.LocalOledBlack

private class HeroGlowBrushCache {
    var color: Color = Color.Unspecified
    var height: Float = -1f
    var heroStop: Float = -1f
    var brush: Brush? = null

    fun getOrCreate(color: Color, height: Float, heroStop: Float): Brush {
        val current = brush
        val unchanged = this.color == color && this.height == height && this.heroStop == heroStop
        if (current != null && unchanged) {
            return current
        }
        return Brush.verticalGradient(
            0f to color,
            heroStop to color,
            1f to color.copy(alpha = 0f),
            startY = 0f,
            endY = height,
        ).also {
            this.color = color
            this.height = height
            this.heroStop = heroStop
            this.brush = it
        }
    }
}

/**
 * Bounded tonal glow behind the hero that interpolates smoothly across slides, caches its
 * gradient shader, and moves purely via GPU translation on scroll so OLED dark surfaces stay
 * pure black without full-screen overdraw or per-frame Brush allocations.
 */
@Composable
internal fun HomeHeroGlow(
    items: List<HeroBannerItem>,
    pager: PagerState,
    scrolled: () -> Float,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val background = MaterialTheme.colorScheme.background
    val isOled = LocalOledBlack.current
    val strength = if (isOled) 0.18f else 0.56f
    val fadeBelow = if (isOled) 160.dp else 260.dp
    val glows = items.map { item ->
        key(item.mediaKey, item.mediaType, item.malId) {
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
    val totalHeight = height + fadeBelow
    val heroStop = remember(height, totalHeight) {
        (height.value / totalHeight.value).coerceIn(0f, 1f)
    }
    val brushCache = remember { HeroGlowBrushCache() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .graphicsLayer {
                val offset = scrolled()
                translationY = -offset.coerceAtMost(size.height)
                alpha = if (offset >= size.height) 0f else 1f
            }
            .drawBehind {
                if (glows.isEmpty() || size.height <= 0f) return@drawBehind
                val at = (pager.currentPage + pager.currentPageOffsetFraction)
                    .coerceIn(0f, glows.lastIndex.toFloat())
                val from = at.toInt()
                val to = (from + 1).coerceAtMost(glows.lastIndex)
                val color = lerp(glows[from].value, glows[to].value, at - from)
                val brush = brushCache.getOrCreate(
                    color = color,
                    height = size.height,
                    heroStop = heroStop,
                )
                drawRect(brush = brush)
            },
    )
}
