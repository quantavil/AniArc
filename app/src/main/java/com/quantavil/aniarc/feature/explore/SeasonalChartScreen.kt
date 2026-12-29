package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaType

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SeasonalChartScreen(
    year: Int,
    season: String,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExploreViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val resources = LocalResources.current

    LaunchedEffect(year, season) {
        viewModel.initializeSeasonalChart(year, season)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExploreEvent.AddedToLibrary -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_added_snackbar, event.title),
                        actionLabel = resources.getString(R.string.explore_open_action),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onOpenDetail(event.malId, event.mediaType)
                    }
                }

                is ExploreEvent.AddFailed -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_add_failed_snackbar, event.title),
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasSyncedPeriod = uiState.seasonalItems.isNotEmpty() || uiState.seasonalError != null || uiState.isLoadingSeasonal
    val displayedSeason = if (hasSyncedPeriod) uiState.seasonalSeason else season
    val displayedYear = if (hasSyncedPeriod) uiState.seasonalYear else year
    val seasonLabel = seasonShortLabel(displayedSeason)
    val subtitleText = if (uiState.isLoadingSeasonal && uiState.seasonalItems.isEmpty()) {
        stringResource(R.string.seasonal_chart_subtitle_loading)
    } else {
        pluralStringResource(
            R.plurals.seasonal_chart_subtitle_count,
            uiState.seasonalItems.size,
            uiState.seasonalItems.size,
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 110.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = navBottomInset + 32.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    ExpressivePageHeader(
                        title = stringResource(R.string.seasonal_chart_title, seasonLabel, displayedYear),
                        subtitle = subtitleText,
                        onBackClick = onBack,
                        backContentDescription = stringResource(R.string.seasonal_back_cd),
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilledTonalIconButton(
                                    onClick = {
                                        viewModel.loadSeasonalChart(displayedYear - 1, displayedSeason)
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.ChevronLeft,
                                        contentDescription = stringResource(R.string.seasonal_prev_year_cd),
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = displayedYear.toString(),
                                        style = MaterialTheme.typography.labelLarge.tabular(),
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = {
                                        viewModel.loadSeasonalChart(displayedYear + 1, displayedSeason)
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = stringResource(R.string.seasonal_next_year_cd),
                                    )
                                }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 0.dp),
                    )

                    ExpressiveChoicePills(
                        options = ExploreViewModel.SEASON_IDS,
                        selected = displayedSeason,
                        label = { seasonShortLabel(it) },
                        onSelect = { s -> viewModel.loadSeasonalChart(displayedYear, s) },
                        contentPadding = PaddingValues(horizontal = 4.dp),
                    )
                }
            }

            when {
                uiState.isLoadingSeasonal && uiState.seasonalItems.isEmpty() -> {
                    items(9, key = { "skel_$it" }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SkeletonBox(
                                shape = AniArcShapeTokens.PosterCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.68f),
                            )
                            SkeletonBox(
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(12.dp),
                            )
                        }
                    }
                }

                uiState.seasonalError != null && uiState.seasonalItems.isEmpty() -> {
                    item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.ErrorOutline,
                            title = stringResource(R.string.seasonal_error_title),
                            body = uiState.seasonalError.orEmpty(),
                            action = {
                                Button(
                                    onClick = viewModel::retrySeasonalChart,
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.explore_retry), fontWeight = FontWeight.Bold)
                                }
                            },
                        )
                    }
                }

                uiState.seasonalItems.isEmpty() -> {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.CalendarMonth,
                            title = stringResource(R.string.seasonal_empty_title),
                            body = stringResource(R.string.seasonal_empty_body),
                        )
                    }
                }

                else -> {
                    items(
                        items = uiState.seasonalItems,
                        key = { "season_${it.malId}" },
                    ) { item ->
                        val enrichment = uiState.enrichmentFor(item)
                        val entry = uiState.libraryEntriesMap[item.malId]
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                MediaPosterCard(
                                    malId = item.malId,
                                    title = item.displayTitle(uiState.titleLanguage),
                                    posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl,
                                    coverAccentHex = enrichment?.coverAccentHex,
                                    mediaType = MediaType.ANIME,
                                    showTrackingOverlay = false,
                                    onClick = { onOpenDetail(item.malId, MediaType.ANIME) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (entry == null) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.quickAdd(item)
                                        },
                                        shapes = IconButtonDefaults.shapes(),
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(32.dp)
                                            .testTag("explore_add_${item.malId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = stringResource(R.string.explore_add_btn),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            if (entry != null) {
                                Text(
                                    text = formatStatusLabel(entry.status, MediaType.ANIME),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor(entry.status),
                                    modifier = Modifier.padding(horizontal = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun seasonShortLabel(season: String): String = when (season.lowercase()) {
    ExploreViewModel.SEASON_SPRING -> stringResource(R.string.explore_season_spring)
    ExploreViewModel.SEASON_SUMMER -> stringResource(R.string.explore_season_summer)
    ExploreViewModel.SEASON_FALL -> stringResource(R.string.explore_season_fall)
    else -> stringResource(R.string.explore_season_winter)
}
