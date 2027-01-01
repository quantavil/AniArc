package com.quantavil.aniarc.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.SettingsIconButton
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.shortName

@Composable
fun StatsScreen(
    onOpenSettings: () -> Unit,
    onOpenDetail: OpenDetailCallback,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    var cachedState by remember { mutableStateOf(viewModel.uiState.value) }
    val uiState = if (isActive) {
        val liveState by viewModel.uiState.collectAsStateWithLifecycle()
        LaunchedEffect(liveState) { cachedState = liveState }
        liveState
    } else {
        cachedState
    }
    StatsContent(
        uiState = uiState,
        onSelectScope = viewModel::selectScope,
        onToggleScoreBar = viewModel::toggleScoreBar,
        onSelectStatusMode = viewModel::selectStatusMode,
        onSelectGenreMode = viewModel::selectGenreMode,
        onSelectTasteMode = viewModel::selectTasteMode,
        onOpenSettings = onOpenSettings,
        onOpenDetail = onOpenDetail,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun StatsContent(
    uiState: StatsUiState,
    onSelectScope: (MediaType?) -> Unit,
    onToggleScoreBar: (Int) -> Unit,
    onSelectStatusMode: (StatusBreakdownMode) -> Unit,
    onSelectGenreMode: (GenreSortMode) -> Unit,
    onSelectTasteMode: (TasteInsightMode) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetail: OpenDetailCallback,
    modifier: Modifier = Modifier,
) {
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val stats = uiState.stats
    val totalTitles = when (uiState.selectedScope) {
        MediaType.ANIME -> stats.animeCount
        MediaType.MANGA -> stats.mangaCount
        null -> stats.animeCount + stats.mangaCount
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = navBottomInset + AniArcSpacing.DockClearance),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header", contentType = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ExpressivePageHeader(
                        title = stringResource(R.string.stats_title),
                        trailing = { SettingsIconButton(onClick = onOpenSettings) },
                    )
                    ConnectedChoiceGroup(
                        options = listOf<MediaType?>(MediaType.ANIME, MediaType.MANGA, null),
                        selected = uiState.selectedScope,
                        label = { scope ->
                            when (scope) {
                                MediaType.ANIME -> stringResource(R.string.stats_scope_anime)
                                MediaType.MANGA -> stringResource(R.string.stats_scope_manga)
                                null -> stringResource(R.string.stats_scope_overview)
                            }
                        },
                        onSelect = onSelectScope,
                        modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    )
                }
            }

            if (uiState.isLoading) {
                item(key = "stats_loading", contentType = "stats_loading") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(2) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    SkeletonBox(
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(104.dp),
                                    )
                                    SkeletonBox(
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(104.dp),
                                    )
                                }
                            }
                        }
                        SkeletonBox(
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )
                        SkeletonBox(
                            shape = MaterialTheme.shapes.extraLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                        )
                    }
                }
            } else if (totalTitles == 0) {
                item(key = "empty", contentType = "empty") {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.BarChart,
                        title = stringResource(R.string.stats_title),
                        body = stringResource(R.string.stats_status_empty),
                    )
                }
            } else {
                val providerShort = uiState.activeTracker.shortName
                // 2x2 KPI Summary Bento Grid (DailyAL-inspired compact overview)
                item(key = "kpi_grid", contentType = "kpi_grid") {
                    StatsKpiGrid(
                        scope = uiState.selectedScope,
                        stats = stats,
                        totalTitles = totalTitles,
                        providerLabel = providerShort,
                        modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    )
                }

                // Status Breakdown Card (with DailyAL's Count | Days toggle for Anime)
                item(key = "status_card", contentType = "status_card") {
                    StatusBreakdownCard(
                        stats = stats,
                        scope = uiState.selectedScope,
                        mode = uiState.statusMode,
                        onModeChange = onSelectStatusMode,
                        modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    )
                }

                // Score Distribution Card (with Your Mean vs Provider & unrated summary)
                item(key = "score_card", contentType = "score_card") {
                    ScoreDistributionCard(
                        stats = stats,
                        selectedScore = uiState.selectedScoreBar,
                        onBarClick = onToggleScoreBar,
                        providerLabel = providerShort,
                        modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                    )
                }

                // DailyAL-inspired "You vs Provider" Taste Insights (Liked More / Rated Lower)
                if (stats.likedMoreThanMal.isNotEmpty() || stats.likedLessThanMal.isNotEmpty()) {
                    item(key = "taste_insights", contentType = "taste_insights") {
                        TasteInsightsSection(
                            stats = stats,
                            mode = uiState.tasteMode,
                            titleLanguage = uiState.titleLanguage,
                            providerLabel = providerShort,
                            onModeChange = onSelectTasteMode,
                            onOpenDetail = onOpenDetail,
                        )
                    }
                }

                // Genres Radar / Spider Chart (with Count | Mean Score toggle)
                if (stats.topGenres.isNotEmpty()) {
                    item(key = "genres", contentType = "genres") {
                        GenresBreakdownCard(
                            genres = stats.topGenres,
                            mode = uiState.genreMode,
                            onModeChange = onSelectGenreMode,
                            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                        )
                    }
                }

                // Formats Donut / Ring Chart (TV, Movie, OVA, ONA, Manga, Manhwa, etc.)
                if (stats.formatStats.isNotEmpty()) {
                    item(key = "formats", contentType = "formats") {
                        FormatsDonutCard(
                            items = stats.formatStats,
                            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                        )
                    }
                }

                // Release Eras Chronological Vertical Column Chart with Score Trend
                if (stats.decadeStats.size >= 2) {
                    item(key = "eras", contentType = "eras") {
                        ReleaseErasTimelineCard(
                            items = stats.decadeStats,
                            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                        )
                    }
                }

                // Top Studios / Authors Ranked Horizontal Bars
                if (stats.studioOrAuthorStats.isNotEmpty()) {
                    item(key = "studios", contentType = "studios") {
                        val title = when (uiState.selectedScope) {
                            MediaType.ANIME -> stringResource(R.string.stats_section_studios)
                            MediaType.MANGA -> stringResource(R.string.stats_section_authors)
                            null -> stringResource(R.string.stats_section_creators)
                        }
                        LabeledBarsCard(
                            title = title,
                            items = stats.studioOrAuthorStats,
                            labelFormatter = { it },
                            showRank = true,
                            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                        )
                    }
                }

                // Compact horizontal Top Rated rail (tappable to open Detail)
                if (uiState.topRatedItems.isNotEmpty()) {
                    item(key = "top_titles", contentType = "top_titles") {
                        TopRatedRailSection(
                            items = uiState.topRatedItems,
                            titleLanguage = uiState.titleLanguage,
                            onOpenDetail = onOpenDetail,
                        )
                    }
                }
            }
        }
    }
}
