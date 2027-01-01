package com.quantavil.aniarc.core.data

import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.TrackerService
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackerRegistry @Inject constructor(
    private val services: Map<TrackerProvider, @JvmSuppressWildcards TrackerService>,
    private val tokenStore: TokenStore,
) {
    fun availableProviders(): Set<TrackerProvider> = services.keys

    fun serviceOrNull(provider: TrackerProvider): TrackerService? = services[provider]

    fun requireService(provider: TrackerProvider): TrackerService = services[provider]
        ?: throw IllegalStateException("No TrackerService registered for ${provider.id}")

    suspend fun isAuthenticated(provider: TrackerProvider): Boolean = tokenStore.readTokenResult(provider.id) is TokenReadResult.Valid

    suspend fun authenticatedProviders(): List<TrackerProvider> = TrackerProvider.entries.filter { provider ->
        provider in services && isAuthenticated(provider)
    }

    fun canBrowsePublicCatalog(provider: TrackerProvider): Boolean = services[provider]
        ?.capabilities
        ?.supportsPublicCatalogWithoutAuth == true
}
