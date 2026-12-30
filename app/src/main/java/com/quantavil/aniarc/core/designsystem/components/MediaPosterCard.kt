package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quantavil.aniarc.core.designsystem.theme.AniArcSansWide
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

/**
 * Clean, unobstructed poster card matching OpenStream's visual restraint:
 * crisp 18.dp corners that soften to 26.dp with a spring squish on press,
 * a subtle hairline border, artwork completely free of heavy scrims and badge clutter,
 * and the title cleanly beneath.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaPosterCard(
    malId: Int,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    posterUrl: String? = null,
    coverAccentHex: Int? = null,
    mediaType: MediaType = MediaType.ANIME,
    meanScore: Float? = null,
    userScore: Int? = null,
    progress: Int? = null,
    totalUnits: Int? = null,
    status: ListStatus? = null,
    syncState: SyncState = SyncState.SYNCED,
    format: String? = null,
    nextEpisodeNumber: Int? = null,
    nextAiringAtEpochSec: Long? = null,
    onLongClick: (() -> Unit)? = null,
    crossfadeMs: Int = 200,
    showTitle: Boolean = true,
    showTrackingOverlay: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val corner by animateDpAsState(
        targetValue = if (pressed) 26.dp else 18.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "posterCorner",
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))

    val progressFraction = remember(progress, totalUnits) {
        when {
            progress == null -> null
            totalUnits != null && totalUnits > 0 -> (progress.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
            progress > 0 -> 0.15f
            else -> 0f
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction ?: 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "posterProgress",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, targetScale = 0.955f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick?.let { callback ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        callback()
                    }
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.16f),
                    shape = shape,
                ),
        ) {
            MediaArtwork(
                malId = malId,
                imageUrl = posterUrl,
                contentDescription = title.takeIf { !showTitle },
                coverAccentHex = coverAccentHex,
                crossfadeMs = crossfadeMs,
                modifier = Modifier.fillMaxSize(),
            )

            // Only show minimal subtle corner pill when explicitly requested (e.g., Library grid).
            if (showTrackingOverlay && (progress != null || syncState == SyncState.PENDING_UPDATE)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.32f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.72f)),
                            ),
                        ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(
                            start = 8.dp,
                            end = 8.dp,
                            bottom = if (progressFraction != null) 7.dp else 6.dp,
                        ),
                ) {
                    if (progress != null) {
                        Text(
                            text = formatProgressText(
                                progress = progress,
                                totalUnits = totalUnits,
                                mediaType = mediaType,
                                includePrefix = false,
                                spacedSlash = false,
                            ),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = OnScrimColor,
                            maxLines = 1,
                        )
                    } else {
                        Box(modifier = Modifier)
                    }
                    when {
                        syncState == SyncState.PENDING_UPDATE -> PendingSyncDot(
                            size = 7.dp,
                            borderColor = HeroScrimEnd,
                        )
                        userScore != null && userScore > 0 -> Text(
                            text = "★ $userScore",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = OnScrimColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (showTrackingOverlay && progressFraction != null) {
                val barColor = if (status != null) statusColor(status) else MaterialTheme.colorScheme.primary
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                        .background(OnScrimColor.copy(alpha = 0.24f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(barColor),
                    )
                }
            }
        }

        if (showTitle) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                minLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp),
            )
        }
    }
}

/**
 * Convenience overload for displaying a [LibraryItem] directly in Home or Library grids.
 */
@Composable
fun MediaPosterCard(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    crossfadeMs: Int = 200,
    showTitle: Boolean = true,
    showTrackingOverlay: Boolean = true,
) {
    MediaPosterCard(
        malId = item.media.malId,
        title = item.media.displayTitle(titleLanguage),
        posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
        coverAccentHex = item.enrichment?.coverAccentHex,
        mediaType = item.media.mediaType,
        meanScore = item.media.meanScore,
        userScore = item.entry.score.takeIf { it > 0 },
        progress = item.entry.progress,
        totalUnits = item.media.totalUnits,
        status = item.entry.status,
        syncState = item.entry.syncState,
        format = item.media.format,
        nextEpisodeNumber = item.enrichment?.nextEpisodeNumber,
        nextAiringAtEpochSec = item.enrichment?.nextAiringAtEpochSec,
        onClick = onClick,
        onLongClick = onLongClick,
        crossfadeMs = crossfadeMs,
        showTitle = showTitle,
        showTrackingOverlay = showTrackingOverlay,
        modifier = modifier,
    )
}

