package com.quantavil.aniarc.feature.explore

import com.quantavil.aniarc.core.domain.model.MediaType

object RankingCategories {
    const val RANKING_AIRING = "airing"
    const val RANKING_UPCOMING = "upcoming"
    const val RANKING_ALL = "all"
    const val RANKING_TV = "tv"
    const val RANKING_MOVIE = "movie"
    const val RANKING_OVA = "ova"
    const val RANKING_ONA = "ona"
    const val RANKING_SPECIAL = "special"
    const val RANKING_POPULAR = "bypopularity"
    const val RANKING_FAVORITE = "favorite"

    const val RANKING_MANGA = "manga"
    const val RANKING_ONESHOTS = "oneshots"
    const val RANKING_DOUJIN = "doujin"
    const val RANKING_LIGHTNOVELS = "lightnovels"
    const val RANKING_NOVELS = "novels"
    const val RANKING_MANHWA = "manhwa"
    const val RANKING_MANHUA = "manhua"

    val ANIME_RANKING_IDS: List<String> = listOf(
        RANKING_AIRING,
        RANKING_UPCOMING,
        RANKING_ALL,
        RANKING_TV,
        RANKING_MOVIE,
        RANKING_OVA,
        RANKING_ONA,
        RANKING_SPECIAL,
        RANKING_POPULAR,
        RANKING_FAVORITE,
    )

    val MANGA_RANKING_IDS: List<String> = listOf(
        RANKING_MANGA,
        RANKING_ALL,
        RANKING_ONESHOTS,
        RANKING_DOUJIN,
        RANKING_LIGHTNOVELS,
        RANKING_NOVELS,
        RANKING_MANHWA,
        RANKING_MANHUA,
        RANKING_POPULAR,
        RANKING_FAVORITE,
    )

    fun rankingIdsFor(type: MediaType): List<String> =
        if (type == MediaType.ANIME) ANIME_RANKING_IDS else MANGA_RANKING_IDS
}
