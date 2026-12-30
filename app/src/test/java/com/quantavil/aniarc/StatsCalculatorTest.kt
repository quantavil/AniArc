package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.StatsCalculator
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsCalculatorTest {

    @Test
    fun compute_handlesEmptyUnratedAndPlanningExclusions() {
        val empty = StatsCalculator.compute(emptyList())
        assertEquals(0, empty.animeCount)
        assertEquals(0, empty.mangaCount)
        assertEquals(0f, empty.meanScore, 0.0001f)

        val animeRated = MediaItem(
            malId = 1,
            mediaType = MediaType.ANIME,
            titleRomaji = "A",
            format = "TV",
            averageDurationMin = 24,
            meanScore = 7.0f,
            releaseYear = 2024,
            genres = setOf("Fantasy", "Drama"),
        )
        val animePlanning = MediaItem(
            malId = 2,
            mediaType = MediaType.ANIME,
            titleRomaji = "B",
            format = "MOVIE",
            averageDurationMin = 120,
            meanScore = 6.0f,
            releaseYear = 2019,
            genres = setOf("Action"),
        )
        val mangaUnrated = MediaItem(
            malId = 3,
            mediaType = MediaType.MANGA,
            titleRomaji = "C",
            format = "MANGA",
            genres = setOf("Fantasy"),
        )

        val stats = StatsCalculator.compute(
            listOf(
                LibraryItem(animeRated, UserEntry(1, MediaType.ANIME, ListStatus.COMPLETED, progress = 10, score = 9)),
                LibraryItem(animePlanning, UserEntry(2, MediaType.ANIME, ListStatus.PLANNING, progress = 0, score = 10)),
                LibraryItem(mangaUnrated, UserEntry(3, MediaType.MANGA, ListStatus.CURRENT, progress = 42, volumesProgress = 5, score = 0)),
            ),
        )

        assertEquals(2, stats.animeCount)
        assertEquals(1, stats.mangaCount)
        assertEquals(10, stats.episodesWatched)
        assertEquals(240f / 1440f, stats.daysWatched, 0.001f)
        assertEquals(42, stats.chaptersRead)
        assertEquals(5, stats.volumesRead)
        assertEquals(9.5f, stats.meanScore, 0.001f)
        assertEquals(1, stats.unratedCount)
        // Only the non-PLANNING title should appear in likedMoreThanMal.
        assertEquals(listOf(1), stats.likedMoreThanMal.map { it.item.media.malId })
        assertTrue(stats.decadeStats.any { it.label == "2020s" && it.count == 1 })
        assertTrue(stats.decadeStats.any { it.label == "2010s" && it.count == 1 })
    }
}
