package com.quantavil.aniarc

import com.quantavil.aniarc.core.network.RetryAfterParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class RetryAfterParserTest {
    @Test
    fun parseMs_returnsNullForMissingBlankOrUnparseableHeaders() {
        assertNull(RetryAfterParser.parseMs(null, nowMs = 1_000L, maxMs = 10_000L))
        assertNull(RetryAfterParser.parseMs("", nowMs = 1_000L, maxMs = 10_000L))
        assertNull(RetryAfterParser.parseMs("   ", nowMs = 1_000L, maxMs = 10_000L))
        assertNull(RetryAfterParser.parseMs("not-a-delay", nowMs = 1_000L, maxMs = 10_000L))
    }

    @Test
    fun parseMs_parsesDelaySecondsWithClampingAndMinimum() {
        assertEquals(0L, RetryAfterParser.parseMs("0", nowMs = 1_000L, maxMs = 10_000L))
        assertEquals(0L, RetryAfterParser.parseMs("-5", nowMs = 1_000L, maxMs = 10_000L))
        assertEquals(3_000L, RetryAfterParser.parseMs("3", nowMs = 1_000L, maxMs = 10_000L))
        assertEquals(10_000L, RetryAfterParser.parseMs("60", nowMs = 1_000L, maxMs = 10_000L))
        assertEquals(1_000L, RetryAfterParser.parseMs("1", nowMs = 1_000L, maxMs = 10_000L, minimumMs = 500L))
        assertEquals(500L, RetryAfterParser.parseMs("0", nowMs = 1_000L, maxMs = 10_000L, minimumMs = 500L))
        assertEquals(10_000L, RetryAfterParser.parseMs(Long.MAX_VALUE.toString(), nowMs = 1_000L, maxMs = 10_000L, minimumMs = 500L))
    }

    @Test
    fun parseMs_parsesHttpDateRelativeToNowWithClamping() {
        val nowMs = 1_800_000_000_000L
        val future = Instant.ofEpochMilli(nowMs + 4_000L)
            .atZone(ZoneOffset.UTC)
            .format(DateTimeFormatter.RFC_1123_DATE_TIME)
        assertEquals(4_000L, RetryAfterParser.parseMs(future, nowMs = nowMs, maxMs = 10_000L))
        assertEquals(1_000L, RetryAfterParser.parseMs(future, nowMs = nowMs, maxMs = 1_000L))

        val past = Instant.ofEpochMilli(nowMs - 5_000L)
            .atZone(ZoneOffset.UTC)
            .format(DateTimeFormatter.RFC_1123_DATE_TIME)
        assertEquals(0L, RetryAfterParser.parseMs(past, nowMs = nowMs, maxMs = 10_000L))
        assertEquals(250L, RetryAfterParser.parseMs(past, nowMs = nowMs, maxMs = 10_000L, minimumMs = 250L))
    }
}
