package com.quantavil.aniarc.core.common

import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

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
