package com.quantavil.aniarc.feature.detail.tabs

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.displayName
import com.quantavil.aniarc.feature.detail.ReviewSort
import com.quantavil.aniarc.feature.detail.components.ReviewCardSkeleton
import com.quantavil.aniarc.feature.detail.components.formatCompactCount
import java.util.Locale

internal const val INITIAL_REVIEWS_PREVIEW = 4

internal fun computeFilteredReviews(
    reviews: List<MediaReview>,
    sort: ReviewSort,
    selectedScore: Int?,
    selectedTag: String?,
    preliminaryTag: String,
): List<MediaReview> = reviews
    .asSequence()
    .filter { review -> selectedScore == null || review.score == selectedScore }
    .filter { review ->
        when (selectedTag) {
            null -> true
            preliminaryTag -> review.isPreliminary
            else -> review.tags.any { it.equals(selectedTag, ignoreCase = true) }
        }
    }
    .let { seq ->
        when (sort) {
            ReviewSort.HELPFUL -> seq.sortedByDescending { it.helpfulCount }
            ReviewSort.NEWEST -> seq.sortedByDescending { it.date.orEmpty() }
            ReviewSort.HIGHEST_SCORE -> seq.sortedByDescending { it.score }
            ReviewSort.LOWEST_SCORE -> seq.sortedBy { if (it.score == 0) Int.MAX_VALUE else it.score }
        }
    }
    .toList()

internal fun reviewsSectionItemCount(
    reviewsCount: Int,
    filteredCount: Int,
    isLoading: Boolean,
    @StringRes error: Int?,
    expanded: Boolean,
    hasActiveFilter: Boolean,
): Int = when {
    isLoading && reviewsCount == 0 -> 1 + 3

    error != null && reviewsCount == 0 -> 1 + 1

    reviewsCount == 0 -> 1 + 1

    filteredCount == 0 -> 1 + 1

    else -> {
        val showAll = expanded || hasActiveFilter
        val visible = if (showAll) filteredCount else minOf(filteredCount, INITIAL_REVIEWS_PREVIEW)
        val hasToggle = !hasActiveFilter && filteredCount > INITIAL_REVIEWS_PREVIEW
        1 + visible + if (hasToggle) 1 else 0
    }
}

@Composable
internal fun DetailSectionHeading(title: String, modifier: Modifier = Modifier, count: Int? = null, showTopDivider: Boolean = true) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (showTopDivider) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f),
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(modifier = Modifier.height(22.dp))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (count != null && count > 0) {
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(
                        text = formatCompactCount(count),
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
    }
}

