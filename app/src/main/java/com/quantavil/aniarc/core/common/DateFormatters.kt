package com.quantavil.aniarc.core.common

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val JST_ZONE: ZoneId = ZoneId.of("Asia/Tokyo")
private val BROADCAST_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

object DateFormatters {
    val STRICT_ISO_DATE: DateTimeFormatter =
        DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.US)
            .withResolverStyle(ResolverStyle.STRICT)
}

fun formatCompactCount(count: Int): String = formatCompactNumber(count.toLong())

fun formatCompactNumber(count: Long): String = when {
    count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0)
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
    else -> count.toString()
}

private val BROADCAST_DAYS = mapOf(
    "monday" to DayOfWeek.MONDAY,
    "tuesday" to DayOfWeek.TUESDAY,
    "wednesday" to DayOfWeek.WEDNESDAY,
    "thursday" to DayOfWeek.THURSDAY,
    "friday" to DayOfWeek.FRIDAY,
    "saturday" to DayOfWeek.SATURDAY,
    "sunday" to DayOfWeek.SUNDAY,
)

/**
 * Converts a JST broadcast day/time into [targetZone] (defaulting to the device's zone),
 * for timezone-adjusted airing schedule display.
 */
fun formatBroadcastLocal(
    dayOfTheWeek: String?,
    startTime: String?,
    targetZone: ZoneId = ZoneId.systemDefault(),
    referenceInstant: Instant = Instant.now(),
): String? {
    val rawDay = dayOfTheWeek?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() && it != "other" }
    val rawTime = startTime?.trim()?.takeIf { it.isNotEmpty() }
    val parsedDay = rawDay?.let(BROADCAST_DAYS::get)
    val parsedTime = rawTime?.let {
        runCatching { LocalTime.parse(it, BROADCAST_TIME_FORMAT) }.getOrNull()
    }
    if (parsedDay != null && parsedTime != null) {
        val baseJstDate = referenceInstant.atZone(JST_ZONE)
            .toLocalDate()
            .with(TemporalAdjusters.nextOrSame(parsedDay))
        val jstZoned = ZonedDateTime.of(baseJstDate, parsedTime, JST_ZONE)
        val localZoned = jstZoned.withZoneSameInstant(targetZone)
        val dayLabel = localZoned.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        val timeLabel = localZoned.format(BROADCAST_TIME_FORMAT)
        val zoneLabel = localZoned.zone.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        return "$dayLabel at $timeLabel $zoneLabel"
    }
    return formatBroadcastFallback(rawDay, rawTime)
}

private fun formatBroadcastFallback(rawDay: String?, rawTime: String?): String? {
    val fallbackDay = rawDay?.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
    }
    return when {
        !fallbackDay.isNullOrEmpty() && !rawTime.isNullOrEmpty() -> "$fallbackDay at $rawTime JST"
        !fallbackDay.isNullOrEmpty() -> fallbackDay
        !rawTime.isNullOrEmpty() -> "$rawTime JST"
        else -> null
    }
}
