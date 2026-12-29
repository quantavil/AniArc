package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.OnScrimMutedColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType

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
)

/**
 * Full-bleed featured/seasonal horizontal pager carousel using 16:10 hero cards,
 * rich procedural artwork fallback, bottom scrim metadata, action pills, and animated dot indicators.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeroBannerCarousel(
    items: List<HeroBannerItem>,
    onDetailsClick: (HeroBannerItem) -> Unit,
    onQuickActionClick: (HeroBannerItem) -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 16f / 10f,
    contentPadding: PaddingValues = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
    pageSpacing: Dp = AniArcSpacing.CardGutter,
) {
    if (items.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { items.size })
    val haptics = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = contentPadding,
            pageSpacing = pageSpacing,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val item = items[page]
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            val cardInteraction = remember { MutableInteractionSource() }
            val actionInteraction = remember { MutableInteractionSource() }

            val metadataLine = remember(item) {
                buildList {
                    if (item.meanScore != null && item.meanScore > 0f) {
                        add(formatScore(item.meanScore))
                    }
                    if (!item.format.isNullOrBlank()) {
                        add(item.format)
                    }
                    if (!item.seasonLabel.isNullOrBlank()) {
                        add(item.seasonLabel)
                    }
                    formatAiringCountdown(item.nextEpisodeNumber, item.nextAiringAtEpochSec)?.let {
                        add(it)
                    }
                }.joinToString(" • ")
            }

            val isTracking = item.status != null
            val quickLabel = if (isTracking) "+1" else "Add"

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .pressScale(cardInteraction, targetScale = 0.985f)
                    .clip(AniArcShapeTokens.HeroCard)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = { onDetailsClick(item) },
                    ),
            ) {
                MediaArtwork(
                    malId = item.malId,
                    imageUrl = item.bannerUrl ?: item.posterUrl,
                    contentDescription = item.title,
                    coverAccentHex = item.coverAccentHex,
                    isHero = true,
                    crossfadeMs = 240,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = pageOffset * 44f
                            val scale = 1.06f
                            scaleX = scale
                            scaleY = scale
                        },
                )

                // Soft top scrim so transparent overlay top bars remain readable.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.32f)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(HeroScrimMid.copy(alpha = 0.55f), HeroScrimStart),
                            ),
                        ),
                )

                // Bottom-to-top cinematic scrim.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.74f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(HeroScrimStart, HeroScrimMid, HeroScrimEnd),
                            ),
                        ),
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    if (item.status != null || item.format != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (item.status != null) {
                                StatusBadge(
                                    status = item.status,
                                    mediaType = item.mediaType,
                                    compact = true,
                                    onScrim = true,
                                )
                            } else if (!item.format.isNullOrBlank()) {
                                FormatChipPill(label = item.format, onScrim = true)
                            }
                            if (item.status != null && item.progress > 0) {
                                Text(
                                    text = formatProgressText(
                                        progress = item.progress,
                                        totalUnits = item.totalUnits,
                                        mediaType = item.mediaType,
                                        includePrefix = true,
                                    ),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = OnScrimMutedColor,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = OnScrimColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (metadataLine.isNotEmpty()) {
                        Text(
                            text = metadataLine,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = OnScrimMutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Button(
                            onClick = { onDetailsClick(item) },
                            shape = AniArcShapeTokens.Pill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OnScrimColor,
                                contentColor = HeroScrimEnd,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Details",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }

                        FilledTonalButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onQuickActionClick(item)
                            },
                            interactionSource = actionInteraction,
                            shape = AniArcShapeTokens.Pill,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .pressScale(actionInteraction, targetScale = 0.94f),
                        ) {
                            if (!isTracking) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = quickLabel,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                                modifier = if (!isTracking) Modifier.padding(start = 4.dp) else Modifier,
                            )
                        }
                    }
                }
            }
        }

        // Animated pill pager indicator.
        if (items.size > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(items.size) { index ->
                    val selected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 24.dp else 7.dp,
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                        label = "heroDotWidth",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
                        },
                        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                        label = "heroDotColor",
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(dotWidth)
                            .clip(AniArcShapeTokens.Pill)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}
