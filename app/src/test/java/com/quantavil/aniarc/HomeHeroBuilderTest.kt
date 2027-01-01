package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.CachedHomeRail
import com.quantavil.aniarc.feature.home.HomeCatalogGroupResult
import com.quantavil.aniarc.feature.home.HomeCatalogLoader
import com.quantavil.aniarc.feature.home.HomeMediaSnapshot
import com.quantavil.aniarc.feature.home.HomeRemoteState
import com.quantavil.aniarc.feature.home.HomeTrailerState
import com.quantavil.aniarc.feature.home.MAX_HERO_ITEMS
import com.quantavil.aniarc.feature.home.buildHomeMediaSnapshot
import com.quantavil.aniarc.feature.home.buildHomeUiState
import com.quantavil.aniarc.feature.home.computeEnabledSections
import com.quantavil.aniarc.feature.home.selectHeroCandidates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeHeroBuilderTest {

    private fun anime(id: Int, format: String = "tv", title: String = "Anime $id"): MediaItem = MediaItem(
        malId = id,
        mediaType = MediaType.ANIME,
        titleRomaji = title,
        format = format,
        posterUrl = "https://poster.example/$id.jpg",
    )

    private fun enrichment(
        id: Int,
        bannerUrl: String?,
        nextAiringAtEpochSec: Long? = null,
    ): Pair<Pair<String, MediaType>, AiringEnrichment> = ("mal:$id" to MediaType.ANIME) to AiringEnrichment(
        malId = id,
        mediaType = MediaType.ANIME,
        bannerUrl = bannerUrl,
        nextAiringAtEpochSec = nextAiringAtEpochSec,
    )

    @Test
    fun selectHeroCandidates_allowsOnlyTvAndMovieFormats() {
        val seasonal = listOf(
            anime(1, format = "TV"),
            anime(2, format = "ona"),
            anime(3, format = "ova"),
            anime(4, format = "special"),
            anime(5, format = "music"),
            anime(6, format = "pv"),
            anime(7, format = "cm"),
            anime(8, format = "tv_special"),
            anime(9, format = "   "),
            anime(10, format = " Movie "),
        )
        val enrichments = (1..10).associate { enrichment(it, "https://banner.example/$it.jpg") }

        val selected = selectHeroCandidates(
            seasonalAnime = seasonal,
            upcomingAnime = emptyList(),
            allEnrichments = enrichments,
        )

        assertEquals(listOf(1, 10), selected.map { it.malId })
    }

    @Test
    fun selectHeroCandidates_requiresNonBlankHdBanner() {
        val seasonal = listOf(
            anime(1, format = "tv"),
            anime(2, format = "tv"),
            anime(3, format = "movie"),
            anime(4, format = "tv"),
        )
        val enrichments = mapOf(
            enrichment(1, bannerUrl = null),
            enrichment(2, bannerUrl = "   "),
            enrichment(3, bannerUrl = "https://banner.example/3.jpg"),
        )
        val libraryItem = LibraryItem(
            media = anime(4, format = "tv"),
            entry = UserEntry(malId = 4, mediaType = MediaType.ANIME, status = ListStatus.PLANNING),
            enrichment = AiringEnrichment(
                malId = 4,
                mediaType = MediaType.ANIME,
                bannerUrl = "https://banner.example/4.jpg",
            ),
        )

        val selected = selectHeroCandidates(
            seasonalAnime = seasonal,
            upcomingAnime = emptyList(),
            allEnrichments = enrichments,
            libraryByKey = mapOf(("mal:4" to MediaType.ANIME) to libraryItem),
        )

        assertEquals(listOf(3, 4), selected.map { it.malId })
    }

    @Test
    fun selectHeroCandidates_interleavesSeasonalAndUpcomingInOrderAndDeduplicates() {
        val seasonal = listOf(
            anime(101, format = "tv"),
            anime(102, format = "tv"),
            anime(103, format = "movie"),
            anime(104, format = "tv"),
        )
        val upcoming = listOf(
            anime(201, format = "tv"),
            anime(101, format = "tv"), // duplicate of seasonal[0]
            anime(202, format = "movie"),
            anime(203, format = "tv"),
            anime(204, format = "tv"),
        )
        val enrichments = (seasonal + upcoming).associate {
            enrichment(it.malId, "https://banner.example/${it.malId}.jpg")
        }

        val selected = selectHeroCandidates(
            seasonalAnime = seasonal,
            upcomingAnime = upcoming,
            allEnrichments = enrichments,
        )

        assertEquals(MAX_HERO_ITEMS, selected.size)
        assertEquals(listOf(101, 201, 102, 103, 202, 104), selected.map { it.malId })
    }

    @Test
    fun buildHomeUiState_ignoresAiringCatalogOrderAndLibraryFallbackForHero() {
        val nowSec = 1_000_000L
        val airingSoonest = anime(999, format = "tv", title = "Soonest Airing Show")
        val seasonal1 = anime(1, format = "tv", title = "Seasonal One")
        val upcoming1 = anime(2, format = "movie", title = "Upcoming One")
        val libraryOnly = anime(500, format = "tv", title = "Library Only")

        val enrichments = mapOf(
            enrichment(999, "https://banner.example/999.jpg", nextAiringAtEpochSec = nowSec + 60),
            enrichment(1, "https://banner.example/1.jpg", nextAiringAtEpochSec = nowSec + 90_000),
            enrichment(2, "https://banner.example/2.jpg"),
            enrichment(500, "https://banner.example/500.jpg"),
        )
        val snapshot = HomeMediaSnapshot(
            libraryItems = listOf(
                LibraryItem(
                    media = libraryOnly,
                    entry = UserEntry(malId = 500, mediaType = MediaType.ANIME, status = ListStatus.CURRENT),
                    enrichment = enrichments["mal:500" to MediaType.ANIME],
                ),
            ),
            airingItems = emptyList(),
            animeEntries = emptyMap(),
            mangaEntries = emptyMap(),
            allEnrichments = enrichments,
        )
        val remote = HomeRemoteState(
            isInitialized = true,
            seasonalAnime = listOf(seasonal1),
            airingAnime = listOf(airingSoonest),
            upcomingAnime = listOf(upcoming1),
        )

        val state = buildHomeUiState(
            prefs = AppPreferences(),
            pendingCount = 0,
            remote = remote,
            snapshot = snapshot,
            trailerState = HomeTrailerState(),
            nowSec = nowSec,
        )

        assertEquals(listOf(1, 2), state.heroItems.map { it.malId })

        val emptyCatalogState = buildHomeUiState(
            prefs = AppPreferences(),
            pendingCount = 0,
            remote = HomeRemoteState(isInitialized = true),
            snapshot = snapshot,
            trailerState = HomeTrailerState(),
            nowSec = nowSec,
        )
        assertTrue(emptyCatalogState.heroItems.isEmpty())
    }

    @Test
    fun requiredGroupsFor_requiresSeasonalAndUpcomingForHeroNotAiring() {
        val heroOnlyGroups = HomeCatalogLoader.requiredGroupsFor(setOf(HomeSection.HERO))
        assertTrue(HomeCatalogKey.SEASONAL in heroOnlyGroups)
        assertTrue(HomeCatalogKey.UPCOMING in heroOnlyGroups)
        assertFalse(HomeCatalogKey.AIRING in heroOnlyGroups)

        val airingGroups = HomeCatalogLoader.requiredGroupsFor(setOf(HomeSection.AIRING_THIS_WEEK))
        assertTrue(HomeCatalogKey.AIRING in airingGroups)
    }

    @Test
    fun computeEnabledSections_hidesNewsOnAniList() {
        val malSections = computeEnabledSections(AppPreferences(activeTracker = TrackerProvider.MAL))
        val anilistSections = computeEnabledSections(AppPreferences(activeTracker = TrackerProvider.ANILIST))

        assertTrue(HomeSection.NEWS in malSections)
        assertFalse(HomeSection.NEWS in anilistSections)
    }

    @Test
    fun missingEnrichmentIdsForItems_filtersKnownAndZeroMalIds() {
        val items = listOf(anime(10), anime(11), anime(0), anime(10), anime(20))
        val known = mapOf(enrichment(11, "https://banner.example/11.jpg"))

        val ids = HomeCatalogLoader.missingEnrichmentIdsForItems(
            items = items,
            knownEnrichments = known,
            mediaType = MediaType.ANIME,
            limit = 10,
        )

        assertEquals(listOf(10, 20), ids)
    }

    @Test
    fun hydrateFromCacheAndApplyGroupResult_updateIndependently() {
        val cached = mapOf(
            HomeCatalogKey.SEASONAL to CachedHomeRail(items = listOf(anime(1)), updatedAtEpochMs = 100L),
        )
        val hydrated = HomeCatalogLoader.hydrateFromCache(cached)
        assertTrue(hydrated.isInitialized)
        assertEquals(listOf(1), hydrated.seasonalAnime.map { it.malId })

        val patched = HomeCatalogLoader.applyGroupResult(
            current = hydrated,
            group = HomeCatalogKey.UPCOMING,
            result = HomeCatalogGroupResult.Media(listOf(anime(2))),
        )
        assertEquals(listOf(1), patched.seasonalAnime.map { it.malId })
        assertEquals(listOf(2), patched.upcomingAnime.map { it.malId })
    }

    @Test
    fun buildHomeUiState_putsWatchingAiringAnimeFirstInAiringCatalog() {
        val nowSec = 10_000L
        val watchingLate = anime(101).copy(airingStatus = "currently_airing")
        val watchingSoon = anime(102).copy(airingStatus = "currently_airing")
        val catalogSoonest = anime(201).copy(airingStatus = "currently_airing")
        val catalogLater = anime(202).copy(airingStatus = "currently_airing")

        val enrichments = mapOf(
            enrichment(101, bannerUrl = "https://b/101.jpg", nextAiringAtEpochSec = nowSec + 5_000L),
            enrichment(102, bannerUrl = "https://b/102.jpg", nextAiringAtEpochSec = nowSec + 1_000L),
            enrichment(201, bannerUrl = "https://b/201.jpg", nextAiringAtEpochSec = nowSec + 200L),
            enrichment(202, bannerUrl = "https://b/202.jpg", nextAiringAtEpochSec = nowSec + 4_000L),
        )
        val library = listOf(
            LibraryItem(
                media = watchingLate,
                entry = UserEntry(malId = 101, mediaType = MediaType.ANIME, status = ListStatus.CURRENT),
                enrichment = enrichments["mal:101" to MediaType.ANIME],
            ),
            LibraryItem(
                media = watchingSoon,
                entry = UserEntry(malId = 102, mediaType = MediaType.ANIME, status = ListStatus.CURRENT),
                enrichment = enrichments["mal:102" to MediaType.ANIME],
            ),
        )
        val snapshot = buildHomeMediaSnapshot(
            library = library,
            allEnrichments = enrichments,
            nowSec = nowSec,
        )
        val state = buildHomeUiState(
            prefs = AppPreferences(),
            pendingCount = 0,
            remote = HomeRemoteState(
                isInitialized = true,
                airingAnime = listOf(catalogSoonest, catalogLater, watchingLate),
            ),
            snapshot = snapshot,
            trailerState = HomeTrailerState(),
            nowSec = nowSec,
        )

        assertEquals(listOf(102, 101, 201, 202), state.airingCatalogItems.map { it.malId })
    }
}
