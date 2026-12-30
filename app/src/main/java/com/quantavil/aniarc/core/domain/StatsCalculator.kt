package com.quantavil.aniarc.core.domain

import com.quantavil.aniarc.core.domain.model.GenreStat
import com.quantavil.aniarc.core.domain.model.LabeledStat
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.RatingDeltaItem
import com.quantavil.aniarc.core.domain.model.StatsSnapshot

/**
 * Pure domain calculator for library statistics and taste insights.
 * Excludes score == 0 (unrated) from all mean score calculations.
 */
object StatsCalculator {

    fun compute(items: List<LibraryItem>): StatsSnapshot {
        var animeCount = 0
        var mangaCount = 0
        var episodesWatched = 0
        var minutesWatched = 0
        var chaptersRead = 0
        var volumesRead = 0
        var unratedCount = 0
        var rewatchCount = 0

        val ratedScores = ArrayList<Int>(items.size)
        val comparedCommunityScores = ArrayList<Float>(items.size)
        val scoreDeltas = ArrayList<Float>(items.size)

        val statusCounts = LinkedHashMap<ListStatus, Int>(ListStatus.entries.size).apply {
            ListStatus.entries.forEach { put(it, 0) }
        }
        val statusMinutes = LinkedHashMap<ListStatus, Int>(ListStatus.entries.size).apply {
            ListStatus.entries.forEach { put(it, 0) }
        }
        val scoreDistribution = LinkedHashMap<Int, Int>(10).apply {
            for (s in 1..10) put(s, 0)
        }

        val genreBuckets = mutableMapOf<String, MutableList<Int>>()
        val formatBuckets = mutableMapOf<String, MutableList<Int>>()
        val studioBuckets = mutableMapOf<String, MutableList<Int>>()
        val decadeBuckets = mutableMapOf<Int, MutableList<Int>>()

        val likedMore = ArrayList<RatingDeltaItem>()
        val likedLess = ArrayList<RatingDeltaItem>()

        for (item in items) {
            val entry = item.entry
            val media = item.media
            val isAnime = media.mediaType == MediaType.ANIME

            if (isAnime) {
                animeCount += 1
                val epMinutes = entry.progress * (media.averageDurationMin ?: 24)
                episodesWatched += entry.progress
                minutesWatched += epMinutes
                statusMinutes[entry.status] = (statusMinutes[entry.status] ?: 0) + epMinutes
            } else {
                mangaCount += 1
                chaptersRead += entry.progress
                volumesRead += entry.volumesProgress
            }

            rewatchCount += entry.repeatCount
            statusCounts[entry.status] = (statusCounts[entry.status] ?: 0) + 1

            // Mandatory rule: exclude score == 0 (unrated) from all mean score calculations.
            val score = entry.score
            if (score > 0) {
                ratedScores.add(score)
                scoreDistribution[score] = (scoreDistribution[score] ?: 0) + 1
                val community = media.meanScore
                if (community != null && community > 0f) {
                    val delta = score.toFloat() - community
                    comparedCommunityScores.add(community)
                    scoreDeltas.add(delta)
                    if (entry.status != ListStatus.PLANNING) {
                        if (delta >= 0.8f) {
                            likedMore.add(RatingDeltaItem(item, score, community, delta))
                        } else if (delta <= -0.8f) {
                            likedLess.add(RatingDeltaItem(item, score, community, delta))
                        }
                    }
                }
            } else {
                unratedCount += 1
            }

            for (genre in media.genres) {
                val trimmed = genre.trim()
                if (trimmed.isNotEmpty()) {
                    genreBuckets.getOrPut(trimmed) { mutableListOf() }.add(score)
                }
            }
            val formatKey = media.format.trim()
            if (formatKey.isNotEmpty()) {
                formatBuckets.getOrPut(formatKey) { mutableListOf() }.add(score)
            }
            for (creator in media.studiosOrAuthors) {
                val trimmed = creator.trim()
                if (trimmed.isNotEmpty()) {
                    studioBuckets.getOrPut(trimmed) { mutableListOf() }.add(score)
                }
            }
            val year = media.releaseYear
            if (year != null && year in 1900..2100) {
                val decade = (year / 10) * 10
                decadeBuckets.getOrPut(decade) { mutableListOf() }.add(score)
            }
        }

        val meanScore = if (ratedScores.isNotEmpty()) ratedScores.average().toFloat() else 0f
        val communityMeanScore = if (comparedCommunityScores.isNotEmpty()) {
            comparedCommunityScores.average().toFloat()
        } else {
            0f
        }
        val scoreBias = if (scoreDeltas.isNotEmpty()) scoreDeltas.average().toFloat() else 0f
        val statusDays = statusMinutes.mapValues { (_, mins) -> mins / 1440f }

        val topGenres = genreBuckets.entries
            .map { (genre, scores) ->
                val rated = scores.filter { it > 0 }
                GenreStat(
                    genre = genre,
                    count = scores.size,
                    meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                    ratedCount = rated.size,
                )
            }
            .sortedWith(compareByDescending<GenreStat> { it.count }.thenByDescending { it.meanScore })
            .take(12)

        val formatStats = formatBuckets.entries
            .map { (format, scores) ->
                val rated = scores.filter { it > 0 }
                LabeledStat(
                    label = format,
                    count = scores.size,
                    meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                    ratedCount = rated.size,
                )
            }
            .sortedByDescending { it.count }
            .take(8)

        val studioOrAuthorStats = studioBuckets.entries
            .map { (creator, scores) ->
                val rated = scores.filter { it > 0 }
                LabeledStat(
                    label = creator,
                    count = scores.size,
                    meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                    ratedCount = rated.size,
                )
            }
            .sortedWith(compareByDescending<LabeledStat> { it.count }.thenByDescending { it.meanScore })
            .take(8)

        val decadeStats = decadeBuckets.entries
            .sortedByDescending { it.key }
            .map { (decade, scores) ->
                val rated = scores.filter { it > 0 }
                LabeledStat(
                    label = "${decade}s",
                    count = scores.size,
                    meanScore = if (rated.isNotEmpty()) rated.average().toFloat() else 0f,
                    ratedCount = rated.size,
                )
            }

        return StatsSnapshot(
            animeCount = animeCount,
            mangaCount = mangaCount,
            episodesWatched = episodesWatched,
            daysWatched = minutesWatched / 1440f,
            chaptersRead = chaptersRead,
            volumesRead = volumesRead,
            meanScore = meanScore,
            communityMeanScore = communityMeanScore,
            scoreBias = scoreBias,
            unratedCount = unratedCount,
            rewatchCount = rewatchCount,
            statusCounts = statusCounts,
            statusDays = statusDays,
            scoreDistribution = scoreDistribution,
            topGenres = topGenres,
            formatStats = formatStats,
            studioOrAuthorStats = studioOrAuthorStats,
            decadeStats = decadeStats,
            likedMoreThanMal = likedMore.sortedByDescending { it.delta }.take(10),
            likedLessThanMal = likedLess.sortedBy { it.delta }.take(10),
        )
    }
}
