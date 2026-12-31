package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import com.quantavil.aniarc.core.sync.SyncCoordinator
import com.quantavil.aniarc.feature.explore.SeasonalChartViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
import org.junit.Test

private class FakeSeasonalChartMediaRepository(
    private val itemsBySeason: Map<Pair<Int, String>, List<MediaItem>>,
) : MediaRepository {
    val fetchedSeasons = mutableListOf<Pair<Int, String>>()

    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeAiringThisWeek(limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeUpcomingAiringCandidates(
        nowEpochSec: Long,
        horizonEpochSec: Long,
        limit: Int,
    ): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> = emptyFlow()
    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> = emptyFlow()
    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> = emptyFlow()
    override fun observeAllEnrichmentsMap(): Flow<Map<Pair<Int, MediaType>, AiringEnrichment>> = flowOf(emptyMap())
    override fun observeCachedArtworkPool(type: MediaType, limit: Int): Flow<List<MediaItem>> = flowOf(emptyList())
    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> = emptyFlow()
    override fun observeAllEntriesMap(type: MediaType): Flow<Map<Int, UserEntry>> = flowOf(emptyMap())
    override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> = flowOf(StatsSnapshot())

    override suspend fun getMediaDetail(
        malId: Int,
        type: MediaType,
    ): Result<MediaDetail> = Result.failure(UnsupportedOperationException())
    override suspend fun incrementProgress(
        malId: Int,
        type: MediaType,
    ): Result<ProgressUpdateResult> = Result.failure(UnsupportedOperationException())
    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> = Result.success(Unit)
    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> = Result.success(entry)
    override suspend fun addToLibrary(
        media: MediaItem,
        status: ListStatus,
    ): Result<UserEntry> = Result.failure(UnsupportedOperationException())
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
    override suspend fun cancelAndClearSession(clearAuthPrefs: suspend () -> Unit) = clearAuthPrefs()
    override suspend fun syncWithTracker(): Result<Unit> = Result.success(Unit)
    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> = Result.success(emptyList())

    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> {
        val key = year to season
        fetchedSeasons.add(key)
        return Result.success(itemsBySeason[key].orEmpty())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SeasonalChartViewModelTest {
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
    fun initializeSeasonalChart_afterSwitchingSeason_preservesSelectedSeasonOnBackNavigation() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val winter2027Item = MediaItem(
                malId = 70001,
                mediaType = MediaType.ANIME,
                titleRomaji = "Winter 2027 Show",
            )
            val winter2026Item = MediaItem(
                malId = 60001,
                mediaType = MediaType.ANIME,
                titleRomaji = "Winter 2026 Show",
            )
            val repo = FakeSeasonalChartMediaRepository(
                itemsBySeason = mapOf(
                    (2027 to AnimeSeason.WINTER) to listOf(winter2027Item),
                    (2026 to AnimeSeason.WINTER) to listOf(winter2026Item),
                ),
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
            val vm = SeasonalChartViewModel(repo, prefs, coordinator)
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.initializeSeasonalChart(2027, AnimeSeason.WINTER)
            advanceUntilIdle()
            val initialState = vm.uiState.first { it.seasonalItems.any { item -> item.malId == 70001 } }
            assertEquals(2027, initialState.seasonalYear)
            assertEquals(AnimeSeason.WINTER, initialState.seasonalSeason)
            assertEquals(listOf(2027 to AnimeSeason.WINTER), repo.fetchedSeasons)

            vm.loadSeasonalChart(2026, AnimeSeason.WINTER)
            advanceUntilIdle()
            val switchedState = vm.uiState.first { it.seasonalItems.any { item -> item.malId == 60001 } }
            assertEquals(2026, switchedState.seasonalYear)
            assertEquals(AnimeSeason.WINTER, switchedState.seasonalSeason)
            assertEquals(
                listOf(2027 to AnimeSeason.WINTER, 2026 to AnimeSeason.WINTER),
                repo.fetchedSeasons,
            )

            // Simulate returning from Detail: LaunchedEffect re-runs with original route args.
            vm.initializeSeasonalChart(2027, AnimeSeason.WINTER)
            advanceUntilIdle()
            val afterBack = vm.uiState.value
            assertEquals(2026, afterBack.seasonalYear)
            assertEquals(AnimeSeason.WINTER, afterBack.seasonalSeason)
            assertEquals(listOf(60001), afterBack.seasonalItems.map { it.malId })
            assertEquals(
                listOf(2027 to AnimeSeason.WINTER, 2026 to AnimeSeason.WINTER),
                repo.fetchedSeasons,
            )

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
