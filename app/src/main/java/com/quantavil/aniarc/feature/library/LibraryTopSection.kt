package com.quantavil.aniarc.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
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
            title = "Library",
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

        LibraryOmnibox(
            query = query,
            mediaType = mediaType,
            isFocused = isSearchFocused,
            onFocusChange = onSearchFocusChange,
            onQueryChange = onQueryChange,
            onClearSearch = onClearSearch,
            onSelectMediaType = onSelectMediaType,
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

@Composable
private fun LibraryOmnibox(
    query: String,
    mediaType: MediaType,
    isFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectMediaType: (MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val showMediaToggle = !isFocused && query.isEmpty()

    Surface(
        shape = CircleShape,
        color = scheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { focusRequester.requestFocus() },
                    )
                    .padding(horizontal = 10.dp),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.library_search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = scheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("library_search_input")
                        .onFocusChanged { focusState ->
                            onFocusChange(focusState.isFocused)
                        },
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty() || isFocused,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                IconButton(
                    onClick = {
                        onClearSearch()
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                        onFocusChange(false)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.library_clear_search),
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(
                visible = showMediaToggle,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest)
                        .padding(3.dp),
                ) {
                    OmniboxMediaPill(
                        label = stringResource(R.string.media_anime),
                        isSelected = mediaType == MediaType.ANIME,
                        onClick = { onSelectMediaType(MediaType.ANIME) },
                        testTag = "library_segment_anime",
                    )
                    OmniboxMediaPill(
                        label = stringResource(R.string.media_manga),
                        isSelected = mediaType == MediaType.MANGA,
                        onClick = { onSelectMediaType(MediaType.MANGA) },
                        testTag = "library_segment_manga",
                    )
                }
            }
        }
    }
}

@Composable
private fun OmniboxMediaPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSelected) scheme.primary else Color.Transparent,
        contentColor = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
        modifier = Modifier
            .heightIn(min = 38.dp)
            .testTag(testTag)
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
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
