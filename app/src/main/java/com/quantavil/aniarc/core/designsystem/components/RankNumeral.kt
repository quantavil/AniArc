package com.quantavil.aniarc.core.designsystem.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.artworkColorScheme

@Immutable
data class RankNumeral(
    val outline: Path,
    val width: Dp,
    val height: Dp,
)

private object RankNumeralFontCache {
    @Volatile
    private var cached: CachedFont? = null

    private data class CachedFont(
        val typeface: Typeface,
        val refHeight: Float,
    )

    fun resolve(context: android.content.Context): Pair<Typeface, Float> {
        cached?.let { return it.typeface to it.refHeight }
        val typeface = runCatching { ResourcesCompat.getFont(context, R.font.numerals) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 100f
        }
        val refPath = android.graphics.Path()
        paint.getTextPath("0", 0, 1, 0f, 0f, refPath)
        val refHeight = refPath.asComposePath().getBounds().height.coerceAtLeast(1f)
        cached = CachedFont(typeface = typeface, refHeight = refHeight)
        return typeface to refHeight
    }
}

/**
 * Builds a vector outline of [number] using Shrikhand (`R.font.numerals`, SIL OFL) normalized so
 * every digit stands at the same optical height as `"0"` at [height].
 */
@Composable
fun rememberRankNumeral(
    number: Int,
    height: Dp,
): RankNumeral {
    val context = LocalContext.current
    val density = LocalDensity.current
    val (typeface, refHeight) = remember(context) { RankNumeralFontCache.resolve(context) }
    return remember(number, height, density, typeface, refHeight) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 100f
        }
        val text = number.toString()
        val rawPath = android.graphics.Path()
        paint.getTextPath(text, 0, text.length, 0f, 0f, rawPath)
        val composePath = rawPath.asComposePath()

        with(density) {
            val scale = height.toPx() / refHeight
            composePath.transform(Matrix().apply { scale(scale, scale) })
            val bounds = composePath.getBounds()
            composePath.translate(-bounds.topLeft)
            RankNumeral(
                outline = composePath,
                width = bounds.width.toDp(),
                height = bounds.height.toDp(),
            )
        }
    }
}

/**
 * Draws a Shrikhand poster-style rank numeral with a rounded cut-out stroke matching
 * [cutoutColor] and a vertical gradient derived from the item's artwork accent color.
 */
@Composable
fun RankNumeral(
    numeral: RankNumeral,
    coverAccentHex: Int?,
    modifier: Modifier = Modifier,
    cutoutColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    strokeWidth: Dp = 8.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val accentScheme = remember(coverAccentHex, isDark) {
        coverAccentHex?.let { artworkColorScheme(Color(it), dark = isDark) }
    }
    val topColor = if (accentScheme != null) {
        if (isDark) accentScheme.primary else accentScheme.onPrimaryContainer
    } else {
        scheme.primary
    }
    val bottomColor = if (accentScheme != null) {
        if (isDark) accentScheme.primaryContainer else accentScheme.primary
    } else {
        scheme.secondary
    }

    Canvas(
        modifier = modifier
            .size(numeral.width, numeral.height)
            .clearAndSetSemantics { },
    ) {
        val strokePx = strokeWidth.toPx()
        if (strokePx > 0f) {
            drawPath(
                path = numeral.outline,
                color = cutoutColor,
                style = Stroke(width = strokePx, join = StrokeJoin.Round),
            )
        }
        drawPath(
            path = numeral.outline,
            brush = Brush.verticalGradient(listOf(topColor, bottomColor)),
        )
    }
}
