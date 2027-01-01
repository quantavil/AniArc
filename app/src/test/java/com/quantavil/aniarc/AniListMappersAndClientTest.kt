package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListFuzzyDateDto
import com.quantavil.aniarc.core.network.anilist.AniListGraphQlClient
import com.quantavil.aniarc.core.network.anilist.AniListMappers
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
import kotlinx.serialization.json.JsonNull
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
        explicitNulls = false
    }

    private fun createRateLimiter(clockMs: () -> Long = { 1_000L }, delayFn: suspend (Long) -> Unit = {}): TokenBucketRateLimiter =
        TokenBucketRateLimiter(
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
        allowNsfwProvider: suspend () -> Boolean = { true },
    ): AniListGraphQlClient = AniListGraphQlClient(
        httpClient = HttpClient(engine),
        rateLimiter = rateLimiter,
        json = json,
        endpoint = "https://graphql.anilist.co",
        clockMs = clockMs,
        delayFn = delayFn,
        tokenProvider = tokenProvider,
        onUnauthorized = onUnauthorized,
        allowNsfwProvider = allowNsfwProvider,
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
    fun `saveMediaListEntry sends scoreRaw explicit nulls for cleared optional fields and returns remoteEntryId`() = runTest {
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
        assertEquals(JsonNull, vars["notes"])
        assertEquals(JsonNull, vars["startedAt"])
        assertEquals(JsonNull, vars["completedAt"])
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
    fun `HTTP 401 invokes unauthorized handler and throws AuthRequiredException`() = runTest {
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

        try {
            client.fetchCurrentUser()
            fail("Expected AuthRequiredException")
        } catch (_: AuthRequiredException) {
            // expected
        }

        assertTrue(unauthorizedCalled)
    }

    @Test
    fun `non-success HTTP response maps to IOException`() = runTest {
        val engine = MockEngine {
            respond(
                content = """{ "errors": [{ "message": "Bad request" }] }""",
                status = HttpStatusCode.BadRequest,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        try {
            createClient(engine).searchMedia("frieren", MediaType.ANIME)
            fail("Expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty().contains("HTTP 400"))
        }
    }

    @Test
    fun `malformed GraphQL response maps to IOException`() = runTest {
        val engine = MockEngine {
            respond(
                content = "not-json",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        try {
            createClient(engine).searchMedia("frieren", MediaType.ANIME)
            fail("Expected IOException")
        } catch (_: IOException) {
            // expected
        }
    }

    @Test
    fun `catalog queries filter adult content when NSFW is disabled`() = runTest {
        val capturedBodies = mutableListOf<String>()
        val engine = MockEngine { request ->
            capturedBodies += request.body.toByteArray().decodeToString()
            respond(
                content = """{ "data": { "Page": { "media": [] } } }""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = createClient(engine = engine, allowNsfwProvider = { false })

        client.searchMedia("frieren", MediaType.ANIME)
        client.fetchSeasonalAnime(2023, "fall")
        client.fetchRankings(MediaType.ANIME, "all")

        assertEquals(3, capturedBodies.size)
        capturedBodies.forEach { body ->
            val vars = json.parseToJsonElement(body).jsonObject["variables"]?.jsonObject
            assertEquals("false", vars?.get("isAdult")?.jsonPrimitive?.content)
        }

        capturedBodies.clear()
        val allowedClient = createClient(engine = engine, allowNsfwProvider = { true })
        allowedClient.searchMedia("frieren", MediaType.ANIME)
        val allowedVars = json.parseToJsonElement(capturedBodies.single()).jsonObject["variables"]?.jsonObject
        assertNull(allowedVars?.get("isAdult"))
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
}
