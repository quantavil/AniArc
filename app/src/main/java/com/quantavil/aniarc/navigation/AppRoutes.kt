package com.quantavil.aniarc.navigation

import androidx.navigation3.runtime.NavKey
import com.quantavil.aniarc.core.domain.model.MediaType
import kotlinx.serialization.Serializable

sealed interface AppRoute : NavKey {
    @Serializable
    data object Auth : AppRoute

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
    data class Detail(val malId: Int, val mediaType: MediaType) : AppRoute

    @Serializable
    data class SeasonalChart(val year: Int, val season: String) : AppRoute
}
