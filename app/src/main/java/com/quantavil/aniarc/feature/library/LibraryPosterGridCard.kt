package com.quantavil.aniarc.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.UserScoreBadge
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryPosterGridCard(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
    showDubBadge: Boolean,
    dubStatus: DubStatus,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDecrement: () -> Unit,
    onPlusOne: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.media.displayTitle(titleLanguage)
    val posterUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl
    val statusTone = statusColor(item.entry.status)
    val totalUnits = item.media.totalUnits?.takeIf { it > 0 }
    val isCompleted = item.entry.status == ListStatus.COMPLETED ||
        (totalUnits != null && item.entry.progress >= totalUnits)
    val canDecrement = item.entry.progress > 0
    val canIncrement = !isCompleted
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "libGridProgress",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val minusInteraction = remember { MutableInteractionSource() }
    val plusInteraction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val decrementContentDescription = if (item.media.mediaType == MediaType.ANIME) {
        stringResource(R.string.library_decrement_episode_cd, displayTitle)
    } else {
        stringResource(R.string.library_decrement_chapter_cd, displayTitle)
    }
    val plusOneContentDescription = when {
        isCompleted -> stringResource(R.string.library_completed_cd, displayTitle)
        item.media.mediaType == MediaType.ANIME -> stringResource(R.string.library_increment_episode_cd, displayTitle)
        else -> stringResource(R.string.library_increment_chapter_cd, displayTitle)
    }
    val scheme = MaterialTheme.colorScheme
    val countAnnotated = remember(item.entry.progress, totalUnits, isCompleted, scheme.onSurface, scheme.onSurfaceVariant, statusTone) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = if (isCompleted) statusTone else scheme.onSurface,
                    fontWeight = FontWeight.Bold,
                ),
            ) {
                append(item.entry.progress.toString())
            }
            withStyle(
                SpanStyle(
                    color = if (isCompleted) statusTone.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                ),
            ) {
                append("/")
                append(totalUnits?.toString() ?: "?")
            }
        }
    }

    val cardShape = RoundedCornerShape(20.dp)
    val posterShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)

    Surface(
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .expressiveSquish(interactionSource, 0.96f)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.68f)
                    .clip(posterShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                MediaArtwork(
                    malId = item.media.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )

                val hasSyncBadge = item.entry.syncState == SyncState.PENDING_UPDATE ||
                    item.entry.syncState == SyncState.SYNC_FAILED
                val showDubPill = showDubBadge &&
                    item.media.mediaType == MediaType.ANIME &&
                    (dubStatus == DubStatus.DUBBED || dubStatus == DubStatus.PARTIAL_DUB)

                // Subtle bottom gradient scrim so badges and the flat progress bar pop cleanly
                if (hasSyncBadge || showDubPill || animatedProgress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.30f)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.72f)),
                                ),
                            ),
                    )
                }

                // Community rating badge (top-left)
                val communityScore = item.media.meanScore
                if (communityScore != null && communityScore > 0f) {
                    ScoreBadge(
                        score = communityScore,
                        compact = true,
                        onScrim = true,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp),
                    )
                }

                // User score badge (top-right)
                if (item.entry.score > 0) {
                    UserScoreBadge(
                        score = item.entry.score,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                    )
                }

                // Sync state icon & dub status pill (bottom-left above flat progress bar)
                if (hasSyncBadge || showDubPill) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 6.dp, end = 6.dp, bottom = 8.dp),
                    ) {
                        if (hasSyncBadge) {
                            LibrarySyncBadge(syncState = item.entry.syncState)
                        }
                        if (showDubPill) {
                            Surface(
                                shape = CircleShape,
                                color = HeroScrimEnd.copy(alpha = 0.78f),
                                contentColor = OnScrimColor,
                            ) {
                                Text(
                                    text = if (dubStatus == DubStatus.DUBBED) "DUB" else "DUB~",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnScrimColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                // Crisp flat status-colored progress bar flush along bottom edge
                if (animatedProgress > 0f) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = statusTone,
                        trackColor = OnScrimColor.copy(alpha = 0.24f),
                        strokeCap = StrokeCap.Butt,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackStepper = fontScale >= 1.3f && maxWidth < 120.dp
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCompleted) {
                            statusTone.copy(alpha = 0.08f)
                        } else {
                            scheme.surfaceContainerHigh
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isCompleted) {
                                statusTone.copy(alpha = 0.30f)
                            } else {
                                scheme.outlineVariant.copy(alpha = 0.28f)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (stackStepper) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = countAnnotated,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 38.dp),
                                ) {
                                    Surface(
                                        onClick = onDecrement,
                                        enabled = canDecrement,
                                        interactionSource = minusInteraction,
                                        shape = RoundedCornerShape(bottomStart = 9.dp),
                                        color = scheme.surfaceContainerHigh.copy(alpha = 0f),
                                        contentColor = if (canDecrement) {
                                            scheme.onSurfaceVariant
                                        } else {
                                            scheme.onSurfaceVariant.copy(alpha = 0.32f)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .expressiveSquish(minusInteraction, 0.86f)
                                            .testTag("library_grid_minus_one_${item.media.malId}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Remove,
                                                contentDescription = decrementContentDescription,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = onPlusOne,
                                        enabled = canIncrement,
                                        interactionSource = plusInteraction,
                                        shape = RoundedCornerShape(bottomEnd = 9.dp),
                                        color = if (isCompleted) {
                                            statusTone.copy(alpha = 0f)
                                        } else {
                                            statusTone.copy(alpha = 0.14f)
                                        },
                                        contentColor = statusTone,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp)
                                            .expressiveSquish(plusInteraction, 0.86f)
                                            .testTag("library_grid_plus_one_${item.media.malId}"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                                contentDescription = plusOneContentDescription,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp),
                            ) {
                                Surface(
                                    onClick = onDecrement,
                                    enabled = canDecrement,
                                    interactionSource = minusInteraction,
                                    shape = RoundedCornerShape(topStart = 9.dp, bottomStart = 9.dp),
                                    color = scheme.surfaceContainerHigh.copy(alpha = 0f),
                                    contentColor = if (canDecrement) {
                                        scheme.onSurfaceVariant
                                    } else {
                                        scheme.onSurfaceVariant.copy(alpha = 0.32f)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(min = 32.dp)
                                        .heightIn(min = 40.dp)
                                        .expressiveSquish(minusInteraction, 0.86f)
                                        .testTag("library_grid_minus_one_${item.media.malId}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Remove,
                                            contentDescription = decrementContentDescription,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                ) {
                                    Text(
                                        text = countAnnotated,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Surface(
                                    onClick = onPlusOne,
                                    enabled = canIncrement,
                                    interactionSource = plusInteraction,
                                    shape = RoundedCornerShape(topEnd = 9.dp, bottomEnd = 9.dp),
                                    color = if (isCompleted) {
                                        statusTone.copy(alpha = 0f)
                                    } else {
                                        statusTone.copy(alpha = 0.14f)
                                    },
                                    contentColor = statusTone,
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(min = 32.dp)
                                        .heightIn(min = 40.dp)
                                        .expressiveSquish(plusInteraction, 0.86f)
                                        .testTag("library_grid_plus_one_${item.media.malId}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                            contentDescription = plusOneContentDescription,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LibrarySyncBadge(
    syncState: SyncState,
    modifier: Modifier = Modifier,
) {
    val isFailed = syncState == SyncState.SYNC_FAILED
    val containerColor = if (isFailed) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.94f)
    } else {
        HeroScrimEnd.copy(alpha = 0.80f)
    }
    val tint = if (isFailed) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    val description = stringResource(
        if (isFailed) R.string.library_sync_failed_cd else R.string.library_sync_pending_cd,
    )
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = tint,
        modifier = modifier
            .size(18.dp)
            .semantics { contentDescription = description },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isFailed) Icons.Rounded.CloudOff else Icons.Rounded.Sync,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
            )
        }
    }
}
