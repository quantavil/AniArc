package com.quantavil.aniarc.core.data

import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Routes user-scoped operations only when valid decrypted MAL tokens exist, failing closed with
 * [AuthRequiredException] otherwise. Public catalog endpoints ([searchMedia], [fetchSeasonalAnime],
 * [fetchRankings], [fetchMediaDetail]) also work in Guest mode whenever `MAL_CLIENT_ID` is configured
 * because [com.quantavil.aniarc.core.network.mal.MalApiClient] falls back to `X-MAL-CLIENT-ID`.
 */
@Singleton
class SwitchingTrackerRepository @Inject constructor(
    private val malTrackerRepository: MalTrackerRepository,
    private val malAuthManager: MalAuthManager,
    private val tokenStore: TokenStore,
) : TrackerRepository {
    override val providerId: String
        get() = malTrackerRepository.providerId

    private suspend fun requireAuthenticated(): Result<TrackerRepository> {
        if (!malAuthManager.isClientIdConfigured) {
            return Result.failure(AuthRequiredException("MyAnimeList client ID is not configured."))
        }
        return when (val tokenResult = tokenStore.readTokenResult()) {
            is TokenReadResult.Valid -> Result.success(malTrackerRepository)

            TokenReadResult.Missing -> Result.failure(
                AuthRequiredException("Please sign in to MyAnimeList to sync."),
            )

            is TokenReadResult.Corrupted -> Result.failure(
                AuthRequiredException(
                    "Stored MyAnimeList credentials could not be decrypted. Please sign in again.",
                    cause = tokenResult.cause,
                ),
            )
        }
    }

    private fun requirePublicCatalog(): Result<TrackerRepository> = if (malAuthManager.isClientIdConfigured) {
        Result.success(malTrackerRepository)
    } else {
        Result.failure(AuthRequiredException("MyAnimeList client ID is not configured."))
    }

    private suspend inline fun <T> withAuthenticated(
        crossinline block: suspend TrackerRepository.() -> Result<T>,
    ): Result<T> = requireAuthenticated().fold(
        onSuccess = { delegate -> delegate.block() },
        onFailure = { error -> Result.failure(error) },
    )

    private suspend inline fun <T> withPublicCatalog(
        crossinline block: suspend TrackerRepository.() -> Result<T>,
    ): Result<T> = requirePublicCatalog().fold(
        onSuccess = { delegate -> delegate.block() },
        onFailure = { error -> Result.failure(error) },
    )

    override suspend fun fetchCurrentUser(): Result<UserProfile> = withAuthenticated { fetchCurrentUser() }

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> = withAuthenticated { syncFullUserList(type) }

    override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> = withAuthenticated { pushEntryUpdate(entry) }

    override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> = withAuthenticated { deleteEntry(malId, type) }

    override suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int,
        offset: Int,
    ): Result<List<MediaItem>> = withPublicCatalog { searchMedia(query, type, limit, offset) }

    override suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int,
    ): Result<List<MediaItem>> = withPublicCatalog { fetchSeasonalAnime(year, season, limit) }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = withAuthenticated { fetchSuggestions(limit = limit) }

    override suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): Result<List<MediaItem>> = withPublicCatalog { fetchRankings(type, rankingType, limit) }

    override suspend fun fetchMediaDetail(
        malId: Int,
        type: MediaType,
    ): Result<MediaDetail> = withPublicCatalog { fetchMediaDetail(malId, type) }
}
