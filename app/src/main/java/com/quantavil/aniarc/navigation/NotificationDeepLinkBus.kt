package com.quantavil.aniarc.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process handoff for notification taps. The non-exported [com.quantavil.aniarc.AiringNotificationActivity]
 * validates and publishes the destination here, so the exported launcher activity never trusts third-party intent extras.
 */
object NotificationDeepLinkBus {
    private val pendingRoute = MutableStateFlow<AppRoute?>(null)
    val pending: StateFlow<AppRoute?> = pendingRoute.asStateFlow()

    fun publish(route: AppRoute) {
        pendingRoute.value = route
    }

    fun consume(): AppRoute? {
        val route = pendingRoute.value
        pendingRoute.value = null
        return route
    }
}
