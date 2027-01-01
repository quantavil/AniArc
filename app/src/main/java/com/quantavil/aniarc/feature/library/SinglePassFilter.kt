package com.quantavil.aniarc.feature.library

import com.quantavil.aniarc.core.domain.model.FilterState
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.SortField
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import java.util.Locale

/**
 * Pure single-pass O(N) fused filter followed by deterministic sort for Library lists.
 * Uses Set<String>.containsAll on media.genres so genre matching stays linear.
 */
fun filterLibraryEntries(entries: List<LibraryItem>, filter: FilterState, titleLang: TitleLanguage): List<LibraryItem> {
    val q = filter.query.trim().lowercase(Locale.ROOT)
    val scoreRange = filter.scoreRange
    val yearRange = filter.yearRange
    val formats = filter.formats
    val genres = filter.genres
    val status = filter.status
    val useMalScore = filter.useMalScoreForRange
    val normalizedFilterGenres = genres.mapTo(hashSetOf()) { it.trim().lowercase() }

    val filtered = buildList(entries.size) {
        for (item in entries) {
            if (status != null && item.entry.status != status) continue
            if (scoreRange != null) {
                val matchesScore = if (useMalScore) {
                    val mean = item.media.meanScore
                    mean != null && mean in scoreRange.first.toFloat()..scoreRange.last.toFloat()
                } else {
                    item.entry.score in scoreRange
                }
                if (!matchesScore) continue
            }
            if (yearRange != null) {
                val year = item.media.releaseYear
                if (year == null || year !in yearRange) continue
            }
            if (formats.isNotEmpty() && item.media.format !in formats) continue
            if (normalizedFilterGenres.isNotEmpty()) {
                val itemGenres = item.media.genres.mapTo(hashSetOf()) { it.trim().lowercase() }
                if (!itemGenres.containsAll(normalizedFilterGenres)) continue
            }
            if (q.isNotEmpty() && !item.matchesQuery(q, titleLang)) continue
            add(item)
        }
    }

    return filtered.sortedWith(buildComparator(filter.sortField, filter.ascending, titleLang))
}

/**
 * Counts visible library entries by [ListStatus]. Key `null` represents the total ("All") count.
 */
fun computeStatusCounts(entries: List<LibraryItem>): Map<ListStatus?, Int> {
    val counts = LinkedHashMap<ListStatus?, Int>(ListStatus.entries.size + 1)
    counts[null] = entries.size
    for (status in ListStatus.entries) {
        counts[status] = 0
    }
    for (item in entries) {
        val current = counts[item.entry.status] ?: 0
        counts[item.entry.status] = current + 1
    }
    return counts
}

/**
 * Collects distinct non-blank genres sorted alphabetically for FilterBottomSheet chips.
 */
fun collectAvailableGenres(entries: List<LibraryItem>): List<String> {
    val genreSet = hashSetOf<String>()
    for (item in entries) {
        for (genre in item.media.genres) {
            val trimmed = genre.trim()
            if (trimmed.isNotEmpty()) {
                genreSet.add(trimmed)
            }
        }
    }
    return genreSet.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

/**
 * Collects distinct non-blank media formats sorted alphabetically for FilterBottomSheet chips.
 */
fun collectAvailableFormats(entries: List<LibraryItem>): List<String> {
    val formatSet = hashSetOf<String>()
    for (item in entries) {
        val trimmed = item.media.format.trim()
        if (trimmed.isNotEmpty()) {
            formatSet.add(trimmed)
        }
    }
    return formatSet.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

private fun buildComparator(sortField: SortField, ascending: Boolean, titleLang: TitleLanguage): Comparator<LibraryItem> {
    val titleTieBreaker = Comparator<LibraryItem> { a, b ->
        String.CASE_INSENSITIVE_ORDER.compare(
            a.media.displayTitle(titleLang),
            b.media.displayTitle(titleLang),
        )
    }

    val primary = when (sortField) {
        SortField.LAST_UPDATED -> Comparator<LibraryItem> { a, b ->
            val cmp = a.entry.updatedAtEpochMs.compareTo(b.entry.updatedAtEpochMs)
            if (ascending) cmp else -cmp
        }

        SortField.MY_SCORE -> Comparator<LibraryItem> { a, b ->
            val cmp = a.entry.score.compareTo(b.entry.score)
            if (ascending) cmp else -cmp
        }

        SortField.MAL_SCORE -> Comparator<LibraryItem> { a, b ->
            compareNullable(a.media.meanScore, b.media.meanScore, ascending)
        }

        SortField.TITLE -> Comparator<LibraryItem> { a, b ->
            val cmp = titleTieBreaker.compare(a, b)
            if (ascending) cmp else -cmp
        }

        SortField.PROGRESS_PERCENT -> Comparator<LibraryItem> { a, b ->
            val cmp = a.progressFraction.compareTo(b.progressFraction)
            val resolved = if (cmp != 0) cmp else a.entry.progress.compareTo(b.entry.progress)
            if (ascending) resolved else -resolved
        }

        SortField.RELEASE_YEAR -> Comparator<LibraryItem> { a, b ->
            compareNullable(a.media.releaseYear, b.media.releaseYear, ascending)
        }
    }

    return Comparator { a, b ->
        val cmp = primary.compare(a, b)
        if (cmp != 0) cmp else titleTieBreaker.compare(a, b)
    }
}

private fun <T : Comparable<T>> compareNullable(a: T?, b: T?, ascending: Boolean): Int {
    if (a == null && b == null) return 0
    if (a == null) return 1
    if (b == null) return -1
    val cmp = a.compareTo(b)
    return if (ascending) cmp else -cmp
}
