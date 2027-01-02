package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.network.mal.AuthCancelledException
import com.quantavil.aniarc.core.network.mal.MalApiClient
import com.quantavil.aniarc.core.network.mal.MalApiException
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalAuthorEdgeDto
import com.quantavil.aniarc.core.network.mal.MalAuthorNodeDto
import com.quantavil.aniarc.core.network.mal.MalGenreDto
import com.quantavil.aniarc.core.network.mal.MalMappers
import com.quantavil.aniarc.core.network.mal.MalMediaNodeDto
import com.quantavil.aniarc.core.network.mal.MalStateMismatchException
import com.quantavil.aniarc.core.network.mal.MalStudioDto
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.PkceSession
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryTokenStore : TokenStore {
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

    override fun observeHasTokens(): Flow<Boolean?> = tokensFlow.map { it != null }
}

class MalMappersAndAuthTest {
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
    fun statusMappingRoundTrip_animeAndManga() {
        val expectedAnime = mapOf(
            ListStatus.CURRENT to "watching",
            ListStatus.PLANNING to "plan_to_watch",
            ListStatus.COMPLETED to "completed",
            ListStatus.PAUSED to "on_hold",
            ListStatus.DROPPED to "dropped",
        )
        for ((domain, mal) in expectedAnime) {
            assertEquals(mal, MalMappers.mapDomainStatusToMal(domain, MediaType.ANIME))
            assertEquals(domain, MalMappers.mapMalStatusToDomain(mal))
        }

        val expectedManga = mapOf(
            ListStatus.CURRENT to "reading",
            ListStatus.PLANNING to "plan_to_read",
            ListStatus.COMPLETED to "completed",
            ListStatus.PAUSED to "on_hold",
            ListStatus.DROPPED to "dropped",
        )
        for ((domain, mal) in expectedManga) {
            assertEquals(mal, MalMappers.mapDomainStatusToMal(domain, MediaType.MANGA))
            assertEquals(domain, MalMappers.mapMalStatusToDomain(mal))
        }
    }

    @Test
    fun zeroTotals_mappedToNull_soOngoingTitlesNeverAutoComplete() {
        val ongoingAnime = MalMediaNodeDto(
            id = 21,
            title = "One Piece",
            numEpisodes = 0,
        )
        val mappedAnime = MalMappers.mapNodeToMediaItem(ongoingAnime, MediaType.ANIME)
        assertNull(mappedAnime.totalUnits)
        assertNull(mappedAnime.totalVolumes)

        val ongoingManga = MalMediaNodeDto(
            id = 13,
            title = "One Piece",
            numChapters = 0,
            numVolumes = 0,
        )
        val mappedManga = MalMappers.mapNodeToMediaItem(ongoingManga, MediaType.MANGA)
        assertNull(mappedManga.totalUnits)
        assertNull(mappedManga.totalVolumes)

        val finishedManga = MalMediaNodeDto(
            id = 2,
            title = "Berserk",
            numChapters = 376,
            numVolumes = 42,
        )
        val mappedFinished = MalMappers.mapNodeToMediaItem(finishedManga, MediaType.MANGA)
        assertEquals(376, mappedFinished.totalUnits)
        assertEquals(42, mappedFinished.totalVolumes)
    }

    @Test
    fun averageEpisodeDuration_convertsSecondsToMinutes() {
        assertEquals(
            24,
            MalMappers.mapNodeToMediaItem(
                MalMediaNodeDto(id = 1, title = "A", averageEpisodeDuration = 1440),
                MediaType.ANIME,
            ).averageDurationMin,
        )
        assertEquals(
            23,
            MalMappers.mapNodeToMediaItem(
                MalMediaNodeDto(id = 2, title = "B", averageEpisodeDuration = 1420),
                MediaType.ANIME,
            ).averageDurationMin,
        )
        assertNull(
            MalMappers.mapNodeToMediaItem(
                MalMediaNodeDto(id = 3, title = "C", averageEpisodeDuration = 0),
                MediaType.ANIME,
            ).averageDurationMin,
        )
        assertNull(
            MalMappers.mapNodeToMediaItem(
                MalMediaNodeDto(id = 4, title = "D", averageEpisodeDuration = null),
                MediaType.ANIME,
            ).averageDurationMin,
        )
        assertNull(
            MalMappers.mapNodeToMediaItem(
                MalMediaNodeDto(id = 5, title = "E", averageEpisodeDuration = 1440),
                MediaType.MANGA,
            ).averageDurationMin,
        )
    }

