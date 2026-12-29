package com.quantavil.aniarc.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.RangeFilterSlider
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.SortField
import kotlin.math.roundToInt

/**
 * AniDash-style filter & sort bottom sheet with live match counter, dual-handle score/year
 * sliders, multi-select format/genre chips, and sticky footer actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultScore = LibraryViewModel.DEFAULT_SCORE_RANGE
    val defaultYear = LibraryViewModel.DEFAULT_YEAR_RANGE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = AniArcShapeTokens.BottomSheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sheet header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal)
                    .padding(bottom = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.library_filter_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Scrollable filter body
            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 16.dp),
            ) {
                // Sort section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.library_filter_sort_by),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FilterChip(
                            selected = draftFilter.ascending,
                            onClick = onToggleSortDirection,
                            shape = AniArcShapeTokens.Chip,
                            leadingIcon = {
                                Icon(
                                    imageVector = if (draftFilter.ascending) {
                                        Icons.Rounded.ArrowUpward
                                    } else {
                                        Icons.Rounded.ArrowDownward
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(
                                        if (draftFilter.ascending) {
                                            R.string.library_filter_sort_asc
                                        } else {
                                            R.string.library_filter_sort_desc
                                        },
                                    ),
                                )
                            },
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SortField.entries.forEach { field ->
                            val selected = draftFilter.sortField == field
                            FilterChip(
                                selected = selected,
                                onClick = { onSortFieldSelect(field) },
                                shape = AniArcShapeTokens.Chip,
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = { Text(text = sortFieldLabel(field)) },
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // Score Range section
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !draftFilter.useMalScoreForRange,
                            onClick = { onUseMalScoreChange(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            label = { Text(stringResource(R.string.library_filter_my_score)) },
                        )
                        SegmentedButton(
                            selected = draftFilter.useMalScoreForRange,
                            onClick = { onUseMalScoreChange(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            label = { Text(stringResource(R.string.library_filter_mal_score)) },
                        )
                    }

                    val activeScore = draftFilter.scoreRange ?: defaultScore
                    val scoreLabel = if (draftFilter.scoreRange == null) {
                        stringResource(R.string.library_filter_any)
                    } else {
                        stringResource(
                            R.string.library_filter_range_format,
                            activeScore.first,
                            activeScore.last,
                        )
                    }
                    RangeFilterSlider(
                        label = stringResource(R.string.library_filter_score_range),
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // Release Year section
                val activeYear = draftFilter.yearRange ?: defaultYear
                val yearLabel = if (draftFilter.yearRange == null) {
                    stringResource(R.string.library_filter_any)
                } else {
                    stringResource(
                        R.string.library_filter_range_format,
                        activeYear.first,
                        activeYear.last,
                    )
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
                )

                // Formats section
                if (availableFormats.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.library_filter_formats),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableFormats.forEach { format ->
                                val selected = format in draftFilter.formats
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleFormat(format) },
                                    shape = AniArcShapeTokens.Chip,
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = { Text(text = formatMediaFormatLabel(format)) },
                                )
                            }
                        }
                    }
                }

                // Genres section
                if (availableGenres.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.library_filter_genres),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableGenres.forEach { genre ->
                                val selected = genre in draftFilter.genres
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleGenre(genre) },
                                    shape = AniArcShapeTokens.Chip,
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    label = { Text(text = genre) },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            // Sticky footer
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = AniArcSpacing.ScreenHorizontal, vertical = 12.dp),
                    ) {
                        TextButton(onClick = onResetAll) {
                            Text(text = stringResource(R.string.library_filter_reset_all))
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Button(
                            onClick = onApply,
                            shape = AniArcShapeTokens.Pill,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("library_filter_apply_btn"),
                        ) {
                            val label = if (matchCount == 1) {
                                stringResource(R.string.library_filter_apply_single)
                            } else {
                                stringResource(R.string.library_filter_apply_format, matchCount)
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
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
