package com.quantavil.aniarc.core.domain.model

import androidx.compose.runtime.Immutable

enum class GenreCategory(val apiFilter: String) {
    GENRES("genres"),
    EXPLICIT("explicit_genres"),
    THEMES("themes"),
    DEMOGRAPHICS("demographics"),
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
