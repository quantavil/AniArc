package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.network.anilist.AniListFuzzyDateDto
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.anilist.AniListMappers
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class AniListMappersAndClientTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun createRateLimiter(
        clockMs: () -> Long = { 1_000L },
        delayFn: suspend (Long) -> Unit = {},
    ): TokenBucketRateLimiter = TokenBucketRateLimiter(
        capacity = 50,
        refillWindowMs = 60_000L,
        clockMs = clockMs,
        delayFn = delayFn,
    )

    private fun createClient(
        engine: MockEngine,
        rateLimiter: TokenBucketRateLimiter = createRateLimiter(),
        tokenProvider: suspend () -> String? = { "test-access-token" },
        onUnauthorized: suspend () -> Unit = {},
        clockMs: () -> Long = { 1_700_000_000_000L },
        delayFn: suspend (Long) -> Unit = {},
    ): AniListGraphQlClient = AniListGraphQlClient(
        httpClient = HttpClient(engine),
        rateLimiter = rateLimiter,
        json = json,
        endpoint = "https://graphql.anilist.co",
        clockMs = clockMs,
        delayFn = delayFn,
        tokenProvider = tokenProvider,
        onUnauthorized = onUnauthorized,
    )

    @Test
    fun `fetchCurrentUser maps profile and score format`() = runTest {
        val engine = MockEngine { request ->
            assertEquals("Bearer test-access-token", request.headers[HttpHeaders.Authorization])
            respond(
                content = """
                    {
                      "data": {
                        "Viewer": {
                          "id": 42,
                          "name": "AniUser",
                          "avatar": { "large": "https://img.example/avatar.png" },
                          "mediaListOptions": { "scoreFormat": "POINT_10_DECIMAL" }
                        }
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val result = createClient(engine).fetchCurrentUser()

        assertEquals(42, result.userId)
        assertEquals("AniUser", result.profile.username)
        assertEquals("https://img.example/avatar.png", result.profile.avatarUrl)
        assertEquals(ScoreFormat.POINT_10_DECIMAL, result.scoreFormat)
    }

    @Test
    fun `fetchFullUserList deduplicates custom lists prefers standard list handles repeating and null idMal`() = runTest {
        var callCount = 0
        val engine = MockEngine {
            callCount += 1
            val body = if (callCount == 1) {
                """
                    {
                      "data": {
                        "Viewer": {
                          "id": 7,
                          "name": "Reader",
                          "mediaListOptions": { "scoreFormat": "POINT_100" }
                        }
                      }
                    }
                """.trimIndent()
            } else {
                """
                    {
                      "data": {
                        "MediaListCollection": {
                          "lists": [
                            {
                              "name": "Custom Favs",
                              "isCustomList": true,
                              "entries": [
                                {
                                  "id": 1001,
                                  "mediaId": 500,
                                  "status": "REPEATING",
                                  "score": 90,
                                  "progress": 12,
                                  "progressVolumes": 2,
                                  "repeat": 1,
                                  "private": true,
                                  "notes": "custom-copy",
                                  "updatedAt": 1700000100,
                                  "media": {
                                    "id": 500,
                                    "idMal": null,
                                    "type": "MANGA",
                                    "title": { "romaji": "Solo Manhwa", "english": "Solo Manhwa EN" },
                                    "coverImage": { "extraLarge": "https://img.example/500.jpg" },
                                    "chapters": 120,
                                    "volumes": 10,
                                    "averageScore": 84
                                  }
                                }
                              ]
                            },
                            {
                              "name": "Reading",
                              "isCustomList": false,
                              "entries": [
                                {
                                  "id": 1001,
                                  "mediaId": 500,
                                  "status": "REPEATING",
                                  "score": 95,
                                  "progress": 15,
                                  "progressVolumes": 3,
                                  "repeat": 2,
                                  "private": false,
                                  "notes": "standard-copy",
                                  "updatedAt": 1700000200,
                                  "media": {
                                    "id": 500,
                                    "idMal": null,
                                    "type": "MANGA",
                                    "title": { "romaji": "Solo Manhwa", "english": "Solo Manhwa EN" },
                                    "coverImage": { "extraLarge": "https://img.example/500.jpg" },
                                    "chapters": 120,
                                    "volumes": 10,
                                    "averageScore": 84
                                  }
                                }
                              ]
                            }
                          ]
                        }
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

        val items = createClient(engine).fetchFullUserList(MediaType.MANGA)

        assertEquals(1, items.size)
        val (media, remoteEntry) = items.single()
        assertEquals(0, media.malId)
        assertEquals(500, media.anilistId)
        assertEquals("al:500", media.mediaKey)
        assertEquals("Solo Manhwa", media.titleRomaji)
        assertEquals("1001", remoteEntry.remoteEntryId)
        assertEquals(500, remoteEntry.anilistMediaId)
        assertEquals("al:500", remoteEntry.entry.mediaKey)
        assertEquals(TrackerProvider.ANILIST, remoteEntry.entry.provider)
        assertEquals("1001", remoteEntry.entry.remoteEntryId)
        assertEquals(ListStatus.CURRENT, remoteEntry.entry.status)
        assertTrue(remoteEntry.isRepeating)
        assertTrue(remoteEntry.entry.isRepeating)
        assertFalse(remoteEntry.isPrivate)
        assertFalse(remoteEntry.entry.isPrivate)
        assertEquals("standard-copy", remoteEntry.entry.notes)
        assertEquals(15, remoteEntry.entry.progress)
        assertEquals(3, remoteEntry.entry.volumesProgress)
        assertEquals(95f, remoteEntry.entry.scoreRaw)
        assertEquals(10, remoteEntry.entry.score)
    }

    @Test
    fun `saveMediaListEntry sends scoreRaw omits blank optional fields and returns remoteEntryId`() = runTest {
        var capturedVariables: String? = null
        val engine = MockEngine { request ->
            val rawBody = request.body.toByteArray().decodeToString()
            capturedVariables = json.parseToJsonElement(rawBody).jsonObject["variables"]?.toString()
            respond(
                content = """
                    {
                      "data": {
                        "SaveMediaListEntry": {
                          "id": 999,
                          "mediaId": 21,
                          "status": "CURRENT",
                          "score": 85,
                          "progress": 6,
                          "repeat": 0,
                          "private": false,
                          "updatedAt": 1700000500,
                          "media": { "id": 21, "idMal": 21 }
                        }
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val entry = UserEntry(
            malId = 21,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 6,
            score = 8,
            scoreRaw = 85f,
            notes = null,
            startDate = null,
            finishDate = null,
            provider = TrackerProvider.ANILIST,
            mediaKey = "mal:21",
        )
        val saved = createClient(engine).saveMediaListEntry(anilistMediaId = 21, entry = entry)

        val vars = json.parseToJsonElement(requireNotNull(capturedVariables)).jsonObject
        assertEquals("21", vars["mediaId"]?.jsonPrimitive?.content)
        assertEquals("85", vars["scoreRaw"]?.jsonPrimitive?.content)
        assertEquals("CURRENT", vars["status"]?.jsonPrimitive?.content)
        assertEquals("false", vars["private"]?.jsonPrimitive?.content)
        assertNull(vars["notes"])
        assertNull(vars["startedAt"])
        assertNull(vars["completedAt"])
        assertEquals("999", saved.remoteEntryId)
        assertEquals("999", saved.entry.remoteEntryId)
        assertEquals(TrackerProvider.ANILIST, saved.entry.provider)
        assertEquals("mal:21", saved.entry.mediaKey)
        assertEquals(21, saved.anilistMediaId)
        assertEquals(85f, saved.entry.scoreRaw)
    }

    @Test
    fun `saveMediaListEntry sends REPEATING and private flags from UserEntry`() = runTest {
        var capturedVariables: String? = null
        val engine = MockEngine { request ->
            val rawBody = request.body.toByteArray().decodeToString()
            capturedVariables = json.parseToJsonElement(rawBody).jsonObject["variables"]?.toString()
            respond(
                content = """
                    {
                      "data": {
                        "SaveMediaListEntry": {
                          "id": 1002,
                          "mediaId": 500,
                          "status": "REPEATING",
                          "score": 90,
                          "progress": 4,
                          "repeat": 1,
                          "private": true,
                          "updatedAt": 1700000600,
                          "media": { "id": 500, "idMal": null }
                        }
                      }
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val entry = UserEntry(
            malId = 0,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 4,
            score = 9,
            scoreRaw = 90f,
            repeatCount = 1,
            provider = TrackerProvider.ANILIST,
            remoteEntryId = "1002",
            isRepeating = true,
            isPrivate = true,
            mediaKey = "al:500",
        )
        val saved = createClient(engine).saveMediaListEntry(anilistMediaId = 500, entry = entry)

        val vars = json.parseToJsonElement(requireNotNull(capturedVariables)).jsonObject
        assertEquals("REPEATING", vars["status"]?.jsonPrimitive?.content)
        assertEquals("true", vars["private"]?.jsonPrimitive?.content)
        assertEquals("al:500", saved.entry.mediaKey)
        assertEquals(TrackerProvider.ANILIST, saved.entry.provider)
        assertEquals("1002", saved.entry.remoteEntryId)
        assertTrue(saved.entry.isRepeating)
        assertTrue(saved.entry.isPrivate)
    }

    @Test
    fun `deleteMediaListEntry sends entry id not mediaId`() = runTest {
        var capturedId: String? = null
        val engine = MockEngine { request ->
            val rawBody = request.body.toByteArray().decodeToString()
            capturedId = json.parseToJsonElement(rawBody)
                .jsonObject["variables"]?.jsonObject?.get("id")?.jsonPrimitive?.content
            respond(
                content = """{ "data": { "DeleteMediaListEntry": { "deleted": true } } }""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        createClient(engine).deleteMediaListEntry("7771")

        assertEquals("7771", capturedId)
    }

    @Test
    fun `mutation 422 throws PermanentSyncException`() = runTest {
        val engine = MockEngine {
            respond(
                content = """{ "errors": [{ "message": "Invalid input" }] }""",
                status = HttpStatusCode.UnprocessableEntity,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        try {
            createClient(engine).deleteMediaListEntry("123")
            fail("Expected PermanentSyncException")
        } catch (e: PermanentSyncException) {
            assertEquals(422, e.statusCode)
        }
    }

    @Test
    fun `partial GraphQL errors are treated as failure`() = runTest {
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "data": { "Page": { "media": [] } },
                      "errors": [{ "message": "Field error in query", "status": 400 }]
                    }
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        try {
            createClient(engine).searchMedia("frieren", MediaType.ANIME)
            fail("Expected IOException on GraphQL errors")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty().contains("Field error in query"))
        }
    }

    @Test
    fun `HTTP 401 clears tokens emits sessionExpired and throws AuthRequiredException`() = runTest {
        var unauthorizedCalled = false
        val engine = MockEngine {
            respond(
                content = """{ "errors": [{ "message": "Invalid token" }] }""",
                status = HttpStatusCode.Unauthorized,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = createClient(
            engine = engine,
            onUnauthorized = { unauthorizedCalled = true },
        )

        var emitted = false
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            client.sessionExpired.first()
            emitted = true
        }

        try {
            client.fetchCurrentUser()
            fail("Expected AuthRequiredException")
        } catch (_: AuthRequiredException) {
            // expected
        }
        collector.join()

        assertTrue(unauthorizedCalled)
        assertTrue(emitted)
    }

    @Test
    fun `rate limit headers are forwarded to TokenBucketRateLimiter`() = runTest {
        var nowMs = 10_000L
        val recordedDelays = mutableListOf<Long>()
        val limiter = createRateLimiter(
            clockMs = { nowMs },
            delayFn = { ms ->
                recordedDelays += ms
                nowMs += ms
            },
        )
        val engine = MockEngine {
            respond(
                content = """{ "data": { "Page": { "media": [] } } }""",
                status = HttpStatusCode.OK,
                headers = headersOf(
                    HttpHeaders.ContentType to listOf(ContentType.Application.Json.toString()),
                    "X-RateLimit-Limit" to listOf("30"),
                    "X-RateLimit-Remaining" to listOf("0"),
                    "X-RateLimit-Reset" to listOf("15"),
                ),
            )
        }
        val client = createClient(engine = engine, rateLimiter = limiter)

        client.searchMedia("naruto", MediaType.ANIME)
        client.searchMedia("bleach", MediaType.ANIME)

        assertTrue(recordedDelays.isNotEmpty())
        assertEquals(5_000L, recordedDelays.first())
    }

    @Test
    fun `searchMedia fetchSeasonalAnime and fetchRankings map items properly`() = runTest {
        val engine = MockEngine {
            respond(
                content = """
                    {
                      "data": {
                        "Page": {
                          "media": [
                            {
                              "id": 154587,
                              "idMal": 52991,
                              "type": "ANIME",
                              "title": { "romaji": "Sousou no Frieren", "english": "Frieren" },
                              "coverImage": { "extraLarge": "https://img.example/frieren.jpg" },
                              "format": "TV",
                              "status": "FINISHED",
                              "episodes": 28,
                              "averageScore": 91,
                              "popularity": 500000,
                              "season": "FALL",
                              "seasonYear": 2023,
                              "genres": ["Adventure", "Drama"]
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
        val client = createClient(engine)

        val search = client.searchMedia("frieren", MediaType.ANIME)
        val seasonal = client.fetchSeasonalAnime(2023, "fall")
        val rankings = client.fetchRankings(MediaType.ANIME, "all")

        assertEquals(1, search.size)
        assertEquals(52991, search.single().malId)
        assertEquals(154587, search.single().anilistId)
        assertEquals("mal:52991", search.single().mediaKey)
        assertEquals(9.1f, search.single().meanScore)
        assertEquals("tv", search.single().format)
        assertEquals("finished_airing", search.single().airingStatus)
        assertEquals(1, seasonal.size)
        assertEquals(1, rankings.size)
        assertEquals(1, rankings.single().rank)
    }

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

    @Test
    fun `fuzzy date round trip and score format and status mapping`() {
        val dto = AniListFuzzyDateDto(year = 2024, month = 4, day = 5)
        val formatted = AniListMappers.formatFuzzyDate(dto)
        assertEquals("2024-04-05", formatted)

        val input = AniListMappers.parseFuzzyDate(formatted)
        assertEquals(2024, input?.year)
        assertEquals(4, input?.month)
        assertEquals(5, input?.day)

        assertNull(AniListMappers.formatFuzzyDate(AniListFuzzyDateDto(year = 2024, month = 4, day = null)))
        assertNull(AniListMappers.parseFuzzyDate("2024-02-31"))

        assertEquals(ScoreFormat.POINT_3, AniListMappers.parseScoreFormat("POINT_3"))
        assertEquals(ScoreFormat.POINT_5, AniListMappers.parseScoreFormat("POINT_5"))
        assertEquals(ScoreFormat.POINT_10, AniListMappers.parseScoreFormat("UNKNOWN"))

        val (status, repeating) = AniListMappers.mapStatusFromAniList("REPEATING")
        assertEquals(ListStatus.CURRENT, status)
        assertTrue(repeating)
        assertEquals("REPEATING", AniListMappers.mapStatusToAniList(ListStatus.CURRENT, isRepeating = true))
        assertEquals("CURRENT", AniListMappers.mapStatusToAniList(ListStatus.CURRENT, isRepeating = false))
    }
}