    @Test
    fun studiosAuthorsAndGenres_mappedCleanly() {
        val anime = MalMappers.mapNodeToMediaItem(
            MalMediaNodeDto(
                id = 52991,
                title = "Sousou no Frieren",
                studios = listOf(MalStudioDto(11, "Madhouse"), MalStudioDto(12, " ")),
                genres = listOf(
                    MalGenreDto(1, "Adventure"),
                    MalGenreDto(2, "Drama"),
                    MalGenreDto(3, "Adventure"),
                ),
            ),
            MediaType.ANIME,
        )
        assertEquals(listOf("Madhouse"), anime.studiosOrAuthors)
        assertEquals(setOf("Adventure", "Drama"), anime.genres)

        val manga = MalMappers.mapNodeToMediaItem(
            MalMediaNodeDto(
                id = 126287,
                title = "Sousou no Frieren",
                authors = listOf(
                    MalAuthorEdgeDto(MalAuthorNodeDto(1, firstName = "Kanehito", lastName = "Yamada")),
                    MalAuthorEdgeDto(MalAuthorNodeDto(2, firstName = "Tsukasa", lastName = "Abe")),
                    MalAuthorEdgeDto(MalAuthorNodeDto(3, firstName = null, lastName = "Solo")),
                ),
            ),
            MediaType.MANGA,
        )
        assertEquals(listOf("Kanehito Yamada", "Tsukasa Abe", "Solo"), manga.studiosOrAuthors)
    }

    @Test
    fun buildPatchFormParams_omitsNullAndBlankOptionalFields() {
        val animeEntry = UserEntry(
            malId = 52991,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 12,
            score = 9,
            repeatCount = 1,
            startDate = null,
            finishDate = "   ",
            notes = "",
            syncState = SyncState.PENDING_UPDATE,
        )
        val animeParams = MalMappers.buildPatchFormParams(animeEntry)
        assertEquals("watching", animeParams["status"])
        assertEquals("9", animeParams["score"])
        assertEquals("12", animeParams["num_watched_episodes"])
        assertEquals("1", animeParams["num_times_rewatched"])
        assertFalse(animeParams.containsKey("start_date"))
        assertFalse(animeParams.containsKey("finish_date"))
        assertFalse(animeParams.containsKey("comments"))
        assertFalse(animeParams.containsKey("num_chapters_read"))

        val mangaEntry = UserEntry(
            malId = 2,
            mediaType = MediaType.MANGA,
            status = ListStatus.COMPLETED,
            progress = 376,
            volumesProgress = 42,
            score = 10,
            repeatCount = 2,
            startDate = "2024-02-29",
            finishDate = "2025-02-29", // invalid non-leap year date must be omitted
            notes = "  Timeless classic  ",
        )
        val mangaParams = MalMappers.buildPatchFormParams(mangaEntry)
        assertEquals("completed", mangaParams["status"])
        assertEquals("10", mangaParams["score"])
        assertEquals("376", mangaParams["num_chapters_read"])
        assertEquals("42", mangaParams["num_volumes_read"])
        assertEquals("2", mangaParams["num_times_reread"])
        assertEquals("2024-02-29", mangaParams["start_date"])
        assertFalse(mangaParams.containsKey("finish_date"))
        assertEquals("Timeless classic", mangaParams["comments"])
    }

    @Test
    fun formatStrictIsoDate_validatesStrictCalendarDates() {
        assertEquals("2026-01-15", MalMappers.formatStrictIsoDate("2026-01-15"))
        assertEquals("2024-02-29", MalMappers.formatStrictIsoDate("2024-02-29"))
        assertNull(MalMappers.formatStrictIsoDate("2025-02-29"))
        assertNull(MalMappers.formatStrictIsoDate("2026-02-30"))
        assertNull(MalMappers.formatStrictIsoDate("2026-01"))
        assertNull(MalMappers.formatStrictIsoDate("2026"))
        assertNull(MalMappers.formatStrictIsoDate("15-01-2026"))
        assertNull(MalMappers.formatStrictIsoDate("   "))
        assertNull(MalMappers.formatStrictIsoDate(null))
    }

