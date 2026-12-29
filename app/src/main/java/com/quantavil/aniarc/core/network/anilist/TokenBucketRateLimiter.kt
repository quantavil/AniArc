package com.quantavil.aniarc.core.network.anilist

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ceil

/**
 * Thread-safe coroutine token-bucket rate limiter tailored for AniList GraphQL enrichment.
 *
 * Defaults to 25 tokens per 60 seconds and supports server-dictated backoff penalties via
 * [recordRetryAfter]. Clock and delay hooks are injectable for deterministic unit testing.
 */
@Singleton
class TokenBucketRateLimiter(
    private val capacity: Int,
    private val refillWindowMs: Long,
    private val clockMs: () -> Long,
    private val delayFn: suspend (Long) -> Unit,
) {
    @Inject
    constructor() : this(
        capacity = DEFAULT_CAPACITY,
        refillWindowMs = DEFAULT_REFILL_WINDOW_MS,
        clockMs = { System.currentTimeMillis() },
        delayFn = { ms -> delay(ms) },
    )

    init {
        require(capacity > 0) { "capacity must be positive, was $capacity" }
        require(refillWindowMs > 0L) { "refillWindowMs must be positive, was $refillWindowMs" }
    }

    private val mutex = Mutex()
    private val refillRatePerMs: Double = capacity.toDouble() / refillWindowMs.toDouble()
    private var availableTokens: Double = capacity.toDouble()
    private var lastRefillMs: Long = clockMs()
    private var retryAfterUntilMs: Long = 0L

    /**
     * Suspends until a request token is available and any active retry-after penalty has elapsed,
     * then consumes exactly one token.
     */
    suspend fun acquire() {
        while (true) {
            val waitMs = mutex.withLock {
                val now = clockMs()
                refillLocked(now)

                if (now < retryAfterUntilMs) {
                    return@withLock retryAfterUntilMs - now
                }

                if (availableTokens >= 1.0) {
                    availableTokens -= 1.0
                    return@withLock 0L
                }

                val deficit = 1.0 - availableTokens
                ceil(deficit / refillRatePerMs).toLong().coerceAtLeast(1L)
            }

            if (waitMs <= 0L) return
            delayFn(waitMs)
        }
    }

    /**
     * Records a server-provided backoff penalty (for example from an HTTP 429 Retry-After header).
     * Never shortens an already longer active penalty.
     */
    suspend fun recordRetryAfter(delayMs: Long) {
        if (delayMs <= 0L) return
        mutex.withLock {
            val penaltyUntil = clockMs() + delayMs
            if (penaltyUntil > retryAfterUntilMs) {
                retryAfterUntilMs = penaltyUntil
            }
        }
    }

    private fun refillLocked(nowMs: Long) {
        val elapsedMs = nowMs - lastRefillMs
        if (elapsedMs > 0L) {
            availableTokens = (availableTokens + elapsedMs * refillRatePerMs)
                .coerceAtMost(capacity.toDouble())
            lastRefillMs = nowMs
        }
    }

    companion object {
        const val DEFAULT_CAPACITY = 25
        const val DEFAULT_REFILL_WINDOW_MS = 60_000L
    }
}
