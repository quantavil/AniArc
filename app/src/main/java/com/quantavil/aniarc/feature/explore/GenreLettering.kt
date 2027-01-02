package com.quantavil.aniarc.feature.explore

import android.content.Context
import android.graphics.Paint
import androidx.annotation.FontRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.quantavil.aniarc.R

private data class GenreFontSpec(
    @param:FontRes val resId: Int,
    val sizeScale: Float = 1f,
    val letterSpacingEm: Float = 0.01f,
    val italic: Boolean = false,
)

private val GENRE_FONT_MAP: Map<String, GenreFontSpec> = mapOf(
    "action" to GenreFontSpec(R.font.genre_action, sizeScale = 1.24f, letterSpacingEm = 0.04f),
    "adventure" to GenreFontSpec(R.font.genre_adventure, sizeScale = 0.90f, letterSpacingEm = 0.01f),
    "award winning" to GenreFontSpec(R.font.genre_adventure, sizeScale = 0.84f, letterSpacingEm = 0.0f),
    "historical" to GenreFontSpec(R.font.genre_adventure, sizeScale = 0.90f, letterSpacingEm = 0.0f),
    "comedy" to GenreFontSpec(R.font.genre_comedy, sizeScale = 1.04f, letterSpacingEm = 0.02f),
    "drama" to GenreFontSpec(R.font.genre_drama, sizeScale = 1.10f, letterSpacingEm = 0.01f),
    "erotica" to GenreFontSpec(R.font.genre_drama, sizeScale = 1.10f, letterSpacingEm = 0.01f),
    "fantasy" to GenreFontSpec(R.font.genre_fantasy, sizeScale = 0.98f, letterSpacingEm = 0.01f),
    "isekai" to GenreFontSpec(R.font.genre_fantasy, sizeScale = 1.04f, letterSpacingEm = 0.02f),
    "horror" to GenreFontSpec(R.font.genre_horror, sizeScale = 1.20f, letterSpacingEm = 0.04f),
    "gore" to GenreFontSpec(R.font.genre_horror, sizeScale = 1.18f, letterSpacingEm = 0.04f),
    "mahou shoujo" to GenreFontSpec(R.font.genre_mahou, sizeScale = 0.96f, letterSpacingEm = 0.01f),
    "mecha" to GenreFontSpec(R.font.genre_mecha, sizeScale = 1.06f, letterSpacingEm = 0.02f),
    "music" to GenreFontSpec(R.font.genre_music, sizeScale = 0.94f, letterSpacingEm = 0.04f),
    "mystery" to GenreFontSpec(R.font.genre_mystery, sizeScale = 0.98f, letterSpacingEm = 0.01f),
    "detective" to GenreFontSpec(R.font.genre_mystery, sizeScale = 0.96f, letterSpacingEm = 0.01f),
    "psychological" to GenreFontSpec(R.font.genre_psychological, sizeScale = 0.86f, letterSpacingEm = -0.02f),
    "avant garde" to GenreFontSpec(R.font.genre_psychological, sizeScale = 0.90f, letterSpacingEm = -0.02f),
    "romance" to GenreFontSpec(R.font.genre_romance, sizeScale = 1.16f, letterSpacingEm = 0.01f),
    "boys love" to GenreFontSpec(R.font.genre_romance, sizeScale = 1.04f, letterSpacingEm = 0.01f),
    "girls love" to GenreFontSpec(R.font.genre_romance, sizeScale = 1.04f, letterSpacingEm = 0.01f),
    "sci-fi" to GenreFontSpec(R.font.genre_scifi_fantasy, sizeScale = 0.98f, letterSpacingEm = 0.03f),
    "slice of life" to GenreFontSpec(R.font.genre_slice_of_life, sizeScale = 1.02f, letterSpacingEm = 0.0f),
    "sports" to GenreFontSpec(R.font.genre_sports, sizeScale = 1.04f, letterSpacingEm = 0.02f, italic = true),
    "supernatural" to GenreFontSpec(R.font.genre_supernatural, sizeScale = 1.14f, letterSpacingEm = 0.02f),
    "thriller" to GenreFontSpec(R.font.genre_thriller, sizeScale = 0.96f, letterSpacingEm = 0.01f),
    "suspense" to GenreFontSpec(R.font.genre_thriller, sizeScale = 0.96f, letterSpacingEm = 0.01f),
    "gourmet" to GenreFontSpec(R.font.genre_gourmet, sizeScale = 1.14f, letterSpacingEm = 0.02f),
    "ecchi" to GenreFontSpec(R.font.genre_ecchi, sizeScale = 1.18f, letterSpacingEm = 0.02f),
    "hentai" to GenreFontSpec(R.font.genre_explicit, sizeScale = 1.26f, letterSpacingEm = 0.05f),
)

private val fontFamilyCache = HashMap<Int, FontFamily>()
private val glyphCheckCache = HashMap<Pair<Int, String>, Boolean>()

private fun canRenderWithFont(context: Context, @FontRes resId: Int, text: String): Boolean {
    val key = resId to text
    glyphCheckCache[key]?.let { return it }
    val typeface = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: return false
    val paint = Paint().apply { this.typeface = typeface }
    val supported = text.all { ch -> ch.isWhitespace() || paint.hasGlyph(ch.toString()) }
    glyphCheckCache[key] = supported
    return supported
}

/**
 * Returns an expressive display [TextStyle] for known genre names when the subsetted font
 * contains all required glyphs; otherwise returns [baseStyle] unchanged.
 */
@Composable
internal fun rememberGenreTitleStyle(title: String, baseStyle: TextStyle): TextStyle {
    val context = LocalContext.current
    return remember(title, baseStyle) {
        val spec = GENRE_FONT_MAP[title.trim().lowercase()] ?: return@remember baseStyle
        if (!canRenderWithFont(context, spec.resId, title)) return@remember baseStyle
        val family = fontFamilyCache.getOrPut(spec.resId) { FontFamily(Font(spec.resId)) }
        val baseSp = if (baseStyle.fontSize.value > 0f) baseStyle.fontSize.value else 20f
        val scaledSp = baseSp * spec.sizeScale
        baseStyle.copy(
            fontFamily = family,
            fontSize = scaledSp.sp,
            lineHeight = (scaledSp * 1.06f).sp,
            letterSpacing = spec.letterSpacingEm.em,
            fontWeight = FontWeight.Normal,
            fontStyle = if (spec.italic) FontStyle.Italic else FontStyle.Normal,
        )
    }
}
