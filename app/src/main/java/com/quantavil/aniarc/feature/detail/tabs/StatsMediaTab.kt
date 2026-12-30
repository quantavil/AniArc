package com.quantavil.aniarc.feature.detail.tabs

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.ScoreDistributionBucket
import com.quantavil.aniarc.feature.detail.components.ExternalLinkCategory
import com.quantavil.aniarc.feature.detail.components.StatsMediaSkeleton
import com.quantavil.aniarc.feature.detail.components.buildYouTubeSearchUrl
import com.quantavil.aniarc.feature.detail.components.categorizeExternalLink
import com.quantavil.aniarc.feature.detail.components.formatCompactCount
import com.quantavil.aniarc.feature.detail.components.formatCompactNumber
import com.quantavil.aniarc.feature.detail.components.formatIsoDuration

@Composable
internal fun StatsMediaTabContent(
    mediaType: MediaType,
    scoreStats: MediaScoreStats?,
    isScoreStatsLoading: Boolean,
    scoreStatsError: String?,
    onRetryScoreStats: () -> Unit,
    videos: List<MediaVideo>,
    isVideosLoading: Boolean,
    videosError: String?,
    onRetryVideos: () -> Unit,
    themes: MediaThemeSongs?,
    isThemesLoading: Boolean,
    themesError: String?,
    onRetryThemes: () -> Unit,
    externalLinks: List<ExternalMediaLink>,
    isExternalLinksLoading: Boolean,
    externalLinksError: String?,
    onRetryExternalLinks: () -> Unit,
    onRetryAllFailed: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onPlayVideo: (MediaVideo) -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAnime = mediaType == MediaType.ANIME
    val validScoreStats = scoreStats?.takeIf { it.total > 0 || it.scores.any { b -> b.votes > 0 } }
    val validThemes = themes?.takeIf { isAnime && (it.openings.isNotEmpty() || it.endings.isNotEmpty()) }
    val hasVideos = isAnime && videos.isNotEmpty()
    val hasLinks = externalLinks.isNotEmpty()

    val anyContent = validScoreStats != null || hasVideos || validThemes != null || hasLinks
    val anyLoading = isScoreStatsLoading || (isAnime && isVideosLoading) || (isAnime && isThemesLoading) || isExternalLinksLoading
    val anyError = scoreStatsError != null || (isAnime && videosError != null) || (isAnime && themesError != null) || externalLinksError != null

    when {
        anyLoading && !anyContent -> {
            StatsMediaSkeleton(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
        }

        !anyContent && anyError -> {
            TabErrorStateCard(
                title = stringResource(R.string.detail_stats_error_title),
                message = scoreStatsError ?: videosError ?: themesError ?: externalLinksError.orEmpty(),
                onRetry = onRetryAllFailed,
                modifier = modifier,
            )
        }

        !anyContent && !anyLoading -> {
            ExpressiveEmptyState(
                icon = Icons.Rounded.BarChart,
                title = stringResource(R.string.detail_stats_empty_title),
                body = stringResource(R.string.detail_stats_empty_body),
                modifier = modifier,
            )
        }

        else -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(AniArcSpacing.SectionVertical),
                modifier = modifier.fillMaxWidth(),
            ) {
                // Score distribution + proportional status breakdown
                when {
                    validScoreStats != null -> {
                        ScoreDistributionSection(
                            stats = validScoreStats,
                            mediaType = mediaType,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }

                    scoreStatsError != null -> {
                        InlineSectionErrorCard(
                            title = stringResource(R.string.detail_stats_section_error_scores),
                            onRetry = onRetryScoreStats,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }
                }

                // Trailers & Videos (anime only)
                if (isAnime) {
                    when {
                        hasVideos -> {
                            VideosSection(
                                videos = videos,
                                onPlayVideo = onPlayVideo,
                                onCopyLink = onCopyText,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        videosError != null -> {
                            InlineSectionErrorCard(
                                title = stringResource(R.string.detail_stats_section_error_videos),
                                onRetry = onRetryVideos,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                            )
                        }
                    }
                }

                // Theme Songs (anime only)
                if (isAnime) {
                    when {
                        validThemes != null -> {
                            ThemeSongsSection(
                                themes = validThemes,
                                onSearchYouTube = { query -> onOpenUrl(buildYouTubeSearchUrl(query)) },
                                onCopyTitle = onCopyText,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                            )
                        }

                        themesError != null -> {
                            InlineSectionErrorCard(
                                title = stringResource(R.string.detail_stats_section_error_themes),
                                onRetry = onRetryThemes,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                            )
                        }
                    }
                }

                // External & Streaming Links
                when {
                    hasLinks -> {
                        ExternalLinksSection(
                            links = externalLinks,
                            onOpenLink = onOpenUrl,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }

                    externalLinksError != null -> {
                        InlineSectionErrorCard(
                            title = stringResource(R.string.detail_stats_section_error_links),
                            onRetry = onRetryExternalLinks,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreDistributionSection(
    stats: MediaScoreStats,
    mediaType: MediaType,
    modifier: Modifier = Modifier,
) {
    val bucketsByScore = remember(stats.scores) {
        val map = stats.scores.associateBy { it.score }
        (1..10).map { s -> map[s] ?: ScoreDistributionBucket(score = s, votes = 0, percentage = 0f) }
    }
    val maxVotes = remember(bucketsByScore) {
        bucketsByScore.maxOfOrNull { it.votes }?.coerceAtLeast(1) ?: 1
    }
    var selectedScore by remember(bucketsByScore) {
        mutableStateOf(bucketsByScore.maxByOrNull { it.votes }?.score ?: 10)
    }
    val selectedBucket = remember(selectedScore, bucketsByScore) {
        bucketsByScore.firstOrNull { it.score == selectedScore }
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier,
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.detail_stats_score_dist),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.detail_stats_total_votes, formatCompactCount(stats.total)),
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                if (selectedBucket != null) {
                    Surface(
                        shape = AniArcShapeTokens.Pill,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.detail_stats_selected_score,
                                selectedBucket.score,
                                formatCompactCount(selectedBucket.votes),
                                selectedBucket.percentage,
                            ),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp),
                ) {
                    bucketsByScore.forEach { bucket ->
                        val isSelected = bucket.score == selectedScore
                        val targetFraction = if (entered) {
                            (bucket.votes.toFloat() / maxVotes.toFloat()).coerceIn(0.04f, 1f)
                        } else {
                            0f
                        }
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = ExpressiveMotion.spatialSpec(),
                            label = "scoreBar_${bucket.score}",
                        )
                        val barColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            val rampAlpha = 0.24f + (bucket.score / 10f) * 0.36f
                            MaterialTheme.colorScheme.primary.copy(alpha = rampAlpha)
                        }
                        val pctLabel = remember(bucket.percentage) {
                            if (bucket.percentage >= 1f) {
                                "${bucket.percentage.toInt()}%"
                            } else if (bucket.percentage > 0f) {
                                "<1%"
                            } else {
                                ""
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedScore = bucket.score }
                                .padding(vertical = 2.dp),
                        ) {
                            Text(
                                text = pctLabel,
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                            Box(
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.74f)
                                        .fillMaxHeight(animatedFraction.coerceAtLeast(0.02f))
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 7.dp,
                                                topEnd = 7.dp,
                                                bottomStart = 3.dp,
                                                bottomEnd = 3.dp,
                                            ),
                                        )
                                        .background(barColor),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bucket.score.toString(),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }

        // Proportional status breakdown (single segmented horizontal bar + legend)
        val isAnime = mediaType == MediaType.ANIME
        val segments = listOf(
            Triple(
                stringResource(if (isAnime) R.string.detail_stats_watching else R.string.detail_stats_reading),
                stats.watching,
                MaterialTheme.colorScheme.primary,
            ),
            Triple(
                stringResource(R.string.detail_stats_completed),
                stats.completed,
                MaterialTheme.colorScheme.tertiary,
            ),
            Triple(
                stringResource(R.string.detail_stats_on_hold),
                stats.onHold,
                MaterialTheme.colorScheme.secondary,
            ),
            Triple(
                stringResource(R.string.detail_stats_dropped),
                stats.dropped,
                MaterialTheme.colorScheme.error,
            ),
            Triple(
                stringResource(if (isAnime) R.string.detail_stats_plan_watch else R.string.detail_stats_plan_read),
                stats.planToWatch,
                MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
        val statusTotal = segments.sumOf { it.second }.coerceAtLeast(1)

        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.detail_stats_status_breakdown),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.detail_stats_total_members, formatCompactCount(statusTotal)),
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Segmented stacked bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(AniArcShapeTokens.Pill),
                ) {
                    segments.forEach { (_, count, color) ->
                        if (count > 0) {
                            val weight = (count.toFloat() / statusTotal.toFloat()).coerceAtLeast(0.01f)
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .background(color),
                            )
                        }
                    }
                }

                // Compact legend rows
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    segments.forEach { (label, count, color) ->
                        val pct = (count.toFloat() / statusTotal.toFloat()) * 100f
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color),
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = formatCompactCount(count),
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.detail_stats_percent, pct),
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(46.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class VideoTab {
    TRAILERS,
    MUSIC,
    EPISODES,
}

@Composable
private fun VideosSection(
    videos: List<MediaVideo>,
    onPlayVideo: (MediaVideo) -> Unit,
    onCopyLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trailers = remember(videos) {
        videos.filter {
            !it.kind.equals("Music Video", ignoreCase = true) &&
                !it.kind.equals("Episode", ignoreCase = true)
        }
    }
    val musicVideos = remember(videos) {
        videos.filter { it.kind.equals("Music Video", ignoreCase = true) }
    }
    val episodes = remember(videos) {
        videos.filter { it.kind.equals("Episode", ignoreCase = true) }
    }
    val availableTabs = remember(trailers, musicVideos, episodes) {
        buildList {
            if (trailers.isNotEmpty()) add(VideoTab.TRAILERS)
            if (musicVideos.isNotEmpty()) add(VideoTab.MUSIC)
            if (episodes.isNotEmpty()) add(VideoTab.EPISODES)
        }
    }
    var selectedTab by remember(availableTabs) {
        mutableStateOf(availableTabs.firstOrNull() ?: VideoTab.TRAILERS)
    }
    val displayedVideos = when (selectedTab) {
        VideoTab.TRAILERS -> trailers
        VideoTab.MUSIC -> musicVideos
        VideoTab.EPISODES -> episodes
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        SectionHeader(title = stringResource(R.string.detail_media_videos))

        if (availableTabs.size > 1) {
            val trailerLabel = stringResource(R.string.detail_media_videos_trailers)
            val musicLabel = stringResource(R.string.detail_media_videos_music)
            val episodeLabel = stringResource(R.string.detail_media_videos_episodes)
            ExpressiveChoicePills(
                options = availableTabs,
                selected = selectedTab,
                label = { tab ->
                    when (tab) {
                        VideoTab.TRAILERS -> trailerLabel
                        VideoTab.MUSIC -> musicLabel
                        VideoTab.EPISODES -> episodeLabel
                    }
                },
                onSelect = { selectedTab = it },
                contentPadding = PaddingValues(horizontal = 20.dp),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
        ) {
            items(
                items = displayedVideos,
                key = { "${it.kind}_${it.title}_${it.youtubeId ?: it.watchUrl.orEmpty()}" },
            ) { video ->
                val durationLabel = remember(video.durationIso) { formatIsoDuration(video.durationIso) }
                val viewsLabel = video.views?.takeIf { it > 0L }?.let {
                    stringResource(R.string.detail_media_videos_views, formatCompactNumber(it))
                }
                val canOpen = !video.youtubeId.isNullOrBlank() || !video.watchUrl.isNullOrBlank()
                val copyableUrl = video.watchUrl?.takeIf { it.isNotBlank() }
                    ?: video.youtubeId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(252.dp)
                        .clickable(enabled = canOpen) { onPlayVideo(video) },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(AniArcShapeTokens.PosterCard)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        if (!video.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = video.thumbnailUrl,
                                contentDescription = video.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(HeroScrimEnd.copy(alpha = 0.28f)),
                        )
                        Surface(
                            shape = CircleShape,
                            color = HeroScrimEnd.copy(alpha = 0.72f),
                            contentColor = OnScrimColor,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = video.title,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        if (!durationLabel.isNullOrBlank()) {
                            Surface(
                                shape = AniArcShapeTokens.Chip,
                                color = HeroScrimEnd.copy(alpha = 0.80f),
                                contentColor = OnScrimColor,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                            ) {
                                Text(
                                    text = durationLabel,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (viewsLabel != null) {
                                Text(
                                    text = viewsLabel,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (copyableUrl != null) {
                            IconButton(
                                onClick = { onCopyLink(copyableUrl) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.detail_media_video_copy_link),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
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
private fun ThemeSongsSection(
    themes: MediaThemeSongs,
    onSearchYouTube: (String) -> Unit,
    onCopyTitle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.detail_media_themes),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                if (themes.openings.isNotEmpty()) {
                    ThemeSongGroup(
                        header = stringResource(R.string.detail_media_openings),
                        songs = themes.openings,
                        onSearchYouTube = onSearchYouTube,
                        onCopyTitle = onCopyTitle,
                    )
                }
                if (themes.openings.isNotEmpty() && themes.endings.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                }
                if (themes.endings.isNotEmpty()) {
                    ThemeSongGroup(
                        header = stringResource(R.string.detail_media_endings),
                        songs = themes.endings,
                        onSearchYouTube = onSearchYouTube,
                        onCopyTitle = onCopyTitle,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSongGroup(
    header: String,
    songs: List<String>,
    onSearchYouTube: (String) -> Unit,
    onCopyTitle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = header,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        songs.forEachIndexed { index, song ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSearchYouTube(song) }
                    .padding(start = 4.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Text(
                    text = "${index + 1}.",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = song,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onCopyTitle(song) },
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.detail_media_theme_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExternalLinksSection(
    links: List<ExternalMediaLink>,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(links) {
        links.groupBy(::categorizeExternalLink)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.detail_media_links),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )

        listOf(
            Triple(ExternalLinkCategory.STREAMING, R.string.detail_media_links_streaming, Icons.Rounded.Tv),
            Triple(ExternalLinkCategory.OFFICIAL, R.string.detail_media_links_official, Icons.Rounded.Public),
            Triple(ExternalLinkCategory.COMMUNITY, R.string.detail_media_links_community, Icons.Rounded.Link),
        ).forEach { (category, labelRes, icon) ->
            val items = grouped[category].orEmpty()
            if (items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items.forEach { link ->
                            val chipBg: Color
                            val chipFg: Color
                            when (category) {
                                ExternalLinkCategory.STREAMING -> {
                                    chipBg = MaterialTheme.colorScheme.primaryContainer
                                    chipFg = MaterialTheme.colorScheme.onPrimaryContainer
                                }

                                ExternalLinkCategory.OFFICIAL -> {
                                    chipBg = MaterialTheme.colorScheme.secondaryContainer
                                    chipFg = MaterialTheme.colorScheme.onSecondaryContainer
                                }

                                ExternalLinkCategory.COMMUNITY -> {
                                    chipBg = MaterialTheme.colorScheme.surfaceContainerHigh
                                    chipFg = MaterialTheme.colorScheme.onSurface
                                }
                            }
                            Surface(
                                shape = AniArcShapeTokens.Pill,
                                color = chipBg,
                                contentColor = chipFg,
                                modifier = Modifier
                                    .clip(AniArcShapeTokens.Pill)
                                    .clickable { onOpenLink(link.url) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = link.name,
                                        style = MaterialTheme.typography.labelLarge,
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

@Composable
private fun InlineSectionErrorCard(
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = onRetry,
                shape = AniArcShapeTokens.Pill,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}
