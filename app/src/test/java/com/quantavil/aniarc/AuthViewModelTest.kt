package com.quantavil.aniarc

import com.quantavil.aniarc.core.data.TrackerRegistry
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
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
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.anilist.AniListTrackerService
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.mal.MalApiClient
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.PkceSession
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenStore
import com.quantavil.aniarc.feature.auth.AuthEvent
import com.quantavil.aniarc.feature.auth.AuthPhase
import com.quantavil.aniarc.feature.auth.AuthUiState
import com.quantavil.aniarc.feature.auth.AuthViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class AuthTestTokenStore : TokenStore {
    private val tokensFlow = MutableStateFlow<TokenPair?>(null)
    private var pkceSession: PkceSession? = null

    override suspend fun readTokens(): TokenPair? = tokensFlow.value
    override suspend fun saveTokens(tokens: TokenPair) {
        tokensFlow.value = tokens
    }
    override suspend fun clearTokens() {
        tokensFlow.value = null
        pkceSession = null
    }
    override suspend fun savePkceSession(codeVerifier: String, state: String) {
        pkceSession = PkceSession(codeVerifier = codeVerifier, state = state)
    }
    override suspend fun readPkceSession(): PkceSession? = pkceSession
    override suspend fun clearPkceSession() {
        pkceSession = null
    }
    override suspend fun consumePkceSession(): PkceSession? {
        val current = pkceSession
        pkceSession = null
        return current
    }
    override fun observeHasTokens(): Flow<Boolean> = tokensFlow.map { it != null }
}

private class FakeAuthMediaRepository : MediaRepository {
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

    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> = Result.failure(UnsupportedOperationException())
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
    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> = Result.success(emptyList())
}

