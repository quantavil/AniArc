package com.quantavil.aniarc.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.displayName
import com.quantavil.aniarc.core.domain.model.shortName

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    onOpenDetail: OpenDetailCallback,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val undoLabel = stringResource(R.string.action_undo)
    val completedTemplate = stringResource(R.string.library_snackbar_completed)
    val errorFallback = stringResource(R.string.library_snackbar_update_failed)
    var quickActionItem by remember { mutableStateOf<LibraryItem?>(null) }
    // Keep text input synchronous on the main thread so BasicTextField never lags or corrupts cursor
    // behind the Dispatchers.Default filtering combine pipeline.
    var searchQuery by rememberSaveable { mutableStateOf(uiState.filter.query) }
    var isSearchFocused by remember { mutableStateOf(false) }

    fun dismissSearch(clearQuery: Boolean) {
        if (clearQuery && searchQuery.isNotEmpty()) {
            searchQuery = ""
            viewModel.onQueryChange("")
        }
        keyboardController?.hide()
        focusManager.clearFocus(force = true)
        isSearchFocused = false
    }

    LaunchedEffect(isActive) {
        if (!isActive && isSearchFocused) {
            dismissSearch(clearQuery = false)
        }
    }

    BackHandler(enabled = isActive && (isSearchFocused || searchQuery.isNotEmpty())) {
        dismissSearch(clearQuery = true)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LibraryUiEvent.ShowUndoAutoComplete -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val result = snackbarHostState.showSnackbar(
                        message = String.format(completedTemplate, event.title),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoAutoComplete(event.previousEntry)
                    }
                }

                is LibraryUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message.ifBlank { errorFallback },
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val totalCount = uiState.statusCounts[null] ?: 0
    val currentCount = uiState.statusCounts[ListStatus.CURRENT] ?: 0
    val activeVerb = if (uiState.mediaType == MediaType.ANIME) {
        stringResource(R.string.status_watching).lowercase()
    } else {
        stringResource(R.string.status_reading).lowercase()
    }
    val subtitle = when {
        totalCount == 0 -> null
        currentCount > 0 -> "$totalCount titles • $currentCount $activeVerb"
        totalCount == 1 -> "1 title"
        else -> "$totalCount titles"
    }

    val activeFilterCount = uiState.filter.activeFilterCount
    val hasActiveQueryOrFilters = searchQuery.isNotBlank() || activeFilterCount > 0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = if (uiState.gridMode) {
            MaterialTheme.colorScheme.background
        } else {
            groupedPageBackground()
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 92.dp),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Fixed top editorial chrome collapses smoothly inside scrollable content when using grid/list
            val fade = ExpressiveMotion.finiteEffectsSpec()
            AnimatedContent(
                targetState = uiState.gridMode,
                transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
                label = "libraryLayoutMode",
                modifier = Modifier.fillMaxSize(),
            ) { isGrid ->
                if (isGrid) {
                    val isCompactWidth = !currentWindowAdaptiveInfoV2().windowSizeClass
                        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
                    val gridColumns = when {
                        isCompactWidth -> GridCells.Fixed(if (uiState.libraryGridColumns == 2) 2 else 3)
                        uiState.libraryGridColumns == 2 -> GridCells.Adaptive(minSize = 172.dp)
                        else -> GridCells.Adaptive(minSize = 124.dp)
                    }
                    LazyVerticalGrid(
                        columns = gridColumns,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = navBottomInset + AniArcSpacing.DockClearance,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(
                            key = "header",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "header",
                        ) {
                            LibraryTopSection(
                                subtitle = subtitle,
                                mediaType = uiState.mediaType,
                                gridMode = uiState.gridMode,
                                query = searchQuery,
                                isSearchFocused = isSearchFocused,
                                onSearchFocusChange = { isSearchFocused = it },
                                activeFilterCount = activeFilterCount,
                                selectedStatus = uiState.filter.status,
                                statusCounts = uiState.statusCounts,
                                onSelectMediaType = viewModel::selectMediaType,
                                onToggleGridMode = viewModel::toggleGridMode,
                                onOpenFilters = viewModel::openFilterSheet,
                                onOpenSettings = onOpenSettings,
                                onQueryChange = { next ->
                                    searchQuery = next
                                    viewModel.onQueryChange(next)
                                },
                                onClearSearch = {
                                    searchQuery = ""
                                    viewModel.onQueryChange("")
                                },
                                onSelectStatus = viewModel::selectStatus,
                                bleedHorizontal = 16.dp,
                            )
                        }

                        when {
                            uiState.isLoading -> {
                                items(
                                    count = 9,
                                    key = { "skel_$it" },
                                    contentType = { "grid_skeleton" },
                                ) {
                                    SkeletonBox(
                                        shape = RoundedCornerShape(20.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.54f),
                                    )
                                }
                            }

                            uiState.filteredItems.isEmpty() -> {
                                item(
                                    key = "empty",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "empty",
                                ) {
                                    LibraryEmptySection(
                                        hasActiveFilters = hasActiveQueryOrFilters,
                                        providerName = uiState.activeTracker.displayName,
                                        onClearFilters = {
                                            dismissSearch(clearQuery = true)
                                            viewModel.clearAllFilters()
                                        },
                                    )
                                }
                            }

                            else -> {
                                items(
                                    items = uiState.filteredItems,
                                    key = { "${it.media.mediaType}_${it.media.mediaKey}" },
                                    contentType = { "grid_card" },
                                ) { item ->
                                    LibraryPosterGridCard(
                                        item = item,
                                        titleLanguage = uiState.titleLanguage,
                                        badgeConfig = uiState.badgeConfig,
                                        dubStatus = uiState.dubIndex.statusFor(item.media.malId, item.media.mediaType),
                                        onClick = {
                                            onOpenDetail(
                                                item.media.malId,
                                                item.media.mediaType,
                                                item.media.mediaKey,
                                                item.media.anilistId,
                                            )
                                        },
                                        onLongClick = { quickActionItem = item },
                                        onDecrement = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.decrementProgress(item)
                                        },
                                        onPlusOne = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.incrementProgress(item)
                                        },
                                        modifier = Modifier
                                            .testTag("library_card_${item.media.mediaType}_${item.media.mediaKey}"),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            bottom = navBottomInset + AniArcSpacing.DockClearance,
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "header", contentType = "header") {
                            LibraryTopSection(
                                subtitle = subtitle,
                                mediaType = uiState.mediaType,
                                gridMode = uiState.gridMode,
                                query = searchQuery,
                                isSearchFocused = isSearchFocused,
                                onSearchFocusChange = { isSearchFocused = it },
                                activeFilterCount = activeFilterCount,
                                selectedStatus = uiState.filter.status,
                                statusCounts = uiState.statusCounts,
                                onSelectMediaType = viewModel::selectMediaType,
                                onToggleGridMode = viewModel::toggleGridMode,
                                onOpenFilters = viewModel::openFilterSheet,
                                onOpenSettings = onOpenSettings,
                                onQueryChange = { next ->
                                    searchQuery = next
                                    viewModel.onQueryChange(next)
                                },
                                onClearSearch = {
                                    searchQuery = ""
                                    viewModel.onQueryChange("")
                                },
                                onSelectStatus = viewModel::selectStatus,
                                bleedHorizontal = 0.dp,
                            )
                        }

                        when {
                            uiState.isLoading -> {
                                items(
                                    count = 7,
                                    key = { "list_skel_$it" },
                                    contentType = { "list_skeleton" },
                                ) {
                                    SkeletonBox(
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 4.dp)
                                            .height(92.dp),
                                    )
                                }
                            }

                            uiState.filteredItems.isEmpty() -> {
                                item(key = "empty", contentType = "empty") {
                                    LibraryEmptySection(
                                        hasActiveFilters = hasActiveQueryOrFilters,
                                        providerName = uiState.activeTracker.displayName,
                                        onClearFilters = {
                                            dismissSearch(clearQuery = true)
                                            viewModel.clearAllFilters()
                                        },
                                    )
                                }
                            }

                            else -> {
                                itemsIndexed(
                                    items = uiState.filteredItems,
                                    key = { _, item -> "${item.media.mediaType}_${item.media.mediaKey}" },
                                    contentType = { _, _ -> "list_row" },
                                ) { index, item ->
                                    LibrarySegmentedListRow(
                                        item = item,
                                        index = index,
                                        count = uiState.filteredItems.size,
                                        titleLanguage = uiState.titleLanguage,
                                        badgeConfig = uiState.badgeConfig,
                                        dubStatus = uiState.dubIndex.statusFor(item.media.malId, item.media.mediaType),
                                        onClick = {
                                            onOpenDetail(
                                                item.media.malId,
                                                item.media.mediaType,
                                                item.media.mediaKey,
                                                item.media.anilistId,
                                            )
                                        },
                                        onLongClick = { quickActionItem = item },
                                        onDecrement = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.decrementProgress(item)
                                        },
                                        onPlusOne = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.incrementProgress(item)
                                        },
                                        onDecrementVolume = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.decrementVolume(item)
                                        },
                                        onPlusOneVolume = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.incrementVolume(item)
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .padding(top = if (index == 0) 4.dp else ListItemDefaults.SegmentedGap)
                                            .testTag("library_card_${item.media.mediaType}_${item.media.mediaKey}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.isFilterSheetOpen) {
        FilterBottomSheet(
            draftFilter = uiState.draftFilter,
            matchCount = uiState.draftMatchCount,
            availableFormats = uiState.availableFormats,
            availableGenres = uiState.availableGenres,
            providerLabel = uiState.activeTracker.shortName,
            onSortFieldSelect = viewModel::setDraftSortField,
            onToggleSortDirection = viewModel::toggleDraftSortDirection,
            onUseMalScoreChange = viewModel::setDraftUseMalScore,
            onScoreRangeChange = viewModel::setDraftScoreRange,
            onYearRangeChange = viewModel::setDraftYearRange,
            onToggleFormat = viewModel::toggleDraftFormat,
            onToggleGenre = viewModel::toggleDraftGenre,
            onResetAll = viewModel::resetDraftFilter,
            onApply = viewModel::applyFilterSheet,
            onDismiss = viewModel::dismissFilterSheet,
        )
    }

    val activeQuickItem = quickActionItem
    if (activeQuickItem != null) {
        LibraryQuickEditSheet(
            item = activeQuickItem,
            titleLanguage = uiState.titleLanguage,
            onPlusOne = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.incrementProgress(activeQuickItem)
                quickActionItem = null
            },
            onStatusSelect = { status ->
                viewModel.updateStatus(activeQuickItem, status)
                quickActionItem = null
            },
            onScoreSelect = { score ->
                viewModel.updateScore(activeQuickItem, score)
                quickActionItem = null
            },
            onOpenDetail = {
                quickActionItem = null
                onOpenDetail(
                    activeQuickItem.media.malId,
                    activeQuickItem.media.mediaType,
                    activeQuickItem.media.mediaKey,
                    activeQuickItem.media.anilistId,
                )
            },
            onDelete = {
                viewModel.deleteEntry(activeQuickItem)
                quickActionItem = null
            },
            onDismiss = { quickActionItem = null },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryEmptySection(hasActiveFilters: Boolean, providerName: String, onClearFilters: () -> Unit) {
    ExpressiveEmptyState(
        icon = if (hasActiveFilters) {
            Icons.Rounded.FilterListOff
        } else {
            Icons.Rounded.CollectionsBookmark
        },
        title = stringResource(
            if (hasActiveFilters) R.string.library_empty_filter_title else R.string.library_empty_status_title,
        ),
        body = if (hasActiveFilters) {
            stringResource(R.string.library_empty_filter_body)
        } else {
            stringResource(R.string.library_empty_status_body, providerName)
        },
        action = {
            if (hasActiveFilters) {
                FilledTonalButton(
                    onClick = onClearFilters,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.library_clear_filters),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    )
}
