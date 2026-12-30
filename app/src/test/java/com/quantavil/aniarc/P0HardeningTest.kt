package com.quantavil.aniarc

import androidx.work.ListenableWorker
import com.quantavil.aniarc.core.common.isSafeGithubReleaseUrl
import com.quantavil.aniarc.core.common.isSafeHttpUrl
import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.network.mal.MalApiClient
import com.quantavil.aniarc.core.network.mal.MalApiException
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.PkceSession
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenStore
import com.quantavil.aniarc.core.sync.SyncWorker
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class P0FakeTokenStore : TokenStore {
    private val tokensFlow = MutableStateFlow<TokenPair?>(null)
    var pkceSession: PkceSession? = null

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

class P0HardeningTest {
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

    @Test
    fun externalLinks_validatesHttpAndGithubReleaseUrls() {
        assertTrue(isSafeHttpUrl("https://myanimelist.net/anime/52991"))
        assertTrue(isSafeHttpUrl("http://example.com/path"))
        assertFalse(isSafeHttpUrl(""))
        assertFalse(isSafeHttpUrl("   "))
        assertFalse(isSafeHttpUrl("intent://evil/#Intent;end"))
        assertFalse(isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(isSafeHttpUrl("tel:+1234567890"))
        assertFalse(isSafeHttpUrl("https://"))

        assertTrue(isSafeGithubReleaseUrl("https://github.com/quantavil/AniArc/releases/latest"))
        assertTrue(isSafeGithubReleaseUrl("https://objects.githubusercontent.com/file"))
        assertFalse(isSafeGithubReleaseUrl("http://github.com/quantavil/AniArc/releases/latest"))
        assertFalse(isSafeGithubReleaseUrl("https://github.com.evil.example/app.apk"))
        assertFalse(isSafeGithubReleaseUrl("https://evil.example/app.apk"))
    }

    @Test
    fun malApiClient_pinsPagingHost_andMaps401ToAuthRequired() = runTest {
        assertTrue(MalApiClient.isPinnedMalApiUrl("https://api.myanimelist.net/v2/users/@me/animelist?offset=1000"))
        assertFalse(MalApiClient.isPinnedMalApiUrl("http://api.myanimelist.net/v2/users/@me/animelist?offset=1000"))
        assertFalse(MalApiClient.isPinnedMalApiUrl("https://api.myanimelist.net.evil.com/v2/users/@me/animelist"))
        assertFalse(MalApiClient.isPinnedMalApiUrl("https://evil.example/next"))

        val pagingClient = MalApiClient.createForTesting(
            mockHttpClient(
                MockEngine {
                    respond(
                        content = """
                            {
                              "data": [],
                              "paging": { "next": "https://evil.example/steal-token" }
                            }
                        """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                },
            ),
        )
        val pagingFailure = runCatching { pagingClient.fetchFullUserList(MediaType.ANIME) }.exceptionOrNull()
        assertTrue(pagingFailure is SecurityException)

        val unauthClient = MalApiClient.createForTesting(
            mockHttpClient(
                MockEngine {
                    respond(content = """{"error":"invalid_token"}""", status = HttpStatusCode.Unauthorized)
                },
            ),
        )
        assertTrue(runCatching { unauthClient.fetchCurrentUser() }.exceptionOrNull() is AuthRequiredException)
        assertTrue(runCatching { unauthClient.deleteEntry(42, MediaType.ANIME) }.exceptionOrNull() is AuthRequiredException)
    }

    @Test
    fun malNewsClient_pinsArticleHostToMyAnimeList() {
        assertTrue(MalNewsClient.isPinnedMalNewsUrl("https://myanimelist.net/news/12345"))
        assertTrue(MalNewsClient.isPinnedMalNewsUrl("https://www.myanimelist.net/news/12345"))
        assertFalse(MalNewsClient.isPinnedMalNewsUrl("http://myanimelist.net/news/12345"))
        assertFalse(MalNewsClient.isPinnedMalNewsUrl("https://myanimelist.net.evil.example/news/12345"))
        assertFalse(MalNewsClient.isPinnedMalNewsUrl("https://evil.example/news/12345"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun authManager_clearsTokensAndEmitsSessionExpired_onInvalidGrantAnd401() = runTest {
        for ((status, body) in listOf(
            HttpStatusCode.BadRequest to """{"error":"invalid_grant","message":"Token revoked"}""",
            HttpStatusCode.Unauthorized to """{"error":"unauthorized"}""",
        )) {
            val tokenStore = P0FakeTokenStore()
            tokenStore.saveTokens(TokenPair("old-a", "old-r", 1_000L))
            val manager = MalAuthManager(
                tokenStore = tokenStore,
                httpClient = mockHttpClient(
                    MockEngine {
                        respond(
                            content = body,
                            status = status,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ),
                clientIdProvider = { "test-client" },
                redirectUri = "aniarc://auth/callback",
                clockMs = { 5_000L },
            )
            var expiredCount = 0
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                manager.sessionExpired.collect { expiredCount += 1 }
            }
            val result = manager.refreshToken("old-r")
            advanceUntilIdle()
            job.cancel()

            assertTrue(result.exceptionOrNull() is AuthRequiredException)
            assertNull(tokenStore.readTokens())
            assertEquals(1, expiredCount)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun authManager_preservesTokensOnTransient503RefreshError() = runTest {
        val tokenStore = P0FakeTokenStore()
        tokenStore.saveTokens(TokenPair("old-a", "old-r", 1_000L))
        val manager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = mockHttpClient(
                MockEngine {
                    respond(content = "Service Unavailable", status = HttpStatusCode.ServiceUnavailable)
                },
            ),
            clientIdProvider = { "test-client" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 5_000L },
        )
        var expiredCount = 0
        val job = launch {
            manager.sessionExpired.collect { expiredCount += 1 }
        }
        val result = manager.refreshToken("old-r")
        advanceUntilIdle()
        job.cancel()

        assertTrue(result.exceptionOrNull() is MalApiException)
        assertNotNull(tokenStore.readTokens())
        assertEquals(0, expiredCount)
    }

    @Test
    fun authManager_consumesPkceSessionBeforeExchange_preventingDuplicateUse() = runTest {
        val tokenStore = P0FakeTokenStore()
        var exchangeCalls = 0
        val manager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = mockHttpClient(
                MockEngine {
                    exchangeCalls += 1
                    respond(content = "bad", status = HttpStatusCode.BadGateway)
                },
            ),
            clientIdProvider = { "test-client" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 5_000L },
        )
        tokenStore.savePkceSession("verifier-1234567890", "state-1")

        val first = manager.handleCallbackQuery(code = "c1", returnedState = "state-1", error = null)
        val second = manager.handleCallbackQuery(code = "c1", returnedState = "state-1", error = null)

        assertTrue(first.isFailure)
        assertTrue(second.isFailure)
        assertEquals(1, exchangeCalls)
        assertNull(tokenStore.readPkceSession())
    }

    @Test
    fun malTrackerRepository_mapsPermanent4xxToPermanentSyncException() = runTest {
        for (status in listOf(
            HttpStatusCode.BadRequest,
            HttpStatusCode.Forbidden,
            HttpStatusCode.NotFound,
            HttpStatusCode.UnprocessableEntity,
        )) {
            val repo = MalTrackerRepository(
                MalApiClient.createForTesting(
                    mockHttpClient(MockEngine { respond(content = "err", status = status) }),
                ),
            )
            val result = repo.pushEntryUpdate(
                UserEntry(malId = 1, mediaType = MediaType.ANIME, status = ListStatus.CURRENT),
            )
            assertTrue("Expected PermanentSyncException for $status", result.exceptionOrNull() is PermanentSyncException)
        }

        val serverErrRepo = MalTrackerRepository(
            MalApiClient.createForTesting(
                mockHttpClient(MockEngine { respond(content = "err", status = HttpStatusCode.InternalServerError) }),
            ),
        )
        val serverErr = serverErrRepo.pushEntryUpdate(
            UserEntry(malId = 1, mediaType = MediaType.ANIME, status = ListStatus.CURRENT),
        ).exceptionOrNull()
        assertTrue(serverErr is MalApiException)
        assertFalse(serverErr is PermanentSyncException)
    }

    @Test
    fun syncWorker_classifyResult_stopsOnAuthAndMaxAttempts() {
        assertEquals(ListenableWorker.Result.success(), SyncWorker.classifyResult(Result.success(Unit), 0))
        assertEquals(
            ListenableWorker.Result.failure(),
            SyncWorker.classifyResult(Result.failure(AuthRequiredException()), 0),
        )
        assertEquals(
            ListenableWorker.Result.retry(),
            SyncWorker.classifyResult(Result.failure(IllegalStateException("timeout")), 0),
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            SyncWorker.classifyResult(
                Result.failure(IllegalStateException("timeout")),
                SyncWorker.MAX_SYNC_ATTEMPTS - 1,
            ),
        )
    }

    @Test
    fun mediaRepositoryPolicies_deadLetterAndEmptyRemoteGuardAndEntityRoundTrip() {
        assertTrue(MediaRepositoryImpl.shouldDeleteAllSyncedOnEmptyRemote(0))
        assertTrue(MediaRepositoryImpl.shouldDeleteAllSyncedOnEmptyRemote(1))
        assertFalse(MediaRepositoryImpl.shouldDeleteAllSyncedOnEmptyRemote(2))
        assertFalse(MediaRepositoryImpl.shouldDeleteAllSyncedOnEmptyRemote(1_496))

        assertEquals(
            1 to SyncState.SYNC_FAILED,
            MediaRepositoryImpl.computeNextSyncFailure(0, SyncState.PENDING_UPDATE, PermanentSyncException(400, "bad")),
        )
        assertEquals(
            1 to SyncState.PENDING_UPDATE,
            MediaRepositoryImpl.computeNextSyncFailure(0, SyncState.PENDING_UPDATE, IllegalStateException("503")),
        )
        assertEquals(
            MediaRepositoryImpl.MAX_ENTRY_SYNC_RETRIES to SyncState.SYNC_FAILED,
            MediaRepositoryImpl.computeNextSyncFailure(
                MediaRepositoryImpl.MAX_ENTRY_SYNC_RETRIES - 1,
                SyncState.PENDING_DELETE,
                IllegalStateException("503"),
            ),
        )

        val media = MediaItem(
            malId = 52991,
            mediaType = MediaType.ANIME,
            titleRomaji = "Sousou no Frieren",
            memberCount = 950_000,
        )
        assertEquals(950_000, MediaEntity.fromDomain(media).toDomain().memberCount)

        val entry = UserEntry(
            malId = 52991,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 12,
            syncState = SyncState.SYNC_FAILED,
            mutationVersion = 7L,
            retryCount = 5,
            lastSyncError = "Bad Request",
        )
        val roundTripped = UserEntryEntity.fromDomain(entry, syncGenerationId = 99L).toDomain()
        assertEquals(7L, roundTripped.mutationVersion)
        assertEquals(5, roundTripped.retryCount)
        assertEquals("Bad Request", roundTripped.lastSyncError)
        assertEquals(SyncState.SYNC_FAILED, roundTripped.syncState)
    }
}
