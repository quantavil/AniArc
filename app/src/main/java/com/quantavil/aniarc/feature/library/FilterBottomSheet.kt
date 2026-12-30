package com.quantavil.aniarc.feature.library

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.RangeFilterSlider
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.SortField
import kotlin.math.roundToInt

/**
 * Expressive AniDash-style filter & sort bottom sheet with connected pills,
 * morphing ToggleButtons, tonal slider cards, and live match count footer.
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
    val defaultScore = LibraryViewModel.DEFAULT_SCORE_RANGE
    val defaultYear = LibraryViewModel.DEFAULT_YEAR_RANGE

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Sheet header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.library_filter_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FilledTonalIconButton(
                    onClick = onDismiss,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                // Sort section card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.library_filter_sort_by),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            ToggleButton(
                                checked = draftFilter.ascending,
                                onCheckedChange = { onToggleSortDirection() },
                                colors = ToggleButtonDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                            ) {
                                Icon(
                                    imageVector = if (draftFilter.ascending) {
                                        Icons.Rounded.ArrowUpward
                                    } else {
                                        Icons.Rounded.ArrowDownward
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (draftFilter.ascending) {
                                            R.string.library_filter_sort_asc
                                        } else {
                                            R.string.library_filter_sort_desc
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SortField.entries.forEach { field ->
                                val selected = draftFilter.sortField == field
                                ToggleButton(
                                    checked = selected,
                                    onCheckedChange = { onSortFieldSelect(field) },
                                    colors = ToggleButtonDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    icon = if (selected) {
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
                                ) {
                                    Text(
                                        text = sortFieldLabel(field),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                // Score range card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        ConnectedChoiceGroup(
                            options = listOf(false, true),
                            selected = draftFilter.useMalScoreForRange,
                            label = { isMal ->
                                stringResource(
                                    if (isMal) R.string.library_filter_mal_score else R.string.library_filter_my_score,
                                )
                            },
                            onSelect = onUseMalScoreChange,
                        )
                        val activeScore = draftFilter.scoreRange ?: defaultScore
                        val scoreLabel = if (draftFilter.scoreRange == null) {
                            stringResource(R.string.library_filter_any)
                        } else {
                            stringResource(R.string.library_filter_range_format, activeScore.first, activeScore.last)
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
                }

                // Release year card
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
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
                        modifier = Modifier.padding(16.dp),
                    )
                }

                // Formats card
                if (availableFormats.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.library_filter_formats),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                availableFormats.forEach { format ->
                                    val selected = format in draftFilter.formats
                                    ToggleButton(
                                        checked = selected,
                                        onCheckedChange = { onToggleFormat(format) },
                                        colors = ToggleButtonDefaults.colors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        icon = if (selected) {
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
                                    ) {
                                        Text(
                                            text = formatMediaFormatLabel(format),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Genres card
                if (availableGenres.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.library_filter_genres),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                availableGenres.forEach { genre ->
                                    val selected = genre in draftFilter.genres
                                    ToggleButton(
                                        checked = selected,
                                        onCheckedChange = { onToggleGenre(genre) },
                                        colors = ToggleButtonDefaults.colors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        ),
                                        icon = if (selected) {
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
                                    ) {
                                        Text(
                                            text = genre,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }

            // Sticky footer
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    TextButton(
                        onClick = onResetAll,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = 52.dp),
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
                            .heightIn(min = 54.dp)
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
                            fontWeight = FontWeight.Black,
                        )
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
