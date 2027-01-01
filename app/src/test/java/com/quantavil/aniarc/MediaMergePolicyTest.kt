package com.quantavil.aniarc

import com.quantavil.aniarc.core.database.MediaMergePolicy
import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.SyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MediaMergePolicyTest {

    @Test
    fun constants_matchExpectedSqlAndErrorBounds() {
        assertEquals(900, MediaMergePolicy.SQLITE_IN_LIMIT)
        assertEquals(250, MediaMergePolicy.MAX_SYNC_ERROR_LEN)
    }

    @Test
    fun shouldDeleteAllSyncedOnEmptyRemote_allowsOnlyZeroOrOneLocalSynced() {
        assertTrue(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(0))
        assertTrue(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(1))
        assertFalse(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(2))
        assertFalse(MediaMergePolicy.shouldDeleteAllSyncedOnEmptyRemote(50))
    }

    @Test
    fun computeNextSyncFailure_permanentErrorDeadLettersImmediately() {
        val permanent = PermanentSyncException(statusCode = 404, message = "Not found")

        assertEquals(
            1 to SyncState.SYNC_FAILED,
            MediaMergePolicy.computeNextSyncFailure(
                previousRetryCount = 0,
                pendingState = SyncState.PENDING_UPDATE,
                error = permanent,
            ),
        )
        assertEquals(
            3 to SyncState.SYNC_FAILED,
            MediaMergePolicy.computeNextSyncFailure(
                previousRetryCount = 2,
                pendingState = SyncState.PENDING_DELETE,
                error = permanent,
            ),
        )
    }

    @Test
    fun computeNextSyncFailure_transientErrorRetriesUntilCapThenDeadLetters() {
        val transient = IOException("Connection reset")
        val maxRetries = MediaRepositoryImpl.MAX_ENTRY_SYNC_RETRIES

        for (prev in 0 until maxRetries - 1) {
            assertEquals(
                (prev + 1) to SyncState.PENDING_UPDATE,
                MediaMergePolicy.computeNextSyncFailure(
                    previousRetryCount = prev,
                    pendingState = SyncState.PENDING_UPDATE,
                    error = transient,
                ),
            )
        }

        assertEquals(
            maxRetries to SyncState.SYNC_FAILED,
            MediaMergePolicy.computeNextSyncFailure(
                previousRetryCount = maxRetries - 1,
                pendingState = SyncState.PENDING_UPDATE,
                error = transient,
            ),
        )
        assertEquals(
            (maxRetries + 1) to SyncState.SYNC_FAILED,
            MediaMergePolicy.computeNextSyncFailure(
                previousRetryCount = maxRetries,
                pendingState = SyncState.PENDING_DELETE,
                error = transient,
            ),
        )
    }

    @Test
    fun computeNextSyncFailure_handlesNullErrorUsingRetryCap() {
        val maxRetries = MediaRepositoryImpl.MAX_ENTRY_SYNC_RETRIES

        assertEquals(
            1 to SyncState.PENDING_DELETE,
            MediaMergePolicy.computeNextSyncFailure(
                previousRetryCount = 0,
                pendingState = SyncState.PENDING_DELETE,
                error = null,
            ),
        )
        assertEquals(
            maxRetries to SyncState.SYNC_FAILED,
            MediaMergePolicy.computeNextSyncFailure(
                previousRetryCount = maxRetries - 1,
                pendingState = SyncState.PENDING_DELETE,
                error = null,
            ),
        )
    }

    @Test
    fun mergeMediaPreservingRichFields_returnsIncomingWhenExistingIsNull() {
        val incoming = MediaItem(
            malId = 52991,
            mediaType = MediaType.ANIME,
            titleRomaji = "Sousou no Frieren",
        )

        val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existing = null, incoming = incoming)
        assertSame(incoming, merged)
    }

    @Test
    fun mergeMediaPreservingRichFields_preservesExistingWhenIncomingIsSparseOrBlank() {
        val existing = MediaItem(
            malId = 52991,
            anilistId = 154587,
            mediaType = MediaType.ANIME,
            titleRomaji = "Sousou no Frieren",
            titleEnglish = "Frieren: Beyond Journey's End",
            titleNative = "葬送のフリーレン",
            posterUrl = "https://img.example/frieren.jpg",
            format = "tv",
            airingStatus = "finished_airing",
            totalUnits = 28,
            totalVolumes = null,
            averageDurationMin = 24,
            meanScore = 9.31f,
            rank = 1,
            popularity = 210,
            memberCount = 950_000,
            releaseYear = 2023,
            season = "fall",
            studiosOrAuthors = listOf("Madhouse"),
            genres = setOf("Adventure", "Drama", "Fantasy"),
            synopsis = "After a ten-year quest to defeat the Demon King...",
            updatedAtEpochMs = 5_000L,
        )
        val sparseIncoming = MediaItem(
            malId = 52991,
            anilistId = null,
            mediaType = MediaType.ANIME,
            titleRomaji = "   ",
            titleEnglish = " ",
            titleNative = "",
            posterUrl = "   ",
            format = "",
            airingStatus = "  ",
            totalUnits = null,
            totalVolumes = 4,
            averageDurationMin = null,
            meanScore = null,
            rank = null,
            popularity = null,
            memberCount = null,
            releaseYear = null,
            season = " ",
            studiosOrAuthors = emptyList(),
            genres = emptySet(),
            synopsis = "",
            updatedAtEpochMs = 1_000L,
        )

        val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existing, sparseIncoming)
        assertEquals(154587, merged.anilistId)
        assertEquals("Sousou no Frieren", merged.titleRomaji)
        assertEquals("Frieren: Beyond Journey's End", merged.titleEnglish)
        assertEquals("葬送のフリーレン", merged.titleNative)
        assertEquals("https://img.example/frieren.jpg", merged.posterUrl)
        assertEquals("tv", merged.format)
        assertEquals("finished_airing", merged.airingStatus)
        assertEquals(28, merged.totalUnits)
        assertEquals(4, merged.totalVolumes)
        assertEquals(24, merged.averageDurationMin)
        assertEquals(9.31f, merged.meanScore)
        assertEquals(1, merged.rank)
        assertEquals(210, merged.popularity)
        assertEquals(950_000, merged.memberCount)
        assertEquals(2023, merged.releaseYear)
        assertEquals("fall", merged.season)
        assertEquals(listOf("Madhouse"), merged.studiosOrAuthors)
        assertEquals(setOf("Adventure", "Drama", "Fantasy"), merged.genres)
        assertEquals("After a ten-year quest to defeat the Demon King...", merged.synopsis)
        assertEquals(5_000L, merged.updatedAtEpochMs)
    }

    @Test
    fun mergeMediaPreservingRichFields_prefersIncomingNonBlankFieldsAndMaxTimestamp() {
        val existing = MediaItem(
            malId = 1,
            anilistId = 10,
            mediaType = MediaType.ANIME,
            titleRomaji = "Old Title",
            titleEnglish = "Old English",
            posterUrl = "https://img.example/old.jpg",
            format = "tv",
            airingStatus = "currently_airing",
            totalUnits = 12,
            meanScore = 7.5f,
            studiosOrAuthors = listOf("Old Studio"),
            genres = setOf("Action"),
            synopsis = "Old synopsis",
            updatedAtEpochMs = 1_000L,
        )
        val incoming = MediaItem(
            malId = 1,
            anilistId = 20,
            mediaType = MediaType.ANIME,
            titleRomaji = "New Title",
            titleEnglish = "New English",
            posterUrl = "https://img.example/new.jpg",
            format = "movie",
            airingStatus = "finished_airing",
            totalUnits = 1,
            meanScore = 8.4f,
            studiosOrAuthors = listOf("New Studio"),
            genres = setOf("Drama", "Sci-Fi"),
            synopsis = "Updated synopsis",
            updatedAtEpochMs = 2_500L,
        )

        val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existing, incoming)
        assertEquals(20, merged.anilistId)
        assertEquals("New Title", merged.titleRomaji)
        assertEquals("New English", merged.titleEnglish)
        assertEquals("https://img.example/new.jpg", merged.posterUrl)
        assertEquals("movie", merged.format)
        assertEquals("finished_airing", merged.airingStatus)
        assertEquals(1, merged.totalUnits)
        assertEquals(8.4f, merged.meanScore)
        assertEquals(listOf("New Studio"), merged.studiosOrAuthors)
        assertEquals(setOf("Drama", "Sci-Fi"), merged.genres)
        assertEquals("Updated synopsis", merged.synopsis)
        assertEquals(2_500L, merged.updatedAtEpochMs)
    }

    @Test
    fun pickFresherEnrichment_handlesNullsAndArtPresence() {
        val noArtOlder = AiringEnrichment(
            malId = 1,
            mediaType = MediaType.ANIME,
            fetchedAtEpochMs = 1_000L,
        )
        val noArtNewer = AiringEnrichment(
            malId = 1,
            mediaType = MediaType.ANIME,
            fetchedAtEpochMs = 2_000L,
        )
        val withBanner = AiringEnrichment(
            malId = 1,
            mediaType = MediaType.ANIME,
            bannerUrl = "https://img.example/banner.jpg",
            fetchedAtEpochMs = 1_000L,
        )
        val withCoverNewer = AiringEnrichment(
            malId = 1,
            mediaType = MediaType.ANIME,
            hdCoverUrl = "https://img.example/cover.jpg",
            fetchedAtEpochMs = 3_000L,
        )

        assertNull(MediaMergePolicy.pickFresherEnrichment(null, null))
        assertSame(withBanner, MediaMergePolicy.pickFresherEnrichment(null, withBanner))
        assertSame(withBanner, MediaMergePolicy.pickFresherEnrichment(withBanner, null))

        // Keeps existing art over incoming without art, bumping fetchedAtEpochMs.
        val keptArt = MediaMergePolicy.pickFresherEnrichment(withBanner, noArtNewer)
        assertEquals("https://img.example/banner.jpg", keptArt?.bannerUrl)
        assertEquals(2_000L, keptArt?.fetchedAtEpochMs)

        // Prefers incoming art even if existing without art has a newer timestamp.
        assertSame(withBanner, MediaMergePolicy.pickFresherEnrichment(noArtNewer, withBanner))

        // When both have art (or neither has art), picks newer or equal incoming.
        assertSame(withCoverNewer, MediaMergePolicy.pickFresherEnrichment(withBanner, withCoverNewer))
        assertSame(withCoverNewer, MediaMergePolicy.pickFresherEnrichment(withCoverNewer, withBanner))
        assertSame(noArtNewer, MediaMergePolicy.pickFresherEnrichment(noArtOlder, noArtNewer))
        val tieBreakIncoming = noArtOlder.copy(nextEpisodeNumber = 9)
        assertSame(tieBreakIncoming, MediaMergePolicy.pickFresherEnrichment(noArtOlder, tieBreakIncoming))
    }
}
