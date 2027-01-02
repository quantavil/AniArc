package com.quantavil.aniarc.feature.home

import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.isSupportedOn
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import java.util.Locale

internal const val MAX_HERO_ITEMS = 6
internal const val RAIL_LIMIT = 18
private val ALLOWED_HERO_FORMATS = setOf("tv", "movie")

internal fun computeEnabledSections(prefs: AppPreferences): Set<HomeSection> = HomeSection.entries.filter { section ->
    prefs.isHomeSectionEnabled(section) && section.isSupportedOn(prefs.activeTracker)
}.toSet()

internal fun buildHomeMediaSnapshot(
    library: List<LibraryItem>,
    allEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
    nowSec: Long = System.currentTimeMillis() / 1_000L,
): HomeMediaSnapshot {
    val animeEntries = HashMap<String, UserEntry>()
    val mangaEntries = HashMap<String, UserEntry>()
    val airingCandidates = mutableListOf<LibraryItem>()
    for (item in library) {
        collectLibrarySnapshotItem(item, nowSec, animeEntries, mangaEntries, airingCandidates)
    }
    val airingItems = airingCandidates
        .sortedWith(airingCandidateComparator(nowSec))
        .take(RAIL_LIMIT)

    return HomeMediaSnapshot(
        libraryItems = library,
        airingItems = airingItems,
        animeEntries = animeEntries,
        mangaEntries = mangaEntries,
        allEnrichments = allEnrichments,
    )
}

private fun collectLibrarySnapshotItem(
    item: LibraryItem,
    nowSec: Long,
    animeEntries: MutableMap<String, UserEntry>,
    mangaEntries: MutableMap<String, UserEntry>,
    airingCandidates: MutableList<LibraryItem>,
) {
    val key = item.media.mediaKey
    if (MediaKey.parseOrNull(key)?.rawId == null) return
    if (item.media.mediaType == MediaType.ANIME) {
        animeEntries[key] = item.entry
        if (isAiringCandidate(item, nowSec)) airingCandidates.add(item)
    } else {
        mangaEntries[key] = item.entry
    }
}

private fun isAiringCandidate(item: LibraryItem, nowSec: Long): Boolean {
    val currentlyAiring = item.media.airingStatus == "currently_airing"
    return currentlyAiring || nextAiringAfter(item, nowSec) != null
}

private fun nextAiringAfter(item: LibraryItem, nowSec: Long): Long? = item.enrichment?.nextAiringAtEpochSec?.takeIf { it > nowSec }

private fun airingCandidateComparator(nowSec: Long): Comparator<LibraryItem> = compareBy<LibraryItem> { item ->
    when (item.entry.status) {
        ListStatus.CURRENT -> 0
        ListStatus.PLANNING -> 1
        else -> 2
    }
}
    .thenBy { item -> if (nextAiringAfter(item, nowSec) != null) 0 else 1 }
    .thenBy { item -> nextAiringAfter(item, nowSec) ?: Long.MAX_VALUE }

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
    val providerLibraryItems = snapshot.libraryItems.filter { it.entry.provider == prefs.activeTracker }
    val libraryByKey = providerLibraryItems.associateBy { it.media.mediaKey to it.media.mediaType }

    val topSeasonal = remote.seasonalAnime.ifEmpty {
        providerLibraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.ANIME }
            .map { it.media }
            .sortedByDescending { it.meanScore ?: 0f }
            .take(RAIL_LIMIT)
            .toList()
    }

    val watchingAiringMedia = snapshot.airingItems
        .asSequence()
        .filter { it.entry.provider == prefs.activeTracker && it.entry.status == ListStatus.CURRENT }
        .map { it.media }
    val baseAiring = remote.airingAnime.ifEmpty {
        snapshot.airingItems
            .filter { it.entry.provider == prefs.activeTracker }
            .map { it.media }
    }
    val airingCatalog = buildList {
        val seen = HashSet<Pair<String, MediaType>>()
        watchingAiringMedia.forEach { media ->
            if (seen.add(media.mediaKey to media.mediaType)) add(media)
        }
        baseAiring.forEach { media ->
            if (seen.add(media.mediaKey to media.mediaType)) add(media)
        }
    }.sortedWith(
        compareBy<MediaItem> { media ->
            if (libraryByKey[media.mediaKey to media.mediaType]?.entry?.status == ListStatus.CURRENT) 0 else 1
        }.thenBy { media ->
            val nextAiring = snapshot.allEnrichments[media.mediaKey to MediaType.ANIME]?.nextAiringAtEpochSec
            if (nextAiring != null && nextAiring > nowSec) 0 else 1
        }.thenBy { media ->
            val nextAiring = snapshot.allEnrichments[media.mediaKey to MediaType.ANIME]?.nextAiringAtEpochSec
            if (nextAiring != null && nextAiring > nowSec) nextAiring else Long.MAX_VALUE
        },
    ).take(RAIL_LIMIT)

    val upcomingAnime = remote.upcomingAnime.ifEmpty {
        providerLibraryItems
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
        providerLibraryItems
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
        providerLibraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.ANIME }
            .map { it.media }
            .sortedWith(
                compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                    .thenByDescending { it.memberCount ?: 0 }
                    .thenByDescending { it.meanScore ?: 0f },
            )
            .take(RAIL_LIMIT)
            .toList()
    }

    val topManga = remote.topManga.ifEmpty {
        providerLibraryItems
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
        providerLibraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.MANGA }
            .map { it.media }
            .sortedWith(
                compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                    .thenByDescending { it.memberCount ?: 0 }
                    .thenByDescending { it.meanScore ?: 0f },
            )
            .take(RAIL_LIMIT)
            .toList()
    }

    val newsItems = remote.newsItems
    val heroItems = if (HomeSection.HERO in enabledSections) {
        buildHeroItems(
            seasonalAnime = remote.seasonalAnime,
            upcomingAnime = remote.upcomingAnime,
            libraryByKey = libraryByKey,
            allEnrichments = snapshot.allEnrichments,
            trailerInfoByKey = trailerState.cache,
            titleLanguage = titleLang,
        )
    } else {
        emptyList()
    }

    val currentAnimeItems = providerLibraryItems
        .asSequence()
        .filter { it.media.mediaType == MediaType.ANIME && it.entry.status == ListStatus.CURRENT }
        .sortedByDescending { it.entry.updatedAtEpochMs }
        .toList()

    val planningItems = providerLibraryItems
        .asSequence()
        .filter { it.entry.status == ListStatus.PLANNING }
        .sortedByDescending { it.entry.updatedAtEpochMs }
        .toList()

    val stillCold = enabledSections.isNotEmpty() &&
        !remote.isInitialized &&
        providerLibraryItems.isEmpty() &&
        remote.seasonalAnime.isEmpty() &&
        remote.airingAnime.isEmpty() &&
        remote.upcomingAnime.isEmpty() &&
        remote.topAnime.isEmpty() &&
        remote.popularAnime.isEmpty() &&
        remote.topManga.isEmpty() &&
        remote.popularManga.isEmpty() &&
        remote.suggestedAnime.isEmpty() &&
        remote.extraRankings.isEmpty() &&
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
        entriesByAnimeKey = snapshot.animeEntries.toImmutableMap(),
        entriesByMangaKey = snapshot.mangaEntries.toImmutableMap(),
        enrichmentsByKey = snapshot.allEnrichments.toImmutableMap(),
        loadingTrailerMalId = trailerState.loadingMalId,
        loadingTrailerKey = trailerState.loadingKey,
        username = prefs.activeUsername(),
        avatarUrl = prefs.activeAvatarUrl(),
    )
}

