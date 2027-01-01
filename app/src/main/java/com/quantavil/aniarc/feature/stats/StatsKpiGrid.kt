package com.quantavil.aniarc.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatSignedDelta
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import kotlin.math.roundToInt

@Composable
internal fun StatsKpiGrid(
    scope: MediaType?,
    stats: StatsSnapshot,
    totalTitles: Int,
    modifier: Modifier = Modifier,
    providerLabel: String = "MAL",
) {
    val completed = stats.statusCounts[ListStatus.COMPLETED] ?: 0
    val completedPct = if (totalTitles > 0) ((completed * 100f) / totalTitles).roundToInt() else 0
    val ratedCount = (totalTitles - stats.unratedCount).coerceAtLeast(0)
    val ratedPct = if (totalTitles > 0) ((ratedCount * 100f) / totalTitles).roundToInt() else 0
    val meanText = if (stats.meanScore > 0f) formatScore(stats.meanScore) else "—"
    val biasText = if (stats.communityMeanScore > 0f && stats.meanScore > 0f) {
        stringResource(R.string.stats_kpi_vs_mal, formatSignedDelta(stats.scoreBias, decimals = 2), providerLabel)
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
