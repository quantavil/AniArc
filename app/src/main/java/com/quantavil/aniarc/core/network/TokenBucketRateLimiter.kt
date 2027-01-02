package com.quantavil.aniarc.core.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/**
 * Thread-safe coroutine token-bucket rate limiter tailored for AniList GraphQL enrichment.
 *
 * Defaults to 25 tokens per 60 seconds, adapts pacing to server-reported `X-RateLimit-*`
 * headers (including degraded-mode limits and low/critical remaining budgets), and supports
 * server-dictated backoff penalties via [recordRetryAfter] and [onResponse]. Clock and delay
 * hooks are injectable for deterministic unit testing.
 */
@Singleton
class TokenBucketRateLimiter(
    private val capacity: Int,
    private val refillWindowMs: Long,
    private val clockMs: () -> Long,
    private val delayFn: suspend (Long) -> Unit,
    private val monotonicClockMs: () -> Long,
) {
    constructor(
        capacity: Int,
        refillWindowMs: Long,
        clockMs: () -> Long,
        delayFn: suspend (Long) -> Unit,
    ) : this(
        capacity = capacity,
        refillWindowMs = refillWindowMs,
        clockMs = clockMs,
        delayFn = delayFn,
        monotonicClockMs = clockMs,
    )

    @Inject
    constructor() : this(
        capacity = DEFAULT_CAPACITY,
        refillWindowMs = DEFAULT_REFILL_WINDOW_MS,
        clockMs = { System.currentTimeMillis() },
        delayFn = { ms -> delay(ms) },
        monotonicClockMs = { System.nanoTime() / NANOS_PER_MS },
    )

    init {
        require(capacity > 0) { "capacity must be positive, was $capacity" }
        require(refillWindowMs > 0L) { "refillWindowMs must be positive, was $refillWindowMs" }
    }

    private val mutex = Mutex()
    private val refillRatePerMs: Double = capacity.toDouble() / refillWindowMs.toDouble()
    private var availableTokens: Double = capacity.toDouble()
    private var lastRefillMs: Long = monotonicClockMs()
    private var retryAfterUntilMs: Long = Long.MIN_VALUE

    private var limit: Int = DEFAULT_SERVER_LIMIT
    private var remaining: Int = DEFAULT_SERVER_LIMIT
    private var resetAtEpochMs: Long = 0L
    private var lastDispatchedMs: Long = NO_DISPATCH_MS

    /**
     * Suspends until a request token is available, any active retry-after penalty has elapsed,
     * and adaptive header-based pacing allows dispatch, then consumes exactly one token.
     */
    suspend fun acquire() {
        while (true) {
            val waitMs = mutex.withLock {
                computeWaitOrConsumeLocked(
                    monoNowMs = monotonicClockMs(),
                    wallNowMs = clockMs(),
                )
            }
            if (waitMs <= 0L) return
            delayFn(waitMs)
        }
    }

    private fun computeWaitOrConsumeLocked(monoNowMs: Long, wallNowMs: Long): Long {
        refillLocked(monoNowMs)
        resetWindowIfElapsedLocked(wallNowMs)

        if (retryAfterUntilMs != Long.MIN_VALUE && monoNowMs < retryAfterUntilMs) {
            return retryAfterUntilMs - monoNowMs
        }

        adaptiveWaitMsLocked(monoNowMs = monoNowMs, wallNowMs = wallNowMs)?.let { return it }

        if (availableTokens >= 1.0) {
            availableTokens -= 1.0
            lastDispatchedMs = monoNowMs
            return 0L
        }

        val deficit = 1.0 - availableTokens
        return ceil(deficit / refillRatePerMs).toLong().coerceAtLeast(1L)
    }

    private fun resetWindowIfElapsedLocked(wallNowMs: Long) {
        if (resetAtEpochMs > 0L && wallNowMs >= resetAtEpochMs) {
            remaining = limit
            resetAtEpochMs = 0L
        }
    }

    private fun adaptiveWaitMsLocked(monoNowMs: Long, wallNowMs: Long): Long? {
        if (remaining <= CRITICAL_REMAINING_THRESHOLD) {
            if (resetAtEpochMs > wallNowMs) {
                return (resetAtEpochMs - wallNowMs).coerceIn(CRITICAL_WAIT_MIN_MS, CRITICAL_WAIT_MAX_MS)
            }
            spacingRemainingMsLocked(monoNowMs, CRITICAL_WAIT_FALLBACK_MS)?.let { return it }
        }
        val minSpacingMs = when {
            limit <= DEGRADED_LIMIT_THRESHOLD -> DEGRADED_SPACING_MS
            remaining <= LOW_REMAINING_THRESHOLD -> LOW_REMAINING_SPACING_MS
            else -> 0L
        }
        return if (minSpacingMs > 0L) spacingRemainingMsLocked(monoNowMs, minSpacingMs) else null
    }

    private fun spacingRemainingMsLocked(monoNowMs: Long, minSpacingMs: Long): Long? {
        if (lastDispatchedMs == NO_DISPATCH_MS) return null
        val nextAllowed = lastDispatchedMs + minSpacingMs
        return if (monoNowMs < nextAllowed) nextAllowed - monoNowMs else null
    }

    /**
     * Records a server-provided backoff penalty (for example from an HTTP 429 Retry-After header).
     * Never shortens an already longer active penalty.
     */
    suspend fun recordRetryAfter(delayMs: Long) {
        if (delayMs <= 0L) return
        mutex.withLock {
            recordRetryAfterLocked(monoNowMs = monotonicClockMs(), delayMs = delayMs)
        }
    }

    /**
     * Updates adaptive rate-limit state from an AniList HTTP response's status and headers.
     */
    suspend fun onResponse(
        statusCode: Int,
        limitHeader: String?,
        remainingHeader: String?,
        resetEpochHeader: String?,
        retryAfterHeader: String?,
    ) {
        mutex.withLock {
            limitHeader?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { parsed ->
                limit = parsed
            }
            remainingHeader?.trim()?.toIntOrNull()?.takeIf { it >= 0 }?.let { parsed ->
                remaining = parsed
            }
            resetEpochHeader?.trim()?.toLongOrNull()?.takeIf { it > 0L }?.let { epochSec ->
                val maxEpochSec = Long.MAX_VALUE / 1_000L
                resetAtEpochMs = epochSec.coerceAtMost(maxEpochSec) * 1_000L
            }

            if (statusCode == HTTP_TOO_MANY_REQUESTS) {
                remaining = 0
                val wallNowMs = clockMs()
                val delayMs = RetryAfterParser.parseMs(
                    headerValue = retryAfterHeader,
                    nowMs = wallNowMs,
                    maxMs = MAX_RETRY_AFTER_SEC * 1_000L,
                    minimumMs = MIN_RETRY_AFTER_SEC * 1_000L,
                ) ?: (DEFAULT_RETRY_AFTER_SEC * 1_000L)
                recordRetryAfterLocked(monoNowMs = monotonicClockMs(), delayMs = delayMs)
            }
        }
    }

    private fun recordRetryAfterLocked(monoNowMs: Long, delayMs: Long) {
        val penaltyUntil = monoNowMs + delayMs
        if (retryAfterUntilMs == Long.MIN_VALUE || penaltyUntil > retryAfterUntilMs) {
            retryAfterUntilMs = penaltyUntil
        }
    }

    private fun refillLocked(monoNowMs: Long) {
        val elapsedMs = monoNowMs - lastRefillMs
        if (elapsedMs > 0L) {
            availableTokens = (availableTokens + elapsedMs * refillRatePerMs)
                .coerceAtMost(capacity.toDouble())
            lastRefillMs = monoNowMs
        }
    }

    companion object {
        const val DEFAULT_CAPACITY = 25
        const val DEFAULT_REFILL_WINDOW_MS = 60_000L

        internal const val DEFAULT_SERVER_LIMIT = 90
        internal const val DEGRADED_LIMIT_THRESHOLD = 35
        internal const val DEGRADED_SPACING_MS = 1_200L
        internal const val LOW_REMAINING_THRESHOLD = 15
        internal const val LOW_REMAINING_SPACING_MS = 900L
        internal const val CRITICAL_REMAINING_THRESHOLD = 5
        internal const val CRITICAL_WAIT_MIN_MS = 1_000L
        internal const val CRITICAL_WAIT_MAX_MS = 10_000L
        internal const val CRITICAL_WAIT_FALLBACK_MS = 2_000L
        internal const val MIN_RETRY_AFTER_SEC = 1L
        internal const val MAX_RETRY_AFTER_SEC = 120L
        internal const val DEFAULT_RETRY_AFTER_SEC = 60L

        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val NO_DISPATCH_MS = Long.MIN_VALUE
        private const val NANOS_PER_MS = 1_000_000L
    }
}
