package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

/**
 * OpenStream-inspired Continue Watching / Reading deck:
 * on phones, displays the latest item as a big 36.dp card with subsequent cards stacked behind
 * like tickets to swipe off; on tablets, renders a spacious horizontal row.
 */
@Composable
fun ContinueTrackingDeck(
    items: List<LibraryItem>,
    titleLanguage: TitleLanguage,
    onCardClick: (LibraryItem) -> Unit,
    onPlusOneClick: (LibraryItem) -> Unit,
    plusOneTestTag: (LibraryItem) -> String,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val density = LocalDensity.current
    val widthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val isCompact = widthDp < 600.dp
    if (!isCompact) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier,
        ) {
            items(items, key = { "${it.media.mediaType}_${it.media.malId}" }) { item ->
                ContinueTrackingCard(
                    item = item,
                    titleLanguage = titleLanguage,
                    onCardClick = { onCardClick(item) },
                    onPlusOneClick = { onPlusOneClick(item) },
                    modifier = Modifier.width(340.dp).animateItem(),
                    plusOneModifier = Modifier.testTag(plusOneTestTag(item)),
                )
            }
        }
        return
    }

    val pager = rememberPagerState(pageCount = { items.size })
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val peek = if (items.size > 1) 28.dp else 0.dp
        val cardWidth = (maxWidth - 32.dp - peek).coerceAtLeast(240.dp)
        HorizontalPager(
            state = pager,
            key = { items.getOrNull(it)?.let { item -> "${item.media.mediaType}_${item.media.malId}" } ?: it },
            pageSize = PageSize.Fixed(cardWidth),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp + peek),
            beyondViewportPageCount = 2,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            ContinueTrackingCard(
                item = item,
                titleLanguage = titleLanguage,
                onCardClick = { onCardClick(item) },
                onPlusOneClick = { onPlusOneClick(item) },
                plusOneModifier = Modifier.testTag(plusOneTestTag(item)),
                modifier = Modifier
                    .zIndex(-page.toFloat())
                    .graphicsLayer {
                        val depth = page - pager.currentPage - pager.currentPageOffsetFraction
                        if (depth > 0f) {
                            val scale = 1f - 0.07f * depth.coerceAtMost(3f)
                            scaleX = scale
                            scaleY = scale
                            val shrink = size.width * (1f - scale) / 2f
                            val shift = -depth * size.width + shrink + 14.dp.toPx() * depth.coerceAtMost(2f)
                            translationX = if (rtl) -shift else shift
                            alpha = (3f - depth).coerceIn(0f, 1f)
                        }
                    },
            )
        }
    }
}

/**
 * Large 36.dp rounded tracking card wrapped in [ArtworkTheme] with a 16:9 artwork header,
 * expressive MaterialShapes.Cookie9Sided +1 button, optional finishing badge, and
 * a crisp flat rounded LinearProgressIndicator.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContinueTrackingCard(
    malId: Int,
    title: String,
    mediaType: MediaType,
    progress: Int,
    totalUnits: Int?,
    onCardClick: () -> Unit,
    onPlusOneClick: () -> Unit,
    modifier: Modifier = Modifier,
    plusOneModifier: Modifier = Modifier,
    posterUrl: String? = null,
    bannerUrl: String? = null,
    coverAccentHex: Int? = null,
    status: ListStatus = ListStatus.CURRENT,
    syncState: SyncState = SyncState.SYNCED,
    nextEpisodeNumber: Int? = null,
    nextAiringAtEpochSec: Long? = null,
) {
    val cardInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current

    val progressFraction = remember(progress, totalUnits) {
        when {
            totalUnits != null && totalUnits > 0 -> (progress.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
            progress > 0 -> 0.25f
            else -> 0f
        }
    }
    val remaining = remember(progress, totalUnits) {
        totalUnits?.let { (it - progress).coerceAtLeast(0) }
    }
    val canIncrement = totalUnits == null || progress < totalUnits
    val unitPrefix = if (mediaType == MediaType.ANIME) "Episode" else "Chapter"
    val subtitleText = remember(progress, totalUnits, remaining, unitPrefix, nextEpisodeNumber, nextAiringAtEpochSec) {
        val base = if (totalUnits != null && totalUnits > 0) {
            "$unitPrefix $progress of $totalUnits"
        } else {
            "$unitPrefix $progress"
        }
        val countdown = formatAiringCountdown(nextEpisodeNumber, nextAiringAtEpochSec)
        when {
            countdown != null -> "$base  ·  $countdown"
            remaining != null && remaining in 1..3 -> "$base  ·  $remaining left"
            else -> base
        }
    }
    val cardShape = RoundedCornerShape(36.dp)
    val image = bannerUrl ?: posterUrl

    ArtworkTheme(accentHex = coverAccentHex) {
        Surface(
            shape = cardShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = modifier
                .fillMaxWidth()
                .pressScale(cardInteraction, targetScale = 0.975f)
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = onCardClick,
                ),
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(cardShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    MediaArtwork(
                        malId = malId,
                        imageUrl = image,
                        contentDescription = title,
                        coverAccentHex = coverAccentHex,
                        isHero = true,
                        crossfadeMs = 180,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.48f to HeroScrimStart,
                                    1f to HeroScrimEnd.copy(alpha = 0.45f),
                                ),
                            ),
                    )

                    if (remaining != null && remaining in 1..3) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsScore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (remaining == 1) "Last one" else "$remaining left",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        }
                    }

                    if (canIncrement) {
                        val unitWord = if (mediaType == MediaType.ANIME) "episode" else "chapter"
                        val plusOneA11yLabel = "Add 1 $unitWord to $title"
                        Surface(
                            shape = MaterialShapes.Cookie9Sided.toShape(),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = plusOneModifier
                                .align(Alignment.Center)
                                .size(68.dp)
                                .pressScale(plusInteraction, targetScale = 0.90f)
                                .semantics {
                                    contentDescription = plusOneA11yLabel
                                }
                                .clickable(
                                    interactionSource = plusInteraction,
                                    indication = null,
                                    onClickLabel = plusOneA11yLabel,
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPlusOneClick()
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = "1",
                                        style = MaterialTheme.typography.titleLarge.tabular(),
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (syncState == SyncState.PENDING_UPDATE) {
                            PendingSyncDot(
                                size = 8.dp,
                                borderColor = Color.Transparent,
                            )
                        }
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (progressFraction > 0f) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.18f),
                            strokeCap = StrokeCap.Round,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .height(4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ContinueTrackingCard(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    onCardClick: () -> Unit,
    onPlusOneClick: () -> Unit,
    modifier: Modifier = Modifier,
    plusOneModifier: Modifier = Modifier,
) {
    ContinueTrackingCard(
        malId = item.media.malId,
        title = item.media.displayTitle(titleLanguage),
        mediaType = item.media.mediaType,
        progress = item.entry.progress,
        totalUnits = item.media.totalUnits,
        posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
        bannerUrl = item.enrichment?.bannerUrl,
        coverAccentHex = item.enrichment?.coverAccentHex,
        status = item.entry.status,
        syncState = item.entry.syncState,
        nextEpisodeNumber = item.enrichment?.nextEpisodeNumber,
        nextAiringAtEpochSec = item.enrichment?.nextAiringAtEpochSec,
        onCardClick = onCardClick,
        onPlusOneClick = onPlusOneClick,
        modifier = modifier,
        plusOneModifier = plusOneModifier,
    )
}
