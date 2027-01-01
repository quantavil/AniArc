package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AniListDetailMappingTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private fun createClient(engine: MockEngine): AniListGraphQlClient = AniListGraphQlClient(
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
        tokenProvider = { "test-access-token" },
        onUnauthorized = {},
        allowNsfwProvider = { true },
    )

    @Test
    fun `fetchMediaDetail maps enrichment relations recommendations and strips html description`() = runTest {
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "data": {
                        "Media": {
                          "id": 154587,
                          "idMal": 52991,
                          "type": "ANIME",
                          "title": { "romaji": "Sousou no Frieren", "english": "Frieren" },
                          "coverImage": { "extraLarge": "https://img.example/cover.jpg", "color": "#4466AA" },
                          "bannerImage": "https://img.example/banner.jpg",
                          "format": "TV",
                          "status": "RELEASING",
                          "episodes": 28,
                          "averageScore": 91,
                          "startDate": { "year": 2023, "month": 9, "day": 29 },
                          "description": "Line one.<br><br>Line <i>two</i> &amp; more.",
                          "nextAiringEpisode": { "episode": 10, "airingAt": 1700003600 },
                          "studios": { "nodes": [{ "id": 11, "name": "Madhouse" }] },
                          "relations": {
                            "edges": [
                              {
                                "relationType": "SOURCE",
                                "node": {
                                  "id": 118586,
                                  "idMal": 126287,
                                  "type": "MANGA",
                                  "title": { "english": "Frieren Manga" },
                                  "coverImage": { "large": "https://img.example/manga.jpg" },
                                  "averageScore": 88
                                }
                              },
                              {
                                "relationType": "SIDE_STORY",
                                "node": {
                                  "id": 200001,
                                  "idMal": null,
                                  "type": "MANGA",
                                  "title": { "romaji": "AniList Only Spin-off" },
                                  "coverImage": { "large": "https://img.example/spinoff.jpg" },
                                  "averageScore": 75
                                }
                              }
                            ]
                          },
                          "recommendations": {
                            "nodes": [
                              {
                                "mediaRecommendation": {
                                  "id": 1,
                                  "idMal": 1,
                                  "type": "ANIME",
                                  "title": { "romaji": "Cowboy Bebop" },
                                  "averageScore": 86
                                }
                              }
                            ]
                          }
                        }
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val detail = createClient(engine).fetchMediaDetail(154587, MediaType.ANIME)

        assertEquals("Line one.\n\nLine two & more.", detail.media.synopsis)
        assertEquals("mal:52991", detail.media.mediaKey)
        assertEquals("2023-09-29", detail.startDate)
        assertNotNull(detail.enrichment)
        assertEquals("mal:52991", detail.enrichment?.mediaKey)
        assertEquals("https://img.example/banner.jpg", detail.enrichment?.bannerUrl)
        assertEquals(10, detail.enrichment?.nextEpisodeNumber)
        assertEquals(1, detail.studios.size)
        assertEquals("Madhouse", detail.studios.single().name)
        assertEquals(2, detail.relations.size)
        assertEquals("source", detail.relations[0].relationType)
        assertEquals("mal:52991", detail.relations[0].sourceMediaKey)
        assertEquals("mal:126287", detail.relations[0].targetMediaKey)
        assertEquals("side_story", detail.relations[1].relationType)
        assertEquals("mal:52991", detail.relations[1].sourceMediaKey)
        assertEquals("al:200001", detail.relations[1].targetMediaKey)
        assertEquals(1, detail.recommendations.size)
        assertEquals("Cowboy Bebop", detail.recommendations.single().titleRomaji)
        assertEquals("mal:1", detail.recommendations.single().mediaKey)
    }
}
