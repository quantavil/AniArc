package com.quantavil.aniarc.core.domain.model

import java.time.LocalDate
import java.util.Locale

/**
 * Shared anime season resolver following the late-December broadcast rollover
 * (Dec 28–Mar 27 = Winter of the upcoming year, Mar 28–Jun 27 = Spring,
 * Jun 28–Sep 27 = Summer, Sep 28–Dec 27 = Fall).
 */
data class AnimeSeason(
    val year: Int,
    val season: String,
) {
    fun displayLabel(): String =
        "${season.replaceFirstChar { it.titlecase(Locale.US) }} $year"

    companion object {
        const val WINTER = "winter"
        const val SPRING = "spring"
        const val SUMMER = "summer"
        const val FALL = "fall"

        val ALL: List<String> = listOf(WINTER, SPRING, SUMMER, FALL)

        fun current(date: LocalDate = LocalDate.now()): AnimeSeason {
            val month = date.monthValue
            val day = date.dayOfMonth
            return when {
                (month == 12 && day >= 28) || month == 1 || month == 2 || (month == 3 && day < 28) ->
                    AnimeSeason(
                        year = if (month == 12 && day >= 28) date.year + 1 else date.year,
                        season = WINTER,
                    )

                (month == 3 && day >= 28) || month == 4 || month == 5 || (month == 6 && day < 28) ->
                    AnimeSeason(year = date.year, season = SPRING)

                (month == 6 && day >= 28) || month == 7 || month == 8 || (month == 9 && day < 28) ->
                    AnimeSeason(year = date.year, season = SUMMER)

                else ->
                    AnimeSeason(year = date.year, season = FALL)
            }
        }
    }
}
