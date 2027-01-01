package com.quantavil.aniarc

import com.quantavil.aniarc.core.network.anilist.TokenBucketRateLimiter
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenBucketRateLimiterTest {

    @Test
    fun normalTokenConsumptionAndRefill_waitsWhenExhausted() = runTest {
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

        limiter.acquire()
        assertEquals(listOf(1_000L), delays)

        delays.clear()
        nowMs += 1_000L
        limiter.acquire()
        assertTrue(delays.isEmpty())
    }

    @Test
    fun degradedLimit_appliesAdaptiveSpacing() = runTest {
        var nowMs = 1_000L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        limiter.acquire()
        limiter.onResponse(
            statusCode = 200,
            limitHeader = "30",
            remainingHeader = "25",
            resetEpochHeader = null,
            retryAfterHeader = null,
        )

        limiter.acquire()
        assertEquals(listOf(TokenBucketRateLimiter.DEGRADED_SPACING_MS), delays)

        delays.clear()
        nowMs += 500L
        limiter.acquire()
        assertEquals(listOf(700L), delays)
    }

    @Test
    fun lowRemaining_spacesRequestsAtLeast900Ms() = runTest {
        var nowMs = 1_000L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        limiter.acquire()
        limiter.onResponse(
            statusCode = 200,
            limitHeader = "90",
            remainingHeader = "12",
            resetEpochHeader = null,
            retryAfterHeader = null,
        )

        limiter.acquire()
        assertEquals(listOf(TokenBucketRateLimiter.LOW_REMAINING_SPACING_MS), delays)
    }

    @Test
    fun criticalRemaining_waitsUntilResetClampedAndRestoresBudgetAfterReset() = runTest {
        var nowMs = 10_000L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        // Reset 4 seconds in the future (14_000ms).
        limiter.onResponse(
            statusCode = 200,
            limitHeader = "90",
            remainingHeader = "3",
            resetEpochHeader = "14",
            retryAfterHeader = null,
        )

        limiter.acquire()
        assertEquals(listOf(4_000L), delays)

        // After reset elapsed, remaining should be restored to limit (90) and allow immediate dispatch.
        delays.clear()
        limiter.acquire()
        assertTrue(delays.isEmpty())
    }

    @Test
    fun criticalRemaining_clampsLongResetWaitAndFallsBackWithoutResetHeader() = runTest {
        var nowMs = 10_000L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        // Reset 25 seconds in the future -> waits in 10s, 10s, 5s chunks.
        limiter.onResponse(
            statusCode = 200,
            limitHeader = "90",
            remainingHeader = "2",
            resetEpochHeader = "35",
            retryAfterHeader = null,
        )

        limiter.acquire()
        assertEquals(listOf(10_000L, 10_000L, 5_000L), delays)

        // Without reset header, falls back to spacing of 2,000ms from last dispatch.
        delays.clear()
        limiter.onResponse(
            statusCode = 200,
            limitHeader = "90",
            remainingHeader = "2",
            resetEpochHeader = null,
            retryAfterHeader = null,
        )

        limiter.acquire()
        assertEquals(listOf(TokenBucketRateLimiter.CRITICAL_WAIT_FALLBACK_MS), delays)
    }

    @Test
    fun http429_setsRemainingZeroAndUsesRetryAfterOrFallback() = runTest {
        var nowMs = 1_000L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        limiter.onResponse(
            statusCode = 429,
            limitHeader = "90",
            remainingHeader = "10",
            resetEpochHeader = null,
            retryAfterHeader = "5",
        )
        limiter.acquire()
        assertEquals(listOf(5_000L), delays)

        // Missing Retry-After defaults to 60s.
        delays.clear()
        limiter.onResponse(
            statusCode = 429,
            limitHeader = "90",
            remainingHeader = null,
            resetEpochHeader = null,
            retryAfterHeader = null,
        )
        limiter.acquire()
        assertEquals(listOf(TokenBucketRateLimiter.DEFAULT_RETRY_AFTER_SEC * 1_000L), delays)

        // Excessive Retry-After is clamped to 120s.
        delays.clear()
        limiter.onResponse(
            statusCode = 429,
            limitHeader = "90",
            remainingHeader = null,
            resetEpochHeader = null,
            retryAfterHeader = "999",
        )
        limiter.acquire()
        assertEquals(listOf(TokenBucketRateLimiter.MAX_RETRY_AFTER_SEC * 1_000L), delays)
    }

    @Test
    fun retryAfterPenalty_isNeverShortened() = runTest {
        var nowMs = 0L
        val delays = mutableListOf<Long>()
        val limiter = TokenBucketRateLimiter(
            capacity = 25,
            refillWindowMs = 60_000L,
            clockMs = { nowMs },
            delayFn = { ms ->
                delays.add(ms)
                nowMs += ms
            },
        )

        limiter.recordRetryAfter(10_000L)
        limiter.recordRetryAfter(3_000L)
        limiter.onResponse(
            statusCode = 429,
            limitHeader = null,
            remainingHeader = null,
            resetEpochHeader = null,
            retryAfterHeader = "2",
        )

        limiter.acquire()
        assertEquals(listOf(10_000L), delays)
    }
}
