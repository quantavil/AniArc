package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.LocalOledBlack
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import java.util.Locale
import kotlin.math.abs

@Immutable
data class HeroBannerItem(
    val malId: Int,
    val mediaType: MediaType,
    val title: String,
    val bannerUrl: String? = null,
    val posterUrl: String? = null,
    val coverAccentHex: Int? = null,
    val meanScore: Float? = null,
    val format: String? = null,
    val seasonLabel: String? = null,
    val nextEpisodeNumber: Int? = null,
    val nextAiringAtEpochSec: Long? = null,
    val status: ListStatus? = null,
    val progress: Int = 0,
    val totalUnits: Int? = null,
    val trailerYoutubeId: String? = null,
    val trailerUrl: String? = null,
    val mediaKey: String = if (malId > 0) "mal:$malId" else "",
    val anilistId: Int? = null,
)

fun heroSlideKey(mediaKey: String, malId: Int, mediaType: MediaType): String = "${mediaType}_${mediaKey.ifBlank { malId.toString() }}"

/** Dramatic portrait hero height matching AniArc's full-bleed editorial layout. */
val heroBannerHeight: Dp
    @Composable get() {
        val density = LocalDensity.current
        val containerSize = LocalWindowInfo.current.containerSize
        val width = with(density) { containerSize.width.toDp() }
        val height = with(density) { containerSize.height.toDp() }
        return if (width < 600.dp) {
            minOf(height * 0.72f, width * 1.56f)
        } else {
            (height * 0.66f).coerceIn(340.dp, 600.dp)
        }
    }

