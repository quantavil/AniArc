package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import com.quantavil.aniarc.feature.explore.ExploreTileArtworkCache
import com.quantavil.aniarc.feature.explore.ExploreViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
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

private class FakeExploreMediaRepository(
    private val animeEntries: Map<String, UserEntry> = emptyMap(),
    private val mangaEntries: Map<String, UserEntry> = emptyMap(),
    private val seasonalItems: List<MediaItem> = emptyList(),
) : MediaRepository {
    var searchAttempts = 0
    var seasonalAttempts = 0
    var shouldFailNextSearch = true
    var lastSearchType: MediaType? = null

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeUpcomingAiringCandidates(nowEpochSec: Long, horizonEpochSec: Long, limit: Int): Flow<List<LibraryItem>> =
        emptyFlow()
    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> = emptyFlow()
    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> = emptyFlow()
    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> = emptyFlow()
    override fun observeAllEnrichmentsMap(): Flow<Map<Pair<String, MediaType>, AiringEnrichment>> = flowOf(emptyMap())
    override fun observeCachedArtworkPool(type: MediaType, limit: Int): Flow<List<MediaItem>> = flowOf(emptyList())
    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> = emptyFlow()
    override fun observeAllEntriesMap(type: MediaType): Flow<Map<String, UserEntry>> {
        val entries = if (type == MediaType.ANIME) animeEntries else mangaEntries
        return flowOf(entries)
    }
    override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> = flowOf(StatsSnapshot())

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> = Result.failure(UnsupportedOperationException())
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
    override suspend fun clearProviderSession(provider: TrackerProvider, clearAuthPrefs: suspend () -> Unit) = clearAuthPrefs()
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

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> {
        seasonalAttempts += 1
        return Result.success(seasonalItems)
    }
    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> = Result.success(emptyList())
}

private class MutableAllowNsfwPrefs(private val delegate: PreferencesRepository, initial: AppPreferences = AppPreferences()) :
    PreferencesRepository by delegate {
    private val state = MutableStateFlow(initial)
    override val currentPreferences: AppPreferences
        get() = state.value
    override val preferences: Flow<AppPreferences> = state

    fun emitAllowNsfw(allow: Boolean) {
        state.value = state.value.copy(allowNsfw = allow)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {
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
    fun retrySearch_bypassesStateFlowConflation_andScopesEntriesByMediaType() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val animeEntry = UserEntry(101, MediaType.ANIME, ListStatus.CURRENT, progress = 3)
            val mangaEntry = UserEntry(101, MediaType.MANGA, ListStatus.PLANNING, progress = 0)
            val repo = FakeExploreMediaRepository(
                animeEntries = mapOf("mal:101" to animeEntry),
                mangaEntries = mapOf("mal:101" to mangaEntry),
            )
            val prefs = FakePreferencesRepository()
            val coordinator = SyncCoordinator(
                mediaRepository = repo,
                aniListEnrichmentClient = AniListEnrichmentClient(
                    httpClient = mockHttpClient(MockEngine { error("unused") }),
                    rateLimiter = noOpLimiter(),
                    json = testJson,
                ),
            )
            val vm = ExploreViewModel(repo, prefs, coordinator, ExploreTileArtworkCache.inMemory())
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            advanceUntilIdle()
            assertEquals(
                ListStatus.CURRENT,
                vm.uiState.first { it.libraryEntriesMap["mal:101"]?.status == ListStatus.CURRENT }.libraryEntriesMap["mal:101"]?.status,
            )

            vm.submitSearch("Frieren")
            advanceTimeBy(400L)
            advanceUntilIdle()
            assertEquals(1, repo.searchAttempts)
            assertTrue(vm.uiState.first { it.hasSearchError }.hasSearchError)

            // Retry with identical query/type must NOT be conflated.
            vm.retrySearch()
            advanceUntilIdle()
            assertEquals(2, repo.searchAttempts)
            val retried = vm.uiState.first { !it.hasSearchError && it.searchResults.size == 1 }
            assertFalse(retried.hasSearchError)
            assertEquals(1, retried.searchResults.size)

            // Switching to MANGA swaps entries atomically without ID collision.
            vm.onMediaTypeChange(MediaType.MANGA)
            advanceUntilIdle()
            assertEquals(
                ListStatus.PLANNING,
                vm.uiState.first { it.libraryEntriesMap["mal:101"]?.status == ListStatus.PLANNING }.libraryEntriesMap["mal:101"]?.status,
            )
            assertEquals(MediaType.MANGA, repo.lastSearchType)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initializeSeasonalChart_loadsCurrentSeasonForArtwork() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val seasonalItem = MediaItem(
                malId = 5114,
                mediaType = MediaType.ANIME,
                titleRomaji = "Fullmetal Alchemist: Brotherhood",
                genres = setOf("Action", "Adventure"),
            )
            val repo = FakeExploreMediaRepository(seasonalItems = listOf(seasonalItem))
            val prefs = FakePreferencesRepository()
            val coordinator = SyncCoordinator(
                mediaRepository = repo,
                aniListEnrichmentClient = AniListEnrichmentClient(
                    httpClient = mockHttpClient(MockEngine { error("unused") }),
                    rateLimiter = noOpLimiter(),
                    json = testJson,
                ),
            )
            val vm = ExploreViewModel(repo, prefs, coordinator, ExploreTileArtworkCache.inMemory())
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            val currentSeason = AnimeSeason.current()
            vm.initializeSeasonalChart(currentSeason.year, currentSeason.season)
            advanceUntilIdle()
            assertEquals(1, repo.seasonalAttempts)
            val loaded = vm.uiState.first { it.seasonalItems.isNotEmpty() }
            assertEquals(5114, loaded.seasonalItems.first().malId)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun allowNsfwChange_reloadsSeasonalAndActiveSearch() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val seasonalItem = MediaItem(
                malId = 52991,
                mediaType = MediaType.ANIME,
                titleRomaji = "Frieren",
                genres = setOf("Fantasy"),
            )
            val repo = FakeExploreMediaRepository(seasonalItems = listOf(seasonalItem))
            repo.shouldFailNextSearch = false
            val prefs = MutableAllowNsfwPrefs(FakePreferencesRepository())
            val coordinator = SyncCoordinator(
                mediaRepository = repo,
                aniListEnrichmentClient = AniListEnrichmentClient(
                    httpClient = mockHttpClient(MockEngine { error("unused") }),
                    rateLimiter = noOpLimiter(),
                    json = testJson,
                ),
            )
            val vm = ExploreViewModel(repo, prefs, coordinator, ExploreTileArtworkCache.inMemory())
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            val currentSeason = AnimeSeason.current()
            vm.initializeSeasonalChart(currentSeason.year, currentSeason.season)
            advanceUntilIdle()
            assertEquals(1, repo.seasonalAttempts)

            vm.submitSearch("Frieren")
            advanceUntilIdle()
            assertEquals(1, repo.searchAttempts)

            prefs.emitAllowNsfw(false)
            advanceUntilIdle()
            assertEquals(2, repo.seasonalAttempts)
            assertEquals(2, repo.searchAttempts)
            assertFalse(vm.uiState.first { !it.allowNsfw }.allowNsfw)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
