package com.quantavil.aniarc.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.formatCompactCount
import com.quantavil.aniarc.core.designsystem.components.MediaPosterCard
import com.quantavil.aniarc.core.designsystem.components.SectionHeader
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.pressScale
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import java.util.Locale

internal val RAIL_CARD_WIDTH = 132.dp
internal val NEWS_CARD_WIDTH = 288.dp
internal val LANDSCAPE_CARD_WIDTH = 286.dp
internal val NEWS_CARD_SHAPE = RoundedCornerShape(20.dp)

internal fun mediaKey(malId: Int, mediaType: MediaType): Long = (malId.toLong() shl 1) or if (mediaType == MediaType.MANGA) 1L else 0L

@Immutable
internal class EnrichmentLookup(
    private val byKey: Map<Long, AiringEnrichment>,
) {
    operator fun get(malId: Int, mediaType: MediaType): AiringEnrichment? = byKey[mediaKey(malId, mediaType)]

    companion object {
        fun fromPairMap(map: Map<Pair<Int, MediaType>, AiringEnrichment>): EnrichmentLookup {
            if (map.isEmpty()) return EnrichmentLookup(emptyMap())
            val packed = HashMap<Long, AiringEnrichment>(map.size)
            for ((key, value) in map) {
                packed[mediaKey(key.first, key.second)] = value
            }
            return EnrichmentLookup(packed)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun NewsBannerCard(
    article: NewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val openArticleLabel = stringResource(R.string.home_cd_open_article)
    val metaLine = remember(article.source, article.publishedAt) {
        listOfNotNull(
            article.source.takeIf { it.isNotBlank() },
            article.publishedAt?.takeIf { it.isNotBlank() },
        ).joinToString("  ·  ")
    }
    val placeholderStart = MaterialTheme.colorScheme.primaryContainer
    val placeholderEnd = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        shape = NEWS_CARD_SHAPE,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier
            .pressScale(interactionSource, targetScale = 0.97f)
            .clip(NEWS_CARD_SHAPE)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = openArticleLabel,
                onClick = onClick,
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .drawWithCache {
                        val gradient = Brush.linearGradient(
                            colors = listOf(placeholderStart, placeholderEnd),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        )
                        onDrawBehind { drawRect(brush = gradient) }
                    },
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    val context = LocalContext.current
                    val imageRequest = remember(context, article.imageUrl) {
                        ImageRequest.Builder(context)
                            .data(article.imageUrl)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Newspaper,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(40.dp),
                    )
                }

                if (article.category.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(AniArcShapeTokens.Pill)
                            .background(HeroScrimEnd.copy(alpha = 0.78f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = article.category.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OnScrimColor,
                            maxLines = 1,
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp),
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (article.summary.isNotBlank()) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (metaLine.isNotEmpty()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun NewsRailSkeleton(
    modifier: Modifier = Modifier,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
        modifier = modifier,
    ) {
        items(
            count = 2,
            contentType = { "news_skeleton" },
        ) {
            Surface(
                shape = NEWS_CARD_SHAPE,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .width(NEWS_CARD_WIDTH)
                    .clearAndSetSemantics { },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SkeletonBox(
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(14.dp),
                        )
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.66f)
                                .height(12.dp),
                        )
                        SkeletonBox(
                            shape = AniArcShapeTokens.Chip,
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(10.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean read-only discovery poster card: artwork with optional score pill top-left and
 * quiet library status dot top-right, title + compact format/year metadata beneath.
 * Zero mutation actions or progress bars.
 */
@Composable
internal fun DiscoveryPosterCard(
    media: MediaItem,
    title: String,
    posterUrl: String?,
    coverAccentHex: Int?,
    libraryStatus: ListStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metaLine = remember(media.format, media.releaseYear) {
        buildList {
            media.format.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
            media.releaseYear?.let { add(it.toString()) }
        }.joinToString("  ·  ").ifBlank { null }
    }

    MediaPosterCard(
        malId = media.malId,
        title = title,
        posterUrl = posterUrl,
        coverAccentHex = coverAccentHex,
        mediaType = media.mediaType,
        meanScore = media.meanScore,
        showTitle = true,
        showTrackingOverlay = false,
        showScoreBadge = true,
        metaLine = metaLine,
        libraryStatusDot = libraryStatus,
        cornerRadius = 16.dp,
        onClick = onClick,
        modifier = modifier,
    )
}

internal fun formatAiringMeta(media: MediaItem): String? = buildList {
    media.format.takeIf { it.isNotBlank() }?.let { add(it.uppercase(Locale.US)) }
    media.memberCount?.takeIf { it > 0 }?.let { add(formatCompactCount(it)) }
}.joinToString("  ·  ").ifBlank { null }

internal data class ExtraRankingRailMeta(
    val titleRes: Int,
    val subtitleRes: Int,
    val mediaType: MediaType,
    val rankingType: String,
)

internal fun extraRankingRailMeta(section: HomeSection): ExtraRankingRailMeta? = when (section) {
    HomeSection.TOP_TV_SERIES -> ExtraRankingRailMeta(
        R.string.home_top_tv_title,
        R.string.home_top_tv_subtitle,
        MediaType.ANIME,
        HomeViewModel.TV_RANKING,
    )

    HomeSection.TOP_MOVIES -> ExtraRankingRailMeta(
        R.string.home_top_movies_title,
        R.string.home_top_movies_subtitle,
        MediaType.ANIME,
        HomeViewModel.MOVIE_RANKING,
    )

    HomeSection.TOP_OVAS -> ExtraRankingRailMeta(
        R.string.home_top_ovas_title,
        R.string.home_top_ovas_subtitle,
        MediaType.ANIME,
        HomeViewModel.OVA_RANKING,
    )

    HomeSection.TOP_ONAS -> ExtraRankingRailMeta(
        R.string.home_top_onas_title,
        R.string.home_top_onas_subtitle,
        MediaType.ANIME,
        HomeViewModel.ONA_RANKING,
    )

    HomeSection.TOP_SPECIALS -> ExtraRankingRailMeta(
        R.string.home_top_specials_title,
        R.string.home_top_specials_subtitle,
        MediaType.ANIME,
        HomeViewModel.SPECIAL_RANKING,
    )

    HomeSection.MOST_FAVORITED_ANIME -> ExtraRankingRailMeta(
        R.string.home_favorited_anime_title,
        R.string.home_favorited_anime_subtitle,
        MediaType.ANIME,
        HomeViewModel.FAVORITE_RANKING,
    )

    HomeSection.TOP_ONESHOTS -> ExtraRankingRailMeta(
        R.string.home_top_oneshots_title,
        R.string.home_top_oneshots_subtitle,
        MediaType.MANGA,
        HomeViewModel.ONESHOTS_RANKING,
    )

    HomeSection.TOP_DOUJINSHI -> ExtraRankingRailMeta(
        R.string.home_top_doujinshi_title,
        R.string.home_top_doujinshi_subtitle,
        MediaType.MANGA,
        HomeViewModel.DOUJIN_RANKING,
    )

    HomeSection.TOP_LIGHT_NOVELS -> ExtraRankingRailMeta(
        R.string.home_top_light_novels_title,
        R.string.home_top_light_novels_subtitle,
        MediaType.MANGA,
        HomeViewModel.LIGHTNOVELS_RANKING,
    )

    HomeSection.TOP_NOVELS -> ExtraRankingRailMeta(
        R.string.home_top_novels_title,
        R.string.home_top_novels_subtitle,
        MediaType.MANGA,
        HomeViewModel.NOVELS_RANKING,
    )

    HomeSection.TOP_MANHWA -> ExtraRankingRailMeta(
        R.string.home_top_manhwa_title,
        R.string.home_top_manhwa_subtitle,
        MediaType.MANGA,
        HomeViewModel.MANHWA_RANKING,
    )

    HomeSection.TOP_MANHUA -> ExtraRankingRailMeta(
        R.string.home_top_manhua_title,
        R.string.home_top_manhua_subtitle,
        MediaType.MANGA,
        HomeViewModel.MANHUA_RANKING,
    )

    HomeSection.MOST_FAVORITED_MANGA -> ExtraRankingRailMeta(
        R.string.home_favorited_manga_title,
        R.string.home_favorited_manga_subtitle,
        MediaType.MANGA,
        HomeViewModel.FAVORITE_RANKING,
    )

    else -> null
}

@Composable
internal fun HomePosterRail(
    keyPrefix: String,
    title: String,
    subtitle: String,
    items: List<MediaItem>,
    mediaType: MediaType,
    titleLanguage: TitleLanguage,
    enrichmentLookup: EnrichmentLookup,
    entriesById: Map<Int, UserEntry>,
    topPadding: Dp,
    onActionClick: (() -> Unit)?,
    onOpenDetail: (Int, MediaType) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(top = topPadding),
    ) {
        SectionHeader(
            title = title,
            subtitle = subtitle,
            onActionClick = onActionClick,
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = AniArcSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { "${keyPrefix}_${it.malId}" },
                contentType = { "poster_card" },
            ) { media ->
                val enrichment = enrichmentLookup[media.malId, mediaType]
                val entry = entriesById[media.malId]
                DiscoveryPosterCard(
                    media = media,
                    title = media.displayTitle(titleLanguage),
                    posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                    coverAccentHex = enrichment?.coverAccentHex,
                    libraryStatus = entry?.status,
                    onClick = { onOpenDetail(media.malId, mediaType) },
                    modifier = Modifier.width(RAIL_CARD_WIDTH),
                )
            }
        }
    }
}
