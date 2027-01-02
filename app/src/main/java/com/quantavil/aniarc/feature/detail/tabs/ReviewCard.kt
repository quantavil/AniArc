package com.quantavil.aniarc.feature.detail.tabs

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.ReviewBodyBlock
import com.quantavil.aniarc.core.common.parseReviewBodyBlocks
import com.quantavil.aniarc.core.common.stripReviewImageTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.ReviewReactions
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.feature.detail.components.formatCompactCount
import com.quantavil.aniarc.feature.detail.components.formatShortDate
import com.quantavil.aniarc.feature.detail.components.resolveReviewSourceLabelRes
import java.util.Locale

private data class ReactionChipItem(val labelRes: Int, val icon: ImageVector, val count: Int)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReviewCard(
    review: MediaReview,
    activeTracker: TrackerProvider,
    onOpenUrl: (String) -> Unit,
    onReadFull: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var spoilerRevealed by remember(review.malId, review.anilistId) { mutableStateOf(!review.isSpoiler) }
    var hasOverflow by remember(review.malId, review.anilistId, review.reviewText) { mutableStateOf(false) }

    val topReactions = remember(review.reactions) {
        extractTopReactions(review.reactions)
    }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(enabled = spoilerRevealed, onClick = onReadFull),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            // Header: Avatar + Username + Date + Score Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    val initials = remember(review.username) {
                        review.username.take(2).uppercase(Locale.US)
                    }
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (!review.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = review.avatarUrl,
                            contentDescription = review.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.username,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val datePart = formatShortDate(review.date)
                    val epPart = review.episodesWatched?.takeIf { it > 0 }?.let {
                        stringResource(R.string.detail_reviews_ep_watched, it)
                    }
                    val subtitle = listOfNotNull(datePart, epPart).joinToString(" · ")
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                if (review.score > 0) {
                    Surface(
                        shape = AniArcShapeTokens.Pill,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.detail_reviews_score, review.score),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Tags row (always visible even above spoiler gate)
            val displayTags = remember(review.tags) { review.tags.distinct() }
            if (displayTags.isNotEmpty() || review.isPreliminary || review.isSpoiler) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    displayTags.forEach { tag ->
                        val lower = tag.lowercase(Locale.US)
                        val isPositive = "recommended" in lower && "not" !in lower
                        val isNegative = "not recommended" in lower
                        val chipBg = when {
                            isPositive -> MaterialTheme.colorScheme.tertiaryContainer
                            isNegative -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                        val chipFg = when {
                            isPositive -> MaterialTheme.colorScheme.onTertiaryContainer
                            isNegative -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = chipBg,
                            contentColor = chipFg,
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (review.isPreliminary) {
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_reviews_tag_preliminary),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (review.isSpoiler && displayTags.none { it.equals("Spoiler", ignoreCase = true) }) {
                        Surface(
                            shape = AniArcShapeTokens.Chip,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_reviews_tag_spoiler),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // Spoiler gate or preview body with real onTextLayout overflow detection
            if (!spoilerRevealed) {
                Surface(
                    shape = AniArcShapeTokens.Chip,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AniArcShapeTokens.Chip)
                        .clickable { spoilerRevealed = true },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_reviews_spoiler_banner),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                val previewText = remember(review.reviewText) { stripReviewImageTokens(review.reviewText) }
                val previewImages = remember(review.reviewText) {
                    parseReviewBodyBlocks(review.reviewText).filterIsInstance<ReviewBodyBlock.Image>()
                }
                if (previewText.isNotEmpty()) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { result ->
                            hasOverflow = result.hasVisualOverflow
                        },
                    )
                }
                if (previewImages.isNotEmpty()) {
                    AsyncImage(
                        model = previewImages.first().url,
                        contentDescription = previewImages.first().caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(AniArcShapeTokens.PosterCard)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(onClick = onReadFull),
                    )
                }
                if (hasOverflow || previewImages.isNotEmpty()) {
                    TextButton(
                        onClick = onReadFull,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_reviews_read_full),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Reaction chips (top non-zero reactions)
            if (topReactions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    topReactions.forEach { reaction ->
                        Surface(
                            shape = AniArcShapeTokens.Pill,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = reaction.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = stringResource(reaction.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = formatCompactCount(reaction.count),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Footer: helpful count + View on MAL
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.detail_reviews_helpful,
                            formatCompactCount(review.helpfulCount),
                        ),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                val url = review.url
                if (!url.isNullOrBlank()) {
                    TextButton(
                        onClick = { onOpenUrl(url) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.heightIn(min = 32.dp),
                    ) {
                        Text(
                            text = stringResource(resolveReviewSourceLabelRes(url, activeTracker)),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun extractTopReactions(reactions: ReviewReactions): List<ReactionChipItem> {
    if (!reactions.hasAny) return emptyList()
    return listOf(
        ReactionChipItem(R.string.detail_reviews_reaction_nice, Icons.Rounded.ThumbUp, reactions.nice),
        ReactionChipItem(R.string.detail_reviews_reaction_love_it, Icons.Rounded.Favorite, reactions.loveIt),
        ReactionChipItem(R.string.detail_reviews_reaction_funny, Icons.Rounded.SentimentVerySatisfied, reactions.funny),
        ReactionChipItem(R.string.detail_reviews_reaction_informative, Icons.Rounded.Lightbulb, reactions.informative),
        ReactionChipItem(R.string.detail_reviews_reaction_well_written, Icons.Rounded.EditNote, reactions.wellWritten),
        ReactionChipItem(R.string.detail_reviews_reaction_creative, Icons.Rounded.AutoAwesome, reactions.creative),
        ReactionChipItem(R.string.detail_reviews_reaction_confusing, Icons.AutoMirrored.Rounded.HelpOutline, reactions.confusing),
    )
        .filter { it.count > 0 }
        .sortedByDescending { it.count }
        .take(4)
}
