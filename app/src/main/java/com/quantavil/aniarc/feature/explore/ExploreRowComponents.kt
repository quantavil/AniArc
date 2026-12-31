package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.RankNumeral
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.onStatusColor
import com.quantavil.aniarc.core.designsystem.components.rememberRankNumeral
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry

internal val RANK_CARD_SHAPE = RoundedCornerShape(22.dp)

internal fun formatMediaMeta(item: MediaItem): String = buildList {
    if (item.format.isNotBlank()) add(formatMediaFormatLabel(item.format))
    item.releaseYear?.let { add(it.toString()) }
    item.totalUnits?.let { units ->
        add(if (item.mediaType == MediaType.ANIME) "$units ep" else "$units ch")
    }
}.joinToString(" • ")

private fun statusIconFor(status: ListStatus): ImageVector = when (status) {
    ListStatus.CURRENT -> Icons.Rounded.PlayCircle
    ListStatus.PLANNING -> Icons.Rounded.Bookmark
    ListStatus.COMPLETED -> Icons.Rounded.CheckCircle
    ListStatus.PAUSED -> Icons.Rounded.PauseCircle
    ListStatus.DROPPED -> Icons.Rounded.Close
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun QuickAddOrStatusAction(
    item: MediaItem,
    entry: UserEntry?,
    testTagPrefix: String,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    onScrim: Boolean = false,
) {
    val targetHeight = if (onScrim) 34.dp else 38.dp
    val hPadding = if (onScrim) 12.dp else 12.dp
    if (entry != null) {
        val accent = statusColor(entry.status)
        val container = if (onScrim) accent.copy(alpha = 0.94f) else accent.copy(alpha = 0.18f)
        val content = if (onScrim) onStatusColor(entry.status) else MaterialTheme.colorScheme.onSurface
        val iconTint = if (onScrim) content else accent
        Surface(
            shape = CircleShape,
            color = container,
            contentColor = content,
            modifier = modifier.heightIn(min = targetHeight),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = hPadding, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = statusIconFor(entry.status),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = formatStatusLabel(entry.status, item.mediaType),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else if (onScrim) {
        Button(
            onClick = onQuickAdd,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = modifier
                .heightIn(min = targetHeight)
                .testTag("${testTagPrefix}_${item.malId}"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.explore_add_btn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    } else {
        FilledTonalButton(
            onClick = onQuickAdd,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = hPadding, vertical = 6.dp),
            modifier = modifier
                .heightIn(min = targetHeight)
                .testTag("${testTagPrefix}_${item.malId}"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.explore_add_btn),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ExploreResultRow(
    item: MediaItem,
    index: Int,
    count: Int,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "explore_add",
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                MediaArtwork(
                    malId = item.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = formatMediaMeta(item)
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item.meanScore?.takeIf { it > 0f }?.let { score ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = formatScore(score),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            QuickAddOrStatusAction(
                item = item,
                entry = entry,
                testTagPrefix = testTagPrefix,
                onQuickAdd = onQuickAdd,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BannerFadeMediaRow(
    item: MediaItem,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    rank: Int? = null,
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl
    // Background fade is heavily scrimmed at 36% alpha: prefer landscape banner, then standard poster over HD cover.
    val fadeUrl = enrichment?.bannerUrl ?: item.posterUrl ?: enrichment?.hdCoverUrl
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val context = LocalContext.current

    Surface(
        onClick = onClick,
        shape = RANK_CARD_SHAPE,
        color = cardColor,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 116.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!fadeUrl.isNullOrBlank()) {
                val request = remember(context, fadeUrl) {
                    ImageRequest.Builder(context)
                        .data(fadeUrl)
                        .crossfade(false)
                        .build()
                }
                Box(modifier = Modifier.matchParentSize()) {
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.36f,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxWidth(0.72f)
                            .fillMaxHeight()
                            .drawWithCache {
                                val fade = Brush.horizontalGradient(
                                    0f to cardColor,
                                    0.55f to cardColor.copy(alpha = 0.55f),
                                    1f to Color.Transparent,
                                )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(fade)
                                }
                            },
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                val posterThumb: @Composable (Modifier) -> Unit = { thumbModifier ->
                    Box(
                        modifier = thumbModifier
                            .width(62.dp)
                            .height(90.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    ) {
                        MediaArtwork(
                            malId = item.malId,
                            imageUrl = posterUrl,
                            contentDescription = displayTitle,
                            coverAccentHex = enrichment?.coverAccentHex,
                            crossfadeMs = 0,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                if (rank != null) {
                    val numeral = rememberRankNumeral(number = rank, height = 28.dp)
                    val slotWidth = when {
                        rank >= 100 -> 108.dp
                        rank >= 10 -> 94.dp
                        else -> 84.dp
                    }
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.width(slotWidth),
                    ) {
                        posterThumb(Modifier.align(Alignment.CenterEnd))
                        RankNumeral(
                            numeral = numeral,
                            coverAccentHex = enrichment?.coverAccentHex,
                            cutoutColor = cardColor,
                            strokeWidth = 6.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .zIndex(2f)
                                .offset(y = 2.dp),
                        )
                    }
                } else {
                    posterThumb(Modifier)
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = formatMediaMeta(item)
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val validScore = item.meanScore?.takeIf { it > 0f }
                    val validMembers = item.memberCount?.takeIf { it > 0 }
                    if (validScore != null || validMembers != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            if (validScore != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                        Text(
                                            text = formatScore(validScore),
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            if (validMembers != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.People,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = formatCompactCount(validMembers),
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                QuickAddOrStatusAction(
                    item = item,
                    entry = entry,
                    testTagPrefix = testTagPrefix,
                    onQuickAdd = onQuickAdd,
                )
            }
        }
    }
}

@Composable
internal fun BannerFadeSkeletonRow(
    showRankSlot: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RANK_CARD_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .height(116.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (showRankSlot) {
                SkeletonBox(
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(28.dp),
                )
            }
            SkeletonBox(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .width(62.dp)
                    .height(90.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(14.dp),
                )
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(11.dp),
                )
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .width(56.dp)
                        .height(16.dp),
                )
            }
        }
    }
}
