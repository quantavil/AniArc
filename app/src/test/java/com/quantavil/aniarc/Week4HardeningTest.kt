package com.quantavil.aniarc

import com.quantavil.aniarc.core.data.DefaultDetailExtrasRepository
import com.quantavil.aniarc.core.data.DefaultDubRepository
import com.quantavil.aniarc.core.data.DefaultNewsRepository
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.decodeStringList
import com.quantavil.aniarc.core.database.entity.decodeStringSet
import com.quantavil.aniarc.core.database.entity.encodeStringCollection
import com.quantavil.aniarc.core.domain.StatsCalculator
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import com.quantavil.aniarc.feature.explore.ExploreViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private class FakeWeek4PreferencesRepository(
    initial: AppPreferences = AppPreferences(),
) : PreferencesRepository {
    private val flow = MutableStateFlow(initial)
    override val currentPreferences: AppPreferences
        get() = flow.value
    override val preferences: Flow<AppPreferences> = flow
    override suspend fun setThemeMode(mode: ThemeMode) {
        flow.value = flow.value.copy(themeMode = mode)
    }
    override suspend fun setDynamicColor(enabled: Boolean) {
        flow.value = flow.value.copy(dynamicColor = enabled)
    }
    override suspend fun setOledBlack(enabled: Boolean) {
        flow.value = flow.value.copy(oledBlack = enabled)
    }
    override suspend fun setPerTitleAccent(enabled: Boolean) {
        flow.value = flow.value.copy(perTitleAccent = enabled)
    }
    override suspend fun setTitleLanguage(language: TitleLanguage) {
        flow.value = flow.value.copy(titleLanguage = language)
    }
    override suspend fun setShowDubBadge(enabled: Boolean) {
        flow.value = flow.value.copy(showDubBadge = enabled)
    }
    override suspend fun setDubLanguage(language: DubLanguage) {
        flow.value = flow.value.copy(dubLanguage = language)
    }
    override suspend fun setDubConfidence(confidence: DubConfidence) {
        flow.value = flow.value.copy(dubConfidence = confidence)
    }
    override suspend fun setAutoStartDate(enabled: Boolean) {
        flow.value = flow.value.copy(autoStartDate = enabled)
    }
    override suspend fun setAutoComplete(enabled: Boolean) {
        flow.value = flow.value.copy(autoComplete = enabled)
    }
    override suspend fun setAiringNotifications(enabled: Boolean) {
        flow.value = flow.value.copy(airingNotifications = enabled)
    }
    override suspend fun setLastLibraryMediaType(type: MediaType) {
        flow.value = flow.value.copy(lastLibraryMediaType = type)
    }
    override suspend fun setLibraryGridMode(gridMode: Boolean) {
        flow.value = flow.value.copy(libraryGridMode = gridMode)
    }
    override suspend fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean) = Unit
    override suspend fun setHomeSectionOrder(order: List<HomeSection>) = Unit
    override suspend fun resetHomeFeedSettings() = Unit
    override suspend fun addRecentSearch(query: String) {
        flow.value = flow.value.copy(recentSearches = (listOf(query) + flow.value.recentSearches).distinct())
    }
    override suspend fun removeRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
    override suspend fun setAuthSession(username: String, avatarUrl: String?, demoMode: Boolean) {
        flow.value = flow.value.copy(username = username, avatarUrl = avatarUrl, useDemoMode = demoMode)
    }
    override suspend fun setLastSyncedEpochMs(epochMs: Long) = Unit
    override suspend fun applyBackupPreferences(imported: AppPreferences) {
        flow.value = imported
    }
    override suspend fun clearAuthSession() {
        flow.value = flow.value.copy(isSignedIn = false, useDemoMode = false)
    }
}

