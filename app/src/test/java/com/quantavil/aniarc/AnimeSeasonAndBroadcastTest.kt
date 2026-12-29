package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.network.mal.MalMappers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AnimeSeasonAndBroadcastTest {

    @Test
    fun animeSeason_rolloverFollowsLateDecemberBoundary() {
        assertEquals(AnimeSeason(2026, AnimeSeason.FALL), AnimeSeason.current(LocalDate.of(2026, 12, 27)))
        assertEquals(AnimeSeason(2027, AnimeSeason.WINTER), AnimeSeason.current(LocalDate.of(2026, 12, 28)))
        assertEquals(AnimeSeason(2027, AnimeSeason.WINTER), AnimeSeason.current(LocalDate.of(2026, 12, 30)))
        assertEquals(AnimeSeason(2027, AnimeSeason.WINTER), AnimeSeason.current(LocalDate.of(2027, 3, 27)))
        assertEquals(AnimeSeason(2027, AnimeSeason.SPRING), AnimeSeason.current(LocalDate.of(2027, 3, 28)))
        assertEquals(AnimeSeason(2027, AnimeSeason.SUMMER), AnimeSeason.current(LocalDate.of(2027, 6, 28)))
        assertEquals(AnimeSeason(2027, AnimeSeason.FALL), AnimeSeason.current(LocalDate.of(2027, 9, 28)))
    }

    @Test
    fun formatBroadcastLocal_convertsJstToTargetTimeZoneWithDayRollover() {
        val ref = Instant.parse("2026-12-30T00:00:00Z")

        val ist = MalMappers.formatBroadcastLocal(
            dayOfTheWeek = "friday",
            startTime = "23:00",
            targetZone = ZoneId.of("Asia/Kolkata"),
            referenceInstant = ref,
        )
        assertEquals("Friday at 19:30 IST", ist)

        val utc = MalMappers.formatBroadcastLocal(
            dayOfTheWeek = "monday",
            startTime = "00:30",
            targetZone = ZoneId.of("UTC"),
            referenceInstant = ref,
        )
        assertEquals("Sunday at 15:30 UTC", utc)

        assertNull(MalMappers.formatBroadcastLocal("other", null, ZoneId.of("UTC"), ref))
        assertEquals("Friday at unknown JST", MalMappers.formatBroadcastLocal("friday", "unknown", ZoneId.of("UTC"), ref))
    }
}
