package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade

/**
 * Applies tactile Material 3 Expressive spring scale feedback while [interactionSource] is pressed.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource, targetScale: Float = 0.96f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = ExpressiveMotion.fastSpatialSpec(),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Resolves a deterministic accent color derived from [accentHex] (when provided by AniList)
 * or blended across the active [colorScheme] roles using [malId].
 */
fun resolveArtworkSeedColor(malId: Int, accentHex: Int?, colorScheme: ColorScheme): Color {
    if (accentHex != null) {
        val raw = Color(accentHex or (0xFF shl 24))
        return lerp(raw, colorScheme.primary, 0.16f)
    }
    val hash = (malId * 31 + 17) and 0x7FFF_FFFF
    val palette = listOf(
        colorScheme.primary,
        colorScheme.secondary,
        colorScheme.tertiary,
        lerp(colorScheme.primary, colorScheme.tertiary, 0.5f),
        lerp(colorScheme.secondary, colorScheme.primary, 0.45f),
        lerp(colorScheme.tertiary, colorScheme.secondary, 0.55f),
    )
    return palette[hash % palette.size]
}

/**
 * Deterministic multi-stop diagonal and radial tonal backdrop with subtle geometric accent arcs.
 * Ensures offline and demo cards without remote artwork still feel designed and cinematic.
 */
@Composable
fun ProceduralArtwork(malId: Int, modifier: Modifier = Modifier, coverAccentHex: Int? = null, isHero: Boolean = false) {
    val colorScheme = MaterialTheme.colorScheme
    val seed = remember(malId, coverAccentHex, colorScheme.primary, colorScheme.secondary, colorScheme.tertiary) {
        resolveArtworkSeedColor(malId, coverAccentHex, colorScheme)
    }
    val hash = remember(malId) { (malId * 2654435761L.toInt()) and 0x7FFF_FFFF }
    val secondarySeed = remember(seed, colorScheme.secondary, colorScheme.tertiary, hash) {
        val partner = when (hash % 3) {
            0 -> colorScheme.tertiary
            1 -> colorScheme.secondary
            else -> colorScheme.primaryContainer
        }
        lerp(seed, partner, 0.48f)
    }
    val deepBase = remember(seed, colorScheme.surfaceContainerLowest) {
        lerp(colorScheme.surfaceContainerLowest, seed, 0.22f)
    }
    val midTone = remember(seed, secondarySeed, colorScheme.surfaceContainerHigh) {
        lerp(colorScheme.surfaceContainerHigh, secondarySeed, 0.44f)
    }
    val highlight = remember(seed, colorScheme.onPrimary) {
        lerp(seed, colorScheme.onPrimary, if (isHero) 0.28f else 0.22f)
    }

    val orb1X = remember(hash) { 0.18f + ((hash % 100) / 100f) * 0.64f }
    val orb1Y = remember(hash) { 0.14f + (((hash / 7) % 100) / 100f) * 0.42f }
    val orb2X = remember(hash) { 0.10f + (((hash / 13) % 100) / 100f) * 0.80f }
    val orb2Y = remember(hash) { 0.42f + (((hash / 19) % 100) / 100f) * 0.46f }
    val angleFlip = remember(hash) { (hash % 2) == 0 }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .drawWithCache {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) {
                    return@drawWithCache onDrawBehind {}
                }

                val bgBrush = Brush.linearGradient(
                    colors = listOf(deepBase, midTone, lerp(deepBase, seed, 0.36f)),
                    start = if (angleFlip) Offset(0f, 0f) else Offset(w, 0f),
                    end = if (angleFlip) Offset(w, h) else Offset(0f, h),
                )

                val primaryCenter = Offset(w * orb1X, h * orb1Y)
                val primaryRadius = if (isHero) maxOf(w, h) * 0.62f else maxOf(w, h) * 0.72f
                val primaryOrbBrush = Brush.radialGradient(
                    colors = listOf(
                        seed.copy(alpha = if (isHero) 0.58f else 0.64f),
                        seed.copy(alpha = 0f),
                    ),
                    center = primaryCenter,
                    radius = primaryRadius,
                )

                val secondaryCenter = Offset(w * orb2X, h * orb2Y)
                val secondaryRadius = maxOf(w, h) * 0.54f
                val secondaryOrbBrush = Brush.radialGradient(
                    colors = listOf(
                        secondarySeed.copy(alpha = 0.42f),
                        secondarySeed.copy(alpha = 0f),
                    ),
                    center = secondaryCenter,
                    radius = secondaryRadius,
                )

                // Subtle anime-inspired geometric rings and diagonal light lines.
                val ringStroke = Stroke(width = (if (isHero) 1.5.dp else 1.dp).toPx())
                val baseRing = minOf(w, h) * 0.28f
                val innerRingColor = highlight.copy(alpha = 0.14f)
                val outerRingColor = highlight.copy(alpha = 0.08f)

                val lineStroke = (if (isHero) 1.25.dp else 0.85.dp).toPx()
                val lineCount = if (isHero) 4 else 3
                val lineColorEven = highlight.copy(alpha = 0.06f)
                val lineColorOdd = highlight.copy(alpha = 0.10f)

                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawCircle(
                        brush = primaryOrbBrush,
                        radius = primaryRadius,
                        center = primaryCenter,
                    )
                    drawCircle(
                        brush = secondaryOrbBrush,
                        radius = secondaryRadius,
                        center = secondaryCenter,
                    )
                    drawCircle(
                        color = innerRingColor,
                        radius = baseRing,
                        center = primaryCenter,
                        style = ringStroke,
                    )
                    drawCircle(
                        color = outerRingColor,
                        radius = baseRing * 1.55f,
                        center = primaryCenter,
                        style = ringStroke,
                    )
                    for (i in 0 until lineCount) {
                        val offsetFactor = 0.16f + i * 0.22f
                        val startX = if (angleFlip) w * (offsetFactor - 0.18f) else w * (1f - offsetFactor + 0.18f)
                        val endX = if (angleFlip) w * (offsetFactor + 0.34f) else w * (1f - offsetFactor - 0.34f)
                        drawLine(
                            color = if (i % 2 == 0) lineColorEven else lineColorOdd,
                            start = Offset(startX, -h * 0.05f),
                            end = Offset(endX, h * 0.88f),
                            strokeWidth = lineStroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            },
    )
}

