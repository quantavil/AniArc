package com.quantavil.aniarc.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaOmnibox
import com.quantavil.aniarc.core.designsystem.components.SettingsIconButton
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.onStatusColor
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType

private val STATUS_TAB_ORDER: List<ListStatus?> = listOf(
    ListStatus.CURRENT,
    ListStatus.PLANNING,
    ListStatus.COMPLETED,
    ListStatus.PAUSED,
    ListStatus.DROPPED,
    null,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LibraryTopSection(
    subtitle: String?,
    mediaType: MediaType,
    gridMode: Boolean,
    query: String,
    activeFilterCount: Int,
    selectedStatus: ListStatus?,
    statusCounts: Map<ListStatus?, Int>,
    onSelectMediaType: (MediaType) -> Unit,
    onToggleGridMode: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenSettings: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectStatus: (ListStatus?) -> Unit,
    bleedHorizontal: Dp,
    isSearchFocused: Boolean = false,
    onSearchFocusChange: (Boolean) -> Unit = {},
    onClearSearch: () -> Unit = { onQueryChange("") },
) {
    val openFiltersLabel = stringResource(R.string.library_open_filters)
    val activeFiltersCd = if (activeFilterCount > 0) {
        pluralStringResource(R.plurals.library_active_filters_cd, activeFilterCount, activeFilterCount)
    } else {
        openFiltersLabel
    }
    val bleedModifier = if (bleedHorizontal > 0.dp) {
        Modifier.fillMaxWidth().layoutBleedHorizontal(bleedHorizontal)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = bleedModifier.padding(bottom = 8.dp)) {
        ExpressivePageHeader(
            title = stringResource(R.string.nav_library),
            subtitle = subtitle,
            trailing = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = onToggleGridMode,
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (gridMode) {
                                Icons.AutoMirrored.Rounded.ViewList
                            } else {
                                Icons.Rounded.GridView
                            },
                            contentDescription = stringResource(
                                if (gridMode) R.string.library_toggle_list_view else R.string.library_toggle_grid_view,
                            ),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    BadgedBox(
                        badge = {
                            if (activeFilterCount > 0) {
                                Badge {
                                    Text(
                                        text = activeFilterCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                    )
                                }
                            }
                        },
                    ) {
                        FilledTonalIconButton(
                            onClick = onOpenFilters,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("library_filter_btn")
                                .semantics {
                                    contentDescription = activeFiltersCd
                                },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    SettingsIconButton(onClick = onOpenSettings)
                }
            },
        )

        MediaOmnibox(
            query = query,
            mediaType = mediaType,
            placeholder = stringResource(R.string.library_search_placeholder),
            clearContentDescription = stringResource(R.string.library_clear_search),
            isFocused = isSearchFocused,
            onFocusChange = onSearchFocusChange,
            onQueryChange = onQueryChange,
            onClearSearch = onClearSearch,
            onSelectMediaType = onSelectMediaType,
            inputTestTag = "library_search_input",
            animeSegmentTestTag = "library_segment_anime",
            mangaSegmentTestTag = "library_segment_manga",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))

        ExpressiveChoicePills(
            options = STATUS_TAB_ORDER,
            selected = selectedStatus,
            keyFor = { it?.name ?: "ALL" },
            accentFor = { status -> status?.let { statusColor(it) } },
            accentContentFor = { status -> status?.let { onStatusColor(it) } },
            label = { status ->
                val count = statusCounts[status] ?: 0
                val baseLabel = if (status == null) {
                    stringResource(R.string.status_all)
                } else {
                    formatStatusLabel(status, mediaType)
                }
                stringResource(R.string.library_status_count_format, baseLabel, count)
            },
            onSelect = onSelectStatus,
        )
    }
}

private fun Modifier.layoutBleedHorizontal(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val extra = horizontal.roundToPx() * 2
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + extra,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
        ),
    )
    layout(placeable.width - extra, placeable.height) {
        placeable.place(-horizontal.roundToPx(), 0)
    }
}