private class FakeExploreMediaRepository(
    private val animeEntries: Map<Int, UserEntry> = emptyMap(),
    private val mangaEntries: Map<Int, UserEntry> = emptyMap(),
) : MediaRepository {
    var searchAttempts = 0
    var shouldFailNextSearch = true
    var lastSearchType: MediaType? = null

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeAiringThisWeek(limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeUpcomingAiringCandidates(nowEpochSec: Long, horizonEpochSec: Long, limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> = emptyFlow()
    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> = emptyFlow()
    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> = emptyFlow()
    override fun observeAllEnrichmentsMap(): Flow<Map<Pair<Int, MediaType>, AiringEnrichment>> = flowOf(emptyMap())
    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> = emptyFlow()
    override fun observeAllEntriesMap(type: MediaType): Flow<Map<Int, UserEntry>> =
        flowOf(if (type == MediaType.ANIME) animeEntries else mangaEntries)
    override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> = flowOf(StatsSnapshot())

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> =
        Result.failure(UnsupportedOperationException())
    override suspend fun incrementProgress(malId: Int, type: MediaType): Result<ProgressUpdateResult> =
        Result.failure(UnsupportedOperationException())
    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> = Result.success(Unit)
    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> = Result.success(entry)
    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> =
        Result.failure(UnsupportedOperationException())
    override suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit> = Result.success(Unit)
    override suspend fun upsertMediaItems(items: List<MediaItem>) = Unit
    override suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>) = Unit
    override suspend fun getEntriesSnapshot(type: MediaType?): List<UserEntry> = emptyList()
    override suspend fun getMediaSnapshot(entries: List<UserEntry>): List<MediaItem> = emptyList()
    override suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment> = emptyList()
    override suspend fun restoreBackupAtomic(
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
        onBeforeApplyPreferences: (suspend () -> Unit)?,
    ): Result<BackupRestoreSummary> = Result.success(BackupRestoreSummary(0, 0))
    override suspend fun getMediaIdsNeedingEnrichment(type: MediaType, staleBeforeMs: Long, limit: Int): List<Int> = emptyList()
    override suspend fun getReleasingAnimeIdsNeedingAiring(staleBeforeMs: Long, limit: Int): List<Int> = emptyList()
    override suspend fun seedDemoDataIfEmpty() = Unit
    override suspend fun clearUserEntries() = Unit
    override suspend fun cancelAndClearSession(clearAuthPrefs: suspend () -> Unit) = clearAuthPrefs()
    override suspend fun syncWithTracker(): Result<Unit> = Result.success(Unit)

    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> {
        searchAttempts += 1
        lastSearchType = type
        if (shouldFailNextSearch) {
            shouldFailNextSearch = false
            return Result.failure(IOException("transient error"))
        }
        return Result.success(
            listOf(
                MediaItem(
                    malId = 52991,
                    mediaType = type,
                    titleRomaji = "Frieren",
                ),
            ),
        )
    }

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> =
        Result.success(emptyList())
    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        Result.success(emptyList())
    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> =
        Result.success(emptyList())
}

@OptIn(ExperimentalCoroutinesApi::class)
class Week4HardeningTest {
    private val testJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun mockHttpClient(engine: MockEngine): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(testJson)
        }
    }

    private fun noOpLimiter(): TokenBucketRateLimiter = TokenBucketRateLimiter(
        capacity = 100,
        refillWindowMs = 1_000L,
        clockMs = { 0L },
        delayFn = { },
    )

    @Test
    fun statsCalculator_handlesEmptyUnratedAndPlanningExclusions() {
        val empty = StatsCalculator.compute(emptyList())
        assertEquals(0, empty.animeCount)
        assertEquals(0, empty.mangaCount)
        assertEquals(0f, empty.meanScore, 0.0001f)

        val animeRated = MediaItem(
            malId = 1,
            mediaType = MediaType.ANIME,
            titleRomaji = "A",
            format = "TV",
            averageDurationMin = 24,
            meanScore = 7.0f,
            releaseYear = 2024,
            genres = setOf("Fantasy", "Drama"),
        )
        val animePlanning = MediaItem(
            malId = 2,
            mediaType = MediaType.ANIME,
            titleRomaji = "B",
            format = "MOVIE",
            averageDurationMin = 120,
            meanScore = 6.0f,
            releaseYear = 2019,
            genres = setOf("Action"),
        )
        val mangaUnrated = MediaItem(
            malId = 3,
            mediaType = MediaType.MANGA,
            titleRomaji = "C",
            format = "MANGA",
            genres = setOf("Fantasy"),
        )

        val stats = StatsCalculator.compute(
            listOf(
                LibraryItem(animeRated, UserEntry(1, MediaType.ANIME, ListStatus.COMPLETED, progress = 10, score = 9)),
                LibraryItem(animePlanning, UserEntry(2, MediaType.ANIME, ListStatus.PLANNING, progress = 0, score = 10)),
                LibraryItem(mangaUnrated, UserEntry(3, MediaType.MANGA, ListStatus.CURRENT, progress = 42, volumesProgress = 5, score = 0)),
            ),
        )

        assertEquals(2, stats.animeCount)
        assertEquals(1, stats.mangaCount)
        assertEquals(10, stats.episodesWatched)
        assertEquals(240f / 1440f, stats.daysWatched, 0.001f)
        assertEquals(42, stats.chaptersRead)
        assertEquals(5, stats.volumesRead)
        assertEquals(9.5f, stats.meanScore, 0.001f)
        assertEquals(1, stats.unratedCount)
        // Only the non-PLANNING title should appear in likedMoreThanMal.
        assertEquals(listOf(1), stats.likedMoreThanMal.map { it.item.media.malId })
        assertTrue(stats.decadeStats.any { it.label == "2020s" && it.count == 1 })
        assertTrue(stats.decadeStats.any { it.label == "2010s" && it.count == 1 })
    }

    @Test
    fun entityStringDelimiters_supportUnitSeparatorAndLegacyJsonFallback() {
        val encoded = encodeStringCollection(listOf("Action", "Sci\u001FFi", " ", "Drama"))
        assertEquals(listOf("Action", "Sci Fi", "Drama"), decodeStringList(encoded))
        assertEquals(setOf("Action", "Sci Fi", "Drama"), decodeStringSet(encoded))

        val legacyJson = """["Slice of Life","Mystery"]"""
        assertEquals(listOf("Slice of Life", "Mystery"), decodeStringList(legacyJson))
        assertEquals(setOf("Slice of Life", "Mystery"), decodeStringSet(legacyJson))

        val entity = MediaEntity(
            malId = 52991,
            anilistId = 154587,
            mediaType = MediaType.ANIME,
            titleRomaji = "Sousou no Frieren",
            titleEnglish = "Frieren",
            titleNative = null,
            posterUrl = null,
            format = "TV",
            airingStatus = "FINISHED",
            totalUnits = 28,
            totalVolumes = null,
            averageDurationMin = 24,
            meanScore = 9.3f,
            rank = 1,
            popularity = 200,
            memberCount = 1_234_567,
            releaseYear = 2023,
            season = "fall",
            studiosOrAuthorsJson = encodeStringCollection(listOf("Madhouse")),
            genresJson = encodeStringCollection(listOf("Adventure", "Drama", "Fantasy")),
            synopsis = null,
            updatedAtEpochMs = 1_000L,
        )
        assertEquals(1_234_567, entity.toDomain().memberCount)
        assertEquals(setOf("Adventure", "Drama", "Fantasy"), entity.toDomain().genres)
    }

    @Test
    fun jikanApiClient_skipsEmptyTopOnaCache_honorsForceRefresh_andDoesNotFailoverOn400() = runTest {
        val requestedHosts = mutableListOf<String>()
        var topOnaCalls = 0
        val engine = MockEngine { request ->
            requestedHosts += "${request.url.host}${request.url.encodedPath}"
            when {
                request.url.encodedPath.endsWith("/top/anime") -> {
                    topOnaCalls += 1
                    val payload = if (topOnaCalls == 1) {
                        """{"data":[]}"""
                    } else {
                        """{"data":[{"mal_id":42,"title":"ONA Title","type":"ONA"}]}"""
                    }
                    respond(
                        content = payload,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                request.url.encodedPath.endsWith("/reviews") -> {
                    respond(
                        content = """{"status":400,"message":"Bad Request"}""",
                        status = HttpStatusCode.BadRequest,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                else -> respond(
                    content = """{"data":[]}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        val client = JikanApiClient(
            httpClient = mockHttpClient(engine),
            rateLimiter = noOpLimiter(),
            baseUrl = "https://api.tenrai.org/v1",
            fallbackBaseUrl = "https://api.jikan.moe/v4",
            clockMs = { 1_000L },
            delayFn = { },
            fallbackRateLimiter = noOpLimiter(),
        )

        // First call returns empty list -> must NOT be cached.
        val firstOna = client.fetchTopOna(limit = 10)
        assertTrue(firstOna.isSuccess)
        assertTrue(firstOna.getOrThrow().isEmpty())

        // Second call hits network again and populates.
        val secondOna = client.fetchTopOna(limit = 10)
        assertEquals(1, secondOna.getOrThrow().size)
        assertEquals(2, topOnaCalls)

        // Cached third call reuses result; forceRefresh hits network again.
        client.fetchTopOna(limit = 10, forceRefresh = false)
        assertEquals(2, topOnaCalls)
        client.fetchTopOna(limit = 10, forceRefresh = true)
        assertEquals(3, topOnaCalls)

        // 400 from primary Tenrai must NOT fail over to Jikan.
        requestedHosts.clear()
        val badReq = client.fetchReviews(malId = 52991, type = MediaType.ANIME)
        assertTrue(badReq.isFailure)
        assertEquals(listOf("api.tenrai.org/v1/anime/52991/reviews"), requestedHosts)
    }

    @Test
    fun supplementalRepositories_routeToDemoFixturesWithoutNetwork() = runTest {
        val failingEngine = MockEngine { error("Network must not be called in Demo Mode") }
        val httpClient = mockHttpClient(failingEngine)
        val prefs = FakeWeek4PreferencesRepository(AppPreferences(useDemoMode = true))

        val jikan = JikanApiClient(
            httpClient = httpClient,
            rateLimiter = noOpLimiter(),
            baseUrl = "https://api.tenrai.org/v1",
            fallbackBaseUrl = "https://api.jikan.moe/v4",
            clockMs = { 1_000L },
            delayFn = { },
            fallbackRateLimiter = noOpLimiter(),
        )
        val news = MalNewsClient(httpClient)
        val dub = DubInfoClient(httpClient, testJson)

        val detailRepo = DefaultDetailExtrasRepository(jikan, prefs)
        val newsRepo = DefaultNewsRepository(news, prefs)
        val dubRepo = DefaultDubRepository(dub, prefs)

        assertTrue(detailRepo.fetchReviews(52991, MediaType.ANIME).getOrThrow().isNotEmpty())
        assertTrue(detailRepo.fetchCharacters(52991, MediaType.ANIME).getOrThrow().isNotEmpty())
        assertTrue(newsRepo.fetchNews(5).getOrThrow().isNotEmpty())
        assertTrue(dubRepo.observeDubIndex().first().loaded)
    }

    @Test
    fun exploreViewModel_retrySearchBypassesStateFlowConflation_andScopesEntriesByMediaType() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val animeEntry = UserEntry(101, MediaType.ANIME, ListStatus.CURRENT, progress = 3)
            val mangaEntry = UserEntry(101, MediaType.MANGA, ListStatus.PLANNING, progress = 0)
            val repo = FakeExploreMediaRepository(
                animeEntries = mapOf(101 to animeEntry),
                mangaEntries = mapOf(101 to mangaEntry),
            )
            val prefs = FakeWeek4PreferencesRepository()
            val coordinator = SyncCoordinator(
                mediaRepository = repo,
                aniListEnrichmentClient = AniListEnrichmentClient(
                    httpClient = mockHttpClient(MockEngine { error("unused") }),
                    rateLimiter = noOpLimiter(),
                    json = testJson,
                ),
            )
            val vm = ExploreViewModel(repo, prefs, coordinator)
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            advanceUntilIdle()
            assertEquals(ListStatus.CURRENT, vm.uiState.value.libraryEntriesMap[101]?.status)

            vm.submitSearch("Frieren")
            advanceTimeBy(400L)
            advanceUntilIdle()
            assertEquals(1, repo.searchAttempts)
            assertTrue(vm.uiState.value.hasSearchError)

            // Retry with identical query/type must NOT be conflated.
            vm.retrySearch()
            advanceUntilIdle()
            assertEquals(2, repo.searchAttempts)
            assertFalse(vm.uiState.value.hasSearchError)
            assertEquals(1, vm.uiState.value.searchResults.size)

            // Switching to MANGA swaps entries atomically without ID collision.
            vm.onMediaTypeChange(MediaType.MANGA)
            advanceUntilIdle()
            assertEquals(ListStatus.PLANNING, vm.uiState.value.libraryEntriesMap[101]?.status)
            assertEquals(MediaType.MANGA, repo.lastSearchType)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