internal fun LazyListScope.reviewsSectionItems(
    reviews: List<MediaReview>,
    filteredReviews: List<MediaReview>,
    isLoading: Boolean,
    @StringRes error: Int?,
    sort: ReviewSort,
    selectedScore: Int?,
    selectedTag: String?,
    expanded: Boolean,
    preliminaryTag: String,
    activeTracker: TrackerProvider,
    onSortChange: (ReviewSort) -> Unit,
    onScoreChange: (Int?) -> Unit,
    onTagChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onToggleExpanded: () -> Unit,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenReader: (List<MediaReview>, Int) -> Unit,
) {
    val hasActiveFilter = selectedScore != null || selectedTag != null

    item(key = "anchor_reviews") {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
        ) {
            DetailSectionHeading(
                title = stringResource(R.string.detail_tab_reviews),
                count = reviews.size.takeIf { it > 0 },
                showTopDivider = true,
            )
            if (reviews.isNotEmpty()) {
                val availableTags = remember(reviews, preliminaryTag) {
                    buildList {
                        reviews.flatMap { it.tags }.forEach { add(it) }
                        if (reviews.any { it.isPreliminary }) add(preliminaryTag)
                    }.distinct().take(6)
                }
                val summaryStats = remember(reviews) {
                    val scored = reviews.map { it.score }.filter { it > 0 }
                    val avg = if (scored.isNotEmpty()) scored.average().toFloat() else null
                    val sentimentReviews = reviews.filter { r ->
                        r.tags.any { t ->
                            val lower = t.lowercase(Locale.US)
                            "recommended" in lower || "mixed feelings" in lower
                        }
                    }
                    val recCount = sentimentReviews.count { r ->
                        r.tags.any { t ->
                            val lower = t.lowercase(Locale.US)
                            "recommended" in lower && "not" !in lower
                        }
                    }
                    val recPct = if (sentimentReviews.isNotEmpty()) {
                        ((recCount.toFloat() / sentimentReviews.size) * 100f).toInt()
                    } else {
                        null
                    }
                    Triple(reviews.size, avg, recPct)
                }

                ReviewsSummaryStrip(
                    count = summaryStats.first,
                    averageScore = summaryStats.second,
                    recommendedPercent = summaryStats.third,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

                ReviewsFilterRow(
                    sort = sort,
                    selectedScore = selectedScore,
                    selectedTag = selectedTag,
                    availableTags = availableTags,
                    onSortChange = onSortChange,
                    onScoreChange = onScoreChange,
                    onTagChange = onTagChange,
                )
            }
        }
    }

    when {
        isLoading && reviews.isEmpty() -> {
            items(count = 3, key = { idx -> "reviews_skeleton_$idx" }) {
                ReviewCardSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                )
            }
        }

        error != null && reviews.isEmpty() -> {
            item(key = "reviews_error") {
                TabErrorStateCard(
                    title = stringResource(R.string.detail_reviews_error_title),
                    message = stringResource(error),
                    onRetry = onRetry,
                )
            }
        }

        reviews.isEmpty() -> {
            item(key = "reviews_empty") {
                ExpressiveEmptyState(
                    icon = Icons.Rounded.RateReview,
                    title = stringResource(R.string.detail_reviews_empty_title),
                    body = stringResource(R.string.detail_reviews_empty_body, activeTracker.displayName),
                )
            }
        }

        filteredReviews.isEmpty() -> {
            item(key = "reviews_filtered_empty") {
                ExpressiveEmptyState(
                    icon = Icons.Rounded.RateReview,
                    title = stringResource(R.string.detail_reviews_filtered_empty_title),
                    body = stringResource(R.string.detail_reviews_filtered_empty_body),
                    action = {
                        FilledTonalButton(
                            onClick = onClearFilters,
                            shape = AniArcShapeTokens.Pill,
                        ) {
                            Text(stringResource(R.string.detail_action_clear_filters))
                        }
                    },
                )
            }
        }

        else -> {
            val showAll = expanded || hasActiveFilter
            val visibleReviews = if (showAll) {
                filteredReviews
            } else {
                filteredReviews.take(INITIAL_REVIEWS_PREVIEW)
            }

            itemsIndexed(
                items = visibleReviews,
                key = { idx, review -> "review_${reviewListKey(review)}_$idx" },
            ) { index, review ->
                ReviewCard(
                    review = review,
                    activeTracker = activeTracker,
                    onOpenUrl = onOpenUrl,
                    onReadFull = { onOpenReader(filteredReviews, index) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                )
            }

            if (!hasActiveFilter && filteredReviews.size > INITIAL_REVIEWS_PREVIEW) {
                item(key = "reviews_expand_toggle") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = 8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onToggleExpanded,
                            shape = AniArcShapeTokens.Pill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                        ) {
                            Text(
                                text = if (expanded) {
                                    stringResource(R.string.detail_reviews_show_fewer)
                                } else {
                                    stringResource(R.string.detail_reviews_show_all, filteredReviews.size)
                                },
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun reviewListKey(review: MediaReview): String = if (review.malId > 0) "m${review.malId}" else "a${review.anilistId ?: 0}"

@Composable
private fun ReviewsFilterRow(
    sort: ReviewSort,
    selectedScore: Int?,
    selectedTag: String?,
    availableTags: List<String>,
    onSortChange: (ReviewSort) -> Unit,
    onScoreChange: (Int?) -> Unit,
    onTagChange: (String?) -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    var scoreMenuOpen by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Box {
            val sortLabel = stringResource(
                when (sort) {
                    ReviewSort.HELPFUL -> R.string.detail_reviews_sort_helpful
                    ReviewSort.NEWEST -> R.string.detail_reviews_sort_newest
                    ReviewSort.HIGHEST_SCORE -> R.string.detail_reviews_sort_highest
                    ReviewSort.LOWEST_SCORE -> R.string.detail_reviews_sort_lowest
                },
            )
            FilterChip(
                selected = sort != ReviewSort.HELPFUL,
                onClick = { sortMenuOpen = true },
                label = { Text(sortLabel, maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = AniArcShapeTokens.Pill,
            )
            DropdownMenu(
                expanded = sortMenuOpen,
                onDismissRequest = { sortMenuOpen = false },
            ) {
                listOf(
                    ReviewSort.HELPFUL to R.string.detail_reviews_sort_helpful,
                    ReviewSort.NEWEST to R.string.detail_reviews_sort_newest,
                    ReviewSort.HIGHEST_SCORE to R.string.detail_reviews_sort_highest,
                    ReviewSort.LOWEST_SCORE to R.string.detail_reviews_sort_lowest,
                ).forEach { (option, labelRes) ->
                    DropdownMenuItem(
                        text = { Text(stringResource(labelRes)) },
                        onClick = {
                            onSortChange(option)
                            sortMenuOpen = false
                        },
                    )
                }
            }
        }

        Box {
            val scoreLabel = if (selectedScore == null) {
                stringResource(R.string.detail_reviews_filter_all_scores)
            } else {
                stringResource(R.string.detail_reviews_filter_score_value, selectedScore)
            }
            FilterChip(
                selected = selectedScore != null,
                onClick = { scoreMenuOpen = true },
                label = {
                    Text(
                        text = scoreLabel,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        maxLines = 1,
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                shape = AniArcShapeTokens.Pill,
            )
            DropdownMenu(
                expanded = scoreMenuOpen,
                onDismissRequest = { scoreMenuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.detail_reviews_filter_all_scores)) },
                    onClick = {
                        onScoreChange(null)
                        scoreMenuOpen = false
                    },
                )
                (10 downTo 1).forEach { scoreValue ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.detail_reviews_score, scoreValue),
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                            )
                        },
                        onClick = {
                            onScoreChange(scoreValue)
                            scoreMenuOpen = false
                        },
                    )
                }
            }
        }

        availableTags.forEach { tag ->
            val isSelected = selectedTag == tag
            FilterChip(
                selected = isSelected,
                onClick = { onTagChange(if (isSelected) null else tag) },
                label = { Text(tag, maxLines = 1) },
                shape = AniArcShapeTokens.Pill,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewsSummaryStrip(count: Int, averageScore: Float?, recommendedPercent: Int?, modifier: Modifier = Modifier) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Surface(
                shape = AniArcShapeTokens.Pill,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Text(
                    text = if (count == 1) {
                        stringResource(R.string.detail_reviews_summary_count_one)
                    } else {
                        stringResource(R.string.detail_reviews_summary_count, count)
                    },
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            if (averageScore != null) {
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_reviews_summary_avg, averageScore),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (recommendedPercent != null) {
                Surface(
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_reviews_summary_recommended, recommendedPercent),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TabErrorStateCard(title: String, message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 40.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        if (message.isNotBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        FilledTonalButton(
            onClick = onRetry,
            shape = AniArcShapeTokens.Pill,
            modifier = Modifier.heightIn(min = 44.dp),
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}
