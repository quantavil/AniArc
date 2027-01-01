package com.quantavil.aniarc.feature.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.CompactSegmentedToggle
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import kotlin.math.roundToInt

private val STATUS_BAR_ORDER = listOf(
    ListStatus.CURRENT,
    ListStatus.COMPLETED,
    ListStatus.PLANNING,
    ListStatus.PAUSED,
    ListStatus.DROPPED,
)

@Composable
internal fun StatusBreakdownCard(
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
internal fun ScoreDistributionCard(
    stats: StatsSnapshot,
    selectedScore: Int?,
    onBarClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    providerLabel: String = "MAL",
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
                            providerLabel,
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
