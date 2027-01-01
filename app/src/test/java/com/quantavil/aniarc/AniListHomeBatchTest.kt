package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AniListHomeBatchTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private fun createClient(engine: MockEngine, allowNsfwProvider: suspend () -> Boolean = { true }): AniListGraphQlClient =
        AniListGraphQlClient(
            httpClient = HttpClient(engine),
            rateLimiter = TokenBucketRateLimiter(
                capacity = 50,
                refillWindowMs = 60_000L,
                clockMs = { 1_000L },
                delayFn = {},
            ),
            json = json,
            endpoint = "https://graphql.anilist.co",
            clockMs = { 1_700_000_000_000L },
            delayFn = {},
            tokenProvider = { null },
            onUnauthorized = {},
            allowNsfwProvider = allowNsfwProvider,
        )

    @Test
    fun `fetchHomeCatalogBatch serves all requested groups in one HTTP call and extracts enrichments`() = runTest {
        var requestCount = 0
        var capturedQuery = ""
        val engine = MockEngine { request ->
            requestCount += 1
            val rawBody = request.body.toByteArray().decodeToString()
            capturedQuery = json.parseToJsonElement(rawBody).jsonObject["query"]?.jsonPrimitive?.content.orEmpty()
            respond(
                content = """
                    {
                      "data": {
                        "seasonal": {
                          "media": [
                            {
                              "id": 154587,
                              "idMal": 52991,
                              "type": "ANIME",
                              "title": { "romaji": "Sousou no Frieren", "english": "Frieren" },
                              "coverImage": {
                                "extraLarge": "https://img.example/frieren_xl.jpg",
                                "color": "#4466AA"
                              },
                              "bannerImage": "https://img.example/frieren_banner.jpg",
                              "format": "TV",
                              "status": "RELEASING",
                              "averageScore": 91,
                              "nextAiringEpisode": { "episode": 12, "airingAt": 1700003600 }
                            }
                          ]
                        },
                        "upcoming": {
                          "media": [
                            {
                              "id": 200001,
                              "idMal": null,
                              "type": "ANIME",
                              "title": { "romaji": "AniList Only Upcoming" },
                              "coverImage": {
                                "extraLarge": "https://img.example/upcoming_xl.jpg",
                                "color": "#FF5522"
                              },
                              "bannerImage": "https://img.example/upcoming_banner.jpg",
                              "format": "MOVIE",
                              "status": "NOT_YET_RELEASED"
                            }
                          ]
                        },
                        "topManhwa": {
                          "media": [
                            {
                              "id": 300001,
                              "idMal": 121496,
                              "type": "MANGA",
                              "title": { "romaji": "Solo Leveling" },
                              "format": "MANGA",
                              "averageScore": 86
                            }
                          ]
                        }
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val groups = setOf(HomeCatalogKey.SEASONAL, HomeCatalogKey.UPCOMING, HomeCatalogKey.TOP_MANHWA)
        val batch = createClient(engine).fetchHomeCatalogBatch(
            groups = groups,
            year = 2026,
            season = "fall",
            limit = 18,
        )

        assertEquals(1, requestCount)
        assertTrue(capturedQuery.contains("seasonal: Page("))
        assertTrue(capturedQuery.contains("upcoming: Page("))
        assertTrue(capturedQuery.contains("topManhwa: Page("))
        assertTrue(capturedQuery.contains("countryOfOrigin: KR"))
        assertTrue(capturedQuery.contains("bannerImage"))
        assertTrue(capturedQuery.contains("nextAiringEpisode"))

        val seasonal = batch.results[HomeCatalogKey.SEASONAL]?.getOrThrow().orEmpty()
        assertEquals(1, seasonal.size)
        assertEquals("mal:52991", seasonal.single().mediaKey)

        val upcoming = batch.results[HomeCatalogKey.UPCOMING]?.getOrThrow().orEmpty()
        assertEquals(1, upcoming.size)
        assertEquals("al:200001", upcoming.single().mediaKey)

        val manhwa = batch.results[HomeCatalogKey.TOP_MANHWA]?.getOrThrow().orEmpty()
        assertEquals(1, manhwa.size)
        assertEquals(MediaType.MANGA, manhwa.single().mediaType)
        assertEquals(1, manhwa.single().rank)

        assertEquals(2, batch.enrichments.size)
        val frierenEnrich = batch.enrichments.firstOrNull { it.mediaKey == "mal:52991" }
        assertNotNull(frierenEnrich)
        assertEquals("https://img.example/frieren_banner.jpg", frierenEnrich?.bannerUrl)
        assertEquals("https://img.example/frieren_xl.jpg", frierenEnrich?.hdCoverUrl)
        assertEquals(12, frierenEnrich?.nextEpisodeNumber)

        val upcomingEnrich = batch.enrichments.firstOrNull { it.mediaKey == "al:200001" }
        assertNotNull(upcomingEnrich)
        assertEquals("https://img.example/upcoming_banner.jpg", upcomingEnrich?.bannerUrl)
    }

    @Test
    fun `fetchHomeCatalogBatch includes isAdult false variable when NSFW disabled`() = runTest {
        var capturedBody = ""
        val engine = MockEngine { request ->
            capturedBody = request.body.toByteArray().decodeToString()
            respond(
                content = """{ "data": { "popularAnime": { "media": [] } } }""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        createClient(engine, allowNsfwProvider = { false }).fetchHomeCatalogBatch(
            groups = setOf(HomeCatalogKey.POPULAR_ANIME),
            year = 2026,
            season = "winter",
            limit = 18,
        )

        val root = json.parseToJsonElement(capturedBody).jsonObject
        val query = root["query"]?.jsonPrimitive?.content.orEmpty()
        val isAdultVar = root["variables"]?.jsonObject?.get("isAdult")?.jsonPrimitive?.content
        assertTrue(query.contains("isAdult: \$isAdult"))
        assertEquals("false", isAdultVar)
    }
}
