package com.quantavil.aniarc.feature.stats

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.StatusCompletedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusCurrentColor
import com.quantavil.aniarc.core.designsystem.theme.StatusDroppedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPausedColor
import com.quantavil.aniarc.core.designsystem.theme.StatusPlanningColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import java.util.Locale

private val STATUS_BAR_ORDER = listOf(
    ListStatus.CURRENT,
    ListStatus.COMPLETED,
    ListStatus.PLANNING,
    ListStatus.PAUSED,
    ListStatus.DROPPED,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.stats_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = AniArcSpacing.ScreenHorizontal,
                end = AniArcSpacing.ScreenHorizontal,
                top = 8.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "scope_selector") {
                ScopeSegmentedControl(
                    selectedScope = uiState.selectedScope,
                    onSelectScope = viewModel::selectScope,
                )
            }

            item(key = "bento_kpis") {
                BentoKpiGrid(
                    scope = uiState.selectedScope,
                    stats = uiState.stats,
                )
            }

            item(key = "status_breakdown") {
                StatusBreakdownCard(
                    scope = uiState.selectedScope,
                    statusCounts = uiState.stats.statusCounts,
                )
            }

            item(key = "score_histogram") {
                Surface(
                    shape = AniArcShapeTokens.PosterCard,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = stringResource(R.string.stats_section_scores),
                            subtitle = stringResource(R.string.stats_section_scores_subtitle),
                            contentPadding = PaddingValues(0.dp),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        ScoreHistogramCanvas(
                            scoreDistribution = uiState.stats.scoreDistribution,
                            selectedScore = uiState.selectedScoreBar,
                            onSelectScore = viewModel::toggleScoreBar,
                        )
                    }
                }
            }

            item(key = "top_genres") {
                TopGenresCard(genres = uiState.stats.topGenres)
            }
        }
    }
}

@Composable
private fun ScopeSegmentedControl(
    selectedScope: MediaType?,
    onSelectScope: (MediaType?) -> Unit,
) {
    val options: List<Pair<MediaType?, String>> = listOf(
        MediaType.ANIME to stringResource(R.string.stats_scope_anime),
        MediaType.MANGA to stringResource(R.string.stats_scope_manga),
        null to stringResource(R.string.stats_scope_overview),
    )

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (scope, label) ->
            SegmentedButton(
                selected = selectedScope == scope,
                onClick = { onSelectScope(scope) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun BentoKpiGrid(
    scope: MediaType?,
    stats: StatsSnapshot,
) {
    val unratedPlaceholder = stringResource(R.string.stats_kpi_unrated_placeholder)
    val meanScoreLabel = if (stats.meanScore > 0f) formatScore(stats.meanScore) else unratedPlaceholder
    val daysLabel = String.format(Locale.US, "%.1f", stats.daysWatched)

    val items: List<KpiMetric> = when (scope) {
        MediaType.ANIME -> listOf(
            KpiMetric(
                label = stringResource(R.string.stats_kpi_titles),
                value = stats.animeCount.toString(),
                icon = Icons.Rounded.Tv,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                contentTint = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_episodes),
                value = formatCompactNumber(stats.episodesWatched),
                icon = Icons.Rounded.Movie,
                containerTint = MaterialTheme.colorScheme.secondaryContainer,
                contentTint = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_days_watched),
                value = daysLabel,
                icon = Icons.Rounded.Schedule,
                containerTint = MaterialTheme.colorScheme.tertiaryContainer,
                contentTint = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_mean_score),
                value = meanScoreLabel,
                icon = Icons.Rounded.Star,
                containerTint = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentTint = MaterialTheme.colorScheme.onSurface,
            ),
        )

        MediaType.MANGA -> listOf(
            KpiMetric(
                label = stringResource(R.string.stats_kpi_titles),
                value = stats.mangaCount.toString(),
                icon = Icons.Rounded.AutoStories,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                contentTint = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_chapters),
                value = formatCompactNumber(stats.chaptersRead),
                icon = Icons.Rounded.LibraryBooks,
                containerTint = MaterialTheme.colorScheme.secondaryContainer,
                contentTint = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_volumes),
                value = formatCompactNumber(stats.volumesRead),
                icon = Icons.Rounded.Layers,
                containerTint = MaterialTheme.colorScheme.tertiaryContainer,
                contentTint = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_mean_score),
                value = meanScoreLabel,
                icon = Icons.Rounded.Star,
                containerTint = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentTint = MaterialTheme.colorScheme.onSurface,
            ),
        )

        null -> listOf(
            KpiMetric(
                label = stringResource(R.string.stats_kpi_anime_titles),
                value = stats.animeCount.toString(),
                icon = Icons.Rounded.Tv,
                containerTint = MaterialTheme.colorScheme.primaryContainer,
                contentTint = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_manga_titles),
                value = stats.mangaCount.toString(),
                icon = Icons.Rounded.AutoStories,
                containerTint = MaterialTheme.colorScheme.secondaryContainer,
                contentTint = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_total_units),
                value = formatCompactNumber(stats.episodesWatched + stats.chaptersRead),
                icon = Icons.Rounded.BarChart,
                containerTint = MaterialTheme.colorScheme.tertiaryContainer,
                contentTint = MaterialTheme.colorScheme.onTertiaryContainer,
            ),
            KpiMetric(
                label = stringResource(R.string.stats_kpi_mean_score),
                value = meanScoreLabel,
                icon = Icons.Rounded.Star,
                containerTint = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentTint = MaterialTheme.colorScheme.onSurface,
            ),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
            modifier = Modifier.fillMaxWidth(),
        ) {
            KpiCard(metric = items[0], modifier = Modifier.weight(1f))
            KpiCard(metric = items[1], modifier = Modifier.weight(1f))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
            modifier = Modifier.fillMaxWidth(),
        ) {
            KpiCard(metric = items[2], modifier = Modifier.weight(1f))
            KpiCard(metric = items[3], modifier = Modifier.weight(1f))
        }
    }
}