/**
 * Displays remote artwork via Coil 3 over a deterministic [ProceduralArtwork] backdrop so
 * loading, error, and null-URL states remain visually crisp. Once loaded, skips composing the
 * backdrop to eliminate overdraw behind opaque covers.
 */
@Composable
fun MediaArtwork(
    malId: Int,
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackImageUrls: List<String> = emptyList(),
    coverAccentHex: Int? = null,
    isHero: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    crossfadeMs: Int = 0,
) {
    val candidates = remember(imageUrl, fallbackImageUrls) {
        buildList {
            imageUrl?.takeIf { it.isNotBlank() }?.let(::add)
            fallbackImageUrls.forEach { url ->
                if (url.isNotBlank() && url !in this) add(url)
            }
        }
    }
    var activeIndex by remember(candidates) { mutableIntStateOf(0) }
    val activeUrl = candidates.getOrNull(activeIndex)
    val hasUrl = activeUrl != null
    var isLoaded by remember(activeUrl) { mutableStateOf(false) }

    Box(modifier = modifier) {
        if (!hasUrl || !isLoaded) {
            ProceduralArtwork(
                malId = malId,
                coverAccentHex = coverAccentHex,
                isHero = isHero,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (activeUrl != null) {
            val context = LocalContext.current
            val request = remember(context, activeUrl, crossfadeMs) {
                ImageRequest.Builder(context)
                    .data(activeUrl)
                    .apply {
                        if (crossfadeMs > 0) {
                            crossfade(crossfadeMs)
                        } else {
                            crossfade(false)
                        }
                    }
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                onSuccess = { isLoaded = true },
                onError = {
                    isLoaded = false
                    if (activeIndex < candidates.lastIndex) {
                        activeIndex += 1
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
