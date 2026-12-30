package com.quantavil.aniarc

import com.quantavil.aniarc.core.designsystem.components.formatMediaFormatLabel
import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SortField
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.feature.library.collectAvailableFormats
import com.quantavil.aniarc.feature.library.collectAvailableGenres
import com.quantavil.aniarc.feature.library.computeStatusCounts
import com.quantavil.aniarc.feature.library.filterLibraryEntries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SinglePassFilterTest {

    private val frieren = item(
        malId = 52991,
        romaji = "Sousou no Frieren",
        english = "Frieren: Beyond Journey's End",
        native = "葬送のフリーレン",
        format = "TV",
        totalUnits = 28,
        meanScore = 9.31f,
        releaseYear = 2023,
        genres = setOf("Adventure", "Drama", "Fantasy"),
        status = ListStatus.COMPLETED,
        progress = 28,
        score = 10,
        updatedAt = 500L,
    )

    private val dandadan = item(
        malId = 57334,
        romaji = "Dandadan",
        english = "DAN DA DAN",
        native = "ダンダダン",
        format = "TV",
        totalUnits = 12,
        meanScore = 8.62f,
        releaseYear = 2026,
        genres = setOf("Action", "Comedy", "Supernatural"),
        status = ListStatus.CURRENT,
        progress = 9,
        score = 8,
        updatedAt = 900L,
    )

    private val yourName = item(
        malId = 32281,
        romaji = "Kimi no Na wa.",
        english = "Your Name.",
        native = "君の名は。",
        format = "MOVIE",
        totalUnits = 1,
        meanScore = 8.84f,
        releaseYear = 2016,
        genres = setOf("Drama", "Supernatural"),
        status = ListStatus.COMPLETED,
        progress = 1,
        score = 9,
        updatedAt = 300L,
    )

    private val onePiece = item(
        malId = 21,
        romaji = "One Piece",
        english = "One Piece",
        native = "ONE PIECE",
        format = "TV",
        totalUnits = null,
        meanScore = 8.72f,
        releaseYear = 1999,
        genres = setOf("Action", "Adventure", "Fantasy"),
        status = ListStatus.CURRENT,
        progress = 1122,
        score = 0, // unrated
        updatedAt = 700L,
    )

    private val mysteryNulls = item(
        malId = 99999,
        romaji = "Alpha Unknown",
        english = null,
        native = null,
        format = "OVA",
        totalUnits = 10,
        meanScore = null,
        releaseYear = null,
        genres = setOf("Mystery"),
        status = ListStatus.PLANNING,
        progress = 2,
        score = 6,
        updatedAt = 100L,
    )

    private val sample = listOf(frieren, dandadan, yourName, onePiece, mysteryNulls)

    @Test
    fun filtersByStatus() {
        val current = filterLibraryEntries(sample, FilterState(status = ListStatus.CURRENT), TitleLanguage.ENGLISH)
        assertEquals(listOf(57334, 21), current.map { it.media.malId })

        val all = filterLibraryEntries(sample, FilterState(status = null), TitleLanguage.ENGLISH)
        assertEquals(5, all.size)
    }

    @Test
    fun filtersByQueryAcrossRomajiEnglishAndNative() {
        val byRomaji = filterLibraryEntries(
            sample,
            FilterState(query = "  sousou  "),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(52991), byRomaji.map { it.media.malId })

        val byEnglish = filterLibraryEntries(
            sample,
            FilterState(query = "your name"),
            TitleLanguage.ROMAJI,
        )
        assertEquals(listOf(32281), byEnglish.map { it.media.malId })

        val byNative = filterLibraryEntries(
            sample,
            FilterState(query = "ダンダダン"),
            TitleLanguage.ROMAJI,
        )
        assertEquals(listOf(57334), byNative.map { it.media.malId })
    }

    @Test
    fun filtersByMyScoreRange() {
        val highUserScores = filterLibraryEntries(
            sample,
            FilterState(scoreRange = 8..10, useMalScoreForRange = false),
            TitleLanguage.ENGLISH,
        )
        assertEquals(setOf(52991, 57334, 32281), highUserScores.map { it.media.malId }.toSet())

        val unratedOnly = filterLibraryEntries(
            sample,
            FilterState(scoreRange = 0..0, useMalScoreForRange = false),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(21), unratedOnly.map { it.media.malId })
    }

    @Test
    fun filtersByMalScoreRangeExcludingNullMeanScore() {
        val malNinePlus = filterLibraryEntries(
            sample,
            FilterState(scoreRange = 9..10, useMalScoreForRange = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(52991), malNinePlus.map { it.media.malId })

        val allNonNullMal = filterLibraryEntries(
            sample,
            FilterState(scoreRange = 0..10, useMalScoreForRange = true),
            TitleLanguage.ENGLISH,
        )
        assertTrue(allNonNullMal.none { it.media.malId == 99999 })
        assertEquals(4, allNonNullMal.size)
    }

    @Test
    fun filtersByYearRangeExcludingNullYear() {
        val modern = filterLibraryEntries(
            sample,
            FilterState(yearRange = 2016..2026),
            TitleLanguage.ENGLISH,
        )
        assertEquals(setOf(52991, 57334, 32281), modern.map { it.media.malId }.toSet())
    }

    @Test
    fun filtersByFormatsAndGenresWithContainsAll() {
        val moviesAndOvas = filterLibraryEntries(
            sample,
            FilterState(formats = setOf("MOVIE", "OVA")),
            TitleLanguage.ENGLISH,
        )
        assertEquals(setOf(32281, 99999), moviesAndOvas.map { it.media.malId }.toSet())

        val adventureFantasy = filterLibraryEntries(
            sample,
            FilterState(genres = setOf("Adventure", "Fantasy")),
            TitleLanguage.ENGLISH,
        )
        assertEquals(setOf(52991, 21), adventureFantasy.map { it.media.malId }.toSet())

        val impossible = filterLibraryEntries(
            sample,
            FilterState(genres = setOf("Adventure", "Mystery")),
            TitleLanguage.ENGLISH,
        )
        assertTrue(impossible.isEmpty())
    }

    @Test
    fun sortsByAllSixFieldsAscendingAndDescending() {
        val lastUpdatedDesc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.LAST_UPDATED, ascending = false),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(57334, 21, 52991, 32281, 99999), lastUpdatedDesc.map { it.media.malId })

        val lastUpdatedAsc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.LAST_UPDATED, ascending = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(99999, 32281, 52991, 21, 57334), lastUpdatedAsc.map { it.media.malId })

        val myScoreDesc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.MY_SCORE, ascending = false),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(52991, 32281, 57334, 99999, 21), myScoreDesc.map { it.media.malId })

        val myScoreAsc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.MY_SCORE, ascending = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(21, 99999, 57334, 32281, 52991), myScoreAsc.map { it.media.malId })

        val malScoreDesc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.MAL_SCORE, ascending = false),
            TitleLanguage.ENGLISH,
        )
        // Null meanScore (99999) stays last.
        assertEquals(listOf(52991, 32281, 21, 57334, 99999), malScoreDesc.map { it.media.malId })

        val malScoreAsc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.MAL_SCORE, ascending = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(57334, 21, 32281, 52991, 99999), malScoreAsc.map { it.media.malId })

        val titleAsc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.TITLE, ascending = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(
            listOf("Alpha Unknown", "DAN DA DAN", "Frieren: Beyond Journey's End", "One Piece", "Your Name."),
            titleAsc.map { it.media.displayTitle(TitleLanguage.ENGLISH) },
        )

        val titleDesc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.TITLE, ascending = false),
            TitleLanguage.ENGLISH,
        )
        assertEquals(titleAsc.reversed().map { it.media.malId }, titleDesc.map { it.media.malId })

        val progressDesc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.PROGRESS_PERCENT, ascending = false),
            TitleLanguage.ENGLISH,
        )
        // 100% (frieren=28, yourName=1), 75% (dandadan), 20% (mysteryNulls), 15% fallback (onePiece totalUnits=null)
        assertEquals(listOf(52991, 32281, 57334, 99999, 21), progressDesc.map { it.media.malId })

        val progressAsc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.PROGRESS_PERCENT, ascending = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(21, 99999, 57334, 32281, 52991), progressAsc.map { it.media.malId })

        val yearDesc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.RELEASE_YEAR, ascending = false),
            TitleLanguage.ENGLISH,
        )
        // Null year (99999) stays last.
        assertEquals(listOf(57334, 52991, 32281, 21, 99999), yearDesc.map { it.media.malId })

        val yearAsc = filterLibraryEntries(
            sample,
            FilterState(sortField = SortField.RELEASE_YEAR, ascending = true),
            TitleLanguage.ENGLISH,
        )
        assertEquals(listOf(21, 32281, 52991, 57334, 99999), yearAsc.map { it.media.malId })
    }

    @Test
    fun computesStatusCountsIncludingAllAndZeroStatuses() {
        val counts = computeStatusCounts(sample)
        assertEquals(5, counts[null])
        assertEquals(2, counts[ListStatus.CURRENT])
        assertEquals(2, counts[ListStatus.COMPLETED])
        assertEquals(1, counts[ListStatus.PLANNING])
        assertEquals(0, counts[ListStatus.PAUSED])
        assertEquals(0, counts[ListStatus.DROPPED])
    }

    @Test
    fun collectsSortedDistinctGenresAndFormats() {
        assertEquals(
            listOf("Action", "Adventure", "Comedy", "Drama", "Fantasy", "Mystery", "Supernatural"),
            collectAvailableGenres(sample),
        )
        assertEquals(listOf("MOVIE", "OVA", "TV"), collectAvailableFormats(sample))
        assertEquals("Movie", formatMediaFormatLabel("MOVIE"))
        assertEquals("Light Novel", formatMediaFormatLabel("LIGHT_NOVEL"))
        assertEquals("TV", formatMediaFormatLabel("tv"))
    }

    private fun item(
        malId: Int,
        romaji: String,
        english: String?,
        native: String?,
        format: String,
        totalUnits: Int?,
        meanScore: Float?,
        releaseYear: Int?,
        genres: Set<String>,
        status: ListStatus,
        progress: Int,
        score: Int,
        updatedAt: Long,
    ): LibraryItem = LibraryItem(
        media = MediaItem(
            malId = malId,
            mediaType = MediaType.ANIME,
            titleRomaji = romaji,
            titleEnglish = english,
            titleNative = native,
            format = format,
            totalUnits = totalUnits,
            meanScore = meanScore,
            releaseYear = releaseYear,
            genres = genres,
        ),
        entry = UserEntry(
            malId = malId,
            mediaType = MediaType.ANIME,
            status = status,
            progress = progress,
            score = score,
            updatedAtEpochMs = updatedAt,
        ),
    )
}
