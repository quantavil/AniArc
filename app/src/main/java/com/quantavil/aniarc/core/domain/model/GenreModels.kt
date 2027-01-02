package com.quantavil.aniarc.core.domain.model

import androidx.compose.runtime.Immutable

enum class GenreCategory(val apiFilter: String) {
    GENRES("genres"),
    EXPLICIT("explicit_genres"),
    THEMES("themes"),
    DEMOGRAPHICS("demographics"),
    TAGS("tags"),
}

/**
 * Returns the genre taxonomy categories supported by [provider].
 *
 * - MyAnimeList exposes native `GENRES`, `THEMES`, `DEMOGRAPHICS`, and `EXPLICIT` (when NSFW is enabled).
 * - AniList exposes `GENRES`, `TAGS` (`MediaTagCollection`), and `EXPLICIT` (when NSFW is enabled);
 *   it has no separate Themes or Demographics collections.
 */
fun availableGenreCategories(provider: TrackerProvider, allowNsfw: Boolean): List<GenreCategory> = buildList {
    add(GenreCategory.GENRES)
    when (provider) {
        TrackerProvider.MAL -> {
            add(GenreCategory.THEMES)
            add(GenreCategory.DEMOGRAPHICS)
        }

        TrackerProvider.ANILIST -> {
            add(GenreCategory.TAGS)
        }
    }
    if (allowNsfw) add(GenreCategory.EXPLICIT)
}

@Immutable
data class MediaGenre(
    val id: Int,
    val name: String,
    val count: Int = 0,
    val category: GenreCategory = GenreCategory.GENRES,
    val key: String = id.toString(),
)

@Immutable
data class GenreMediaPage(val items: List<MediaItem>, val hasNextPage: Boolean = false, val currentPage: Int = 1)
