package com.quantavil.aniarc

import com.quantavil.aniarc.core.data.ProviderRoutedDetailExtrasRepository
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderRoutedDetailExtrasTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private fun noOpLimiter(): TokenBucketRateLimiter = TokenBucketRateLimiter(
        capacity = 50,
        refillWindowMs = 1_000L,
        clockMs = { 0L },
        delayFn = {},
    )

    private fun createAniListClient(engine: MockEngine): AniListGraphQlClient = AniListGraphQlClient(
        httpClient = HttpClient(engine),
        rateLimiter = noOpLimiter(),
        json = json,
        endpoint = "https://graphql.anilist.co",
        clockMs = { 1_000L },
        delayFn = {},
        tokenProvider = { null },
        onUnauthorized = {},
        allowNsfwProvider = { true },
    )

    private fun createJikanClient(engine: MockEngine): JikanApiClient = JikanApiClient(
        httpClient = HttpClient(engine) {
            install(ContentNegotiation) { json(json) }
        },
        rateLimiter = noOpLimiter(),
        baseUrl = "https://api.tenrai.org/v1",
        fallbackBaseUrl = null,
        clockMs = { 1_000L },
        delayFn = {},
    )

    private fun anilistExtrasResponse(): String = """
        {
          "data": {
            "Media": {
              "id": 154587,
              "idMal": 52991,
              "reviews": {
                "nodes": [
                  {
                    "id": 1,
                    "body": "Great AniList review",
                    "score": 90,
                    "rating": 12,
                    "createdAt": 1700000000,
                    "user": { "name": "ALReviewer" }
                  }
                ]
              },
              "characters": {
                "edges": [
                  {
                    "role": "MAIN",
                    "node": { "id": 10, "name": { "full": "Frieren" }, "favourites": 500 },
                    "voiceActors": [
                      { "id": 20, "name": { "full": "Atsumi Tanezaki" }, "languageV2": "Japanese" }
                    ]
                  }
                ]
              },
              "stats": {
                "scoreDistribution": [
                  { "score": 90, "amount": 60 },
                  { "score": 100, "amount": 40 }
                ],
                "statusDistribution": [
                  { "status": "CURRENT", "amount": 25 },
                  { "status": "COMPLETED", "amount": 75 }
                ]
              },
              "trailer": { "id": "dQw4w9WgXcQ", "site": "youtube" }
            }
          }
        }
    """.trimIndent()

    @Test
    fun `AniList login routes all detail extras and genres natively with zero Jikan calls`() = runTest {
        var anilistCalls = 0
        var jikanCalls = 0
        val anilistEngine = MockEngine { request ->
            anilistCalls += 1
            val payload = request.body.toByteArray().decodeToString()
            val body = if (payload.contains("GenreCollection")) {
                """{ "data": { "GenreCollection": ["Action", "Drama"] } }"""
            } else {
                anilistExtrasResponse()
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val jikanEngine = MockEngine {
            jikanCalls += 1
            error("Unexpected Jikan call during AniList session")
        }

        val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.ANILIST))
        val repo = ProviderRoutedDetailExtrasRepository(
            preferencesRepository = prefs,
            aniListGraphQlClient = createAniListClient(anilistEngine),
            jikanApiClient = createJikanClient(jikanEngine),
        )

        val key = MediaKey.forAniList(999999)
        val ids = ExternalIds(malId = null, anilistId = 999999)

        val reviews = repo.fetchReviews(key, ids, MediaType.ANIME).getOrThrow()
        val chars = repo.fetchCharacters(key, ids, MediaType.ANIME).getOrThrow()
        val stats = repo.fetchScoreStats(key, ids, MediaType.ANIME).getOrThrow()
        val videos = repo.fetchVideos(key, ids, MediaType.ANIME).getOrThrow()
        val themes = repo.fetchThemes(key, ids, MediaType.ANIME).getOrThrow()
        val genres = repo.fetchGenres(MediaType.ANIME, GenreCategory.GENRES).getOrThrow()

        assertEquals(0, jikanCalls)
        // 1 batched AniList GraphQL request for all 4 detail tabs + 1 GenreCollection request.
        assertEquals(2, anilistCalls)
        assertEquals("Action", genres.first().key)
        assertEquals("ALReviewer", reviews.single().username)
        assertEquals(9, reviews.single().score)
        assertEquals("Frieren", chars.single().name)
        assertEquals(25, stats.watching)
        assertEquals(75, stats.completed)
        assertEquals(2, stats.scores.size)
        assertEquals("dQw4w9WgXcQ", videos.single().youtubeId)
        assertTrue(themes.openings.isEmpty())
        assertTrue(themes.endings.isEmpty())
    }

    @Test
    fun `AniList failure never falls back to Jikan for reviews or score stats but does for characters`() = runTest {
        var jikanCharCalls = 0
        var jikanReviewCalls = 0
        var jikanStatsCalls = 0
        val failingAniList = MockEngine {
            respond(
                content = """{ "errors": [{ "message": "AniList down" }] }""",
                status = HttpStatusCode.InternalServerError,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val jikanEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/reviews") -> jikanReviewCalls += 1
                path.endsWith("/statistics") -> jikanStatsCalls += 1
                path.endsWith("/characters") -> jikanCharCalls += 1
            }
            respond(
                content = """{ "data": [] }""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.ANILIST))
        val repo = ProviderRoutedDetailExtrasRepository(
            preferencesRepository = prefs,
            aniListGraphQlClient = createAniListClient(failingAniList),
            jikanApiClient = createJikanClient(jikanEngine),
        )

        val key = MediaKey.forMal(52991)
        val ids = ExternalIds(malId = 52991, anilistId = 154587)

        assertTrue(repo.fetchReviews(key, ids, MediaType.ANIME).isFailure)
        assertTrue(repo.fetchScoreStats(key, ids, MediaType.ANIME).isFailure)
        assertTrue(repo.fetchCharacters(key, ids, MediaType.ANIME).isSuccess)

        assertEquals(0, jikanReviewCalls)
        assertEquals(0, jikanStatsCalls)
        assertEquals(1, jikanCharCalls)
    }

    @Test
    fun `MAL login uses Jikan for community data and AniList trailer then Jikan for videos`() = runTest {
        var anilistCalls = 0
        var jikanReviewCalls = 0
        var jikanVideoCalls = 0
        val anilistEngine = MockEngine {
            anilistCalls += 1
            respond(
                content = """{ "data": { "Media": { "trailer": { "id": "abc123XYZ", "site": "youtube" } } } }""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val jikanEngine = MockEngine { request ->
            val path = request.url.encodedPath
            when {
                path.endsWith("/reviews") -> {
                    jikanReviewCalls += 1
                    respond(
                        content = """{ "data": [] }""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                path.endsWith("/videos") -> {
                    jikanVideoCalls += 1
                    respond(
                        content = """{ "data": { "promo": [] } }""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                path.contains("/genres/") -> {
                    respond(
                        content = """{ "data": [{ "mal_id": 1, "name": "Action", "count": 100 }] }""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                else -> error("Unexpected Jikan path: $path")
            }
        }

        val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.MAL))
        val repo = ProviderRoutedDetailExtrasRepository(
            preferencesRepository = prefs,
            aniListGraphQlClient = createAniListClient(anilistEngine),
            jikanApiClient = createJikanClient(jikanEngine),
        )

        val key = MediaKey.forMal(52991)
        val ids = ExternalIds(malId = 52991, anilistId = 154587)

        repo.fetchReviews(key, ids, MediaType.ANIME).getOrThrow()
        assertEquals(0, anilistCalls)
        assertEquals(1, jikanReviewCalls)

        val videos = repo.fetchVideos(key, ids, MediaType.ANIME).getOrThrow()
        assertEquals(1, anilistCalls)
        assertEquals(0, jikanVideoCalls)
        assertEquals("abc123XYZ", videos.single().youtubeId)

        val genres = repo.fetchGenres(MediaType.ANIME, GenreCategory.GENRES).getOrThrow()
        assertEquals("1", genres.single().key)
    }
}