private data class KpiMetric(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val containerTint: Color,
    val contentTint: Color,
)

@Composable
private fun KpiCard(
    metric: KpiMetric,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = metric.containerTint,
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(
                imageVector = metric.icon,
                contentDescription = null,
                tint = metric.contentTint.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = metric.value,
                style = MaterialTheme.typography.headlineMedium.tabular(),
                fontWeight = FontWeight.ExtraBold,
                color = metric.contentTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metric.label,
                style = MaterialTheme.typography.labelMedium,
                color = metric.contentTint.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusBreakdownCard(
    scope: MediaType?,
    statusCounts: Map<ListStatus, Int>,
) {
    val total = STATUS_BAR_ORDER.sumOf { statusCounts[it] ?: 0 }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(
                title = stringResource(R.string.stats_section_status),
                subtitle = stringResource(R.string.stats_section_status_subtitle),
                contentPadding = PaddingValues(0.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (total == 0) {
                Text(
                    text = stringResource(R.string.stats_status_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    STATUS_BAR_ORDER.forEach { status ->
                        val count = statusCounts[status] ?: 0
                        if (count > 0) {
                            val color = when (status) {
                                ListStatus.CURRENT -> StatusCurrentColor
                                ListStatus.COMPLETED -> StatusCompletedColor
                                ListStatus.PLANNING -> StatusPlanningColor
                                ListStatus.PAUSED -> StatusPausedColor
                                ListStatus.DROPPED -> StatusDroppedColor
                            }
                            Box(
                                modifier = Modifier
                                    .weight(count.toFloat())
                                    .fillMaxHeight()
                                    .background(color),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    STATUS_BAR_ORDER.forEach { status ->
                        val count = statusCounts[status] ?: 0
                        val label = when {
                            scope == null && status == ListStatus.CURRENT -> stringResource(R.string.stats_status_active)
                            scope == null && status == ListStatus.PLANNING -> stringResource(R.string.stats_status_planning)
                            scope != null -> formatStatusLabel(status, scope)
                            else -> formatStatusLabel(status, MediaType.ANIME)
                        }
                        val pct = String.format(Locale.US, "%.0f%%", count * 100f / total)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(statusColor(status)),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$count ($pct)",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopGenresCard(genres: List<GenreStat>) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            SectionHeader(
                title = stringResource(R.string.stats_section_genres),
                subtitle = stringResource(R.string.stats_section_genres_subtitle),
                contentPadding = PaddingValues(0.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (genres.isEmpty()) {
                Text(
                    text = stringResource(R.string.stats_genres_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val maxCount = genres.maxOf { it.count }.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    genres.take(8).forEachIndexed { index, genreStat ->
                        GenreBarRow(
                            rank = index + 1,
                            stat = genreStat,
                            maxCount = maxCount,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreBarRow(
    rank: Int,
    stat: GenreStat,
    maxCount: Int,
) {
    val progress by animateFloatAsState(
        targetValue = (stat.count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "genre_bar_$rank",
    )
    val countLabel = if (stat.count == 1) {
        stringResource(R.string.stats_genre_count_singular)
    } else {
        stringResource(R.string.stats_genre_count, stat.count)
    }
    val avgText = if (stat.meanScore > 0f) {
        stringResource(R.string.stats_genre_avg, formatScore(stat.meanScore))
    } else {
        stringResource(R.string.stats_kpi_unrated_placeholder)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = rank.toString(),
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stat.genre,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = avgText,
                style = MaterialTheme.typography.labelSmall.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .clip(AniArcShapeTokens.Chip)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

private fun formatCompactNumber(value: Int): String =
    String.format(Locale.US, "%,d", value)
