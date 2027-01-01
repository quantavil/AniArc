package com.quantavil.aniarc.feature.home

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.repository.CachedHomeRail
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.NewsRepository
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

class HomeCatalogLoader @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val newsRepository: NewsRepository,
    private val detailExtrasRepository: DetailExtrasRepository,
) {
    internal suspend fun fetchGroupsStreaming(
        targetGroups: Set<HomeCatalogKey>,
        onGroupLoaded: suspend (HomeCatalogKey, Result<HomeCatalogGroupResult>) -> Unit,
    ) {
        if (targetGroups.isEmpty()) return
        val currentSeason = AnimeSeason.current()
        val requestNews = HomeCatalogKey.NEWS in targetGroups
        val mediaGroups = targetGroups - HomeCatalogKey.NEWS

        coroutineScope {
            // Launch NEWS immediately in parallel with hero/catalog groups when enabled for active provider.
            if (requestNews) {
                launch {
                    val result = runCatchingNonCancel {
                        newsRepository.fetchNews(limit = NEWS_LIMIT)
                    }.getOrElse { Result.failure(it) }
                        .map { articles -> HomeCatalogGroupResult.News(articles) }
                    onGroupLoaded(HomeCatalogKey.NEWS, result)
                }
            }

            if (mediaGroups.isEmpty()) return@coroutineScope

            // Prefer single batched query when active provider supports it (AniList).
            val batch = runCatchingNonCancel {
                mediaRepository.fetchHomeCatalogBatch(
                    groups = mediaGroups,
                    year = currentSeason.year,
                    season = currentSeason.season,
                    limit = RAIL_LIMIT,
                )
            }.getOrNull()

            if (batch != null) {
                batch.results.forEach { (group, result) ->
                    onGroupLoaded(group, result.map(HomeCatalogGroupResult::Media))
                }
                return@coroutineScope
            }

            // Priority order for non-batching providers (MAL): launch Hero-critical groups first.
            val orderedGroups = buildList {
                if (HomeCatalogKey.SEASONAL in mediaGroups) add(HomeCatalogKey.SEASONAL)
                if (HomeCatalogKey.UPCOMING in mediaGroups) add(HomeCatalogKey.UPCOMING)
                mediaGroups.forEach { group ->
                    if (group != HomeCatalogKey.SEASONAL && group != HomeCatalogKey.UPCOMING) {
                        add(group)
                    }
                }
            }

            orderedGroups.forEach { group ->
                launch {
                    val result = runCatchingNonCancel {
                        fetchSingleMediaGroup(group, currentSeason)
                    }.getOrElse { Result.failure(it) }
                        .map(HomeCatalogGroupResult::Media)
                    onGroupLoaded(group, result)
                }
            }
        }
    }

    private suspend fun fetchSingleMediaGroup(group: HomeCatalogKey, currentSeason: AnimeSeason): Result<List<MediaItem>> = when (group) {
        HomeCatalogKey.SEASONAL -> mediaRepository.fetchSeasonalAnime(currentSeason.year, currentSeason.season)

        HomeCatalogKey.AIRING -> mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.AIRING_RANKING)

        HomeCatalogKey.SUGGESTED_ANIME -> mediaRepository.fetchSuggestions(limit = SUGGESTIONS_LIMIT)

        HomeCatalogKey.UPCOMING -> mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.UPCOMING_RANKING)

        HomeCatalogKey.TOP_ANIME -> mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.ALL_RANKING)

        HomeCatalogKey.POPULAR_ANIME -> mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.POPULAR_RANKING)

        HomeCatalogKey.TOP_MANGA -> mediaRepository.fetchRankings(MediaType.MANGA, HomeViewModel.ALL_RANKING)

        HomeCatalogKey.POPULAR_MANGA -> mediaRepository.fetchRankings(MediaType.MANGA, HomeViewModel.POPULAR_RANKING)

        HomeCatalogKey.NEWS -> Result.success(emptyList())

        else -> {
            val spec = EXTRA_SPEC_BY_GROUP[group]
            if (spec != null) {
                mediaRepository.fetchRankings(spec.mediaType, spec.rankingType)
            } else {
                Result.success(emptyList())
            }
        }
    }

    internal suspend fun fetchVideos(mediaKey: String, externalIds: ExternalIds): Result<List<MediaVideo>> = runCatchingNonCancel {
        detailExtrasRepository.fetchVideos(
            mediaKey = MediaKey(mediaKey),
            externalIds = externalIds,
            mediaType = MediaType.ANIME,
        )
    }.getOrElse { Result.failure(it) }

    internal companion object {
        const val SUGGESTIONS_LIMIT = 20
        const val NEWS_LIMIT = 15

        val EXTRA_RANKING_SPECS: List<ExtraRankingSpec> = listOf(
            ExtraRankingSpec(HomeSection.TOP_TV_SERIES, HomeCatalogKey.TOP_TV_SERIES, MediaType.ANIME, HomeViewModel.TV_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MOVIES, HomeCatalogKey.TOP_MOVIES, MediaType.ANIME, HomeViewModel.MOVIE_RANKING),
            ExtraRankingSpec(HomeSection.TOP_OVAS, HomeCatalogKey.TOP_OVAS, MediaType.ANIME, HomeViewModel.OVA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_ONAS, HomeCatalogKey.TOP_ONAS, MediaType.ANIME, HomeViewModel.ONA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_SPECIALS, HomeCatalogKey.TOP_SPECIALS, MediaType.ANIME, HomeViewModel.SPECIAL_RANKING),
            ExtraRankingSpec(
                HomeSection.MOST_FAVORITED_ANIME,
                HomeCatalogKey.MOST_FAVORITED_ANIME,
                MediaType.ANIME,
                HomeViewModel.FAVORITE_RANKING,
            ),
            ExtraRankingSpec(HomeSection.TOP_ONESHOTS, HomeCatalogKey.TOP_ONESHOTS, MediaType.MANGA, HomeViewModel.ONESHOTS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_DOUJINSHI, HomeCatalogKey.TOP_DOUJINSHI, MediaType.MANGA, HomeViewModel.DOUJIN_RANKING),
            ExtraRankingSpec(
                HomeSection.TOP_LIGHT_NOVELS,
                HomeCatalogKey.TOP_LIGHT_NOVELS,
                MediaType.MANGA,
                HomeViewModel.LIGHTNOVELS_RANKING,
            ),
            ExtraRankingSpec(HomeSection.TOP_NOVELS, HomeCatalogKey.TOP_NOVELS, MediaType.MANGA, HomeViewModel.NOVELS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MANHWA, HomeCatalogKey.TOP_MANHWA, MediaType.MANGA, HomeViewModel.MANHWA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MANHUA, HomeCatalogKey.TOP_MANHUA, MediaType.MANGA, HomeViewModel.MANHUA_RANKING),
            ExtraRankingSpec(
                HomeSection.MOST_FAVORITED_MANGA,
                HomeCatalogKey.MOST_FAVORITED_MANGA,
                MediaType.MANGA,
                HomeViewModel.FAVORITE_RANKING,
            ),
        )

        private val EXTRA_SPEC_BY_GROUP: Map<HomeCatalogKey, ExtraRankingSpec> = EXTRA_RANKING_SPECS.associateBy { it.group }

        fun requiredGroupsFor(enabledSections: Set<HomeSection>): Set<HomeCatalogKey> = buildSet {
            if (HomeSection.THIS_SEASON in enabledSections || HomeSection.HERO in enabledSections) {
                add(HomeCatalogKey.SEASONAL)
            }
            if (HomeSection.AIRING_THIS_WEEK in enabledSections) {
                add(HomeCatalogKey.AIRING)
            }
            if (HomeSection.SUGGESTED_ANIME in enabledSections) add(HomeCatalogKey.SUGGESTED_ANIME)
            if (HomeSection.UPCOMING_ANIME in enabledSections || HomeSection.HERO in enabledSections) {
                add(HomeCatalogKey.UPCOMING)
            }
            if (HomeSection.TOP_ANIME in enabledSections) add(HomeCatalogKey.TOP_ANIME)
            if (HomeSection.POPULAR_ANIME in enabledSections) add(HomeCatalogKey.POPULAR_ANIME)
            if (HomeSection.TOP_MANGA in enabledSections) add(HomeCatalogKey.TOP_MANGA)
            if (HomeSection.POPULAR_MANGA in enabledSections) add(HomeCatalogKey.POPULAR_MANGA)
            if (HomeSection.NEWS in enabledSections) add(HomeCatalogKey.NEWS)
            EXTRA_RANKING_SPECS.forEach { spec ->
                if (spec.section in enabledSections) add(spec.group)
            }
        }

        fun mediaTypeForGroup(group: HomeCatalogKey): MediaType? = when (group) {
            HomeCatalogKey.NEWS -> null

            HomeCatalogKey.TOP_MANGA,
            HomeCatalogKey.POPULAR_MANGA,
            HomeCatalogKey.TOP_ONESHOTS,
            HomeCatalogKey.TOP_DOUJINSHI,
            HomeCatalogKey.TOP_LIGHT_NOVELS,
            HomeCatalogKey.TOP_NOVELS,
            HomeCatalogKey.TOP_MANHWA,
            HomeCatalogKey.TOP_MANHUA,
            HomeCatalogKey.MOST_FAVORITED_MANGA,
            -> MediaType.MANGA

            else -> MediaType.ANIME
        }

        fun applyGroupResult(current: HomeRemoteState, group: HomeCatalogKey, result: HomeCatalogGroupResult): HomeRemoteState =
            when (result) {
                is HomeCatalogGroupResult.News -> {
                    val articles = result.articles
                    if (articles.isEmpty()) current else current.copy(newsItems = articles, isOffline = false)
                }

                is HomeCatalogGroupResult.Media -> {
                    val items = result.items
                    if (items.isEmpty()) {
                        current.copy(isOffline = false)
                    } else {
                        patchMediaGroup(current.copy(isOffline = false), group, items)
                    }
                }
            }

        fun hydrateFromCache(cached: Map<HomeCatalogKey, CachedHomeRail>): HomeRemoteState {
            var state = HomeRemoteState()
            cached.forEach { (group, rail) ->
                state = if (group == HomeCatalogKey.NEWS) {
                    if (rail.newsItems.isNotEmpty()) state.copy(newsItems = rail.newsItems) else state
                } else {
                    if (rail.items.isNotEmpty()) patchMediaGroup(state, group, rail.items) else state
                }
            }
            val hasData = state.newsItems.isNotEmpty() ||
                state.seasonalAnime.isNotEmpty() ||
                state.airingAnime.isNotEmpty() ||
                state.upcomingAnime.isNotEmpty() ||
                state.topAnime.isNotEmpty() ||
                state.popularAnime.isNotEmpty() ||
                state.topManga.isNotEmpty() ||
                state.popularManga.isNotEmpty() ||
                state.extraRankings.isNotEmpty()
            return if (hasData) state.copy(isInitialized = true) else state
        }

        private fun patchMediaGroup(current: HomeRemoteState, group: HomeCatalogKey, items: List<MediaItem>): HomeRemoteState =
            when (group) {
                HomeCatalogKey.SEASONAL -> current.copy(seasonalAnime = items)

                HomeCatalogKey.AIRING -> current.copy(airingAnime = items)

                HomeCatalogKey.SUGGESTED_ANIME -> current.copy(suggestedAnime = items)

                HomeCatalogKey.UPCOMING -> current.copy(upcomingAnime = items)

                HomeCatalogKey.TOP_ANIME -> current.copy(topAnime = items)

                HomeCatalogKey.POPULAR_ANIME -> current.copy(popularAnime = items)

                HomeCatalogKey.TOP_MANGA -> current.copy(topManga = items)

                HomeCatalogKey.POPULAR_MANGA -> current.copy(popularManga = items)

                HomeCatalogKey.NEWS -> current

                else -> {
                    val spec = EXTRA_SPEC_BY_GROUP[group] ?: return current
                    current.copy(extraRankings = current.extraRankings + (spec.section to items))
                }
            }

        fun missingEnrichmentIdsForItems(
            items: List<MediaItem>,
            knownEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
            mediaType: MediaType,
            limit: Int,
        ): List<Int> = items
            .asSequence()
            .filter { it.mediaType == mediaType && it.malId > 0 }
            .filter { (it.mediaKey to mediaType) !in knownEnrichments }
            .map { it.malId }
            .distinct()
            .take(limit)
            .toList()
    }
}
