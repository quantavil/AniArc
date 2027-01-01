package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.network.anilist.AniListFuzzyDateDto
import com.quantavil.aniarc.core.network.anilist.AniListMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AniListMappersTest {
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