    @Test
    fun fetchFullUserList_followsPagingNextCursorUntilNull() = runTest {
        val requestedUrls = mutableListOf<String>()
        val engine = MockEngine { request ->
            val url = request.url.toString()
            requestedUrls.add(url)
            val body = when {
                url.contains("offset=2") -> """
                    {
                      "data": [
                        {
                          "node": { "id": 3, "title": "Title 3", "num_episodes": 0 },
                          "list_status": { "status": "watching", "num_episodes_watched": 10 }
                        }
                      ],
                      "paging": {}
                    }
                """.trimIndent()

                url.contains("offset=1") -> """
                    {
                      "data": [
                        {
                          "node": { "id": 2, "title": "Title 2", "num_episodes": 12 },
                          "list_status": { "status": "completed", "score": 8, "num_episodes_watched": 12 }
                        }
                      ],
                      "paging": { "next": "https://api.myanimelist.net/v2/users/@me/animelist?offset=2" }
                    }
                """.trimIndent()

                else -> """
                    {
                      "data": [
                        {
                          "node": { "id": 1, "title": "Title 1", "num_episodes": 24, "average_episode_duration": 1440 },
                          "list_status": { "status": "plan_to_watch", "num_episodes_watched": 0 }
                        }
                      ],
                      "paging": { "next": "https://api.myanimelist.net/v2/users/@me/animelist?offset=1" }
                    }
                """.trimIndent()
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }

        val apiClient = MalApiClient.createForTesting(mockHttpClient(engine))
        val progressCounts = mutableListOf<Int>()
        val results = apiClient.fetchFullUserList(MediaType.ANIME) { progressCounts.add(it) }

        assertEquals(3, requestedUrls.size)
        assertTrue(requestedUrls.first().contains("limit=1000"))
        assertTrue(requestedUrls.first().contains("nsfw=true"))
        assertTrue(requestedUrls.first().contains("num_episodes"))
        assertTrue(requestedUrls.first().contains("average_episode_duration"))
        assertTrue(requestedUrls.first().contains("studios"))
        assertEquals(listOf(1, 2, 3), progressCounts)
        assertEquals(3, results.size)
        assertEquals(24, results[0].first.averageDurationMin)
        assertEquals(ListStatus.COMPLETED, results[1].second.status)
        assertNull(results[2].first.totalUnits)
    }

    @Test
    fun deleteEntry_treats200And404AsSuccess_andThrowsOn500() = runTest {
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Delete, request.method)
            val status = when {
                request.url.encodedPath.contains("/100/") -> HttpStatusCode.OK
                request.url.encodedPath.contains("/200/") -> HttpStatusCode.NotFound
                else -> HttpStatusCode.InternalServerError
            }
            respond(content = "", status = status)
        }

        val apiClient = MalApiClient.createForTesting(mockHttpClient(engine))
        apiClient.deleteEntry(100, MediaType.ANIME)
        apiClient.deleteEntry(200, MediaType.MANGA)

