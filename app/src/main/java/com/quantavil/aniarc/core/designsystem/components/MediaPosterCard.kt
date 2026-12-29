package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.OnScrimMutedColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

/**
 * Strictly 2:3 poster card with remote Coil 3 artwork, deterministic tonal fallback,
 * optional score/status/countdown overlays, scrim title, progress pill, pending-sync dot,
 * and subtle 3.dp bottom progress bar.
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
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .pressScale(interactionSource)
            .clip(AniArcShapeTokens.PosterCard)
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
        MediaArtwork(
            malId = malId,
            imageUrl = posterUrl,
            contentDescription = title,
            coverAccentHex = coverAccentHex,
            crossfadeMs = crossfadeMs,
            modifier = Modifier.fillMaxSize(),
        )

        // Bottom dark scrim for title and metadata legibility.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(HeroScrimStart, HeroScrimMid, HeroScrimEnd),
                    ),
                ),
        )

        // Top badges row.
        val hasCountdown = remember(nextEpisodeNumber, nextAiringAtEpochSec) {
            formatAiringCountdown(nextEpisodeNumber, nextAiringAtEpochSec) != null
        }
        val showTopRow = (meanScore != null && meanScore > 0f) ||
            (userScore != null && userScore > 0) ||
            hasCountdown ||
            status != null
        if (showTopRow) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(8.dp),
            ) {
                if (meanScore != null && meanScore > 0f) {
                    ScoreBadge(score = meanScore, compact = true, onScrim = true)
                } else {
                    Box(modifier = Modifier)
                }

                when {
                    userScore != null && userScore > 0 -> {
                        UserScoreBadge(score = userScore, compact = true)
                    }
                    hasCountdown -> {
                        AiringCountdownPill(
                            nextEpisodeNumber = nextEpisodeNumber,
                            nextAiringAtEpochSec = nextAiringAtEpochSec,
                            onScrim = true,
                            compact = true,
                        )
                    }
                    status != null -> {
                        StatusBadge(
                            status = status,
                            mediaType = mediaType,
                            compact = true,
                            onScrim = true,
                        )
                    }
                }
            }
        }

        // Bottom title + progress / format / sync dot.
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(
                    start = 10.dp,
                    end = 10.dp,
                    bottom = if (progressFraction != null) 11.dp else 10.dp,
                ),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val showMetaRow = progress != null || !format.isNullOrBlank() || syncState == SyncState.PENDING_UPDATE
            if (showMetaRow) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    when {
                        progress != null -> {
                            Text(
                                text = formatProgressText(
                                    progress = progress,
                                    totalUnits = totalUnits,
                                    mediaType = mediaType,
                                    includePrefix = mediaType == MediaType.MANGA,
                                    spacedSlash = false,
                                ),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = OnScrimColor,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(AniArcShapeTokens.Pill)
                                    .background(OnScrimColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        !format.isNullOrBlank() -> {
                            Text(
                                text = format,
                                style = MaterialTheme.typography.labelSmall,
                                color = OnScrimMutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        else -> Box(modifier = Modifier)
                    }

                    if (syncState == SyncState.PENDING_UPDATE) {
                        PendingSyncDot(
                            size = 8.dp,
                            borderColor = HeroScrimEnd,
                        )
                    }
                }
            }
        }

        // Subtle 3.dp bottom linear progress bar.
        if (progressFraction != null) {
            val barColor = status?.let(::statusColor) ?: MaterialTheme.colorScheme.primary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
                    .background(OnScrimColor.copy(alpha = 0.22f)),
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
        modifier = modifier,
    )
}