/**
 * OpenStream-style ranked card: an oversized numeral colored from the poster's own scheme
 * leaning across the bottom-left corner with a crisp cutout edge.
 */
@Composable
fun RankedPosterCard(
    rank: Int,
    malId: Int,
    title: String,
    posterUrl: String?,
    coverAccentHex: Int?,
    posterWidth: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val posterHeight = posterWidth / 0.68f
    val density = LocalDensity.current
    val fontSizeSp = with(density) { (posterHeight * 0.48f).toSp() }
    val text = rank.toString()
    val accentScheme = rememberArtworkScheme(coverAccentHex)
    val numeralColor = accentScheme.primary
    val numeralPath = remember(text, fontSizeSp, density) {
        val px = with(density) { fontSizeSp.toPx() }
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            textSize = px
            isFakeBoldText = true
        }
        val bounds = android.graphics.Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val raw = android.graphics.Path()
        paint.getTextPath(text, 0, text.length, -bounds.left.toFloat(), -bounds.top.toFloat(), raw)
        Path().apply { addPath(raw.asComposePath()) }
    }
    val pathSize = remember(numeralPath) {
        val b = numeralPath.getBounds()
        b.width to b.height
    }

    Box(
        modifier = modifier
            .size(
                width = posterWidth + with(density) { (pathSize.first * 0.50f).toDp() },
                height = posterHeight + 10.dp,
            )
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        MediaPosterCard(
            malId = malId,
            title = title,
            posterUrl = posterUrl,
            coverAccentHex = coverAccentHex,
            showTitle = false,
            showTrackingOverlay = false,
            onClick = onClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = posterWidth, height = posterHeight),
        )
        // Cutout stroke clears the poster corner behind the solid filled numeral.
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(
                    width = with(density) { pathSize.first.toDp() },
                    height = with(density) { pathSize.second.toDp() },
                )
                .drawBehind {
                    drawPath(
                        path = numeralPath,
                        color = Color.Transparent,
                        style = Stroke(width = 8.dp.toPx()),
                        blendMode = BlendMode.Clear,
                    )
                    drawPath(
                        path = numeralPath,
                        color = numeralColor,
                        style = Fill,
                    )
                },
        )
    }
}

/**
 * Wide 16:9 landscape card used for Airing This Week — mirrors OpenStream's
 * "New episodes this week" rail with bold bottom-left title and compact top-right countdown pill.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LandscapeBannerCard(
    malId: Int,
    title: String,
    imageUrl: String?,
    coverAccentHex: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    nextEpisodeNumber: Int? = null,
    nextAiringAtEpochSec: Long? = null,
    subtitle: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 32.dp else 24.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "landscapeCorner",
    )
    val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .pressScale(interaction, targetScale = 0.965f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        MediaArtwork(
            malId = malId,
            imageUrl = imageUrl,
            contentDescription = title,
            coverAccentHex = coverAccentHex,
            isHero = true,
            crossfadeMs = 200,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.60f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.85f)),
                    ),
                ),
        )

        val countdown = remember(nextEpisodeNumber, nextAiringAtEpochSec) {
            formatAiringCountdown(nextEpisodeNumber, nextAiringAtEpochSec)
        }
        if (countdown != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
            ) {
                AiringCountdownPill(
                    nextEpisodeNumber = nextEpisodeNumber,
                    nextAiringAtEpochSec = nextAiringAtEpochSec,
                    onScrim = true,
                    compact = true,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = OnScrimColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = OnScrimColor.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
