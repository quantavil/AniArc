package com.quantavil.aniarc.feature.home

import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import java.util.Locale

internal const val MAX_HERO_ITEMS = 6
internal const val RAIL_LIMIT = 18

internal fun computeEnabledSections(prefs: AppPreferences): Set<HomeSection> = HomeSection.entries.filter { prefs.isHomeSectionEnabled(it) }.toSet()

internal fun buildHomeMediaSnapshot(
    library: List<LibraryItem>,
    allEnrichments: Map<Pair<Int, MediaType>, AiringEnrichment>,
    nowSec: Long = System.currentTimeMillis() / 1_000L,
): HomeMediaSnapshot {
    val animeEntries = HashMap<Int, UserEntry>()
    val mangaEntries = HashMap<Int, UserEntry>()
    val airingCandidates = mutableListOf<LibraryItem>()
    for (item in library) {
        if (item.media.mediaType == MediaType.ANIME) {
            animeEntries[item.media.malId] = item.entry
            if (item.media.airingStatus == "currently_airing" ||
                (item.enrichment?.nextAiringAtEpochSec ?: 0L) > nowSec
            ) {
                airingCandidates.add(item)
            }
        } else {
            mangaEntries[item.media.malId] = item.entry
        }
    }
    val airingItems = airingCandidates
        .sortedWith(
            compareBy<LibraryItem> {
                when (it.entry.status) {
                    ListStatus.CURRENT -> 0
                    ListStatus.PLANNING -> 1
                    else -> 2
                }
            }.thenBy {
                val airingAt = it.enrichment?.nextAiringAtEpochSec
                if (airingAt != null && airingAt > nowSec) 0 else 1
            }.thenBy {
                val airingAt = it.enrichment?.nextAiringAtEpochSec
                if (airingAt != null && airingAt > nowSec) airingAt else Long.MAX_VALUE
            },
        )
        .take(RAIL_LIMIT)

    return HomeMediaSnapshot(
        libraryItems = library,
        airingItems = airingItems,
        animeEntries = animeEntries,
        mangaEntries = mangaEntries,
        allEnrichments = allEnrichments,
    )
}

