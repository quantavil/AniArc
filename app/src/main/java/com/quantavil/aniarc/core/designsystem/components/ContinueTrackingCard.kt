package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

/**
 * 260.dp wide landscape card for Home's "Continue Watching / Reading" rail with a left 2:3
 * thumbnail, tabular progress readout, animated linear progress bar, and tactile +1 pill button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
            progress > 0 -> 0.15f
            else -> 0f
        }
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "continueCardProgress",
    )
    val canIncrement = totalUnits == null || progress < totalUnits
    val countdownText = remember(nextEpisodeNumber, nextAiringAtEpochSec) {
        formatAiringCountdown(nextEpisodeNumber, nextAiringAtEpochSec)
    }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .width(260.dp)
            .pressScale(cardInteraction, targetScale = 0.98f)
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                onClick = onCardClick,
            ),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
        ) {
            MediaArtwork(
                malId = malId,
                imageUrl = posterUrl,
                contentDescription = title,
                coverAccentHex = coverAccentHex,
                crossfadeMs = 0,
                modifier = Modifier
                    .width(74.dp)
                    .aspectRatio(2f / 3f)
                    .clip(AniArcShapeTokens.Chip),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 111.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = formatProgressText(
                                progress = progress,
                                totalUnits = totalUnits,
                                mediaType = mediaType,
                                includePrefix = true,
                                spacedSlash = true,
                            ),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        if (syncState == SyncState.PENDING_UPDATE) {
                            PendingSyncDot(
                                size = 7.dp,
                                borderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                        }
                    }

                    // Expressive rounded linear progress bar.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                            .height(5.dp)
                            .clip(AniArcShapeTokens.Pill)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(AniArcShapeTokens.Pill)
                                .background(statusColor(status)),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (countdownText != null) {
                        Text(
                            text = countdownText,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp),
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f))
                    }

                    FilledTonalButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPlusOneClick()
                        },
                        enabled = canIncrement,
                        interactionSource = plusInteraction,
                        shape = AniArcShapeTokens.Pill,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = plusOneModifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 48.dp)
                            .widthIn(min = 56.dp)
                            .pressScale(plusInteraction, targetScale = 0.92f),
                    ) {
                        Text(
                            text = "+1",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Convenience overload consuming a [LibraryItem] directly.
 */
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
