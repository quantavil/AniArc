package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.mal.MalApiClient
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.installMalBearerAuth
import com.quantavil.aniarc.core.security.PkceSession
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class MalTestTokenStore : TokenStore {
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

class MalApiClientTest {
    private val testJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun jsonClient(engine: MockEngine): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(testJson)
        }
    }

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    @Test
    fun bearerAuth_proactivelyRefreshesTokenWithinSkewWindow() = runTest {
        val tokenStore = MalTestTokenStore()
        tokenStore.saveTokens(
            TokenPair(
                accessToken = "old-access",
                refreshToken = "old-refresh",
                expiresAtEpochMs = System.currentTimeMillis() + 30_000L,
            ),
        )
        var refreshCalls = 0
        val tokenEngine = MockEngine {
            refreshCalls += 1
            respond(
                content = """{"token_type":"Bearer","expires_in":7200,"access_token":"new-access","refresh_token":"new-refresh"}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = jsonClient(tokenEngine),
            clientIdProvider = { "test-client-id" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 1_000_000L },
        )

        var authorizationHeader: String? = null
        val apiEngine = MockEngine { request ->
            authorizationHeader = request.headers[HttpHeaders.Authorization]
            respond(
                content = """{"id":1,"name":"tester"}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val apiClient = MalApiClient.createForTesting(
            jsonClient(apiEngine).config {
                installMalBearerAuth(tokenStore = tokenStore, authManager = authManager)
            },
        )

        val profile = apiClient.fetchCurrentUser()
        assertEquals("tester", profile.name)
        assertEquals(1, refreshCalls)
        assertEquals("Bearer new-access", authorizationHeader)
        assertEquals("new-access", tokenStore.readTokens()?.accessToken)
        assertEquals("new-refresh", tokenStore.readTokens()?.refreshToken)
    }

    @Test
    fun bearerAuth_doesNotRefreshTokenFarFromExpiry() = runTest {
        val tokenStore = MalTestTokenStore()
        tokenStore.saveTokens(
            TokenPair(
                accessToken = "far-access",
                refreshToken = "far-refresh",
                expiresAtEpochMs = System.currentTimeMillis() + 3_600_000L,
            ),
        )
        val tokenEngine = MockEngine {
            error("Token endpoint must not be called when token is still fresh")
        }
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = jsonClient(tokenEngine),
            clientIdProvider = { "test-client-id" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 1_000_000L },
        )

        var authorizationHeader: String? = null
        val apiEngine = MockEngine { request ->
            authorizationHeader = request.headers[HttpHeaders.Authorization]
            respond(
                content = """{"id":1,"name":"tester"}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val apiClient = MalApiClient.createForTesting(
            jsonClient(apiEngine).config {
                installMalBearerAuth(tokenStore = tokenStore, authManager = authManager)
            },
        )

        apiClient.fetchCurrentUser()
        assertEquals("Bearer far-access", authorizationHeader)
    }

    @Test
    fun publicCatalogRequests_useClientIdWithoutBearerToken() = runTest {
        val tokenStore = MalTestTokenStore()
        tokenStore.saveTokens(
            TokenPair(
                accessToken = "user-access",
                refreshToken = "user-refresh",
                expiresAtEpochMs = System.currentTimeMillis() + 3_600_000L,
            ),
        )
        val authManager = MalAuthManager(
            tokenStore = tokenStore,
            httpClient = jsonClient(MockEngine { error("Token endpoint must not be called") }),
            clientIdProvider = { "test-client-id" },
            redirectUri = "aniarc://auth/callback",
            clockMs = { 1_000_000L },
        )

        data class RecordedRequest(val path: String, val authorization: String?, val clientIdHeader: String?)

        val recorded = mutableListOf<RecordedRequest>()
        val apiEngine = MockEngine { request ->
            recorded += RecordedRequest(
                path = request.url.encodedPath,
                authorization = request.headers[HttpHeaders.Authorization],
                clientIdHeader = request.headers["X-MAL-CLIENT-ID"],
            )
            val body = when {
                request.url.encodedPath.endsWith("/users/@me") -> """{"id":1,"name":"tester"}"""
                request.url.encodedPath.endsWith("/anime/52991") -> """{"id":52991,"title":"Frieren"}"""
                else -> """{"data":[]}"""
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val apiClient = MalApiClient.createForTesting(
            httpClient = jsonClient(apiEngine).config {
                installMalBearerAuth(tokenStore = tokenStore, authManager = authManager)
            },
            clientIdProvider = { "test-client-id" },
        )

        apiClient.fetchRankings(MediaType.ANIME, "all")
        apiClient.searchMedia("frieren", MediaType.ANIME)
        apiClient.fetchSeasonalAnime(2026, "winter")
        apiClient.fetchMediaDetail(52991, MediaType.ANIME)
        apiClient.fetchSuggestions()
        apiClient.fetchCurrentUser()

        val publicRequests = recorded.dropLast(2)
        assertEquals(4, publicRequests.size)
        publicRequests.forEach { request ->
            assertNull("Public catalog request ${request.path} must not send bearer", request.authorization)
            assertEquals("test-client-id", request.clientIdHeader)
        }
        val suggestions = recorded[recorded.size - 2]
        assertEquals("/v2/anime/suggestions", suggestions.path)
        assertEquals("Bearer user-access", suggestions.authorization)
        assertNull(suggestions.clientIdHeader)
        val authenticated = recorded.last()
        assertEquals("/v2/users/@me", authenticated.path)
        assertEquals("Bearer user-access", authenticated.authorization)
        assertNull(authenticated.clientIdHeader)
    }

    @Test
    fun malApiClient_pacesRequestsThroughTokenBucketRateLimiter() = runTest {
        var nowMs = 0L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 1,
            refillWindowMs = 1_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )
        val apiEngine = MockEngine {
            respond(
                content = """{"data":[]}""",
                status = HttpStatusCode.OK,
                headers = jsonHeaders(),
            )
        }
        val apiClient = MalApiClient.createForTesting(
            httpClient = jsonClient(apiEngine),
            rateLimiter = limiter,
        )

        apiClient.fetchRankings(MediaType.ANIME, "all")
        apiClient.fetchRankings(MediaType.ANIME, "airing")

        assertEquals(listOf(1_000L), delays)
    }
}