/**
 * Full-bleed edge-to-edge hero carousel with tall artwork melting into the active slide's
 * dynamic color glow, centered bold title, metadata line, expressive Trailer + Details pills,
 * and morphing page indicators.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeroBannerCarousel(
    items: List<HeroBannerItem>,
    onDetailsClick: (HeroBannerItem) -> Unit,
    onTrailerClick: (HeroBannerItem) -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState = rememberPagerState(pageCount = { items.size }),
    loadingTrailerMalId: Int? = null,
    loadingTrailerKey: String? = null,
    scrolled: () -> Float = { 0f },
    fadeWithArtworkGlow: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 0.dp),
    pageSpacing: Dp = 0.dp,
) {
    if (items.isEmpty()) return

    LaunchedEffect(items.size) {
        if (pagerState.currentPage >= items.size) {
            pagerState.scrollToPage((items.size - 1).coerceAtLeast(0))
        }
    }

    val density = LocalDensity.current
    val wide = with(density) { LocalWindowInfo.current.containerSize.width.toDp() } >= 600.dp
    val height = heroBannerHeight
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val pageBackground = MaterialTheme.colorScheme.background
    val isOled = LocalOledBlack.current
    val glowStrength = if (isOled) 0.18f else 0.56f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = contentPadding,
            pageSpacing = pageSpacing,
            key = { index ->
                items.getOrNull(index)
                    ?.let { heroSlideKey(it.mediaKey, it.malId, it.mediaType) }
                    ?: "hero_placeholder_$index"
            },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            val isTrailerLoading = if (loadingTrailerKey != null) {
                loadingTrailerKey == item.mediaKey
            } else {
                loadingTrailerMalId != null && loadingTrailerMalId == item.malId
            }
            val drift: () -> Float = {
                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            }
            val pictureUrl = if (wide) {
                item.bannerUrl ?: item.posterUrl
            } else {
                item.posterUrl ?: item.bannerUrl
            }
            val facts = remember(item) {
                buildList {
                    item.meanScore?.takeIf { it > 0f }?.let { add(formatScore(it)) }
                    item.format?.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
                    item.seasonLabel?.takeIf { it.isNotBlank() }?.let(::add)
                    formatAiringCountdown(item.nextEpisodeNumber, item.nextAiringAtEpochSec)?.let(::add)
                }.joinToString("  ·  ")
            }

            val slideScheme = rememberArtworkScheme(item.coverAccentHex)
            val fadeToColor = remember(
                fadeWithArtworkGlow,
                item.coverAccentHex,
                pageBackground,
                slideScheme.primaryContainer,
                glowStrength,
            ) {
                if (fadeWithArtworkGlow && item.coverAccentHex != null) {
                    lerp(pageBackground, slideScheme.primaryContainer, glowStrength)
                } else {
                    pageBackground
                }
            }

            ArtworkTheme(accentHex = item.coverAccentHex) {
                val clickInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = clickInteraction,
                            indication = null,
                            onClick = { onDetailsClick(item) },
                        ),
                ) {
                    MeltingArtwork(
                        modifier = Modifier.fillMaxSize(),
                        meltFrom = if (wide) 0.34f else 0.48f,
                        fadeToColor = fadeToColor,
                    ) {
                        MediaArtwork(
                            malId = item.malId,
                            imageUrl = pictureUrl,
                            contentDescription = null,
                            coverAccentHex = item.coverAccentHex,
                            isHero = true,
                            contentScale = ContentScale.Crop,
                            crossfadeMs = 240,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = drift() * size.width * 0.22f * if (rtl) -1f else 1f
                                    translationY = scrolled() * 0.35f
                                },
                        )
                    }

                    if (wide) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithCache {
                                    val scrimBrush = Brush.horizontalGradient(
                                        0f to HeroScrimEnd.copy(alpha = 0.68f),
                                        0.52f to HeroScrimEnd.copy(alpha = 0.28f),
                                        1f to Color.Transparent,
                                        startX = 0f,
                                        endX = size.width,
                                    )
                                    onDrawBehind { drawRect(brush = scrimBrush) }
                                },
                        )
                    }

                    Column(
                        horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(if (wide) Alignment.BottomStart else Alignment.BottomCenter)
                            .padding(start = if (wide) 32.dp else 24.dp, end = 24.dp, bottom = 36.dp)
                            .widthIn(max = if (wide) 480.dp else 420.dp)
                            .graphicsLayer {
                                alpha = (1f - abs(drift()) * 2.2f).coerceIn(0f, 1f)
                            },
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = onArtwork,
                            textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (facts.isNotEmpty()) {
                            Text(
                                text = facts,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = onArtwork.copy(alpha = 0.88f),
                                textAlign = if (wide) TextAlign.Start else TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 18.dp),
                        ) {
                            val buttonHeight = 56.dp
                            val loadingLabel = stringResource(R.string.home_cd_trailer_loading)
                            Button(
                                onClick = {
                                    if (!isTrailerLoading) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTrailerClick(item)
                                    }
                                },
                                shapes = ButtonDefaults.shapesFor(buttonHeight),
                                contentPadding = ButtonDefaults.contentPaddingFor(
                                    buttonHeight,
                                    hasStartIcon = true,
                                ),
                                modifier = Modifier
                                    .heightIn(min = buttonHeight)
                                    .widthIn(min = 148.dp)
                                    .then(
                                        if (isTrailerLoading) {
                                            Modifier.semantics { contentDescription = loadingLabel }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                if (isTrailerLoading) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.home_hero_trailer),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                            }

                            FilledTonalButton(
                                onClick = { onDetailsClick(item) },
                                shapes = ButtonDefaults.shapesFor(buttonHeight),
                                contentPadding = ButtonDefaults.contentPaddingFor(
                                    buttonHeight,
                                    hasStartIcon = true,
                                ),
                                modifier = Modifier
                                    .heightIn(min = buttonHeight)
                                    .widthIn(min = 132.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.home_hero_details),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            HeroPageMarks(
                pager = pagerState,
                count = items.size,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun HeroPageMarks(pager: PagerState, count: Int, modifier: Modifier = Modifier) {
    val color = onArtwork
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(
        modifier = modifier
            .size(width = (count * 12 + 18).dp, height = 6.dp)
            .clearAndSetSemantics { }
            .drawBehind {
                val dot = 6.dp.toPx()
                val gap = 6.dp.toPx()
                val at = pager.currentPage + pager.currentPageOffsetFraction
                var x = 0f
                repeat(count) { index ->
                    val near = (1f - abs(at - index)).coerceIn(0f, 1f)
                    val width = dot + 18.dp.toPx() * near
                    drawRoundRect(
                        color = color.copy(alpha = 0.35f + 0.65f * near),
                        topLeft = Offset(if (rtl) size.width - x - width else x, 0f),
                        size = Size(width, dot),
                        cornerRadius = CornerRadius(dot / 2f),
                    )
                    x += width + gap
                }
            },
    )
}
