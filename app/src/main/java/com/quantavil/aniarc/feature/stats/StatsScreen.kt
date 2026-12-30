package com.quantavil.aniarc.feature.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.CompactSegmentedToggle
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SettingsIconButton
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.UserScoreBadge
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatSignedDelta
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.LabeledStat
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.RatingDeltaItem
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import kotlin.math.roundToInt

private val STATUS_BAR_ORDER = listOf(
    ListStatus.CURRENT,
    ListStatus.COMPLETED,
    ListStatus.PLANNING,
    ListStatus.PAUSED,
    ListStatus.DROPPED,
)

@Composable
fun StatsScreen(
    onOpenSettings: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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
    onOpenDetail: (Int, MediaType) -> Unit,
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
            item(key = "header") {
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
                item(key = "stats_loading") {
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
                item(key = "empty") {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.BarChart,
                        title = stringResource(R.string.stats_title),
                        body = stringResource(R.string.stats_status_empty),
                    )
                }
            } else {
                // 2x2 KPI Summary Bento Grid (DailyAL-inspired compact overview)
                item(key = "kpi_grid") {
                    StatsKpiGrid(
                        scope = uiState.selectedScope,
                        stats = stats,
                        totalTitles = totalTitles,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // Status Breakdown Card (with DailyAL's Count | Days toggle for Anime)
                item(key = "status_card") {
                    StatusBreakdownCard(
                        stats = stats,
                        scope = uiState.selectedScope,
                        mode = uiState.statusMode,
                        onModeChange = onSelectStatusMode,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // Score Distribution Card (with Your Mean vs MAL & unrated summary)
                item(key = "score_card") {
                    ScoreDistributionCard(
                        stats = stats,
                        selectedScore = uiState.selectedScoreBar,
                        onBarClick = onToggleScoreBar,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                // DailyAL-inspired "You vs MAL" Taste Insights (Liked More / Rated Lower)
                if (stats.likedMoreThanMal.isNotEmpty() || stats.likedLessThanMal.isNotEmpty()) {
                    item(key = "taste_insights") {
                        TasteInsightsSection(
                            stats = stats,
                            mode = uiState.tasteMode,
                            titleLanguage = uiState.titleLanguage,
                            onModeChange = onSelectTasteMode,
                            onOpenDetail = onOpenDetail,
                        )
                    }
                }

                // Genres Radar / Spider Chart (with Count | Mean Score toggle)
                if (stats.topGenres.isNotEmpty()) {
                    item(key = "genres") {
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
                    item(key = "formats") {
                        FormatsDonutCard(
                            items = stats.formatStats,
                            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                        )
                    }
                }

                // Release Eras Chronological Vertical Column Chart with Score Trend
                if (stats.decadeStats.size >= 2) {
                    item(key = "eras") {
                        ReleaseErasTimelineCard(
                            items = stats.decadeStats,
                            modifier = Modifier.padding(horizontal = AniArcSpacing.ScreenHorizontal),
                        )
                    }
                }

                // Top Studios / Authors Ranked Horizontal Bars
                if (stats.studioOrAuthorStats.isNotEmpty()) {
                    item(key = "studios") {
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
                    item(key = "top_titles") {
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

@Composable
private fun StatsKpiGrid(
    scope: MediaType?,
    stats: StatsSnapshot,
    totalTitles: Int,
    modifier: Modifier = Modifier,
) {
    val completed = stats.statusCounts[ListStatus.COMPLETED] ?: 0
    val completedPct = if (totalTitles > 0) ((completed * 100f) / totalTitles).roundToInt() else 0
    val ratedCount = (totalTitles - stats.unratedCount).coerceAtLeast(0)
    val ratedPct = if (totalTitles > 0) ((ratedCount * 100f) / totalTitles).roundToInt() else 0
    val meanText = if (stats.meanScore > 0f) formatScore(stats.meanScore) else "—"
    val biasText = if (stats.communityMeanScore > 0f && stats.meanScore > 0f) {
        stringResource(R.string.stats_kpi_vs_mal, formatSignedDelta(stats.scoreBias, decimals = 2))
    } else {
        stringResource(R.string.stats_kpi_no_scores)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            when (scope) {
                MediaType.ANIME -> {
                    KpiCard(
                        icon = Icons.Rounded.CollectionsBookmark,
                        label = stringResource(R.string.stats_kpi_titles),
                        value = totalTitles.toString(),
                        subtitle = stringResource(R.string.stats_kpi_completed_pct, completed, completedPct),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        icon = Icons.Rounded.Schedule,
                        label = stringResource(R.string.stats_kpi_time_watched),
                        value = stringResource(R.string.stats_days_value, stats.daysWatched),
                        subtitle = stringResource(
                            R.string.stats_kpi_episodes_sub,
                            formatCompactCount(stats.episodesWatched),
                        ),
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }

                MediaType.MANGA -> {
                    KpiCard(
                        icon = Icons.Rounded.CollectionsBookmark,
                        label = stringResource(R.string.stats_kpi_titles),
                        value = totalTitles.toString(),
                        subtitle = stringResource(R.string.stats_kpi_completed_pct, completed, completedPct),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        label = stringResource(R.string.stats_kpi_reading),
                        value = formatCompactCount(stats.chaptersRead),
                        subtitle = stringResource(
                            R.string.stats_kpi_volumes_sub,
                            formatCompactCount(stats.volumesRead),
                        ),
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }

                null -> {
                    KpiCard(
                        icon = Icons.Rounded.CollectionsBookmark,
                        label = stringResource(R.string.stats_kpi_tracked),
                        value = totalTitles.toString(),
                        subtitle = stringResource(R.string.stats_kpi_split_sub, stats.animeCount, stats.mangaCount),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        icon = Icons.Rounded.Schedule,
                        label = stringResource(R.string.stats_kpi_time_watched),
                        value = stringResource(R.string.stats_days_value, stats.daysWatched),
                        subtitle = stringResource(
                            R.string.stats_kpi_mixed_sub,
                            formatCompactCount(stats.episodesWatched),
                            formatCompactCount(stats.chaptersRead),
                        ),
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            KpiCard(
                icon = Icons.Rounded.Star,
                label = stringResource(R.string.stats_kpi_mean_score),
                value = meanText,
                subtitle = biasText,
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                accentColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
            if (scope == null) {
                KpiCard(
                    icon = Icons.Rounded.CheckCircle,
                    label = stringResource(R.string.stats_kpi_completed_label),
                    value = completed.toString(),
                    subtitle = stringResource(R.string.stats_kpi_completion_rate, completedPct),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            } else {
                val extraRepeat = if (stats.rewatchCount > 0) {
                    stringResource(
                        if (scope == MediaType.ANIME) R.string.stats_kpi_rewatches else R.string.stats_kpi_rereads,
                        stats.rewatchCount,
                    )
                } else {
                    stringResource(R.string.stats_kpi_unrated_sub, stats.unratedCount)
                }
                KpiCard(
                    icon = Icons.Rounded.ThumbUp,
                    label = stringResource(R.string.stats_kpi_rated),
                    value = "$ratedPct%",
                    subtitle = extraRepeat,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    containerColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.tabular(),
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusBreakdownCard(
    stats: StatsSnapshot,
    scope: MediaType?,
    mode: StatusBreakdownMode,
    onModeChange: (StatusBreakdownMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showDays = scope == MediaType.ANIME && mode == StatusBreakdownMode.DAYS
    val totalValue = if (showDays) {
        stats.statusDays.values.sum().coerceAtLeast(0.01f)
    } else {
        stats.statusCounts.values.sum().coerceAtLeast(1).toFloat()
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.stats_section_status),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                if (scope == MediaType.ANIME) {
                    CompactSegmentedToggle(
                        leftLabel = stringResource(R.string.stats_toggle_count),
                        rightLabel = stringResource(R.string.stats_toggle_days),
                        isLeftSelected = mode == StatusBreakdownMode.COUNT,
                        onSelectLeft = { onModeChange(StatusBreakdownMode.COUNT) },
                        onSelectRight = { onModeChange(StatusBreakdownMode.DAYS) },
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(CircleShape),
            ) {
                STATUS_BAR_ORDER.forEach { status ->
                    val raw = if (showDays) {
                        stats.statusDays[status] ?: 0f
                    } else {
                        (stats.statusCounts[status] ?: 0).toFloat()
                    }
                    val weight = raw / totalValue
                    val animated by animateFloatAsState(
                        targetValue = if (raw > 0f) weight.coerceAtLeast(0.03f) else 0f,
                        animationSpec = ExpressiveMotion.effectsSpec(),
                        label = "statusBar_${status.name}",
                    )
                    if (animated > 0.001f) {
                        Box(
                            modifier = Modifier
                                .weight(animated)
                                .fillMaxHeight()
                                .background(statusColor(status), RoundedCornerShape(6.dp)),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                STATUS_BAR_ORDER.forEach { status ->
                    val raw = if (showDays) {
                        stats.statusDays[status] ?: 0f
                    } else {
                        (stats.statusCounts[status] ?: 0).toFloat()
                    }
                    val pct = if (totalValue > 0f) ((raw * 100f) / totalValue).roundToInt() else 0
                    val label = if (scope != null) {
                        formatStatusLabel(status, scope)
                    } else {
                        when (status) {
                            ListStatus.CURRENT -> stringResource(R.string.stats_status_active)
                            ListStatus.PLANNING -> stringResource(R.string.stats_status_planned)
                            ListStatus.COMPLETED -> stringResource(R.string.stats_status_completed)
                            ListStatus.PAUSED -> stringResource(R.string.stats_status_on_hold)
                            ListStatus.DROPPED -> stringResource(R.string.stats_status_dropped)
                        }
                    }
                    val valueText = if (showDays) {
                        stringResource(R.string.stats_days_value, raw)
                    } else {
                        raw.toInt().toString()
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {},
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(statusColor(status), CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.widthIn(min = 38.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreDistributionCard(
    stats: StatsSnapshot,
    selectedScore: Int?,
    onBarClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalRated = stats.scoreDistribution.values.sum()
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.stats_section_scores),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.semantics { heading() },
                )
                if (totalRated > 0) {
                    val summary = if (stats.communityMeanScore > 0f) {
                        stringResource(
                            R.string.stats_score_summary,
                            formatScore(stats.meanScore),
                            formatScore(stats.communityMeanScore),
                            stats.unratedCount,
                        )
                    } else {
                        stringResource(
                            R.string.stats_score_summary_basic,
                            formatScore(stats.meanScore),
                            stats.unratedCount,
                        )
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (totalRated == 0) {
                Text(
                    text = stringResource(R.string.stats_score_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ScoreHistogramCanvas(
                    scoreDistribution = stats.scoreDistribution,
                    selectedScore = selectedScore,
                    onSelectScore = onBarClick,
                )
            }
        }
    }
}

@Composable
private fun TasteInsightsSection(
    stats: StatsSnapshot,
    mode: TasteInsightMode,
    titleLanguage: TitleLanguage,
    onModeChange: (TasteInsightMode) -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
) {
    val activeMode = when {
        mode == TasteInsightMode.LIKED_MORE && stats.likedMoreThanMal.isEmpty() -> TasteInsightMode.RATED_LOWER
        mode == TasteInsightMode.RATED_LOWER && stats.likedLessThanMal.isEmpty() -> TasteInsightMode.LIKED_MORE
        else -> mode
    }
    val items = if (activeMode == TasteInsightMode.LIKED_MORE) {
        stats.likedMoreThanMal
    } else {
        stats.likedLessThanMal
    }
    if (items.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_section_taste),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            if (stats.likedMoreThanMal.isNotEmpty() && stats.likedLessThanMal.isNotEmpty()) {
                CompactSegmentedToggle(
                    leftLabel = stringResource(R.string.stats_taste_liked_more),
                    rightLabel = stringResource(R.string.stats_taste_rated_lower),
                    isLeftSelected = activeMode == TasteInsightMode.LIKED_MORE,
                    onSelectLeft = { onModeChange(TasteInsightMode.LIKED_MORE) },
                    onSelectRight = { onModeChange(TasteInsightMode.RATED_LOWER) },
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = items,
                key = { "${it.item.media.mediaType}_${it.item.media.malId}" },
            ) { entry ->
                TasteDeltaCard(
                    deltaItem = entry,
                    titleLanguage = titleLanguage,
                    onClick = { onOpenDetail(entry.item.media.malId, entry.item.media.mediaType) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TasteDeltaCard(
    deltaItem: RatingDeltaItem,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
) {
    val item = deltaItem.item
    val title = item.media.displayTitle(titleLanguage)
    val isPositive = deltaItem.delta >= 0f
    val deltaText = formatSignedDelta(deltaItem.delta, decimals = 1)
    val fontScale = LocalDensity.current.fontScale
    val cardWidth = if (fontScale >= 1.3f) 144.dp else 132.dp

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = Modifier.width(cardWidth),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
            ) {
                MediaArtwork(
                    malId = item.media.malId,
                    imageUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                    contentDescription = null,
                    coverAccentHex = item.enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.44f)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(HeroScrimStart, HeroScrimEnd.copy(alpha = 0.86f)))),
                )
                Surface(
                    shape = CircleShape,
                    color = if (isPositive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = if (isPositive) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                ) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = stringResource(R.string.stats_taste_your_score, deltaItem.userScore),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = OnScrimColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.stats_taste_mal_score, formatScore(deltaItem.communityScore)),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Medium,
                        color = OnScrimColor.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            )
        }
    }
}

@Composable
private fun GenresBreakdownCard(
    genres: List<GenreStat>,
    mode: GenreSortMode,
    onModeChange: (GenreSortMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayed = remember(genres, mode) {
        when (mode) {
            GenreSortMode.COUNT -> genres.sortedWith(
                compareByDescending<GenreStat> { it.count }.thenByDescending { it.meanScore },
            ).take(7)
            GenreSortMode.SCORE -> {
                val multi = genres.filter { it.ratedCount >= 2 }
                val source = if (multi.size >= 3) multi else genres.filter { it.meanScore > 0f }
                source.sortedWith(
                    compareByDescending<GenreStat> { it.meanScore }.thenByDescending { it.count },
                ).take(7)
            }
        }
    }
    if (displayed.isEmpty()) return

    val maxMetric = if (mode == GenreSortMode.COUNT) {
        displayed.maxOf { it.count }.coerceAtLeast(1).toFloat()
    } else {
        10f
    }

    val chartItems = displayed.map { stat ->
        val countLabel = pluralStringResource(R.plurals.stats_genre_count, stat.count, stat.count)
        val avgLabel = if (stat.meanScore > 0f) {
            stringResource(R.string.stats_genre_avg_format, formatScore(stat.meanScore))
        } else {
            null
        }
        val detail = when {
            mode == GenreSortMode.SCORE && avgLabel != null -> "$avgLabel • $countLabel"
            avgLabel != null -> "$countLabel • $avgLabel"
            else -> countLabel
        }
        ChartDatum(
            id = stat.genre,
            label = stat.genre,
            value = if (mode == GenreSortMode.COUNT) stat.count.toFloat() else stat.meanScore,
            detailText = detail,
            secondaryScore = stat.meanScore,
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.stats_section_genres),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                CompactSegmentedToggle(
                    leftLabel = stringResource(R.string.stats_toggle_count),
                    rightLabel = stringResource(R.string.stats_toggle_score),
                    isLeftSelected = mode == GenreSortMode.COUNT,
                    onSelectLeft = { onModeChange(GenreSortMode.COUNT) },
                    onSelectRight = { onModeChange(GenreSortMode.SCORE) },
                )
            }

            RadarMetricChart(
                items = chartItems,
                maxValue = maxMetric,
                accentColor = if (mode == GenreSortMode.SCORE) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                tapHint = stringResource(R.string.stats_radar_tap_hint),
                contentDescriptionText = stringResource(R.string.stats_radar_cd),
            )
        }
    }
}

@Composable
private fun FormatsDonutCard(
    items: List<LabeledStat>,
    modifier: Modifier = Modifier,
) {
    val chartItems = items.map { stat ->
        val countLabel = pluralStringResource(R.plurals.stats_genre_count, stat.count, stat.count)
        val detail = if (stat.meanScore > 0f) {
            "$countLabel • ${stringResource(R.string.stats_genre_avg_format, formatScore(stat.meanScore))}"
        } else {
            countLabel
        }
        ChartDatum(
            id = stat.label,
            label = formatMediaFormatLabel(stat.label),
            value = stat.count.toFloat(),
            detailText = detail,
            secondaryScore = stat.meanScore,
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_section_formats),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            DonutBreakdownChart(
                items = chartItems,
                totalLabel = stringResource(R.string.stats_donut_total_label),
                otherLabel = stringResource(R.string.stats_donut_other),
                contentDescriptionText = stringResource(R.string.stats_donut_cd),
            )
        }
    }
}

@Composable
private fun ReleaseErasTimelineCard(
    items: List<LabeledStat>,
    modifier: Modifier = Modifier,
) {
    // Chronological order: oldest decade on left -> newest on right.
    val chronological = remember(items) { items.asReversed() }
    val chartItems = chronological.map { stat ->
        val countLabel = pluralStringResource(R.plurals.stats_genre_count, stat.count, stat.count)
        val detail = if (stat.meanScore > 0f) {
            "$countLabel • ${stringResource(R.string.stats_genre_avg_format, formatScore(stat.meanScore))}"
        } else {
            countLabel
        }
        ChartDatum(
            id = stat.label,
            label = stat.label,
            value = stat.count.toFloat(),
            detailText = detail,
            secondaryScore = stat.meanScore,
        )
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Text(
                text = stringResource(R.string.stats_section_eras),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            TimelineColumnChart(
                items = chartItems,
                tapHint = stringResource(R.string.stats_era_tap_hint),
                trendNote = stringResource(R.string.stats_era_trend_note),
                contentDescriptionText = stringResource(R.string.stats_era_cd),
            )
        }
    }
}

@Composable
private fun LabeledBarsCard(
    title: String,
    items: List<LabeledStat>,
    labelFormatter: (String) -> String,
    modifier: Modifier = Modifier,
    showRank: Boolean = false,
) {
    val maxCount = items.maxOf { it.count }.coerceAtLeast(1).toFloat()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            items.forEachIndexed { idx, stat ->
                val countLabel = pluralStringResource(R.plurals.stats_genre_count, stat.count, stat.count)
                val trailing = if (stat.meanScore > 0f) {
                    "$countLabel • ${stringResource(R.string.stats_genre_avg_format, formatScore(stat.meanScore))}"
                } else {
                    countLabel
                }
                HorizontalMetricBar(
                    label = labelFormatter(stat.label),
                    trailingText = trailing,
                    ratio = (stat.count.toFloat() / maxCount).coerceIn(0.06f, 1f),
                    barColor = MaterialTheme.colorScheme.secondary,
                    rank = if (showRank) idx + 1 else null,
                )
            }
        }
    }
}

@Composable
private fun TopRatedRailSection(
    items: List<LibraryItem>,
    titleLanguage: TitleLanguage,
    onOpenDetail: (Int, MediaType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.stats_section_top_titles),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .semantics { heading() },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(
                items = items,
                key = { "${it.media.mediaType}_${it.media.malId}" },
            ) { item ->
                val title = item.media.displayTitle(titleLanguage)
                Surface(
                    onClick = { onOpenDetail(item.media.malId, item.media.mediaType) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier.width(114.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)),
                        ) {
                            MediaArtwork(
                                malId = item.media.malId,
                                imageUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                                contentDescription = title,
                                coverAccentHex = item.enrichment?.coverAccentHex,
                                crossfadeMs = 0,
                                modifier = Modifier.fillMaxSize(),
                            )
                            val community = item.media.meanScore
                            if (community != null && community > 0f) {
                                ScoreBadge(
                                    score = community,
                                    compact = true,
                                    onScrim = true,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp),
                                )
                            }
                            if (item.entry.score > 0) {
                                UserScoreBadge(
                                    score = item.entry.score,
                                    compact = true,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp),
                                )
                            }
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            minLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}
