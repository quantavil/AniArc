package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCardSkeleton
import com.quantavil.aniarc.core.designsystem.components.StatusBadge
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState

@OptIn(ExperimentalMaterial3Api::class)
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
        viewModel.loadSeasonalChart(year, season)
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

    val seasonLabel = seasonDisplayLabel(uiState.seasonalSeason)
    val subtitleText = if (uiState.isLoadingSeasonal && uiState.seasonalItems.isEmpty()) {
        stringResource(R.string.seasonal_chart_subtitle_loading)
    } else {
        stringResource(R.string.seasonal_chart_subtitle_count, uiState.seasonalItems.size)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.seasonal_back_cd),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(
                                R.string.seasonal_chart_title,
                                seasonLabel,
                                uiState.seasonalYear,
                            ),
                            style = MaterialTheme.typography.titleLarge.tabular(),
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SeasonalControlsRow(
                selectedYear = uiState.seasonalYear,
                selectedSeason = uiState.seasonalSeason,
                onYearChange = { newYear ->
                    viewModel.loadSeasonalChart(newYear, uiState.seasonalSeason)
                },
                onSeasonChange = { newSeason ->
                    viewModel.loadSeasonalChart(uiState.seasonalYear, newSeason)
                },
                modifier = Modifier.padding(bottom = 12.dp),
            )

            when {
                uiState.isLoadingSeasonal && uiState.seasonalItems.isEmpty() -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(
                            start = AniArcSpacing.ScreenHorizontal,
                            end = AniArcSpacing.ScreenHorizontal,
                            top = 4.dp,
                            bottom = 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        userScrollEnabled = false,
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        items(12) {
                            MediaPosterCardSkeleton()
                        }
                    }
                }

                uiState.seasonalError != null && uiState.seasonalItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    ) {
                        SeasonalStateCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = stringResource(R.string.seasonal_error_title),
                            body = uiState.seasonalError.orEmpty(),
                            actionLabel = stringResource(R.string.explore_retry),
                            onAction = viewModel::retrySeasonalChart,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 20.dp),
                        )
                    }
                }

                uiState.seasonalItems.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    ) {
                        SeasonalStateCard(
                            icon = Icons.Rounded.CalendarMonth,
                            title = stringResource(R.string.seasonal_empty_title),
                            body = stringResource(R.string.seasonal_empty_body),
                            actionLabel = stringResource(R.string.explore_retry),
                            onAction = viewModel::retrySeasonalChart,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 20.dp),
                        )
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(
                            start = AniArcSpacing.ScreenHorizontal,
                            end = AniArcSpacing.ScreenHorizontal,
                            top = 4.dp,
                            bottom = 32.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        items(
                            items = uiState.seasonalItems,
                            key = { "${it.mediaType}-${it.malId}" },
                        ) { item ->
                            val entry = uiState.libraryEntriesMap[item.malId]
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MediaPosterCard(
                                    malId = item.malId,
                                    title = item.displayTitle(uiState.titleLanguage),
                                    posterUrl = item.posterUrl,
                                    mediaType = item.mediaType,
                                    meanScore = item.meanScore,
                                    userScore = entry?.score?.takeIf { it > 0 },
                                    progress = entry?.progress,
                                    totalUnits = item.totalUnits,
                                    status = entry?.status,
                                    syncState = entry?.syncState ?: SyncState.SYNCED,
                                    format = item.format,
                                    onClick = { onOpenDetail(item.malId, item.mediaType) },
                                )

                                if (entry != null) {
                                    StatusBadge(
                                        status = entry.status,
                                        mediaType = item.mediaType,
                                        compact = true,
                                        onScrim = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    FilledTonalButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.quickAdd(item)
                                        },
                                        shape = AniArcShapeTokens.Pill,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 34.dp)
                                            .testTag("explore_add_${item.malId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = stringResource(R.string.explore_add_btn),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonalControlsRow(
    selectedYear: Int,
    selectedSeason: String,
    onYearChange: (Int) -> Unit,
    onSeasonChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = AniArcShapeTokens.Pill,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .padding(horizontal = AniArcSpacing.ScreenHorizontal),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                IconButton(
                    onClick = { onYearChange(selectedYear - 1) },
                    enabled = selectedYear > ExploreViewModel.MIN_SEASON_YEAR,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.seasonal_prev_year_cd),
                    )
                }

                Text(
                    text = selectedYear.toString(),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp),
                )

                IconButton(
                    onClick = { onYearChange(selectedYear + 1) },
                    enabled = selectedYear < ExploreViewModel.MAX_SEASON_YEAR,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.seasonal_next_year_cd),
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = ExploreViewModel.SEASON_IDS,
                key = { it },
            ) { seasonId ->
                FilterChip(
                    selected = selectedSeason.equals(seasonId, ignoreCase = true),
                    onClick = { onSeasonChange(seasonId) },
                    shape = AniArcShapeTokens.Chip,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = {
                        Text(
                            text = seasonDisplayLabel(seasonId),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SeasonalStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onAction,
                shape = AniArcShapeTokens.Pill,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun seasonDisplayLabel(seasonId: String): String = when (seasonId.trim().lowercase()) {
    ExploreViewModel.SEASON_WINTER -> stringResource(R.string.explore_season_winter)
    ExploreViewModel.SEASON_SPRING -> stringResource(R.string.explore_season_spring)
    ExploreViewModel.SEASON_SUMMER -> stringResource(R.string.explore_season_summer)
    ExploreViewModel.SEASON_FALL -> stringResource(R.string.explore_season_fall)
    else -> seasonId
}