internal fun buildHomeUiState(
    prefs: AppPreferences,
    pendingCount: Int,
    remote: HomeRemoteState,
    snapshot: HomeMediaSnapshot,
    trailerState: HomeTrailerState,
    nowSec: Long = System.currentTimeMillis() / 1_000L,
): HomeUiState {
    val titleLang = prefs.titleLanguage
    val enabledSections = computeEnabledSections(prefs)
    val sectionOrder = prefs.resolvedHomeSectionOrder()
    val libraryByKey = snapshot.libraryItems.associateBy { it.media.malId to it.media.mediaType }

    val topSeasonal = remote.seasonalAnime.ifEmpty {
        snapshot.libraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.ANIME }
            .map { it.media }
            .sortedByDescending { it.meanScore ?: 0f }
            .take(RAIL_LIMIT)
            .toList()
    }

    val airingCatalog = remote.airingAnime
        .ifEmpty { snapshot.airingItems.map { it.media } }
        .sortedWith(
            compareBy<MediaItem> { media ->
                val nextAiring = snapshot.allEnrichments[media.malId to MediaType.ANIME]?.nextAiringAtEpochSec
                if (nextAiring != null && nextAiring > nowSec) 0 else 1
            }.thenBy { media ->
                val nextAiring = snapshot.allEnrichments[media.malId to MediaType.ANIME]?.nextAiringAtEpochSec
                if (nextAiring != null && nextAiring > nowSec) nextAiring else Long.MAX_VALUE
            },
        )

    val upcomingAnime = remote.upcomingAnime.ifEmpty {
        snapshot.libraryItems
            .asSequence()
            .filter {
                it.media.mediaType == MediaType.ANIME &&
                    (it.media.airingStatus == "not_yet_aired" || it.entry.status == ListStatus.PLANNING)
            }
            .map { it.media }
            .sortedByDescending { it.meanScore ?: 0f }
            .take(RAIL_LIMIT)
            .toList()
    }

    val topAnime = remote.topAnime.ifEmpty {
        snapshot.libraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.ANIME }
            .map { it.media }
            .sortedWith(
                compareBy<MediaItem> { it.rank ?: Int.MAX_VALUE }
                    .thenByDescending { it.meanScore ?: 0f },
            )
            .take(RAIL_LIMIT)
            .toList()
    }

    val popularAnime = remote.popularAnime.ifEmpty {
        snapshot.libraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.ANIME }
            .map { it.media }
            .sortedWith(
                compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                    .thenByDescending { it.meanScore ?: 0f },
            )
            .take(RAIL_LIMIT)
            .toList()
    }

    val topManga = remote.topManga.ifEmpty {
        snapshot.libraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.MANGA }
            .map { it.media }
            .sortedWith(
                compareBy<MediaItem> { it.rank ?: Int.MAX_VALUE }
                    .thenByDescending { it.meanScore ?: 0f },
            )
            .take(RAIL_LIMIT)
            .toList()
    }

    val popularManga = remote.popularManga.ifEmpty {
        snapshot.libraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.MANGA }
            .map { it.media }
            .sortedWith(
                compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                    .thenByDescending { it.meanScore ?: 0f },
            )
            .take(RAIL_LIMIT)
            .toList()
    }

    val newsItems = remote.newsItems
    val heroItems = if (HomeSection.HERO in enabledSections) {
        buildHeroItems(
            airingAnime = airingCatalog,
            upcomingAnime = upcomingAnime,
            seasonalFallback = topSeasonal,
            libraryByKey = libraryByKey,
            allEnrichments = snapshot.allEnrichments,
            trailerInfoByMalId = trailerState.cache,
            titleLanguage = titleLang,
        )
    } else {
        emptyList()
    }

    val currentAnimeItems = snapshot.libraryItems
        .asSequence()
        .filter { it.media.mediaType == MediaType.ANIME && it.entry.status == ListStatus.CURRENT }
        .sortedByDescending { it.entry.updatedAtEpochMs }
        .toList()

    val planningItems = snapshot.libraryItems
        .asSequence()
        .filter { it.entry.status == ListStatus.PLANNING }
        .sortedByDescending { it.entry.updatedAtEpochMs }
        .toList()

    val stillCold = enabledSections.isNotEmpty() &&
        !remote.isInitialized &&
        snapshot.libraryItems.isEmpty() &&
        remote.seasonalAnime.isEmpty() &&
        remote.airingAnime.isEmpty() &&
        newsItems.isEmpty()

    return HomeUiState(
        isLoading = stillCold,
        isRefreshing = remote.isRefreshing,
        isOffline = remote.isOffline,
        pendingSyncCount = pendingCount,
        titleLanguage = titleLang,
        enabledSections = enabledSections.toImmutableSet(),
        sectionOrder = sectionOrder.toImmutableList(),
        heroItems = heroItems.toImmutableList(),
        newsItems = newsItems.toImmutableList(),
        airingCatalogItems = airingCatalog.toImmutableList(),
        suggestedAnimeItems = remote.suggestedAnime.toImmutableList(),
        topSeasonalItems = topSeasonal.toImmutableList(),
        upcomingAnimeItems = upcomingAnime.toImmutableList(),
        topAnimeItems = topAnime.toImmutableList(),
        popularAnimeItems = popularAnime.toImmutableList(),
        topMangaItems = topManga.toImmutableList(),
        popularMangaItems = popularManga.toImmutableList(),
        extraRankingItems = remote.extraRankings.mapValues { (_, list) -> list.toImmutableList() }.toImmutableMap(),
        currentAnimeItems = currentAnimeItems.toImmutableList(),
        planningItems = planningItems.toImmutableList(),
        entriesByAnimeId = snapshot.animeEntries.toImmutableMap(),
        entriesByMangaId = snapshot.mangaEntries.toImmutableMap(),
        enrichmentsByKey = snapshot.allEnrichments.toImmutableMap(),
        loadingTrailerMalId = trailerState.loadingMalId,
        username = prefs.username,
        avatarUrl = prefs.avatarUrl,
    )
}