/**
 * Pure JVM unit tests for [AuthViewModel].
 *
 * Flows requiring Android framework instances (`startMalLogin(Context)`, `retry(Context)`,
 * `handleCallbackUri(Uri)`, and `CustomTabsIntent` launches) throw `RuntimeException("Stub!")`
 * without Robolectric or a test seam around `Context`/`Uri`, so those transitions are verified
 * at the `MalAuthManager` query layer in `MalMappersAndAuthTest`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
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

    private fun createViewModel(
        clientId: String = "test-client-id",
        aniListClientId: String = "test-anilist-id",
        trackerEngine: MockEngine = MockEngine { error("unused") },
        aniListEngine: MockEngine = MockEngine { error("unused") },
        prefs: FakePreferencesRepository = FakePreferencesRepository(),
    ): Triple<AuthViewModel, MalTrackerRepository, FakePreferencesRepository> {
        val tokenStore = AuthTestTokenStore()
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = mockHttpClient(MockEngine { error("unused") }),
            clientIdProvider = { clientId },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 1_000_000L },
        )
        val aniListAuthManager = AniListAuthManager(
            tokenStore = tokenStore,
            clientIdProvider = { aniListClientId },
            clockMs = { 1_000_000L },
        )
        val aniListGraphQlClient = AniListGraphQlClient(
            httpClient = mockHttpClient(aniListEngine),
            rateLimiter = TokenBucketRateLimiter(
                capacity = 30,
                refillWindowMs = 60_000L,
                clockMs = { 1_000_000L },
                delayFn = {},
            ),
            json = testJson,
            endpoint = "https://graphql.anilist.co",
            clockMs = { 1_000_000L },
            delayFn = {},
            tokenProvider = { "test-token" },
            onUnauthorized = {},
        )
        val trackerRepo = MalTrackerRepository(
            apiClient = MalApiClient.createForTesting(mockHttpClient(trackerEngine)),
        )
        val trackerRegistry = TrackerRegistry(
            services = mapOf(
                TrackerProvider.ANILIST to AniListTrackerService(aniListGraphQlClient),
            ),
            tokenStore = tokenStore,
        )
        val vm = AuthViewModel(
            malAuthManager = authManager,
            malTrackerRepository = trackerRepo,
            aniListAuthManager = aniListAuthManager,
            aniListGraphQlClient = aniListGraphQlClient,
            trackerRegistry = trackerRegistry,
            mediaRepository = FakeAuthMediaRepository(),
            preferencesRepository = prefs,
        )
        return Triple(vm, trackerRepo, prefs)
    }

    @Test
    fun initialState_reportsMissingClientIdWhenBlank() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val (vm, _, _) = createViewModel(clientId = "")
            val state = vm.uiState.value
            assertTrue(state.isClientIdMissing)
            assertEquals(AuthPhase.IDLE, state.phase)
            assertFalse(state.isBusy)
            assertFalse(state.canRetryInitialSync)
            assertNull(state.errorMessageRes)
            assertNull(state.syncStage)
            assertEquals(0, state.animeCount)
            assertEquals(0, state.mangaCount)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initialState_reportsConfiguredWhenClientIdPresent() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val (vm, _, _) = createViewModel(clientId = "valid-client-id")
            val state = vm.uiState.value
            assertFalse(state.isClientIdMissing)
            assertEquals(AuthPhase.IDLE, state.phase)
            assertFalse(state.isBusy)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun continueAsGuest_setsGuestModeAndEmitsNavigateToHome() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val (vm, _, prefs) = createViewModel()
            assertFalse(prefs.currentPreferences.isGuestMode)

            vm.continueAsGuest()
            advanceUntilIdle()

            assertTrue(prefs.currentPreferences.isGuestMode)
            assertEquals(AuthEvent.NavigateToHome, vm.events.first())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onBrowserResumedWithoutCallback_keepsIdleWhenNotAwaitingBrowser() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val (vm, _, _) = createViewModel()
            vm.onBrowserResumedWithoutCallback()
            advanceUntilIdle()

            assertEquals(AuthPhase.IDLE, vm.uiState.value.phase)
            assertNull(vm.uiState.value.errorMessageRes)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun syncProgress_isIgnoredWhilePhaseIsIdle() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val engine = MockEngine {
                respond(
                    content = """
                        {
                          "data": [
                            { "node": { "id": 1, "title": "Title 1" }, "list_status": { "status": "watching", "num_episodes_watched": 3 } },
                            {
                              "node": { "id": 2, "title": "Title 2" },
                              "list_status": { "status": "completed", "num_episodes_watched": 12 }
                            }
                          ],
                          "paging": {}
                        }
                    """.trimIndent(),
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
            val (vm, trackerRepo, _) = createViewModel(trackerEngine = engine)

            val result = trackerRepo.syncFullUserList(MediaType.ANIME)
            advanceUntilIdle()

            assertTrue(result.isSuccess)
            assertEquals(2, trackerRepo.syncProgress.value.animeCount)
            assertEquals(0, vm.uiState.value.animeCount)
            assertEquals(0, vm.uiState.value.mangaCount)
            assertNull(vm.uiState.value.syncStage)

            trackerRepo.resetSyncProgress()
            assertEquals(0, trackerRepo.syncProgress.value.animeCount)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initialState_reportsAniListClientIdMissingWhenBlank() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val (vm, _, _) = createViewModel(aniListClientId = "")
            val state = vm.uiState.value
            assertTrue(state.isAniListClientIdMissing)
            assertFalse(state.isClientIdMissing)
            assertEquals(AuthPhase.IDLE, state.phase)
            assertFalse(state.isBusy)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initialState_reportsAniListConfiguredWhenClientIdPresent() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val (vm, _, _) = createViewModel(aniListClientId = "valid-anilist-id")
            assertFalse(vm.uiState.value.isAniListClientIdMissing)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun authUiState_isBusyOnlyDuringTokenExchangeAndSync() {
        assertFalse(AuthUiState(phase = AuthPhase.IDLE).isBusy)
        assertFalse(AuthUiState(phase = AuthPhase.AWAITING_BROWSER).isBusy)
        assertTrue(AuthUiState(phase = AuthPhase.EXCHANGING_TOKEN).isBusy)
        assertTrue(AuthUiState(phase = AuthPhase.SYNCING_MAL).isBusy)
        assertTrue(AuthUiState(phase = AuthPhase.SYNCING_ANILIST).isBusy)
    }
}
