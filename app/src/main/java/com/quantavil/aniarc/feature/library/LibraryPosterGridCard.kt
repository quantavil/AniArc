package com.quantavil.aniarc.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import com.quantavil.aniarc.core.designsystem.components.PosterBadgeOverlay
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.CardBadgeConfig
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
    badgeConfig: CardBadgeConfig,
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
    val targetFraction = if (isCompleted) 1f else item.progressFraction
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "libGridProgress",
    )
    val interactionSource = remember { MutableInteractionSource() }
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
                    color = if (isCompleted) statusTone.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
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
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.25f)),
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
                    .background(scheme.surfaceContainerHighest),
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
                val showDubPill = badgeConfig.showDubBadge &&
                    item.media.mediaType == MediaType.ANIME &&
                    (dubStatus == DubStatus.DUBBED || dubStatus == DubStatus.PARTIAL_DUB)
                val hasBottomBadge = hasSyncBadge ||
                    (showDubPill && badgeConfig.dubBadgeCorner in BOTTOM_CORNERS) ||
                    (badgeConfig.showMalScore && (item.media.meanScore ?: 0f) > 0f && badgeConfig.malScoreCorner in BOTTOM_CORNERS) ||
                    (badgeConfig.showUserScore && item.entry.score > 0 && badgeConfig.userScoreCorner in BOTTOM_CORNERS)

                if (hasBottomBadge || item.progressFraction > 0f) {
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
                }

                PosterBadgeOverlay(
                    config = badgeConfig,
                    communityScore = item.media.meanScore,
                    userScore = item.entry.score,
                    dubStatus = dubStatus,
                    isAnime = item.media.mediaType == MediaType.ANIME,
                    hasBottomProgressBar = item.progressFraction > 0f,
                    syncBadge = if (hasSyncBadge) {
                        { LibrarySyncBadge(syncState = item.entry.syncState) }
                    } else {
                        null
                    },
                )

                if (item.progressFraction > 0f) {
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
                    color = scheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                val stackStepper = LocalDensity.current.fontScale >= 1.3f
                val meterFill = statusTone.copy(alpha = if (isCompleted) 0.18f else 0.22f)
                val dividerColor = if (isCompleted) {
                    statusTone.copy(alpha = 0.26f)
                } else {
                    scheme.outlineVariant.copy(alpha = 0.34f)
                }
                val borderColor = if (isCompleted) {
                    statusTone.copy(alpha = 0.32f)
                } else {
                    scheme.outlineVariant.copy(alpha = 0.26f)
                }
                val stepperShape = if (stackStepper) RoundedCornerShape(14.dp) else AniArcShapeTokens.Pill

                if (stackStepper) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(stepperShape)
                            .background(scheme.surfaceContainerHigh)
                            .border(1.dp, borderColor, stepperShape),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (animatedProgress > 0f) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .padding(end = 0.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                            .background(meterFill),
                                    )
                                }
                            }
                            Text(
                                text = countAnnotated,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                        HorizontalDivider(color = dividerColor)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 38.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clickable(enabled = canDecrement, onClick = onDecrement)
                                    .testTag("library_grid_minus_one_${item.media.malId}")
                                    .semantics { contentDescription = decrementContentDescription },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = null,
                                    tint = if (canDecrement) {
                                        scheme.onSurfaceVariant
                                    } else {
                                        scheme.onSurfaceVariant.copy(alpha = 0.32f)
                                    },
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            VerticalDivider(
                                color = dividerColor,
                                modifier = Modifier.height(38.dp),
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clickable(enabled = canIncrement, onClick = onPlusOne)
                                    .testTag("library_grid_plus_one_${item.media.malId}")
                                    .semantics { contentDescription = plusOneContentDescription },
                            ) {
                                Icon(
                                    imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = statusTone,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                } else {
                    // Compact Fill-Meter Pill matching EntryEditorSheet's flat hairline-divided stepper
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(stepperShape)
                            .background(scheme.surfaceContainerHigh)
                            .border(1.dp, borderColor, stepperShape),
                    ) {
                        if (animatedProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                    .background(meterFill),
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .clickable(enabled = canDecrement, onClick = onDecrement)
                                    .testTag("library_grid_minus_one_${item.media.malId}")
                                    .semantics { contentDescription = decrementContentDescription },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = null,
                                    tint = if (canDecrement) {
                                        scheme.onSurface
                                    } else {
                                        scheme.onSurface.copy(alpha = 0.30f)
                                    },
                                    modifier = Modifier.size(15.dp),
                                )
                            }

                            VerticalDivider(
                                color = dividerColor,
                                modifier = Modifier.fillMaxHeight(),
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(horizontal = 2.dp),
                            ) {
                                Text(
                                    text = countAnnotated,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            VerticalDivider(
                                color = dividerColor,
                                modifier = Modifier.fillMaxHeight(),
                            )

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .width(30.dp)
                                    .fillMaxHeight()
                                    .clickable(enabled = canIncrement, onClick = onPlusOne)
                                    .testTag("library_grid_plus_one_${item.media.malId}")
                                    .semantics { contentDescription = plusOneContentDescription },
                            ) {
                                Icon(
                                    imageVector = if (isCompleted) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = statusTone,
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

private val BOTTOM_CORNERS = setOf(
    BadgeCorner.BOTTOM_START,
    BadgeCorner.BOTTOM_END,
)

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
