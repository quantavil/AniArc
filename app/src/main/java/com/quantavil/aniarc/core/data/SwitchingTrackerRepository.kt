package com.quantavil.aniarc.core.data

import com.quantavil.aniarc.core.domain.fake.FakeTrackerRepository
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.network.mal.MalTrackerRepository
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Delegates to [FakeTrackerRepository] strictly when explicit Demo Mode is active.
 * In non-demo mode, fails closed with [AuthRequiredException] if credentials or valid
 * decrypted tokens are missing — never writing production data into the fake tracker.
 */
@Singleton
class SwitchingTrackerRepository @Inject constructor(
    private val malTrackerRepository: MalTrackerRepository,
    private val fakeTrackerRepository: FakeTrackerRepository,
    private val preferencesRepository: PreferencesRepository,
    private val malAuthManager: MalAuthManager,
    private val tokenStore: TokenStore,
) : TrackerRepository {
    override val providerId: String
        get() = malTrackerRepository.providerId

    private suspend fun activeDelegate(): Result<TrackerRepository> {
        val prefs = preferencesRepository.preferences.first()
        if (prefs.useDemoMode) {
            return Result.success(fakeTrackerRepository)
        }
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

    private suspend inline fun <T> withDelegate(
        crossinline block: suspend TrackerRepository.() -> Result<T>,
    ): Result<T> = activeDelegate().fold(
        onSuccess = { delegate -> delegate.block() },
        onFailure = { error -> Result.failure(error) },
    )

    override suspend fun fetchCurrentUser(): Result<UserProfile> =
        withDelegate { fetchCurrentUser() }

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> =
        withDelegate { syncFullUserList(type) }

    override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> =
        withDelegate { pushEntryUpdate(entry) }

    override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> =
        withDelegate { deleteEntry(malId, type) }

    override suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int,
        offset: Int,
    ): Result<List<MediaItem>> = withDelegate { searchMedia(query, type, limit, offset) }

    override suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int,
    ): Result<List<MediaItem>> = withDelegate { fetchSeasonalAnime(year, season, limit) }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        withDelegate { fetchSuggestions(limit = limit) }

    override suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): Result<List<MediaItem>> = withDelegate { fetchRankings(type, rankingType, limit) }

    override suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> =
        withDelegate { fetchMediaDetail(malId, type) }
}
