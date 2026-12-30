package com.quantavil.aniarc.feature.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.RangeFilterSlider
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.SortField
import kotlin.math.roundToInt

private val OrderedSortFields = listOf(
    SortField.LAST_UPDATED,
    SortField.TITLE,
    SortField.MY_SCORE,
    SortField.MAL_SCORE,
    SortField.PROGRESS_PERCENT,
    SortField.RELEASE_YEAR,
)

/**
 * Clean, flat M3 Expressive filter & sort bottom sheet with a balanced 2-column sort grid,
 * compact inline toggles, hairline-separated sections, and a sticky match-count footer.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    draftFilter: FilterState,
    matchCount: Int,
    availableFormats: List<String>,
    availableGenres: List<String>,
    onSortFieldSelect: (SortField) -> Unit,
    onToggleSortDirection: () -> Unit,
    onUseMalScoreChange: (Boolean) -> Unit,
    onScoreRangeChange: (IntRange?) -> Unit,
    onYearRangeChange: (IntRange?) -> Unit,
    onToggleFormat: (String) -> Unit,
    onToggleGenre: (String) -> Unit,
    onResetAll: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scheme = MaterialTheme.colorScheme
    val dividerColor = scheme.outlineVariant.copy(alpha = 0.24f)
    val defaultScore = LibraryViewModel.DEFAULT_SCORE_RANGE
    val defaultYear = LibraryViewModel.DEFAULT_YEAR_RANGE
    val activeFilterCount = draftFilter.activeFilterCount

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = scheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sheet header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.library_filter_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.onSurface,
                )
                if (activeFilterCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = activeFilterCount.toString(),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(
                    onClick = onDismiss,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = scheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            HorizontalDivider(color = dividerColor)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                // Sort section
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SectionHeading(text = stringResource(R.string.library_filter_sort_by))
                        SortDirectionPill(
                            ascending = draftFilter.ascending,
                            onClick = onToggleSortDirection,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrderedSortFields.chunked(2).forEach { pair ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                pair.forEach { field ->
                                    SortOptionPill(
                                        label = sortFieldLabel(field),
                                        selected = draftFilter.sortField == field,
                                        onClick = { onSortFieldSelect(field) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = dividerColor)

                // Score range section
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 18.dp),
                ) {
                    val activeScore = draftFilter.scoreRange ?: defaultScore
                    val scoreLabel = if (draftFilter.scoreRange == null) {
                        stringResource(R.string.library_filter_any)
                    } else {
                        stringResource(R.string.library_filter_range_format, activeScore.first, activeScore.last)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        SectionHeading(text = stringResource(R.string.library_filter_score_range))
                        CompactScoreSourceToggle(
                            useMalScore = draftFilter.useMalScoreForRange,
                            onChange = onUseMalScoreChange,
                        )
                    }
                    RangeFilterSlider(
                        label = stringResource(
                            if (draftFilter.useMalScoreForRange) {
                                R.string.library_filter_mal_score
                            } else {
                                R.string.library_filter_my_score
                            },
                        ),
                        value = activeScore.first.toFloat()..activeScore.last.toFloat(),
                        onValueChange = { floatRange ->
                            val start = floatRange.start.roundToInt().coerceIn(defaultScore.first, defaultScore.last)
                            val end = floatRange.endInclusive.roundToInt().coerceIn(start, defaultScore.last)
                            onScoreRangeChange(start..end)
                        },
                        valueRange = defaultScore.first.toFloat()..defaultScore.last.toFloat(),
                        steps = 9,
                        valueLabel = scoreLabel,
                        minBoundLabel = defaultScore.first.toString(),
                        maxBoundLabel = defaultScore.last.toString(),
                    )
                }

                HorizontalDivider(color = dividerColor)

                // Release year section
                val activeYear = draftFilter.yearRange ?: defaultYear
                val yearLabel = if (draftFilter.yearRange == null) {
                    stringResource(R.string.library_filter_any)
                } else {
                    stringResource(R.string.library_filter_range_format, activeYear.first, activeYear.last)
                }
                RangeFilterSlider(
                    label = stringResource(R.string.library_filter_year_range),
                    value = activeYear.first.toFloat()..activeYear.last.toFloat(),
                    onValueChange = { floatRange ->
                        val start = floatRange.start.roundToInt().coerceIn(defaultYear.first, defaultYear.last)
                        val end = floatRange.endInclusive.roundToInt().coerceIn(start, defaultYear.last)
                        onYearRangeChange(start..end)
                    },
                    valueRange = defaultYear.first.toFloat()..defaultYear.last.toFloat(),
                    valueLabel = yearLabel,
                    minBoundLabel = defaultYear.first.toString(),
                    maxBoundLabel = defaultYear.last.toString(),
                    modifier = Modifier.padding(vertical = 18.dp),
                )

                // Formats section
                if (availableFormats.isNotEmpty()) {
                    HorizontalDivider(color = dividerColor)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 18.dp),
                    ) {
                        SectionHeadingWithCount(
                            text = stringResource(R.string.library_filter_formats),
                            selectedCount = draftFilter.formats.size,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableFormats.forEach { format ->
                                CompactFilterChip(
                                    label = formatMediaFormatLabel(format),
                                    selected = format in draftFilter.formats,
                                    onClick = { onToggleFormat(format) },
                                )
                            }
                        }
                    }
                }

                // Genres section
                if (availableGenres.isNotEmpty()) {
                    HorizontalDivider(color = dividerColor)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 18.dp),
                    ) {
                        SectionHeadingWithCount(
                            text = stringResource(R.string.library_filter_genres),
                            selectedCount = draftFilter.genres.size,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableGenres.forEach { genre ->
                                CompactFilterChip(
                                    label = genre,
                                    selected = genre in draftFilter.genres,
                                    onClick = { onToggleGenre(genre) },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
            }

            HorizontalDivider(color = dividerColor)

            // Sticky footer
            Surface(
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    TextButton(
                        onClick = onResetAll,
                        enabled = activeFilterCount > 0,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.library_filter_reset_all),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Button(
                        onClick = onApply,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("library_filter_apply_btn"),
                    ) {
                        val label = pluralStringResource(
                            R.plurals.library_filter_apply_format,
                            matchCount,
                            matchCount,
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
private fun SectionHeadingWithCount(
    text: String,
    selectedCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        SectionHeading(text = text)
        if (selectedCount > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = selectedCount.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun SortDirectionPill(
    ascending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = AniArcShapeTokens.Pill,
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = if (ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(
                    if (ascending) R.string.library_filter_sort_asc else R.string.library_filter_sort_desc,
                ),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SortOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        border = if (selected) {
            BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f))
        } else {
            null
        },
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactScoreSourceToggle(
    useMalScore: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(AniArcShapeTokens.Pill)
            .background(scheme.surfaceContainerHigh)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        listOf(false, true).forEach { isMal ->
            val selected = useMalScore == isMal
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(AniArcShapeTokens.Pill)
                    .background(if (selected) scheme.primary else scheme.surfaceContainerHigh)
                    .clickable { onChange(isMal) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(
                        if (isMal) R.string.library_filter_mal_score else R.string.library_filter_my_score,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CompactFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        border = if (selected) {
            BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f))
        } else {
            null
        },
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun sortFieldLabel(field: SortField): String = when (field) {
    SortField.LAST_UPDATED -> stringResource(R.string.library_sort_last_updated)
    SortField.MY_SCORE -> stringResource(R.string.library_sort_my_score)
    SortField.MAL_SCORE -> stringResource(R.string.library_sort_mal_score)
    SortField.TITLE -> stringResource(R.string.library_sort_title)
    SortField.PROGRESS_PERCENT -> stringResource(R.string.library_sort_progress_percent)
    SortField.RELEASE_YEAR -> stringResource(R.string.library_sort_release_year)
}
