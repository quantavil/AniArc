package com.quantavil.aniarc.core.designsystem.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.LocalOledBlack
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.artworkColorScheme
import com.quantavil.aniarc.core.designsystem.theme.lerpScheme
import com.quantavil.aniarc.core.designsystem.theme.withOledSurfaces
import io.github.reactivecircus.cache4k.Cache

private data class ArtworkSchemeKey(
    val accentHex: Int,
    val isDark: Boolean,
    val oled: Boolean,
)

private const val MAX_ARTWORK_SCHEME_CACHE_SIZE = 32L

private val artworkSchemeCache = Cache.Builder<ArtworkSchemeKey, ColorScheme>()
    .maximumCacheSize(MAX_ARTWORK_SCHEME_CACHE_SIZE)
    .build()

object ExpressiveMotion {
    @Composable
    fun reducedMotion(): Boolean {
        val context = LocalContext.current
        return remember {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f,
                ) == 0f
            }.getOrDefault(false)
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun <T> effectsSpec(): AnimationSpec<T> = if (reducedMotion()) snap() else MaterialTheme.motionScheme.defaultEffectsSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun <T> spatialSpec(): AnimationSpec<T> = if (reducedMotion()) snap() else MaterialTheme.motionScheme.defaultSpatialSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun <T> fastEffectsSpec(): AnimationSpec<T> = if (reducedMotion()) snap() else MaterialTheme.motionScheme.fastEffectsSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun <T> fastSpatialSpec(): AnimationSpec<T> = if (reducedMotion()) snap() else MaterialTheme.motionScheme.fastSpatialSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun finiteEffectsSpec(): FiniteAnimationSpec<Float> = if (reducedMotion()) snap() else MaterialTheme.motionScheme.defaultEffectsSpec()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun finiteSpatialSpec(): FiniteAnimationSpec<IntOffset> = if (reducedMotion()) snap() else MaterialTheme.motionScheme.defaultSpatialSpec()
}

/** True when the current surface background is dark. */
val isDarkPage: Boolean
    @Composable get() = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Crisp text color for typography overlaid directly on MeltingArtwork. */
val onArtwork: Color
    @Composable get() = if (isDarkPage) MaterialTheme.colorScheme.onBackground else OnScrimColor

@Composable
fun rememberArtworkScheme(
    accentHex: Int?,
    dark: Boolean? = null,
): ColorScheme {
    val base = MaterialTheme.colorScheme
    val oled = LocalOledBlack.current
    val isDark = dark ?: (base.background.luminance() < 0.5f)
    return remember(accentHex, base, isDark, oled) {
        if (accentHex == null) {
            base
        } else {
            val key = ArtworkSchemeKey(accentHex = accentHex, isDark = isDark, oled = oled)
            artworkSchemeCache.get(key) ?: run {
                val seed = Color(accentHex or (0xFF shl 24))
                artworkColorScheme(seed, isDark).let {
                    if (isDark && oled) it.withOledSurfaces() else it
                }.also { artworkSchemeCache.put(key, it) }
            }
        }
    }
}

/**
 * Applies a full tonal Material 3 scheme derived from an anime/manga cover accent hex,
 * cross-fading smoothly when the active item changes.
 */
@Composable
fun ArtworkTheme(
    accentHex: Int?,
    dark: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val target = rememberArtworkScheme(accentHex, dark)
    val spec = ExpressiveMotion.effectsSpec<Float>()
    val fade = remember { Animatable(1f) }
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (target == to) return@LaunchedEffect
        from = lerpScheme(from, to, fade.value)
        fade.snapTo(0f)
        to = target
        fade.animateTo(1f, spec)
    }
    val scheme = lerpScheme(from, to, fade.value)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}

/**
 * Edge-to-edge hero artwork container that melts smoothly into [fadeToColor] using a cached
 * foreground vertical gradient on dark themes (no offscreen FBO / DstIn), or ends in a soft
 * rounded card edge with a readable bottom scrim on light themes.
 */
@Composable
fun MeltingArtwork(
    modifier: Modifier = Modifier,
    meltFrom: Float = 0.48f,
    fadeToColor: Color = Color.Unspecified,
    content: @Composable BoxScope.() -> Unit,
) {
    val dark = isDarkPage
    val scrim = MaterialTheme.colorScheme.scrim
    val resolvedFadeTo = if (fadeToColor != Color.Unspecified) {
        fadeToColor
    } else {
        MaterialTheme.colorScheme.background
    }
    Box(
        modifier = modifier
            .then(
                if (dark) {
                    Modifier.clipToBounds()
                } else {
                    Modifier.clip(RoundedCornerShape(bottomStart = 40.dp, bottomEnd = 40.dp))
                },
            )
            .drawWithCache {
                val topScrimBrush = Brush.verticalGradient(
                    0f to scrim.copy(alpha = 0.52f),
                    0.22f to Color.Transparent,
                    startY = 0f,
                    endY = size.height,
                )
                val bottomScrimBrush = if (dark) {
                    Brush.verticalGradient(
                        meltFrom to Color.Transparent,
                        0.76f to resolvedFadeTo.copy(alpha = resolvedFadeTo.alpha * 0.72f),
                        0.97f to resolvedFadeTo,
                        startY = 0f,
                        endY = size.height,
                    )
                } else {
                    Brush.verticalGradient(
                        meltFrom to Color.Transparent,
                        1f to scrim.copy(alpha = 0.86f),
                        startY = 0f,
                        endY = size.height,
                    )
                }
                onDrawWithContent {
                    drawContent()
                    drawRect(brush = bottomScrimBrush)
                    drawRect(brush = topScrimBrush)
                }
            },
        content = content,
    )
}