internal fun selectHeroCandidates(
    airingAnime: List<MediaItem>,
    upcomingAnime: List<MediaItem>,
    seasonalFallback: List<MediaItem> = emptyList(),
): List<MediaItem> {
    val candidates = mutableListOf<MediaItem>()
    val seen = HashSet<Pair<Int, MediaType>>()

    fun addCandidate(media: MediaItem) {
        val key = media.malId to media.mediaType
        if (seen.add(key)) {
            candidates.add(media)
        }
    }

    // Interleave Top Airing + Top Upcoming so the hero stays fresh and independent of user data.
    val maxLen = maxOf(airingAnime.size, upcomingAnime.size)
    for (i in 0 until maxLen) {
        airingAnime.getOrNull(i)?.let(::addCandidate)
        upcomingAnime.getOrNull(i)?.let(::addCandidate)
        if (candidates.size >= MAX_HERO_ITEMS) return candidates.take(MAX_HERO_ITEMS)
    }

    seasonalFallback.forEach { media ->
        addCandidate(media)
        if (candidates.size >= MAX_HERO_ITEMS) return candidates.take(MAX_HERO_ITEMS)
    }

    return candidates.take(MAX_HERO_ITEMS)
}

internal fun buildHeroItems(
    airingAnime: List<MediaItem>,
    upcomingAnime: List<MediaItem>,
    seasonalFallback: List<MediaItem> = emptyList(),
    libraryByKey: Map<Pair<Int, MediaType>, LibraryItem>,
    allEnrichments: Map<Pair<Int, MediaType>, AiringEnrichment>,
    trailerInfoByMalId: Map<Int, HeroTrailerInfo>,
    titleLanguage: TitleLanguage,
): List<HeroBannerItem> = selectHeroCandidates(
    airingAnime = airingAnime,
    upcomingAnime = upcomingAnime,
    seasonalFallback = seasonalFallback,
).map { media ->
    val libraryMatch = libraryByKey[media.malId to media.mediaType]
    val enrichment = libraryMatch?.enrichment ?: allEnrichments[media.malId to media.mediaType]
    val entry = libraryMatch?.entry
    val trailer = trailerInfoByMalId[media.malId]
    HeroBannerItem(
        malId = media.malId,
        mediaType = media.mediaType,
        title = media.displayTitle(titleLanguage),
        bannerUrl = enrichment?.bannerUrl,
        posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
        coverAccentHex = enrichment?.coverAccentHex,
        meanScore = media.meanScore,
        format = media.format.takeIf { it.isNotBlank() },
        seasonLabel = formatSeasonLabel(media.season, media.releaseYear),
        nextEpisodeNumber = enrichment?.nextEpisodeNumber,
        nextAiringAtEpochSec = enrichment?.nextAiringAtEpochSec,
        status = entry?.status,
        progress = entry?.progress ?: 0,
        totalUnits = media.totalUnits,
        trailerYoutubeId = trailer?.youtubeId,
        trailerUrl = trailer?.watchUrl,
    )
}

internal fun preferredTrailerUrl(youtubeId: String?, watchUrl: String?): String? {
    val cleanId = youtubeId?.trim()?.takeIf { it.isNotEmpty() }
    if (cleanId != null) {
        return "https://www.youtube.com/watch?v=$cleanId"
    }
    return watchUrl?.trim()?.takeIf { it.isNotEmpty() }
}

internal fun extractTrailerInfo(videos: List<MediaVideo>): HeroTrailerInfo {
    val preferredWithId = videos.firstOrNull {
        it.kind.equals("Trailer", ignoreCase = true) && !it.youtubeId.isNullOrBlank()
    } ?: videos.firstOrNull { !it.youtubeId.isNullOrBlank() }

    val fallbackWithUrl = preferredWithId
        ?: videos.firstOrNull {
            it.kind.equals("Trailer", ignoreCase = true) && !it.watchUrl.isNullOrBlank()
        }
        ?: videos.firstOrNull { !it.watchUrl.isNullOrBlank() }

    return HeroTrailerInfo(
        youtubeId = preferredWithId?.youtubeId?.takeIf { it.isNotBlank() },
        watchUrl = fallbackWithUrl?.watchUrl?.takeIf { it.isNotBlank() },
    )
}

internal fun formatSeasonLabel(season: String?, year: Int?): String? {
    val cleanSeason = season?.trim()?.takeIf { it.isNotEmpty() }
        ?.replaceFirstChar { it.titlecase(Locale.US) }
    return when {
        cleanSeason != null && year != null -> "$cleanSeason $year"
        cleanSeason != null -> cleanSeason
        year != null -> year.toString()
        else -> null
    }
}
