package com.quantavil.aniarc.feature.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ArtworkTheme
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import java.util.Locale
import kotlin.math.abs

private val STATUS_BAR_ORDER = listOf(
    ListStatus.CURRENT,
    ListStatus.COMPLETED,
    ListStatus.PLANNING,
    ListStatus.PAUSED,
    ListStatus.DROPPED,
)

private enum class StatsRecapPage { HIGHLIGHT, FAVOURITE, GENRE, COUNTS }

private val DOCK_CLEARANCE = 112.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatsScreen(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val totalTitles = when (uiState.selectedScope) {
        MediaType.ANIME -> uiState.stats.animeCount
        MediaType.MANGA -> uiState.stats.mangaCount
        null -> uiState.stats.animeCount + uiState.stats.mangaCount
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = navBottomInset + DOCK_CLEARANCE),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ExpressivePageHeader(
                        title = stringResource(R.string.stats_title),
                        trailing = {
                            FilledTonalIconButton(
                                onClick = onOpenSettings,
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.action_settings),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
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
                        onSelect = viewModel::selectScope,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            if (totalTitles == 0) {
                item(key = "empty") {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.BarChart,
                        title = stringResource(R.string.stats_title),
                        body = stringResource(R.string.stats_status_empty),
                    )
                }
            } else {
                // Swipeable OpenStream RecapCards Pager
                item(key = "recap_pager") {
                    StatsRecapPager(
                        scope = uiState.selectedScope,
                        stats = uiState.stats,
                        topItem = uiState.topRatedItems.firstOrNull(),
                        titleLanguage = uiState.titleLanguage,
                    )
                }

                // Status Breakdown Card
                item(key = "status_card") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        StatsSectionTitle(stringResource(R.string.stats_section_status))
                        StatusBreakdownCard(
                            stats = uiState.stats,
                            scope = uiState.selectedScope,
                        )
                    }
                }

                // Score Distribution Card
                item(key = "score_card") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        StatsSectionTitle(stringResource(R.string.stats_section_scores))
                        ScoreDistributionCard(
                            distribution = uiState.stats.scoreDistribution,
                            selectedScore = uiState.selectedScoreBar,
                            onBarClick = viewModel::toggleScoreBar,
                        )
                    }
                }

                // Top Genres (OpenStream single-color thick rounded pill bars)
                if (uiState.stats.topGenres.isNotEmpty()) {
                    item(key = "genres") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            StatsSectionTitle(stringResource(R.string.stats_section_genres))
                            GenreBarsCard(genres = uiState.stats.topGenres.take(8))
                        }
                    }
                }

                // Top Rated Titles list (OpenStream TitleRow style)
                if (uiState.topRatedItems.isNotEmpty()) {
                    item(key = "top_titles") {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) {
                            StatsSectionTitle(stringResource(R.string.stats_section_top_titles))
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(16.dp),
                                ) {
                                    uiState.topRatedItems.forEach { item ->
                                        val title = item.media.displayTitle(uiState.titleLanguage)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(46.dp)
                                                    .height(68.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                            ) {
                                                MediaArtwork(
                                                    malId = item.media.malId,
                                                    imageUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl,
                                                    contentDescription = title,
                                                    coverAccentHex = item.enrichment?.coverAccentHex,
                                                    crossfadeMs = 0,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = formatStatusLabel(item.entry.status, item.media.mediaType),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = statusColor(item.entry.status),
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                            if (item.entry.score > 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Star,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                        Text(
                                                            text = item.entry.score.toString(),
                                                            style = MaterialTheme.typography.labelLarge.tabular(),
                                                            fontWeight = FontWeight.Black,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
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
            }
        }
    }
}

@Composable
private fun StatsSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier
            .padding(start = 4.dp)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatsRecapPager(
    scope: MediaType?,
    stats: StatsSnapshot,
    topItem: LibraryItem?,
    titleLanguage: TitleLanguage,
) {
    val pages = buildList {
        add(StatsRecapPage.HIGHLIGHT)
        if (topItem != null) add(StatsRecapPage.FAVOURITE)
        if (stats.topGenres.isNotEmpty()) add(StatsRecapPage.GENRE)
        add(StatsRecapPage.COUNTS)
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { index ->
            val page = pages[index]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .graphicsLayer {
                        val away = abs(pagerState.currentPage - index + pagerState.currentPageOffsetFraction)
                            .coerceAtMost(1f)
                        scaleX = 1f - 0.05f * away
                        scaleY = 1f - 0.05f * away
                    },
            ) {
                when (page) {
                    StatsRecapPage.HIGHLIGHT -> HighlightRecapCard(scope, stats)
                    StatsRecapPage.FAVOURITE -> if (topItem != null) FavouriteRecapCard(topItem, titleLanguage)
                    StatsRecapPage.GENRE -> GenreRecapCard(stats.topGenres)
                    StatsRecapPage.COUNTS -> CountsRecapCard(scope, stats)
                }
            }
        }

        // Minimal dot indicators
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pages.size) { index ->
                val active = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(width = if (active) 22.dp else 7.dp, height = 7.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun RecapCardShell(
    background: Color,
    contentColor: Color,
    body: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(40.dp))
            .background(background),
    ) {
        body()
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = contentColor.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HighlightRecapCard(
    scope: MediaType?,
    stats: StatsSnapshot,
) {
    val scheme = MaterialTheme.colorScheme
    val (eyebrow, bigValue, subLabel) = when (scope) {
        MediaType.ANIME -> Triple(
            "Time invested",
            "${String.format(Locale.US, "%.1f", stats.daysWatched)}d",
            "${stats.episodesWatched} episodes watched",
        )
        MediaType.MANGA -> Triple(
            "Pages turned",
            stats.chaptersRead.toString(),
            "${stats.volumesRead} volumes completed",
        )
        null -> Triple(
            "Total tracked",
            (stats.animeCount + stats.mangaCount).toString(),
            "${stats.episodesWatched} ep • ${stats.chaptersRead} ch",
        )
    }

    RecapCardShell(scheme.primary, scheme.onPrimary) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 64.dp, y = (-56).dp)
                .size(230.dp)
                .clip(MaterialShapes.Sunny.toShape())
                .background(scheme.primaryContainer.copy(alpha = 0.5f)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(28.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onPrimary.copy(alpha = 0.9f),
            )
            Text(
                text = bigValue,
                style = MaterialTheme.typography.displayLarge.tabular(),
                fontWeight = FontWeight.Black,
                color = scheme.onPrimary,
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = scheme.onPrimary.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun FavouriteRecapCard(
    item: LibraryItem,
    titleLanguage: TitleLanguage,
) {
    val title = item.media.displayTitle(titleLanguage)
    val artUrl = item.enrichment?.hdCoverUrl ?: item.media.posterUrl
    ArtworkTheme(item.enrichment?.coverAccentHex) {
        val scheme = MaterialTheme.colorScheme
        RecapCardShell(scheme.primaryContainer, OnScrimColor) {
            if (!artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.2f to Color.Transparent,
                            1f to scheme.scrim.copy(alpha = 0.92f),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(28.dp)
                    .padding(bottom = 26.dp),
            ) {
                Text(
                    text = if (item.entry.score > 0) {
                        stringResource(R.string.stats_recap_top_rated, item.entry.score)
                    } else {
                        stringResource(R.string.stats_recap_most_progressed)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = OnScrimColor.copy(alpha = 0.9f),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = OnScrimColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GenreRecapCard(genres: List<GenreStat>) {
    val scheme = MaterialTheme.colorScheme
    val top = genres.first()
    val others = genres.drop(1).take(2).map { it.genre }
    RecapCardShell(scheme.tertiaryContainer, scheme.onTertiaryContainer) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-48).dp, y = (-48).dp)
                .size(210.dp)
                .clip(MaterialShapes.Flower.toShape())
                .background(scheme.tertiary.copy(alpha = 0.35f)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(28.dp)
                .padding(bottom = 26.dp),
        ) {
            Text(
                text = "Favourite genre",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = scheme.onTertiaryContainer,
            )
            Text(
                text = top.genre,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Black,
                color = scheme.onTertiaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (others.isNotEmpty()) {
                Text(
                    text = "Followed by ${others.joinToString(" & ")}",
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onTertiaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CountsRecapCard(
    scope: MediaType?,
    stats: StatsSnapshot,
) {
    val scheme = MaterialTheme.colorScheme
    val meanText = if (stats.meanScore > 0f) formatScore(stats.meanScore) else "—"
    RecapCardShell(scheme.secondaryContainer, scheme.onSecondaryContainer) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 84.dp)
                .size(240.dp)
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(scheme.surface.copy(alpha = 0.45f)),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(28.dp),
        ) {
            if (scope != MediaType.MANGA) {
                RecapStatLine(stats.animeCount.toString(), "anime titles")
            }
            if (scope != MediaType.ANIME) {
                RecapStatLine(stats.mangaCount.toString(), "manga titles")
            }
            RecapStatLine(
                (stats.statusCounts[ListStatus.COMPLETED] ?: 0).toString(),
                "completed",
            )
            RecapStatLine(meanText, "mean score")
        }
    }
}

@Composable
private fun RecapStatLine(value: String, label: String) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall.tabular(),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
            modifier = Modifier.padding(bottom = 5.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusBreakdownCard(
    stats: StatsSnapshot,
    scope: MediaType?,
) {
    val total = stats.statusCounts.values.sum().coerceAtLeast(1)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(CircleShape),
            ) {
                STATUS_BAR_ORDER.forEach { status ->
                    val count = stats.statusCounts[status] ?: 0
                    val weight = (count.toFloat() / total.toFloat())
                    val animated by animateFloatAsState(
                        targetValue = if (count > 0) weight.coerceAtLeast(0.03f) else 0f,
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

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                STATUS_BAR_ORDER.forEach { status ->
                    val count = stats.statusCounts[status] ?: 0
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(statusColor(status), CircleShape),
                        )
                        Text(
                            text = "$label ($count)",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreDistributionCard(
    distribution: Map<Int, Int>,
    selectedScore: Int?,
    onBarClick: (Int) -> Unit,
) {
    val totalRated = distribution.values.sum()
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            if (totalRated == 0) {
                Text(
                    text = stringResource(R.string.stats_score_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ScoreHistogramCanvas(
                    scoreDistribution = distribution,
                    selectedScore = selectedScore,
                    onSelectScore = onBarClick,
                )
            }
        }
    }
}

@Composable
private fun GenreBarsCard(genres: List<GenreStat>) {
    val maxCount = genres.maxOf { it.count }.coerceAtLeast(1)
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            genres.forEach { stat ->
                val ratio = (stat.count.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stat.genre,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        val countLabel = pluralStringResource(
                            R.plurals.stats_genre_count,
                            stat.count,
                            stat.count,
                        )
                        val avgLabel = if (stat.meanScore > 0f) {
                            " • Avg ${formatScore(stat.meanScore)}"
                        } else {
                            ""
                        }
                        Text(
                            text = "$countLabel$avgLabel",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }
    }
}
