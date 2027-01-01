package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.dub.DubInfoClient
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class JikanAndDubTest {
    private val testJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    private fun createClient(engine: MockEngine): HttpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(testJson)
        }
    }

    private fun createNoOpLimiter(): TokenBucketRateLimiter = TokenBucketRateLimiter(
        capacity = 100,
        refillWindowMs = 1_000L,
        clockMs = { 0L },
        delayFn = { },
    )

    @Test
    fun fetchReviews_parsesFieldsTagsSpoilerAndHelpfulVotes() = runTest {
        val engine = MockEngine { request ->
            assertEquals("api.tenrai.org", request.url.host)
            assertTrue(request.url.encodedPath.endsWith("/v1/anime/52991/reviews"))
            assertEquals("true", request.url.parameters["spoiler"])
            assertEquals("true", request.url.parameters["preliminary"])
            respond(
                content = """
                    {
                      "data": [
                        {
                          "mal_id": 1001,
                          "url": "https://myanimelist.net/reviews.php?id=1001",
                          "date": "2024-03-29T18:10:00+00:00",
                          "review": "Masterpiece pacing and score.",
                          "score": 10,
                          "tags": ["Recommended", "Well-Written"],
                          "is_spoiler": true,
                          "is_preliminary": false,
                          "episodes_watched": 28,
                          "reactions": { "overall": 420 },
                          "user": {
                            "username": "FrierenFan",
                            "images": {
                              "webp": { "image_url": "https://cdn.example/avatar.webp" },
                              "jpg": { "image_url": "https://cdn.example/avatar.jpg" }
                            }
                          }
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val api = JikanApiClient(createClient(engine), createNoOpLimiter())
        val result = api.fetchReviews(52991, MediaType.ANIME)
        assertTrue(result.isSuccess)
        val reviews = result.getOrThrow()
        assertEquals(1, reviews.size)
        val first = reviews.first()
        assertEquals(1001, first.malId)
        assertEquals("FrierenFan", first.username)
        assertEquals("https://cdn.example/avatar.webp", first.avatarUrl)
        assertEquals(10, first.score)
        assertEquals(listOf("Recommended", "Well-Written"), first.tags)
        assertTrue(first.isSpoiler)
        assertFalse(first.isPreliminary)
        assertEquals(420, first.helpfulCount)
        assertEquals(28, first.episodesWatched)
    }

    @Test
    fun fetchCharacters_sortsMainFirstAndFiltersJpEnVoiceActors() = runTest {
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "data": [
                        {
                          "character": { "mal_id": 1, "name": "Popular Supporting" },
                          "role": "Supporting",
                          "favorites": 9999,
                          "voice_actors": [
                            { "person": { "mal_id": 10, "name": "VA JP" }, "language": "Japanese" },
                            { "person": { "mal_id": 11, "name": "VA FR" }, "language": "French" }
                          ]
                        },
                        {
                          "character": { "mal_id": 2, "name": "Main Low" },
                          "role": "Main",
                          "favorites": 100,
                          "voice_actors": [
                            { "person": { "mal_id": 12, "name": "VA EN" }, "language": "English" }
                          ]
                        },
                        {
                          "character": { "mal_id": 3, "name": "Main High" },
                          "role": "Main",
                          "favorites": 5000,
                          "voice_actors": [
                            { "person": { "mal_id": 13, "name": "Main JP" }, "language": "Japanese" },
                            { "person": { "mal_id": 14, "name": "Main EN" }, "language": "English" },
                            { "person": { "mal_id": 15, "name": "Main DE" }, "language": "German" }
                          ]
                        }
                      ]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val api = JikanApiClient(createClient(engine), createNoOpLimiter())
        val chars = api.fetchCharacters(52991, MediaType.ANIME).getOrThrow()
        assertEquals(listOf("Main High", "Main Low", "Popular Supporting"), chars.map { it.name })
        assertEquals(2, chars[0].voiceActors.size)
        assertEquals(listOf("Japanese", "English"), chars[0].voiceActors.map { it.language })
        assertEquals(1, chars[2].voiceActors.size)
        assertEquals("Japanese", chars[2].voiceActors.first().language)
    }

    @Test
    fun fetchScoreStats_handlesAnimeAndMangaVariants() = runTest {
        val engine = MockEngine { request ->
            val body = if (request.url.encodedPath.contains("/anime/")) {
                """
                {
                  "data": {
                    "watching": 100,
                    "completed": 500,
                    "on_hold": 25,
                    "dropped": 15,
                    "plan_to_watch": 200,
                    "total": 840,
                    "scores": [
                      { "score": 10, "votes": 400, "percentage": 50.0 },
                      { "score": 8, "votes": 200, "percentage": 25.0 }
                    ]
                  }
                }
                """.trimIndent()
            } else {
                """
                {
                  "data": {
                    "reading": 40,
                    "completed": 160,
                    "on_hold": 10,
                    "dropped": 5,
                    "plan_to_read": 85,
                    "total": 300,
                    "scores": [
                      { "score": 9, "votes": 120, "percentage": 40.0 }
                    ]
                  }
                }
                """.trimIndent()
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val api = JikanApiClient(createClient(engine), createNoOpLimiter())
        val animeStats = api.fetchScoreStats(52991, MediaType.ANIME).getOrThrow()
        assertEquals(100, animeStats.watching)
        assertEquals(200, animeStats.planToWatch)
        assertEquals(840, animeStats.total)
        assertEquals(listOf(8, 10), animeStats.scores.map { it.score })

        val mangaStats = api.fetchScoreStats(126287, MediaType.MANGA).getOrThrow()
        assertEquals(40, mangaStats.watching)
        assertEquals(85, mangaStats.planToWatch)
        assertEquals(300, mangaStats.total)
        assertEquals(listOf(9), mangaStats.scores.map { it.score })
    }

    @Test
    fun fetchVideosAndThemes_parseCorrectly() = runTest {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            val body = when {
                path.endsWith("/videos") -> """
                    {
                      "data": {
                        "promo": [
                          {
                            "title": "PV 1",
                            "trailer": {
                              "youtube_id": "Iwr1aLEDpe4",
                              "url": "https://www.youtube.com/watch?v=Iwr1aLEDpe4",
                              "images": { "maximum_image_url": "https://img.example/pv1.jpg" }
                            }
                          }
                        ],
                        "music_videos": [
                          {
                            "title": "OP MV",
                            "video": {
                              "url": "https://youtu.be/OIBODIPC_8Y",
                              "images": { "large_image_url": "https://img.example/mv.jpg" }
                            }
                          }
                        ]
                      }
                    }
                """.trimIndent()

                path.endsWith("/themes") -> """
                    {
                      "data": {
                        "openings": ["\"Yuusha\" by YOASOBI"],
                        "endings": ["\"Anytime Anywhere\" by milet"]
                      }
                    }
                """.trimIndent()

                else -> """
                    {
                      "data": [
                        { "name": "Official Site", "url": "https://frieren-anime.jp/" },
                        { "name": "Crunchyroll", "url": "https://www.crunchyroll.com/" }
                      ]
                    }
                """.trimIndent()
            }
            respond(
                content = body,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val api = JikanApiClient(createClient(engine), createNoOpLimiter())
        val videos = api.fetchVideos(52991).getOrThrow()
        assertEquals(2, videos.size)
        assertEquals("Trailer", videos[0].kind)
        assertEquals("Iwr1aLEDpe4", videos[0].youtubeId)
        assertEquals("Music Video", videos[1].kind)
        assertEquals("OIBODIPC_8Y", videos[1].youtubeId)

        val themes = api.fetchThemes(52991).getOrThrow()
        assertEquals(1, themes.openings.size)
        assertEquals(1, themes.endings.size)
    }

    @Test
    fun getWithRetry_retriesOnceOnHttp429() = runTest {
        var attempts = 0
        val recordedDelays = mutableListOf<Long>()
        val engine = MockEngine {
            attempts += 1
            if (attempts == 1) {
                respond(
                    content = """{"status":429}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(HttpHeaders.RetryAfter, "1"),
                )
            } else {
                respond(
                    content = """{"data":{"openings":["Track 1"],"endings":[]}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        var nowMs = 0L
        val limiter = TokenBucketRateLimiter(
            capacity = 10,
            refillWindowMs = 1_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                recordedDelays.add(ms)
                nowMs += ms
            },
        )
        val api = JikanApiClient(
            httpClient = createClient(engine),
            rateLimiter = limiter,
            baseUrl = JikanApiClient.DEFAULT_BASE_URL,
            clockMs = { nowMs },
            delayFn = { ms ->
                recordedDelays.add(ms)
                nowMs += ms
            },
        )

        val result = api.fetchThemes(52991)
        assertTrue(result.isSuccess)
        assertEquals(2, attempts)
        assertEquals(listOf("Track 1"), result.getOrThrow().openings)
        assertTrue(recordedDelays.any { it == 1_000L })
    }

    @Test
    fun getWithRetry_failsOverFromPrimaryToFallbackOnServerErrorAndNetworkError() = runTest {
        val requestedHosts = mutableListOf<String>()
        val serverErrorEngine = MockEngine { request ->
            requestedHosts.add("${request.url.host}${request.url.encodedPath}")
            if (request.url.host == "api.tenrai.org") {
                respond(
                    content = """{"error":"upstream down"}""",
                    status = HttpStatusCode.BadGateway,
                )
            } else {
                respond(
                    content = """{"data":{"openings":["Fallback OP"],"endings":[]}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        val apiServerError = JikanApiClient(createClient(serverErrorEngine), createNoOpLimiter())
        val serverFallbackResult = apiServerError.fetchThemes(52991)
        assertTrue(serverFallbackResult.isSuccess)
        assertEquals(listOf("Fallback OP"), serverFallbackResult.getOrThrow().openings)
        assertEquals(
            listOf("api.tenrai.org/v1/anime/52991/themes", "api.jikan.moe/v4/anime/52991/themes"),
            requestedHosts,
        )

        val networkErrorHosts = mutableListOf<String>()
        val networkErrorEngine = MockEngine { request ->
            networkErrorHosts.add(request.url.host)
            if (request.url.host == "api.tenrai.org") {
                throw IOException("timeout")
            }
            respond(
                content = """{"data":{"openings":["Recovered OP"],"endings":[]}}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val apiNetworkError = JikanApiClient(createClient(networkErrorEngine), createNoOpLimiter())
        val networkFallbackResult = apiNetworkError.fetchThemes(52991)
        assertTrue(networkFallbackResult.isSuccess)
        assertEquals(listOf("Recovered OP"), networkFallbackResult.getOrThrow().openings)
        assertEquals(listOf("api.tenrai.org", "api.jikan.moe"), networkErrorHosts)
    }

    @Test
    fun getWithRetry_failsOverToFallbackAfterPrimary429RetryExhausted() = runTest {
        val requests = mutableListOf<String>()
        val engine = MockEngine { request ->
            requests.add(request.url.host)
            if (request.url.host == "api.tenrai.org") {
                respond(
                    content = """{"status":429}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(HttpHeaders.RetryAfter, "1"),
                )
            } else {
                respond(
                    content = """{"data":{"openings":["Fallback After 429"],"endings":[]}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )
            }
        }

        var nowMs = 0L
        val limiter = TokenBucketRateLimiter(
            capacity = 10,
            refillWindowMs = 1_000L,
            clockMs = { nowMs },
            delayFn = { ms -> nowMs += ms },
        )
        val api = JikanApiClient(
            httpClient = createClient(engine),
            rateLimiter = limiter,
            baseUrl = JikanApiClient.DEFAULT_BASE_URL,
            fallbackBaseUrl = JikanApiClient.FALLBACK_BASE_URL,
            clockMs = { nowMs },
            delayFn = { ms -> nowMs += ms },
        )

        val result = api.fetchThemes(52991)
        assertTrue(result.isSuccess)
        assertEquals(listOf("Fallback After 429"), result.getOrThrow().openings)
        assertEquals(listOf("api.tenrai.org", "api.tenrai.org", "api.jikan.moe"), requests)
    }

    @Test
    fun extractYoutubeId_handlesDirectAndCommonUrlFormats() {
        assertEquals(
            "Iwr1aLEDpe4",
            JikanApiClient.extractYoutubeId("Iwr1aLEDpe4", null, null),
        )
        assertEquals(
            "OIBODIPC_8Y",
            JikanApiClient.extractYoutubeId(null, "https://youtu.be/OIBODIPC_8Y?si=abc", null),
        )
        assertEquals(
            "abc123DEF_9",
            JikanApiClient.extractYoutubeId(null, "https://www.youtube.com/watch?feature=share&v=abc123DEF_9&t=10", null),
        )
        assertEquals(
            "xyz987UVW-1",
            JikanApiClient.extractYoutubeId(null, null, "https://www.youtube-nocookie.com/embed/xyz987UVW-1?enablejsapi=1"),
        )
        assertEquals(
            "shortID1234",
            JikanApiClient.extractYoutubeId(null, "https://www.youtube.com/shorts/shortID1234", null),
        )
        assertNull(
            JikanApiClient.extractYoutubeId("bad/id", "https://myanimelist.net/anime/52991", null),
        )
    }

    @Test
    fun dubInfoClient_parsesIndexAndProvidesO1Lookup() = runTest {
        val engine = MockEngine { request ->
            assertTrue(request.url.encodedPath.endsWith("/normal/dubbed_english.json"))
            respond(
                content = """{"dubbed":[52991,5114],"partial":[21,41467]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Plain.toString()),
            )
        }

        val client = DubInfoClient(
            httpClient = createClient(engine),
            json = testJson,
        )

        assertEquals(DubStatus.UNKNOWN, client.statusFor(52991, MediaType.ANIME))

        client.ensureLoaded(DubLanguage.ENGLISH, DubConfidence.NORMAL)

        assertTrue(client.dubIndex.value.loaded)
        assertEquals(DubStatus.DUBBED, client.statusFor(52991, MediaType.ANIME))
        assertEquals(DubStatus.PARTIAL_DUB, client.statusFor(21, MediaType.ANIME))
        assertEquals(DubStatus.SUB_ONLY, client.statusFor(999999, MediaType.ANIME))
        assertEquals(DubStatus.UNKNOWN, client.statusFor(52991, MediaType.MANGA))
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
            httpClient = createClient(engine),
            rateLimiter = createNoOpLimiter(),
            baseUrl = "https://api.tenrai.org/v1",
            fallbackBaseUrl = "https://api.jikan.moe/v4",
            clockMs = { 1_000L },
            delayFn = { },
            fallbackRateLimiter = createNoOpLimiter(),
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

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun concurrentDuplicateRequests_coalesceToSingleNetworkCall() = runTest {
        var attempts = 0
        val firstStarted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val engine = MockEngine {
            attempts += 1
            firstStarted.complete(Unit)
            release.await()
            respond(
                content = """{"data":{"openings":["Shared OP"],"endings":[]}}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val api = JikanApiClient(
            httpClient = createClient(engine),
            rateLimiter = createNoOpLimiter(),
            baseUrl = JikanApiClient.DEFAULT_BASE_URL,
            clockMs = { 1_000L },
            delayFn = { },
        )

        val first = async { api.fetchThemes(52991) }
        firstStarted.await()
        val second = async { api.fetchThemes(52991) }
        runCurrent()
        release.complete(Unit)

        val firstResult = first.await()
        val secondResult = second.await()
        assertTrue(firstResult.isSuccess)
        assertTrue(secondResult.isSuccess)
        assertEquals(listOf("Shared OP"), firstResult.getOrThrow().openings)
        assertEquals(listOf("Shared OP"), secondResult.getOrThrow().openings)
        assertEquals(1, attempts)
    }
}