private fun resolveHeroBannerUrl(
    media: MediaItem,
    allEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
    libraryByKey: Map<Pair<String, MediaType>, LibraryItem>,
): String? {
    val libKey = media.mediaKey to media.mediaType
    return libraryByKey[libKey]?.enrichment?.bannerUrl?.takeIf { it.isNotBlank() }
        ?: allEnrichments[libKey]?.bannerUrl?.takeIf { it.isNotBlank() }
}

private fun isEligibleHeroCandidate(
    media: MediaItem,
    allEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
    libraryByKey: Map<Pair<String, MediaType>, LibraryItem>,
): Boolean {
    if (media.mediaType != MediaType.ANIME) return false
    val normalizedFormat = media.format.trim().lowercase(Locale.ROOT)
    if (normalizedFormat !in ALLOWED_HERO_FORMATS) return false
    return resolveHeroBannerUrl(media, allEnrichments, libraryByKey) != null
}

internal fun selectHeroCandidates(
    seasonalAnime: List<MediaItem>,
    upcomingAnime: List<MediaItem>,
    allEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
    libraryByKey: Map<Pair<String, MediaType>, LibraryItem> = emptyMap(),
): List<MediaItem> {
    val candidates = mutableListOf<MediaItem>()
    val seen = HashSet<Pair<String, MediaType>>()

    fun addCandidate(media: MediaItem) {
        val key = media.mediaKey to media.mediaType
        if (seen.add(key)) {
            candidates.add(media)
        }
    }

    val eligibleSeasonal = seasonalAnime.filter {
        isEligibleHeroCandidate(it, allEnrichments, libraryByKey)
    }
    val eligibleUpcoming = upcomingAnime.filter {
        isEligibleHeroCandidate(it, allEnrichments, libraryByKey)
    }

    // Interleave seasonal + upcoming TV/Movie candidates with HD banners, preserving source order.
    val maxLen = maxOf(eligibleSeasonal.size, eligibleUpcoming.size)
    for (i in 0 until maxLen) {
        eligibleSeasonal.getOrNull(i)?.let(::addCandidate)
        eligibleUpcoming.getOrNull(i)?.let(::addCandidate)
        if (candidates.size >= MAX_HERO_ITEMS) return candidates.take(MAX_HERO_ITEMS)
    }

    return candidates.take(MAX_HERO_ITEMS)
}

internal fun buildHeroItems(
    seasonalAnime: List<MediaItem>,
    upcomingAnime: List<MediaItem>,
    libraryByKey: Map<Pair<String, MediaType>, LibraryItem>,
    allEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
    trailerInfoByKey: Map<String, HeroTrailerInfo>,
    titleLanguage: TitleLanguage,
): List<HeroBannerItem> = selectHeroCandidates(
    seasonalAnime = seasonalAnime,
    upcomingAnime = upcomingAnime,
    allEnrichments = allEnrichments,
    libraryByKey = libraryByKey,
).map { media ->
    val libraryMatch = libraryByKey[media.mediaKey to media.mediaType]
    val enrichment = libraryMatch?.enrichment ?: allEnrichments[media.mediaKey to media.mediaType]
    val bannerUrl = resolveHeroBannerUrl(media, allEnrichments, libraryByKey)
    val entry = libraryMatch?.entry
    val trailer = trailerInfoByKey[media.mediaKey]
    HeroBannerItem(
        malId = media.malId,
        mediaType = media.mediaType,
        mediaKey = media.mediaKey,
        anilistId = media.anilistId,
        title = media.displayTitle(titleLanguage),
        bannerUrl = bannerUrl,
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
