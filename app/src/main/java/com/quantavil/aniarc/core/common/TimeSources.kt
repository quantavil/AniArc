package com.quantavil.aniarc.core.common

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * Adapts a millisecond clock lambda into a Kotlin [TimeSource] so `cache4k` TTL caches
 * stay deterministically unit-testable without real sleeps.
 */
fun clockMsToTimeSource(clockMs: () -> Long): TimeSource = object : TimeSource {
    override fun markNow(): TimeMark {
        val originMs = clockMs()
        return object : TimeMark {
            override fun elapsedNow(): Duration = (clockMs() - originMs).milliseconds
        }
    }
}
