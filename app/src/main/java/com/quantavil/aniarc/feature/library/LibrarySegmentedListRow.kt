package com.quantavil.aniarc.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.AiringCountdownPill
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.UserScoreBadge
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatProgressText
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.CardBadgeConfig
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibrarySegmentedListRow(
    item: LibraryItem,
    index: Int,
    count: Int,
    titleLanguage: TitleLanguage,
    badgeConfig: CardBadgeConfig,
    dubStatus: DubStatus,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDecrement: () -> Unit,
    onPlusOne: () -> Unit,
    onDecrementVolume: () -> Unit,
    onPlusOneVolume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.media.displayTitle(titleLanguage)
    val posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl
    val isManga = item.media.mediaType == MediaType.MANGA
    var useVolumeMode by remember(item.media.malId, isManga) { mutableStateOf(false) }
    val isVolumeStep = isManga && useVolumeMode
    val statusTone = statusColor(item.entry.status)
    val targetProgressFraction = if (isVolumeStep) {
        val totalVol = item.media.totalVolumes?.takeIf { it > 0 }
        if (totalVol != null) {
            (item.entry.volumesProgress.toFloat() / totalVol.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    } else {
        item.progressFraction
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgressFraction,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "libRowProgress",
    )
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape

    val metaText = remember(item.media.format, item.media.releaseYear) {
        buildList {
            if (item.media.format.isNotBlank()) add(formatMediaFormatLabel(item.media.format))
            item.media.releaseYear?.let { add(it.toString()) }
        }.joinToString(" • ")
    }

    val progressText = if (isVolumeStep) {
        val totalVol = item.media.totalVolumes?.toString() ?: "?"
        "Vol ${item.entry.volumesProgress}/$totalVol"
    } else {
        formatProgressText(item.entry.progress, item.media.totalUnits, item.media.mediaType)
    }

    val communityScore = item.media.meanScore?.takeIf { badgeConfig.showMalScore && it > 0f }
    val userScore = item.entry.score.takeIf { badgeConfig.showUserScore && it > 0 }
    val totalStepMax = if (isVolumeStep) {
        item.media.totalVolumes?.takeIf { it > 0 }
    } else {
        item.media.totalUnits?.takeIf { it > 0 }
    }
    val currentStepValue = if (isVolumeStep) item.entry.volumesProgress else item.entry.progress
    val isCompleted = if (isVolumeStep) {
        totalStepMax != null && currentStepValue >= totalStepMax
    } else {
        item.entry.status == ListStatus.COMPLETED || (totalStepMax != null && currentStepValue >= totalStepMax)
    }
    val canDecrement = currentStepValue > 0
    val canIncrement = !isCompleted
    val minusContentDescription = when {
        isVolumeStep -> stringResource(R.string.library_decrement_volume_cd, displayTitle)
        isManga -> stringResource(R.string.library_decrement_chapter_cd, displayTitle)
        else -> stringResource(R.string.library_decrement_episode_cd, displayTitle)
    }
    val plusContentDescription = when {
        isCompleted -> stringResource(R.string.library_completed_cd, displayTitle)
        isVolumeStep -> stringResource(R.string.library_increment_volume_cd, displayTitle)
        isManga -> stringResource(R.string.library_increment_chapter_cd, displayTitle)
        else -> stringResource(R.string.library_increment_episode_cd, displayTitle)
    }

    Surface(
        shape = shape,
        color = scheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                MediaArtwork(
                    malId = item.media.malId,
                    imageUrl = posterUrl,
                    contentDescription = null,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item.entry.syncState == SyncState.PENDING_UPDATE ||
                    item.entry.syncState == SyncState.SYNC_FAILED
                ) {
                    LibrarySyncBadge(
                        syncState = item.entry.syncState,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (communityScore != null || userScore != null || metaText.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (communityScore != null) {
                            ScoreBadge(
                                score = communityScore,
                                compact = true,
                                onScrim = false,
                            )
                        }
                        if (userScore != null) {
                            UserScoreBadge(
                                score = userScore,
                                compact = true,
                            )
                        }
                        if (metaText.isNotBlank()) {
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatStatusLabel(item.entry.status, item.media.mediaType),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTone,
                    )
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = scheme.onSurfaceVariant,
                    )
                    if (isManga) {
                        val toggleCd = stringResource(
                            if (useVolumeMode) {
                                R.string.library_switch_to_chapters_cd
                            } else {
                                R.string.library_switch_to_volumes_cd
                            },
                            displayTitle,
                        )
                        Surface(
                            onClick = { useVolumeMode = !useVolumeMode },
                            shape = CircleShape,
                            color = scheme.surfaceContainerHighest,
                            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .semantics { contentDescription = toggleCd },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (useVolumeMode) "Vol" else "Ch",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                    val hasDub = dubStatus == DubStatus.DUBBED || dubStatus == DubStatus.PARTIAL_DUB
                    if (badgeConfig.showDubBadge && !isManga && hasDub) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(
                                    if (dubStatus == DubStatus.DUBBED) {
                                        R.string.dub_badge
                                    } else {
                                        R.string.dub_badge_partial
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    if (item.entry.status == ListStatus.CURRENT && item.media.mediaType == MediaType.ANIME) {
                        AiringCountdownPill(
                            nextEpisodeNumber = item.enrichment?.nextEpisodeNumber,
                            nextAiringAtEpochSec = item.enrichment?.nextAiringAtEpochSec,
                            compact = true,
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = statusTone,
                    trackColor = statusTone.copy(alpha = 0.18f),
                    strokeCap = StrokeCap.Butt,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(4.dp),
                )
            }

            val minusInteraction = remember { MutableInteractionSource() }
            val plusInteraction = remember { MutableInteractionSource() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.width(48.dp),
            ) {
                Surface(
                    onClick = if (isVolumeStep) onDecrementVolume else onDecrement,
                    enabled = canDecrement,
                    interactionSource = minusInteraction,
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceContainerHighest.copy(alpha = 0.7f),
                    contentColor = if (canDecrement) {
                        scheme.onSurfaceVariant
                    } else {
                        scheme.onSurfaceVariant.copy(alpha = 0.32f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = scheme.outlineVariant.copy(alpha = 0.28f),
                    ),
                    modifier = Modifier
                        .size(width = 48.dp, height = 48.dp)
                        .expressiveSquish(minusInteraction, 0.88f)
                        .testTag("library_list_minus_one_${item.media.malId}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = minusContentDescription,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Surface(
                    onClick = if (isVolumeStep) onPlusOneVolume else onPlusOne,
                    enabled = canIncrement,
                    interactionSource = plusInteraction,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCompleted) {
                        statusTone.copy(alpha = 0.08f)
                    } else {
                        statusTone.copy(alpha = 0.16f)
                    },
                    contentColor = statusTone,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCompleted) {
                            statusTone.copy(alpha = 0.30f)
                        } else {
                            statusTone.copy(alpha = 0.22f)
                        },
                    ),
                    modifier = Modifier
                        .size(width = 48.dp, height = 48.dp)
                        .expressiveSquish(plusInteraction, 0.88f)
                        .testTag("library_list_plus_one_${item.media.malId}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = plusContentDescription,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
