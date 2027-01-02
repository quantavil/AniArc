package com.quantavil.aniarc

import androidx.work.ListenableWorker
import com.quantavil.aniarc.core.database.MediaMergePolicy
import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.database.entity.decodeStringList
import com.quantavil.aniarc.core.database.entity.decodeStringSet
import com.quantavil.aniarc.core.database.entity.encodeStringCollection
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import com.quantavil.aniarc.core.network.github.ReleaseUpdaterClient
import com.quantavil.aniarc.core.sync.SyncWorker
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnrichmentAndSyncTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    @Test
    fun aniListBatching_splits120IdsStrictlyInto50_50_20() = runTest {
        val batchSizes = mutableListOf<Int>()
        val engine = MockEngine { request ->
            val rawBody = (request.body as? OutgoingContent.ByteArrayContent)
                ?.bytes()
                ?.decodeToString()
                .orEmpty()
            val payload = json.parseToJsonElement(rawBody).jsonObject
            val idMalIn = payload["variables"]
                ?.jsonObject
                ?.get("idMalIn")
                ?.jsonArray
                ?.map { it.jsonPrimitive.int }
                .orEmpty()
            batchSizes.add(idMalIn.size)

            val mediaJson = idMalIn.joinToString(",") { id ->
                """
                {
                  "id": ${10000 + id},
                  "idMal": $id,
                  "bannerImage": "https://img.example/$id.jpg",
                  "coverImage": { "extraLarge": "https://cover.example/$id.jpg", "color": "#E85D75" },
                  "nextAiringEpisode": { "episode": 5, "airingAt": 1800000000 }
                }
                """.trimIndent()
            }
            respond(
                content = """{"data":{"Page":{"media":[$mediaJson]}}}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }

        val client = AniListEnrichmentClient(
            httpClient = HttpClient(engine),
            rateLimiter = TokenBucketRateLimiter(
                capacity = 25,
                refillWindowMs = 60_000L,
                clockMs = { 0L },
                delayFn = {},
            ),
            json = json,
            endpoint = AniListEnrichmentClient.GRAPHQL_ENDPOINT,
            clockMs = { 123_456L },
            delayFn = {},
        )

        val result = client.fetchEnrichments((1..120).toList(), MediaType.ANIME)
        assertTrue(result.isSuccess)
        assertEquals(listOf(50, 50, 20), batchSizes)
        assertEquals(120, result.getOrThrow().size)
        assertEquals(123_456L, result.getOrThrow().first().fetchedAtEpochMs)
        assertEquals(0xFFE85D75.toInt(), result.getOrThrow().first().coverAccentHex)
    }

    @Test
    fun aniList429_honorsRetryAfterAndSucceedsOnRetry() = runTest {
        var nowMs = 1_000L
        val recordedDelays = mutableListOf<Long>()
        var attempts = 0

        val engine = MockEngine {
            attempts += 1
            if (attempts == 1) {
                respond(
                    content = """{"errors":[{"message":"Too Many Requests.","status":429}]}""",
                    status = HttpStatusCode.TooManyRequests,
                    headers = headersOf(
                        HttpHeaders.ContentType to listOf(ContentType.Application.Json.toString()),
                        HttpHeaders.RetryAfter to listOf("3"),
                    ),
                )
            } else {
                respond(
                    content = """
                        {
                          "data": {
                            "Page": {
                              "media": [
                                {
                                  "id": 777,
                                  "idMal": 42,
                                  "bannerImage": "https://banner/42.jpg",
                                  "coverImage": { "extraLarge": "https://cover/42.jpg", "color": "#4A90E2" }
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
        }

        val fakeDelay: suspend (Long) -> Unit = { ms ->
            recordedDelays.add(ms)
            nowMs += ms
        }
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = fakeDelay,
        )
        val client = AniListEnrichmentClient(
            httpClient = HttpClient(engine),
            rateLimiter = limiter,
            json = json,
            endpoint = AniListEnrichmentClient.GRAPHQL_ENDPOINT,
            clockMs = { nowMs },
            delayFn = fakeDelay,
        )

        val result = client.fetchEnrichments(listOf(42), MediaType.ANIME)
        assertTrue(result.isSuccess)
        assertEquals(2, attempts)
        assertTrue("Expected Retry-After delay of 3000ms, got $recordedDelays", recordedDelays.contains(3_000L))
        assertEquals(1, result.getOrThrow().size)
        assertEquals(42, result.getOrThrow().first().malId)
        assertEquals(0xFF4A90E2.toInt(), result.getOrThrow().first().coverAccentHex)
    }

    @Test
    fun parseHexColor_handlesValidInvalidAndBlankStringsSafely() {
        assertEquals(0xFFE85D75.toInt(), AniListEnrichmentClient.parseHexColor("#E85D75"))
        assertEquals(0xFF0A1B2C.toInt(), AniListEnrichmentClient.parseHexColor("  #0a1b2c  "))
        assertNull(AniListEnrichmentClient.parseHexColor(null))
        assertNull(AniListEnrichmentClient.parseHexColor(""))
        assertNull(AniListEnrichmentClient.parseHexColor("   "))
        assertNull(AniListEnrichmentClient.parseHexColor("E85D75"))
        assertNull(AniListEnrichmentClient.parseHexColor("#GGGGGG"))
        assertNull(AniListEnrichmentClient.parseHexColor("#12345"))
        assertNull(AniListEnrichmentClient.parseHexColor("not-a-color"))
    }

    @Test
    fun tokenBucketRateLimiter_waitsWhenExhaustedAndHonorsRetryAfter() = runTest {
        var nowMs = 0L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 2,
            refillWindowMs = 2_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        limiter.acquire()
        limiter.acquire()
        assertTrue(delays.isEmpty())

        // Bucket exhausted: 1 token refills per 1,000 ms.
        limiter.acquire()
        assertEquals(listOf(1_000L), delays)

        // Explicit Retry-After penalty overrides immediate availability.
        delays.clear()
        limiter.recordRetryAfter(5_000L)
        limiter.acquire()
        assertEquals(listOf(5_000L), delays)
    }

    @Test
    fun releaseUpdater_isNewerVersionHandlesSemverEdgeCases() {
        assertTrue(ReleaseUpdaterClient.isNewerVersion("0.1.0-debug", "v0.2.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("0.2.0", "v0.2.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("0.10.0", "0.2.0"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("0.2.0", "v0.10.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("1.0", "1.0.0"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("1.0.0", "1.0.1"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("v0.2.0-debug", "0.2.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("0.2.0", "v0.2.0-debug"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("1.2.1-alpha", "1.2.1-beta"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("1.2.0", "1.2.1-alpha"))
        assertTrue(ReleaseUpdaterClient.isNewerVersion("1.2.0", "1.2.1"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("", "v0.2.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("invalid", "v0.2.0"))
    }

    @Test
    fun mergeMediaPreservingRichFields_doesNotClobberWithSparseRecommendation() {
        val rich = MediaItem(
            malId = 1,
            mediaType = MediaType.ANIME,
            titleRomaji = "Frieren",
            titleEnglish = "Frieren: Beyond Journey's End",
            posterUrl = "https://example.com/rich.jpg",
            format = "tv",
            airingStatus = "finished_airing",
            totalUnits = 28,
            averageDurationMin = 24,
            meanScore = 9.3f,
            rank = 1,
            popularity = 200,
            releaseYear = 2023,
            season = "fall",
            studiosOrAuthors = listOf("Madhouse"),
            genres = setOf("Adventure", "Fantasy"),
            synopsis = "Rich cached synopsis",
            updatedAtEpochMs = 500L,
        )
        val sparse = MediaItem(
            malId = 1,
            mediaType = MediaType.ANIME,
            titleRomaji = "Frieren",
            posterUrl = "https://example.com/sparse.jpg",
            meanScore = 9.31f,
            updatedAtEpochMs = 0L,
        )

        val merged = MediaMergePolicy.mergeMediaPreservingRichFields(rich, sparse)
        assertEquals("Frieren: Beyond Journey's End", merged.titleEnglish)
        assertEquals("tv", merged.format)
        assertEquals(28, merged.totalUnits)
        assertEquals(listOf("Madhouse"), merged.studiosOrAuthors)
        assertEquals(setOf("Adventure", "Fantasy"), merged.genres)
        assertEquals("Rich cached synopsis", merged.synopsis)
        assertEquals(500L, merged.updatedAtEpochMs)
        assertEquals(9.31f, merged.meanScore)
    }

    @Test
    fun aniListEnrichment_partialChunkFailureReportsFailedIds() = runTest {
        var call = 0
        val fullFirstChunk = buildString {
            append("""{"data":{"Page":{"media":[""")
            append((1..50).joinToString(",") { id -> """{"id":${id + 100},"idMal":$id}""" })
            append("]}}}")
        }
        val client = HttpClient(
            MockEngine {
                call += 1
                if (call == 1) {
                    respond(
                        content = fullFirstChunk,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                } else {
                    respond(
                        content = "Internal Error",
                        status = HttpStatusCode.BadRequest,
                    )
                }
            },
        )
        val enrichmentClient = AniListEnrichmentClient(
            httpClient = client,
            rateLimiter = TokenBucketRateLimiter(capacity = 100, refillWindowMs = 1_000L, clockMs = { 0L }, delayFn = {}),
            json = json,
            endpoint = AniListEnrichmentClient.GRAPHQL_ENDPOINT,
            clockMs = { 10_000L },
            delayFn = {},
        )

        val ids = (1..60).toList()
        val batch = enrichmentClient.fetchEnrichmentsDetailed(ids, MediaType.ANIME)
        assertEquals(50, batch.enrichments.size)
        assertEquals(50, batch.succeededIds.size)
        assertEquals(10, batch.failedIds.size)

        val result = enrichmentClient.fetchEnrichments(ids, MediaType.ANIME)
        assertTrue(result.isFailure)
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
        assertTrue(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(0))
        assertTrue(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(1))
        assertFalse(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(2))
        assertFalse(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(1_496))

        assertEquals(
            1 to SyncState.SYNC_FAILED,
            MediaMergePolicy.computeNextSyncFailure(0, SyncState.PENDING_UPDATE, PermanentSyncException(400, "bad")),
        )
        assertEquals(
            1 to SyncState.PENDING_UPDATE,
            MediaMergePolicy.computeNextSyncFailure(0, SyncState.PENDING_UPDATE, IllegalStateException("503")),
        )
        assertEquals(
            MediaMergePolicy.MAX_TRACKED_RETRY_COUNT to SyncState.PENDING_DELETE,
            MediaMergePolicy.computeNextSyncFailure(
                MediaMergePolicy.MAX_TRACKED_RETRY_COUNT - 1,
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

    @Test
    fun entityStringDelimiters_supportUnitSeparatorAndLegacyJsonFallback() {
        val encoded = encodeStringCollection(listOf("Action", "Sci\u001FFi", " ", "Drama"))
        assertEquals(listOf("Action", "Sci Fi", "Drama"), decodeStringList(encoded))
        assertEquals(setOf("Action", "Sci Fi", "Drama"), decodeStringSet(encoded))

        val legacyJson = """["Slice of Life","Mystery"]"""
        assertEquals(listOf("Slice of Life", "Mystery"), decodeStringList(legacyJson))
        assertEquals(setOf("Slice of Life", "Mystery"), decodeStringSet(legacyJson))

        val entity = MediaEntity(
            mediaKey = "mal:52991",
            malId = 52991,
            anilistId = 154587,
            mediaType = MediaType.ANIME,
            titleRomaji = "Sousou no Frieren",
            titleEnglish = "Frieren",
            titleNative = null,
            posterUrl = null,
            format = "TV",
            airingStatus = "FINISHED",
            totalUnits = 28,
            totalVolumes = null,
            averageDurationMin = 24,
            meanScore = 9.3f,
            rank = 1,
            popularity = 200,
            memberCount = 1_234_567,
            releaseYear = 2023,
            season = "fall",
            studiosOrAuthorsJson = encodeStringCollection(listOf("Madhouse")),
            genresJson = encodeStringCollection(listOf("Adventure", "Drama", "Fantasy")),
            synopsis = null,
            updatedAtEpochMs = 1_000L,
        )
        assertEquals(1_234_567, entity.toDomain().memberCount)
        assertEquals(setOf("Adventure", "Drama", "Fantasy"), entity.toDomain().genres)
    }
}