        val failure = runCatching { apiClient.deleteEntry(300, MediaType.ANIME) }.exceptionOrNull()
        assertNotNull(failure)
        assertTrue(failure is MalApiException)
        assertEquals(500, (failure as MalApiException).statusCode)
    }

    @Test
    fun pkceVerifier_hasRequiredLengthAndUrlSafeCharset() {
        val allowed = Regex("^[A-Za-z0-9\\-._~]{64}$")
        val v1 = MalAuthManager.generateCodeVerifier()
        val v2 = MalAuthManager.generateCodeVerifier()

        assertEquals(64, v1.length)
        assertTrue(allowed.matches(v1))
        assertTrue(allowed.matches(v2))
        assertNotEquals(v1, v2)
    }

    @Test
    fun authorizeUrl_containsExpectedPkceParameters_andRejectsStateMismatch() = runTest {
        val tokenStore = InMemoryTokenStore()
        var tokenEndpointCalled = false
        val engine = MockEngine {
            tokenEndpointCalled = true
            respond(
                content = """{"token_type":"Bearer","expires_in":3600,"access_token":"acc","refresh_token":"ref"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = mockHttpClient(engine),
            clientIdProvider = { "test-client-id" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 1_000_000L },
        )

        val authUrl = authManager.createAuthorizationUrl()
        val savedSession = tokenStore.pkceSession
        assertNotNull(savedSession)
        assertTrue(authUrl.startsWith("https://myanimelist.net/v1/oauth2/authorize?"))
        assertTrue(authUrl.contains("code_challenge_method=plain"))
        assertTrue(authUrl.contains("client_id=test-client-id"))
        assertTrue(authUrl.contains("redirect_uri=aniarc%3A%2F%2Fauth%2Fcallback"))
        assertTrue(authUrl.contains("state=${savedSession?.state}"))

        val result = authManager.handleCallbackQuery(
            code = "auth-code-123",
            returnedState = "tampered-state",
            error = null,
        )
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is MalStateMismatchException)
        assertFalse(tokenEndpointCalled)
        assertNotNull(tokenStore.pkceSession)
    }

    @Test
    fun handleCallbackQuery_exchangesCodeOnMatchingState_andHandlesCancel() = runTest {
        val tokenStore = InMemoryTokenStore()
        val engine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://myanimelist.net/v1/oauth2/token", request.url.toString())
            respond(
                content = """{"token_type":"Bearer","expires_in":3600,"access_token":"access-1","refresh_token":"refresh-1"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = mockHttpClient(engine),
            clientIdProvider = { "test-client-id" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 10_000L },
        )

        authManager.createAuthorizationUrl()
        val validState = tokenStore.pkceSession?.state
        val success = authManager.handleCallbackQuery(
            code = "valid-code",
            returnedState = validState,
            error = null,
        )
        assertTrue(success.isSuccess)
        assertEquals("access-1", success.getOrThrow().accessToken)
        assertEquals("refresh-1", success.getOrThrow().refreshToken)
        assertEquals(3_610_000L, success.getOrThrow().expiresAtEpochMs)
        assertNull(tokenStore.pkceSession)

        authManager.createAuthorizationUrl()
        val unverifiedCancel = authManager.handleCallbackQuery(
            code = null,
            returnedState = null,
            error = "access_denied",
        )
        assertTrue(unverifiedCancel.isFailure)
        assertTrue(unverifiedCancel.exceptionOrNull() is AuthCancelledException)
        assertNotNull(tokenStore.pkceSession)

        val cancelState = tokenStore.pkceSession?.state
        val cancelResult = authManager.handleCallbackQuery(
            code = null,
            returnedState = cancelState,
            error = "access_denied",
        )
        assertTrue(cancelResult.isFailure)
        assertTrue(cancelResult.exceptionOrNull() is AuthCancelledException)
        assertNull(tokenStore.pkceSession)
    }

    @Test
    fun refreshToken_updatesStoredTokenPair() = runTest {
        val tokenStore = InMemoryTokenStore()
        tokenStore.saveTokens(
            TokenPair(
                accessToken = "old-access",
                refreshToken = "old-refresh",
                expiresAtEpochMs = 1_000L,
            ),
        )
        val engine = MockEngine {
            respond(
                content = """{"token_type":"Bearer","expires_in":7200,"access_token":"new-access","refresh_token":"new-refresh"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = mockHttpClient(engine),
            clientIdProvider = { "test-client-id" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 50_000L },
        )

        val refreshed = authManager.refreshToken("old-refresh")
        assertTrue(refreshed.isSuccess)
        assertEquals("new-access", tokenStore.readTokens()?.accessToken)
        assertEquals("new-refresh", tokenStore.readTokens()?.refreshToken)
        assertEquals(7_250_000L, tokenStore.readTokens()?.expiresAtEpochMs)
    }

    @Test
    fun authManager_stateMismatchPreservesPkceSession() = runTest {
        val tokenStore = InMemoryTokenStore()
        var exchangeCalls = 0
        val client = mockHttpClient(
            MockEngine {
                exchangeCalls += 1
                respond(
                    content = """{"token_type":"Bearer","expires_in":3600,"access_token":"ok-a","refresh_token":"ok-r"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            },
        )
        val manager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = client,
            clientIdProvider = { "test-client" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 1_000L },
        )
        tokenStore.savePkceSession(codeVerifier = "verifier-12345", state = "expected-state")

        val badResult = manager.handleCallbackQuery(
            code = "auth-code",
            returnedState = "wrong-state",
            error = null,
        )
        assertTrue(badResult.isFailure)
        assertEquals(0, exchangeCalls)
        assertNotNull("PKCE session must remain intact after spoofed callback", tokenStore.readPkceSession())

        val goodResult = manager.handleCallbackQuery(
            code = "auth-code",
            returnedState = "expected-state",
            error = null,
        )
        assertTrue(goodResult.isSuccess)
        assertEquals(1, exchangeCalls)
        assertNull("PKCE session must be cleared after successful exchange", tokenStore.readPkceSession())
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun authManager_clearsTokensAndEmitsSessionExpired_onInvalidGrantAnd401() = runTest {
        for ((status, body) in listOf(
            HttpStatusCode.BadRequest to """{"error":"invalid_grant","message":"Token revoked"}""",
            HttpStatusCode.Unauthorized to """{"error":"unauthorized"}""",
        )) {
            val tokenStore = InMemoryTokenStore()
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
        val tokenStore = InMemoryTokenStore()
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
        val tokenStore = InMemoryTokenStore()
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
}
