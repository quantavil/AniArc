package com.quantavil.aniarc.feature.home

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.NewsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject

class HomeCatalogLoader @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val newsRepository: NewsRepository,
    private val detailExtrasRepository: DetailExtrasRepository,
) {
    private fun <T> CoroutineScope.asyncIfRequested(enabled: Boolean, block: suspend () -> Result<T>): Deferred<Result<T>>? = if (enabled) {
        async { runCatchingNonCancel { block() }.getOrElse { Result.failure(it) } }
    } else {
        null
    }

    internal suspend fun fetchGroups(targetGroups: Set<HomeCatalogGroup>): CatalogFetchBundle {
        val currentSeason = AnimeSeason.current()
        return coroutineScope {
            val seasonalDeferred = asyncIfRequested(HomeCatalogGroup.SEASONAL in targetGroups) {
                mediaRepository.fetchSeasonalAnime(currentSeason.year, currentSeason.season)
            }
            val airingDeferred = asyncIfRequested(HomeCatalogGroup.AIRING in targetGroups) {
                mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.AIRING_RANKING)
            }
            val suggestedAnimeDeferred = asyncIfRequested(HomeCatalogGroup.SUGGESTED_ANIME in targetGroups) {
                mediaRepository.fetchSuggestions(limit = SUGGESTIONS_LIMIT)
            }
            val upcomingDeferred = asyncIfRequested(HomeCatalogGroup.UPCOMING in targetGroups) {
                mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.UPCOMING_RANKING)
            }
            val topAnimeDeferred = asyncIfRequested(HomeCatalogGroup.TOP_ANIME in targetGroups) {
                mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.ALL_RANKING)
            }
            val popularAnimeDeferred = asyncIfRequested(HomeCatalogGroup.POPULAR_ANIME in targetGroups) {
                mediaRepository.fetchRankings(MediaType.ANIME, HomeViewModel.POPULAR_RANKING)
            }
            val topMangaDeferred = asyncIfRequested(HomeCatalogGroup.TOP_MANGA in targetGroups) {
                mediaRepository.fetchRankings(MediaType.MANGA, HomeViewModel.ALL_RANKING)
            }
            val popularMangaDeferred = asyncIfRequested(HomeCatalogGroup.POPULAR_MANGA in targetGroups) {
                mediaRepository.fetchRankings(MediaType.MANGA, HomeViewModel.POPULAR_RANKING)
            }
            val extraSpecsToFetch = EXTRA_RANKING_SPECS.filter { it.group in targetGroups }
            val extraDeferreds = extraSpecsToFetch.map { spec ->
                spec to async {
                    runCatchingNonCancel {
                        if (spec.section == HomeSection.TOP_ONAS) {
                            detailExtrasRepository.fetchTopOna(limit = RAIL_LIMIT).onSuccess { items ->
                                mediaRepository.upsertMediaItems(items)
                            }
                        } else {
                            mediaRepository.fetchRankings(spec.mediaType, spec.rankingType)
                        }
                    }.getOrElse { Result.failure(it) }
                }
            }
            val newsDeferred = asyncIfRequested(HomeCatalogGroup.NEWS in targetGroups) {
                newsRepository.fetchNews(limit = NEWS_LIMIT)
            }
            CatalogFetchBundle(
                seasonal = seasonalDeferred?.await(),
                airing = airingDeferred?.await(),
                suggestedAnime = suggestedAnimeDeferred?.await(),
                upcoming = upcomingDeferred?.await(),
                topAnime = topAnimeDeferred?.await(),
                popularAnime = popularAnimeDeferred?.await(),
                topManga = topMangaDeferred?.await(),
                popularManga = popularMangaDeferred?.await(),
                news = newsDeferred?.await(),
                extraRankings = extraDeferreds.map { (spec, deferred) ->
                    spec to deferred.await()
                },
            )
        }
    }

    internal suspend fun fetchVideos(malId: Int): Result<List<MediaVideo>> = runCatchingNonCancel {
        detailExtrasRepository.fetchVideos(malId = malId, mediaType = MediaType.ANIME)
    }.getOrElse { Result.failure(it) }

    internal companion object {
        const val SUGGESTIONS_LIMIT = 20
        const val NEWS_LIMIT = 15

        val EXTRA_RANKING_SPECS: List<ExtraRankingSpec> = listOf(
            ExtraRankingSpec(HomeSection.TOP_TV_SERIES, HomeCatalogGroup.TOP_TV_SERIES, MediaType.ANIME, HomeViewModel.TV_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MOVIES, HomeCatalogGroup.TOP_MOVIES, MediaType.ANIME, HomeViewModel.MOVIE_RANKING),
            ExtraRankingSpec(HomeSection.TOP_OVAS, HomeCatalogGroup.TOP_OVAS, MediaType.ANIME, HomeViewModel.OVA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_ONAS, HomeCatalogGroup.TOP_ONAS, MediaType.ANIME, HomeViewModel.ONA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_SPECIALS, HomeCatalogGroup.TOP_SPECIALS, MediaType.ANIME, HomeViewModel.SPECIAL_RANKING),
            ExtraRankingSpec(
                HomeSection.MOST_FAVORITED_ANIME,
                HomeCatalogGroup.MOST_FAVORITED_ANIME,
                MediaType.ANIME,
                HomeViewModel.FAVORITE_RANKING,
            ),
            ExtraRankingSpec(HomeSection.TOP_ONESHOTS, HomeCatalogGroup.TOP_ONESHOTS, MediaType.MANGA, HomeViewModel.ONESHOTS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_DOUJINSHI, HomeCatalogGroup.TOP_DOUJINSHI, MediaType.MANGA, HomeViewModel.DOUJIN_RANKING),
            ExtraRankingSpec(
                HomeSection.TOP_LIGHT_NOVELS,
                HomeCatalogGroup.TOP_LIGHT_NOVELS,
                MediaType.MANGA,
                HomeViewModel.LIGHTNOVELS_RANKING,
            ),
            ExtraRankingSpec(HomeSection.TOP_NOVELS, HomeCatalogGroup.TOP_NOVELS, MediaType.MANGA, HomeViewModel.NOVELS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MANHWA, HomeCatalogGroup.TOP_MANHWA, MediaType.MANGA, HomeViewModel.MANHWA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MANHUA, HomeCatalogGroup.TOP_MANHUA, MediaType.MANGA, HomeViewModel.MANHUA_RANKING),
            ExtraRankingSpec(
                HomeSection.MOST_FAVORITED_MANGA,
                HomeCatalogGroup.MOST_FAVORITED_MANGA,
                MediaType.MANGA,
                HomeViewModel.FAVORITE_RANKING,
            ),
        )

        fun requiredGroupsFor(enabledSections: Set<HomeSection>): Set<HomeCatalogGroup> = buildSet {
            if (HomeSection.THIS_SEASON in enabledSections || HomeSection.HERO in enabledSections) {
                add(HomeCatalogGroup.SEASONAL)
            }
            if (HomeSection.AIRING_THIS_WEEK in enabledSections) {
                add(HomeCatalogGroup.AIRING)
            }
            if (HomeSection.SUGGESTED_ANIME in enabledSections) add(HomeCatalogGroup.SUGGESTED_ANIME)
            if (HomeSection.UPCOMING_ANIME in enabledSections || HomeSection.HERO in enabledSections) {
                add(HomeCatalogGroup.UPCOMING)
            }
            if (HomeSection.TOP_ANIME in enabledSections) add(HomeCatalogGroup.TOP_ANIME)
            if (HomeSection.POPULAR_ANIME in enabledSections) add(HomeCatalogGroup.POPULAR_ANIME)
            if (HomeSection.TOP_MANGA in enabledSections) add(HomeCatalogGroup.TOP_MANGA)
            if (HomeSection.POPULAR_MANGA in enabledSections) add(HomeCatalogGroup.POPULAR_MANGA)
            if (HomeSection.NEWS in enabledSections) add(HomeCatalogGroup.NEWS)
            EXTRA_RANKING_SPECS.forEach { spec ->
                if (spec.section in enabledSections) add(spec.group)
            }
        }

        fun collectSucceededGroups(bundle: CatalogFetchBundle): Set<HomeCatalogGroup> = buildSet {
            if (bundle.seasonal?.isSuccess == true) add(HomeCatalogGroup.SEASONAL)
            if (bundle.airing?.isSuccess == true) add(HomeCatalogGroup.AIRING)
            if (bundle.suggestedAnime?.isSuccess == true) add(HomeCatalogGroup.SUGGESTED_ANIME)
            if (bundle.upcoming?.isSuccess == true) add(HomeCatalogGroup.UPCOMING)
            if (bundle.topAnime?.isSuccess == true) add(HomeCatalogGroup.TOP_ANIME)
            if (bundle.popularAnime?.isSuccess == true) add(HomeCatalogGroup.POPULAR_ANIME)
            if (bundle.topManga?.isSuccess == true) add(HomeCatalogGroup.TOP_MANGA)
            if (bundle.popularManga?.isSuccess == true) add(HomeCatalogGroup.POPULAR_MANGA)
            if (bundle.news?.isSuccess == true) add(HomeCatalogGroup.NEWS)
            bundle.extraRankings.forEach { (spec, result) ->
                if (result.isSuccess) add(spec.group)
            }
        }

        fun mergeCatalogBundle(current: HomeRemoteState, bundle: CatalogFetchBundle, markOfflineOnFailure: Boolean): HomeRemoteState {
            val results = listOfNotNull(
                bundle.seasonal,
                bundle.airing,
                bundle.suggestedAnime,
                bundle.upcoming,
                bundle.topAnime,
                bundle.popularAnime,
                bundle.topManga,
                bundle.popularManga,
                bundle.news,
            ) + bundle.extraRankings.map { it.second }
            val anySuccess = results.any { it.isSuccess }
            val allFailed = results.isNotEmpty() && results.all { it.isFailure }

            val mergedExtraRankings = if (bundle.extraRankings.isEmpty()) {
                current.extraRankings
            } else {
                current.extraRankings.toMutableMap().apply {
                    bundle.extraRankings.forEach { (spec, result) ->
                        result.getOrNull()?.takeIf { it.isNotEmpty() }?.let { items ->
                            put(spec.section, items)
                        }
                    }
                }
            }

            return current.copy(
                newsItems = bundle.news?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.newsItems,
                seasonalAnime = bundle.seasonal?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.seasonalAnime,
                airingAnime = bundle.airing?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.airingAnime,
                suggestedAnime = bundle.suggestedAnime?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.suggestedAnime,
                upcomingAnime = bundle.upcoming?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.upcomingAnime,
                topAnime = bundle.topAnime?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.topAnime,
                popularAnime = bundle.popularAnime?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.popularAnime,
                topManga = bundle.topManga?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.topManga,
                popularManga = bundle.popularManga?.getOrNull()?.takeIf { it.isNotEmpty() } ?: current.popularManga,
                extraRankings = mergedExtraRankings,
                isOffline = when {
                    anySuccess -> false
                    markOfflineOnFailure && allFailed -> true
                    else -> current.isOffline
                },
            )
        }

        fun missingEnrichmentIds(
            bundle: CatalogFetchBundle,
            knownEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
            mediaType: MediaType,
            limit: Int,
        ): List<Int> = buildList<MediaItem> {
            if (mediaType == MediaType.ANIME) {
                bundle.seasonal?.getOrNull()?.let(::addAll)
                bundle.upcoming?.getOrNull()?.let(::addAll)
                bundle.airing?.getOrNull()?.let(::addAll)
                bundle.suggestedAnime?.getOrNull()?.let(::addAll)
                bundle.topAnime?.getOrNull()?.let(::addAll)
                bundle.popularAnime?.getOrNull()?.let(::addAll)
            } else {
                bundle.topManga?.getOrNull()?.let(::addAll)
                bundle.popularManga?.getOrNull()?.let(::addAll)
            }
            bundle.extraRankings.forEach { (spec, result) ->
                if (spec.mediaType == mediaType) {
                    result.getOrNull()?.let(::addAll)
                }
            }
        }
            .asSequence()
            .filter { it.malId > 0 }
            .filter { (it.mediaKey to mediaType) !in knownEnrichments }
            .map { it.malId }
            .distinct()
            .take(limit)
            .toList()
    }
}
