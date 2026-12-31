package com.quantavil.aniarc.navigation

import androidx.navigation3.runtime.NavKey
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaType
import kotlinx.serialization.Serializable

sealed interface AppRoute : NavKey {
    @Serializable
    data object Auth : AppRoute

    @Serializable
    data object MainTabs : AppRoute

    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Library : AppRoute

    @Serializable
    data object Explore : AppRoute

    @Serializable
    data object Stats : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object HomeFeedSettings : AppRoute

    @Serializable
    data object LibraryCardsSettings : AppRoute

    @Serializable
    data class Detail(val malId: Int, val mediaType: MediaType) : AppRoute

    @Serializable
    data class SeasonalChart(val year: Int, val season: String) : AppRoute

    @Serializable
    data class Rankings(val mediaType: MediaType, val initialRanking: String) : AppRoute

    @Serializable
    data class GenreBrowse(
        val mediaType: MediaType,
        val initialGenreId: Int? = null,
        val initialGenreName: String? = null,
    ) : AppRoute

    @Serializable
    data class NewsArticle(
        val url: String,
        val title: String,
        val summary: String,
        val imageUrl: String? = null,
        val publishedAt: String? = null,
        val category: String = "",
        val source: String = "MyAnimeList",
    ) : AppRoute

    @Serializable
    data class MalEntity(
        val kind: MalEntityKind,
        val malId: Int,
        val name: String = "",
        val url: String = "",
    ) : AppRoute
}
