package com.quantavil.aniarc

import com.quantavil.aniarc.core.database.dao.UserEntryDao
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.github.ReleaseUpdaterClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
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
                        {"data":{"Page":{"media":[{"id":777,"idMal":42,"bannerImage":"https://banner/42.jpg","coverImage":{"extraLarge":"https://cover/42.jpg","color":"#4A90E2"}}]}}}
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
        assertFalse(ReleaseUpdaterClient.isNewerVersion("v0.2.0-debug", "0.2.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("", "v0.2.0"))
        assertFalse(ReleaseUpdaterClient.isNewerVersion("invalid", "v0.2.0"))
    }

    @Test
    fun drainBeforePull_preservesPendingUpdatesAndDeletesWhenPushFails() = runTest {
        val dao = InMemoryUserEntryDao()
        val events = mutableListOf<String>()

        // Entry 1: PENDING_UPDATE succeeds -> pushed before pull, then synced.
        val updateSuccess = UserEntry(
            malId = 1,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 7,
            updatedAtEpochMs = 100L,
            syncState = SyncState.PENDING_UPDATE,
        )
        // Entry 2: PENDING_UPDATE fails -> must NOT be overwritten by stale remote value during pull.
        val updateFail = UserEntry(
            malId = 2,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 11,
            updatedAtEpochMs = 101L,
            syncState = SyncState.PENDING_UPDATE,
        )
        // Entry 3: PENDING_DELETE succeeds -> hard-deleted before pull.
        val deleteSuccess = UserEntry(
            malId = 3,
            mediaType = MediaType.MANGA,
            status = ListStatus.DROPPED,
            progress = 2,
            updatedAtEpochMs = 102L,
            syncState = SyncState.PENDING_DELETE,
        )
        // Entry 4: PENDING_DELETE fails -> must remain PENDING_DELETE and NOT be resurrected by pull.
        val deleteFail = UserEntry(
            malId = 4,
            mediaType = MediaType.MANGA,
            status = ListStatus.PAUSED,
            progress = 4,
            updatedAtEpochMs = 103L,
            syncState = SyncState.PENDING_DELETE,
        )
        // Entry 5: SYNCED -> updated cleanly by pull.
        val syncedExisting = UserEntry(
            malId = 5,
            mediaType = MediaType.ANIME,
            status = ListStatus.PLANNING,
            progress = 0,
            updatedAtEpochMs = 50L,
            syncState = SyncState.SYNCED,
        )

        dao.upsertAll(
            listOf(updateSuccess, updateFail, deleteSuccess, deleteFail, syncedExisting)
                .map { UserEntryEntity.fromDomain(it) },
        )

        val tracker = FakeSyncTrackerRepository(
            events = events,
            onPush = { entry ->
                if (entry.malId == 1) Result.success(entry) else Result.failure(RuntimeException("Offline"))
            },
            onDelete = { malId, _ ->
                if (malId == 3) Result.success(Unit) else Result.failure(RuntimeException("Offline"))
            },
            remoteAnime = listOf(
                sampleMedia(1, MediaType.ANIME) to updateSuccess.copy(progress = 7, syncState = SyncState.SYNCED),
                sampleMedia(2, MediaType.ANIME) to updateFail.copy(progress = 3, syncState = SyncState.SYNCED),
                sampleMedia(5, MediaType.ANIME) to syncedExisting.copy(status = ListStatus.CURRENT, progress = 2, syncState = SyncState.SYNCED),
            ),
            remoteManga = listOf(
                sampleMedia(4, MediaType.MANGA) to deleteFail.copy(syncState = SyncState.SYNCED),
            ),
        )

        val result = SyncCoordinator.syncSinglePendingCheck(
            userEntryDao = dao,
            trackerRepository = tracker,
        )
        assertTrue(result.isSuccess)

        // Verify strict drain-before-pull order.
        val firstPullIndex = events.indexOfFirst { it.startsWith("pull:") }
        val lastPushOrDeleteIndex = events.indexOfLast { it.startsWith("push:") || it.startsWith("delete:") }
        assertTrue("Expected pushes/deletes before pull, events=$events", lastPushOrDeleteIndex < firstPullIndex)

        val row1 = dao.getByIdIncludingPending(1, MediaType.ANIME)
        assertEquals(SyncState.SYNCED, row1?.syncState)
        assertEquals(7, row1?.progress)

        val row2 = dao.getByIdIncludingPending(2, MediaType.ANIME)
        assertEquals(SyncState.PENDING_UPDATE, row2?.syncState)
        assertEquals(11, row2?.progress)

        assertNull(dao.getByIdIncludingPending(3, MediaType.MANGA))

        val row4 = dao.getByIdIncludingPending(4, MediaType.MANGA)
        assertEquals(SyncState.PENDING_DELETE, row4?.syncState)

        val row5 = dao.getByIdIncludingPending(5, MediaType.ANIME)
        assertEquals(SyncState.SYNCED, row5?.syncState)
        assertEquals(ListStatus.CURRENT, row5?.status)
        assertEquals(2, row5?.progress)
    }

    private fun sampleMedia(malId: Int, type: MediaType): MediaItem = MediaItem(
        malId = malId,
        mediaType = type,
        titleRomaji = "Title $malId",
    )

    private class FakeSyncTrackerRepository(
        private val events: MutableList<String>,
        private val onPush: (UserEntry) -> Result<UserEntry>,
        private val onDelete: (Int, MediaType) -> Result<Unit>,
        private val remoteAnime: List<Pair<MediaItem, UserEntry>>,
        private val remoteManga: List<Pair<MediaItem, UserEntry>>,
    ) : TrackerRepository {
        override val providerId: String = "fake"

        override suspend fun fetchCurrentUser(): Result<UserProfile> =
            Result.success(UserProfile(id = 1, username = "tester"))

        override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> {
            events.add("pull:$type")
            return Result.success(if (type == MediaType.ANIME) remoteAnime else remoteManga)
        }

        override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> {
            events.add("push:${entry.malId}")
            return onPush(entry)
        }

        override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> {
            events.add("delete:$malId")
            return onDelete(malId, type)
        }

        override suspend fun searchMedia(query: String, type: MediaType, limit: Int, offset: Int): Result<List<MediaItem>> =
            Result.success(emptyList())

        override suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int): Result<List<MediaItem>> =
            Result.success(emptyList())

        override suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int): Result<List<MediaItem>> =
            Result.success(emptyList())

        override suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> =
            Result.failure(UnsupportedOperationException("Not needed"))
    }

    private class InMemoryUserEntryDao : UserEntryDao {
        private val state = MutableStateFlow<Map<Pair<Int, MediaType>, UserEntryEntity>>(emptyMap())

        override suspend fun upsert(entry: UserEntryEntity) {
            state.value = state.value + ((entry.malId to entry.mediaType) to entry)
        }

        override suspend fun upsertAll(entries: List<UserEntryEntity>) {
            val next = state.value.toMutableMap()
            for (entry in entries) {
                next[entry.malId to entry.mediaType] = entry
            }
            state.value = next
        }

        override fun observeVisibleAll(): Flow<List<UserEntryEntity>> =
            state.map { map -> map.values.filter { it.syncState != SyncState.PENDING_DELETE } }

        override fun observeVisibleByType(mediaType: MediaType): Flow<List<UserEntryEntity>> =
            state.map { map ->
                map.values.filter { it.mediaType == mediaType && it.syncState != SyncState.PENDING_DELETE }
            }

        override fun observeCurrentByType(mediaType: MediaType, limit: Int): Flow<List<UserEntryEntity>> =
            state.map { map ->
                map.values.filter {
                    it.mediaType == mediaType && it.status == ListStatus.CURRENT && it.syncState != SyncState.PENDING_DELETE
                }.take(limit)
            }

        override fun observeCurrentAll(limit: Int): Flow<List<UserEntryEntity>> =
            state.map { map ->
                map.values.filter {
                    it.status == ListStatus.CURRENT && it.syncState != SyncState.PENDING_DELETE
                }.take(limit)
            }

        override fun observeVisibleById(malId: Int, mediaType: MediaType): Flow<UserEntryEntity?> =
            state.map { map ->
                map[malId to mediaType]?.takeIf { it.syncState != SyncState.PENDING_DELETE }
            }

        override suspend fun getByIdIncludingPending(malId: Int, mediaType: MediaType): UserEntryEntity? =
            state.value[malId to mediaType]

        override suspend fun getVisibleAllSnapshot(): List<UserEntryEntity> =
            state.value.values.filter { it.syncState != SyncState.PENDING_DELETE }

        override suspend fun getVisibleByTypeSnapshot(mediaType: MediaType): List<UserEntryEntity> =
            state.value.values.filter { it.mediaType == mediaType && it.syncState != SyncState.PENDING_DELETE }

        override suspend fun getPendingSyncEntries(): List<UserEntryEntity> =
            state.value.values
                .filter { it.syncState != SyncState.SYNCED }
                .sortedBy { it.updatedAtEpochMs }

        override fun observePendingSyncCount(): Flow<Int> =
            state.map { map -> map.values.count { it.syncState != SyncState.SYNCED } }

        override suspend fun updateSyncState(malId: Int, mediaType: MediaType, syncState: SyncState) {
            val existing = state.value[malId to mediaType] ?: return
            state.value = state.value + ((malId to mediaType) to existing.copy(syncState = syncState))
        }

        override suspend fun markPendingDelete(malId: Int, mediaType: MediaType, updatedAtMs: Long) {
            val existing = state.value[malId to mediaType] ?: return
            state.value = state.value + (
                (malId to mediaType) to existing.copy(
                    syncState = SyncState.PENDING_DELETE,
                    updatedAtEpochMs = updatedAtMs,
                )
            )
        }

        override suspend fun hardDelete(malId: Int, mediaType: MediaType) {
            state.value = state.value - (malId to mediaType)
        }

        override suspend fun countAll(): Int = state.value.size

        override suspend fun clearAll() {
            state.value = emptyMap()
        }
    }
}
