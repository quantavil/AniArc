package com.quantavil.aniarc

import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedFixturesTest {
    @Test
    fun fixturesContainAllStatusesTypesAndEdgeCases() {
        val media = SeedFixtures.seedMediaItems()
        val entries = SeedFixtures.seedUserEntries()

        assertEquals(50, media.size)
        assertEquals(50, entries.size)
        assertEquals(30, media.count { it.mediaType == MediaType.ANIME })
        assertEquals(20, media.count { it.mediaType == MediaType.MANGA })
        assertEquals(ListStatus.entries.toSet(), entries.map { it.status }.toSet())
        assertTrue(media.any { it.totalUnits == null })
        assertTrue(entries.any { it.score == 0 })
        assertTrue(entries.any { it.syncState == SyncState.PENDING_UPDATE })
        assertTrue(entries.any { it.syncState == SyncState.PENDING_DELETE })
    }

    @Test
    fun computeStatsExcludesUnratedZeroScores() {
        val media = SeedFixtures.seedMediaItems().associateBy { it.malId to it.mediaType }
        val entries = SeedFixtures.seedUserEntries().filter { it.syncState != SyncState.PENDING_DELETE }
        val library = entries.mapNotNull { e ->
            media[e.malId to e.mediaType]?.let { LibraryItem(it, e) }
        }
        val expectedRated = entries.map { it.score }.filter { it > 0 }
        val stats = MediaRepositoryImpl.computeStats(library)
        assertEquals(expectedRated.average().toFloat(), stats.meanScore, 0.001f)
        assertEquals(entries.count { it.score == 0 }, stats.unratedCount)
        assertEquals(entries.size, stats.statusCounts.values.sum())
        assertTrue(stats.formatStats.isNotEmpty())
        assertTrue(stats.decadeStats.isNotEmpty())
        assertTrue(stats.statusDays.values.sum() > 0f)
    }
}
