package com.quantavil.aniarc.feature.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.CompactSegmentedToggle
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.UserScoreBadge
import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.LabeledStat
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.TitleLanguage

@Composable
internal fun GenresBreakdownCard(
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
internal fun FormatsDonutCard(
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
internal fun ReleaseErasTimelineCard(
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
internal fun LabeledBarsCard(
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
internal fun TopRatedRailSection(
    items: List<LibraryItem>,
    titleLanguage: TitleLanguage,
    onOpenDetail: OpenDetailCallback,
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
                key = { "${it.media.mediaType}_${it.media.mediaKey}" },
            ) { item ->
                val title = item.media.displayTitle(titleLanguage)
                Surface(
                    onClick = {
                        onOpenDetail(
                            item.media.malId,
                            item.media.mediaType,
                            item.media.mediaKey,
                            item.media.anilistId,
                        )
                    },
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
