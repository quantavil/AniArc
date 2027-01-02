package com.quantavil.aniarc.feature.detail.tabs

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.FullscreenImageViewerDialog
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.ScoreBadge
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.components.formatScore
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimMid
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaTag
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.shortName
import com.quantavil.aniarc.feature.detail.components.buildYouTubeSearchUrl
import com.quantavil.aniarc.feature.detail.components.formatCompactNumber
import com.quantavil.aniarc.feature.detail.components.formatIsoDuration
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OverviewTabContent(
    media: MediaItem,
    sourceMaterial: String?,
    broadcastInfo: String?,
    serialization: String?,
    membersCount: Int?,
    relations: List<MediaRelation>,
    recommendations: List<MediaItem>,
    enrichmentsMap: Map<Pair<String, MediaType>, AiringEnrichment>,
    effectiveTitleLanguage: TitleLanguage,
    isSynopsisExpanded: Boolean,
    onToggleSynopsis: () -> Unit,
    onOpenDetail: OpenDetailCallback,
    modifier: Modifier = Modifier,
    onOpenGenre: (String) -> Unit = {},
    mediaTags: List<MediaTag> = emptyList(),
    showMetadata: Boolean = true,
    startDate: String? = null,
    endDate: String? = null,
    numScoringUsers: Int? = null,
    ageRating: String? = null,
    background: String? = null,
    pictures: List<String> = emptyList(),
    videos: List<MediaVideo> = emptyList(),
    @StringRes videosError: Int? = null,
    onRetryVideos: () -> Unit = {},
    themes: MediaThemeSongs? = null,
    @StringRes themesError: Int? = null,
    onRetryThemes: () -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onCopyText: (String) -> Unit = {},
    onPlayVideo: (MediaVideo) -> Unit = {},
    activeTracker: TrackerProvider = TrackerProvider.MAL,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (!media.synopsis.isNullOrBlank()) {
            DetailSynopsisSection(
                synopsis = media.synopsis.orEmpty(),
                expanded = isSynopsisExpanded,
                onToggle = onToggleSynopsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 18.dp),
            )
        }

        val showAuthorPills = media.mediaType == MediaType.MANGA && media.studiosOrAuthors.isNotEmpty()
        if (media.genres.isNotEmpty() || showAuthorPills) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                media.genres.forEach { genre ->
                    val interactionSource = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onOpenGenre(genre) },
                        interactionSource = interactionSource,
                        shape = AniArcShapeTokens.Pill,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.62f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        ),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.expressiveSquish(interactionSource),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(start = 13.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.62f),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                if (showAuthorPills) {
                    media.studiosOrAuthors.take(2).forEach { creator ->
                        Surface(
                            shape = AniArcShapeTokens.Pill,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.52f),
                            ),
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = stringResource(R.string.detail_by_creator, creator),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }

        if (mediaTags.isNotEmpty()) {
            MediaTagsSection(
                tags = mediaTags,
                onOpenTag = { tagName -> onOpenGenre("tag:$tagName") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
            )
        }

        val validThemes = themes?.takeIf {
            media.mediaType == MediaType.ANIME && (it.openings.isNotEmpty() || it.endings.isNotEmpty())
        }
        val hasVideosSection = media.mediaType == MediaType.ANIME &&
            (videos.isNotEmpty() || videosError != null || validThemes != null || themesError != null)
        if (showMetadata) {
            DetailMetadataSection(
                media = media,
                sourceMaterial = sourceMaterial,
                broadcastInfo = broadcastInfo,
                serialization = serialization,
                membersCount = membersCount,
                startDate = startDate,
                endDate = endDate,
                numScoringUsers = numScoringUsers,
                ageRating = ageRating,
                activeTracker = activeTracker,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = if (hasVideosSection) 20.dp else AniArcSpacing.SectionVertical),
            )
        }

        if (!background.isNullOrBlank()) {
            var bgExpanded by remember(background) { mutableStateOf(false) }
            DetailBackgroundSection(
                background = background,
                expanded = bgExpanded,
                onToggle = { bgExpanded = !bgExpanded },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = AniArcSpacing.SectionVertical),
            )
        }

        if (pictures.isNotEmpty()) {
            var viewerInitialIndex by remember(pictures) { mutableStateOf<Int?>(null) }
            DetailGallerySection(
                pictures = pictures,
                onPictureClick = { index -> viewerInitialIndex = index },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AniArcSpacing.SectionVertical),
            )
            viewerInitialIndex?.let { startIndex ->
                FullscreenImageViewerDialog(
                    imageUrls = pictures,
                    initialIndex = startIndex,
                    closeContentDescription = stringResource(R.string.detail_gallery_close_cd),
                    imageContentDescription = { index, total ->
                        stringResource(R.string.detail_gallery_image_cd, index, total)
                    },
                    onDismiss = { viewerInitialIndex = null },
                )
            }
        }

        if (hasVideosSection) {
            TrailerAndSongsSection(
                videos = videos,
                videosError = videosError,
                onRetryVideos = onRetryVideos,
                themes = validThemes,
                themesError = themesError,
                onRetryThemes = onRetryThemes,
                onPlayVideo = onPlayVideo,
                onSearchYouTube = { query -> onOpenUrl(buildYouTubeSearchUrl(query)) },
                onCopyText = onCopyText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = AniArcSpacing.SectionVertical),
            )
        }

        if (relations.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = AniArcSpacing.SectionVertical),
            ) {
                SectionHeader(title = stringResource(R.string.detail_relations))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                ) {
                    items(
                        items = relations,
                        key = { "${it.targetType}_${it.targetMediaKey}_${it.relationType}" },
                    ) { relation ->
                        val relEnrich = enrichmentsMap[relation.targetMediaKey to relation.targetType]
                        val targetKey = MediaKey.parseOrNull(relation.targetMediaKey)?.rawId?.let {
                            relation.targetMediaKey
                        }
                        val targetAniListId = MediaKey.parseOrNull(relation.targetMediaKey)?.anilistIdOrNull()
                        RelationCard(
                            relation = relation,
                            posterUrlOverride = relEnrich?.hdCoverUrl ?: relation.targetPosterUrl,
                            coverAccentHex = relEnrich?.coverAccentHex,
                            onClick = {
                                onOpenDetail(
                                    relation.targetMalId,
                                    relation.targetType,
                                    targetKey,
                                    targetAniListId,
                                )
                            },
                        )
                    }
                }
            }
        }

        if (recommendations.isNotEmpty()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(bottom = AniArcSpacing.SectionVertical),
            ) {
                SectionHeader(title = stringResource(R.string.detail_recommendations))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                ) {
                    items(
                        items = recommendations,
                        key = { "${it.mediaType}_${it.mediaKey}" },
                    ) { rec ->
                        val recEnrich = enrichmentsMap[rec.mediaKey to rec.mediaType]
                        MediaPosterCard(
                            malId = rec.malId,
                            title = rec.displayTitle(effectiveTitleLanguage),
                            posterUrl = recEnrich?.hdCoverUrl ?: rec.posterUrl,
                            coverAccentHex = recEnrich?.coverAccentHex,
                            mediaType = rec.mediaType,
                            meanScore = rec.meanScore,
                            onClick = {
                                onOpenDetail(rec.malId, rec.mediaType, rec.mediaKey, rec.anilistId)
                            },
                            modifier = Modifier.width(128.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandableTextSection(
    title: String,
    text: String,
    collapsedMaxLines: Int,
    titleStyle: androidx.compose.ui.text.TextStyle,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hasOverflow by remember(text) { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Text(
            text = title,
            style = titleStyle,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded) {
                    hasOverflow = result.hasVisualOverflow
                }
            },
            modifier = Modifier
                .clip(AniArcShapeTokens.Chip)
                .clickable(enabled = hasOverflow || expanded, onClick = onToggle),
        )
        if (hasOverflow || expanded) {
            TextButton(
                onClick = onToggle,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Text(
                    text = stringResource(if (expanded) R.string.detail_show_less else R.string.detail_read_more),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun DetailSynopsisSection(synopsis: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    ExpandableTextSection(
        title = stringResource(R.string.detail_synopsis),
        text = synopsis,
        collapsedMaxLines = 4,
        titleStyle = MaterialTheme.typography.titleLarge,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier,
    )
}

@Composable
internal fun DetailMetadataSection(
    media: MediaItem,
    sourceMaterial: String?,
    broadcastInfo: String?,
    serialization: String?,
    membersCount: Int?,
    modifier: Modifier = Modifier,
    startDate: String? = null,
    endDate: String? = null,
    numScoringUsers: Int? = null,
    ageRating: String? = null,
    activeTracker: TrackerProvider = TrackerProvider.MAL,
) {
    val seasonYearValue = remember(media.season, media.releaseYear) {
        buildString {
            if (!media.season.isNullOrBlank()) {
                append(media.season.replaceFirstChar { it.uppercase(Locale.US) })
            }
            if (media.releaseYear != null) {
                if (isNotEmpty()) append(' ')
                append(media.releaseYear)
            }
        }.ifBlank { null }
    }
    val airingStatusFormatted = remember(media.airingStatus) {
        media.airingStatus
            .takeIf { it.isNotBlank() }
            ?.replace('_', ' ')
            ?.split(' ')
            ?.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase(Locale.US) } }
    }

    val stripItems = buildList {
        media.rank?.takeIf { it > 0 }?.let {
            add("#$it" to stringResource(R.string.detail_meta_rank))
        }
        media.popularity?.takeIf { it > 0 }?.let {
            add("#$it" to stringResource(R.string.detail_meta_popular_short))
        }
        membersCount?.takeIf { it > 0 }?.let {
            add(formatCompactCount(it) to stringResource(R.string.detail_meta_members))
        }
        if (media.mediaType == MediaType.ANIME &&
            media.averageDurationMin != null &&
            media.averageDurationMin > 0
        ) {
            add(
                stringResource(R.string.detail_meta_per_ep_value, media.averageDurationMin) to
                    stringResource(R.string.detail_meta_per_ep),
            )
        } else if (media.mediaType == MediaType.MANGA &&
            media.totalVolumes != null &&
            media.totalVolumes > 0
        ) {
            add(media.totalVolumes.toString() to stringResource(R.string.detail_meta_volumes))
        } else if (size < 4) {
            media.meanScore?.takeIf { it > 0f }?.let {
                add(formatScore(it) to stringResource(R.string.detail_meta_score, activeTracker.shortName))
            }
        }
    }

    val rows = buildList {
        airingStatusFormatted?.let { add(stringResource(R.string.detail_meta_status) to it) }
        seasonYearValue?.let {
            add(
                stringResource(
                    if (media.season.isNullOrBlank()) R.string.detail_meta_year else R.string.detail_meta_season,
                ) to it,
            )
        }
        sourceMaterial?.takeIf { it.isNotBlank() }?.let {
            add(
                stringResource(R.string.detail_meta_source) to
                    it.replace('_', ' ').replaceFirstChar { c -> c.uppercase(Locale.US) },
            )
        }
        broadcastInfo?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_broadcast) to it)
        }
        serialization?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_serialization) to it)
        }
        val dateRange = buildString {
            val s = startDate?.takeIf { it.isNotBlank() }
            val e = endDate?.takeIf { it.isNotBlank() }
            when {
                s != null && e != null && s != e -> append("$s – $e")
                s != null -> append(s)
                e != null -> append(e)
            }
        }.ifBlank { null }
        dateRange?.let {
            add(
                stringResource(
                    if (media.mediaType == MediaType.ANIME) R.string.detail_meta_aired else R.string.detail_meta_published,
                ) to it,
            )
        }
        ageRating?.takeIf { it.isNotBlank() }?.let {
            add(stringResource(R.string.detail_meta_age_rating) to it)
        }
        numScoringUsers?.takeIf { it > 0 }?.let {
            add(stringResource(R.string.detail_meta_scored_by) to formatCompactCount(it))
        }
    }

    if (stripItems.isEmpty() && rows.isEmpty()) return

    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    Column(modifier = modifier) {
        if (stripItems.isNotEmpty()) {
            HorizontalDivider(color = dividerColor)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
            ) {
                stripItems.forEachIndexed { index, (value, label) ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (index < stripItems.lastIndex) {
                        VerticalDivider(
                            color = dividerColor,
                            modifier = Modifier.height(30.dp),
                        )
                    }
                }
            }
            HorizontalDivider(color = dividerColor)
        }

        if (rows.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (stripItems.isNotEmpty()) 4.dp else 0.dp),
            ) {
                rows.forEachIndexed { index, (label, value) ->
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(color = dividerColor)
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
private fun TrailerAndSongsSection(
    videos: List<MediaVideo>,
    @StringRes videosError: Int?,
    onRetryVideos: () -> Unit,
    themes: MediaThemeSongs?,
    @StringRes themesError: Int?,
    onRetryThemes: () -> Unit,
    onPlayVideo: (MediaVideo) -> Unit,
    onSearchYouTube: (String) -> Unit,
    onCopyText: (String) -> Unit,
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

    val hasVideos = videos.isNotEmpty() || videosError != null
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(
                if (hasVideos) R.string.detail_overview_trailer else R.string.detail_media_themes,
            ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        if (videos.isNotEmpty()) {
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

            if (displayedVideos.size == 1) {
                val video = displayedVideos.first()
                VideoPreviewCard(
                    video = video,
                    showDurationBadge = false,
                    onClick = { onPlayVideo(video) },
                    onCopyLink = onCopyText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
                ) {
                    items(
                        items = displayedVideos,
                        key = { "${it.kind}_${it.title}_${it.youtubeId ?: it.watchUrl.orEmpty()}" },
                    ) { video ->
                        VideoPreviewCard(
                            video = video,
                            showDurationBadge = true,
                            onClick = { onPlayVideo(video) },
                            onCopyLink = onCopyText,
                            modifier = Modifier.width(264.dp),
                        )
                    }
                }
            }
        } else if (videosError != null) {
            InlineSectionErrorCard(
                title = stringResource(R.string.detail_stats_section_error_videos),
                onRetry = onRetryVideos,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
        }

        // Theme songs intentionally sit at the end of Trailers & Songs.
        when {
            themes != null -> {
                ThemeSongsSection(
                    themes = themes,
                    onSearchYouTube = onSearchYouTube,
                    onCopyTitle = onCopyText,
                    showTitle = hasVideos,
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
}

@Composable
private fun VideoPreviewCard(
    video: MediaVideo,
    showDurationBadge: Boolean,
    onClick: () -> Unit,
    onCopyLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canOpen = !video.youtubeId.isNullOrBlank() || !video.watchUrl.isNullOrBlank()
    val duration = remember(video.durationIso) { formatIsoDuration(video.durationIso) }
    val viewsLabel = video.views?.takeIf { it > 0L }?.let {
        stringResource(R.string.detail_media_videos_views, formatCompactNumber(it))
    }
    val copyableUrl = video.watchUrl?.takeIf { it.isNotBlank() }
        ?: video.youtubeId?.takeIf { it.isNotBlank() }?.let { "https://www.youtube.com/watch?v=$it" }
    val subtitle = when {
        showDurationBadge -> viewsLabel ?: stringResource(R.string.detail_overview_trailer_youtube)
        !duration.isNullOrBlank() && viewsLabel != null -> "$duration · $viewsLabel"
        !duration.isNullOrBlank() -> stringResource(R.string.detail_overview_trailer_meta, duration)
        viewsLabel != null -> viewsLabel
        else -> stringResource(R.string.detail_overview_trailer_youtube)
    }
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .pressScale(interaction, targetScale = 0.98f)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(
                enabled = canOpen,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        if (!video.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = video.thumbnailUrl,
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
                        0.35f to Color.Transparent,
                        1f to HeroScrimEnd.copy(alpha = 0.78f),
                    ),
                ),
        )
        if (showDurationBadge && !duration.isNullOrBlank()) {
            Surface(
                shape = AniArcShapeTokens.Chip,
                color = HeroScrimEnd.copy(alpha = 0.76f),
                contentColor = OnScrimColor,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = duration,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
        if (copyableUrl != null) {
            IconButton(
                onClick = { onCopyLink(copyableUrl) },
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(HeroScrimEnd.copy(alpha = 0.56f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.detail_media_video_copy_link),
                        tint = OnScrimColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = OnScrimColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = OnScrimColor.copy(alpha = 0.82f),
                    maxLines = 1,
                )
            }
            Surface(
                shape = CircleShape,
                color = OnScrimColor.copy(alpha = 0.92f),
                contentColor = HeroScrimEnd,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RelationCard(relation: MediaRelation, posterUrlOverride: String?, coverAccentHex: Int?, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val relationLabel = remember(relation.relationType) {
        relation.relationType.replace('_', ' ').uppercase(Locale.US)
    }

    Box(
        modifier = Modifier
            .width(136.dp)
            .aspectRatio(2f / 3f)
            .pressScale(interactionSource)
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        MediaArtwork(
            malId = relation.targetMalId,
            imageUrl = posterUrlOverride,
            contentDescription = relation.targetTitle,
            coverAccentHex = coverAccentHex,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(HeroScrimStart, HeroScrimMid, HeroScrimEnd),
                    ),
                ),
        )
        val relScore = relation.meanScore
        if (relScore != null && relScore > 0f) {
            ScoreBadge(
                score = relScore,
                compact = true,
                onScrim = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(10.dp),
        ) {
            Text(
                text = relationLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clip(AniArcShapeTokens.Chip)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
            Text(
                text = stringResource(
                    if (relation.targetType == MediaType.ANIME) R.string.media_anime else R.string.media_manga,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = OnScrimColor.copy(alpha = 0.78f),
            )
            Text(
                text = relation.targetTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = OnScrimColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DetailBackgroundSection(background: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    ExpandableTextSection(
        title = stringResource(R.string.detail_background),
        text = background,
        collapsedMaxLines = 3,
        titleStyle = MaterialTheme.typography.titleMedium,
        expanded = expanded,
        onToggle = onToggle,
        modifier = modifier,
    )
}

@Composable
private fun DetailGallerySection(pictures: List<String>, onPictureClick: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        SectionHeader(title = stringResource(R.string.detail_gallery))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(AniArcSpacing.CardGutter),
        ) {
            itemsIndexed(
                items = pictures,
                key = { _, url -> "gallery_$url" },
            ) { index, url ->
                val interaction = remember { MutableInteractionSource() }
                val imageCd = stringResource(R.string.detail_gallery_image_cd, index + 1, pictures.size)
                Surface(
                    onClick = { onPictureClick(index) },
                    interactionSource = interaction,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(0.72f)
                        .expressiveSquish(interaction, 0.96f)
                        .semantics { contentDescription = imageCd },
                ) {
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaTagsSection(tags: List<MediaTag>, onOpenTag: (String) -> Unit, modifier: Modifier = Modifier) {
    val nonSpoilers = remember(tags) { tags.filterNot { it.isSpoiler } }
    val spoilers = remember(tags) { tags.filter { it.isSpoiler } }
    var showSpoilers by remember(tags) { mutableStateOf(false) }
    val visibleTags = if (showSpoilers) tags else nonSpoilers

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier,
    ) {
        SectionHeader(title = stringResource(R.string.detail_tags_heading))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            visibleTags.forEach { tag ->
                Surface(
                    onClick = { onOpenTag(tag.name) },
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (tag.isSpoiler) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        },
                    ),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = tag.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        if (tag.rank > 0) {
                            Text(
                                text = "${tag.rank}%",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            if (spoilers.isNotEmpty()) {
                Surface(
                    onClick = { showSpoilers = !showSpoilers },
                    shape = AniArcShapeTokens.Pill,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    ),
                    contentColor = MaterialTheme.colorScheme.primary,
                ) {
                    Text(
                        text = if (showSpoilers) {
                            stringResource(R.string.detail_tags_hide_spoilers)
                        } else {
                            stringResource(R.string.detail_tags_show_spoilers, spoilers.size)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
