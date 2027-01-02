package com.quantavil.aniarc.core.network

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * Parses HTTP `Retry-After` headers expressed either as delay-seconds or an RFC 1123 HTTP-date,
 * clamped to [0, maxMs].
 */
object RetryAfterParser {
    fun parseMs(headerValue: String?, nowMs: Long, maxMs: Long, minimumMs: Long = 0L): Long? {
        val raw = headerValue?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val seconds = raw.toLongOrNull()
        if (seconds != null) {
            val maxSeconds = maxMs / 1_000L
            if (seconds >= maxSeconds) return maxMs
            return (seconds.coerceAtLeast(0L) * 1_000L).coerceIn(minimumMs, maxMs)
        }
        val parsedAtMs = runCatching {
            ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME)
                .toInstant()
                .toEpochMilli()
        }.getOrNull() ?: return null
        return (parsedAtMs - nowMs).coerceIn(minimumMs, maxMs)
    }
}
