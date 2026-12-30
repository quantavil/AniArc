package com.quantavil.aniarc.core.network.mal

import androidx.compose.runtime.Immutable
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class MalSyncProgress(
    val activeType: MediaType? = null,
    val animeCount: Int = 0,
    val mangaCount: Int = 0,
)

@Singleton
class MalTrackerRepository @Inject constructor(
    private val apiClient: MalApiClient,
) : TrackerRepository {
    override val providerId: String = "mal"

    private val _syncProgress = MutableStateFlow(MalSyncProgress())
    val syncProgress: StateFlow<MalSyncProgress> = _syncProgress.asStateFlow()

    fun resetSyncProgress() {
        _syncProgress.value = MalSyncProgress()
    }

    override suspend fun fetchCurrentUser(): Result<UserProfile> = runCatchingCancellable {
        MalMappers.mapUserProfile(apiClient.fetchCurrentUser())
    }

    override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> =
        runCatchingCancellable {
            _syncProgress.update { current ->
                current.copy(activeType = type)
            }
            val list = apiClient.fetchFullUserList(type) { count ->
                _syncProgress.update { current ->
                    when (type) {
                        MediaType.ANIME -> current.copy(activeType = type, animeCount = count)
                        MediaType.MANGA -> current.copy(activeType = type, mangaCount = count)
                    }
                }
            }
            _syncProgress.update { current ->
                when (type) {
                    MediaType.ANIME -> current.copy(activeType = null, animeCount = list.size)
                    MediaType.MANGA -> current.copy(activeType = null, mangaCount = list.size)
                }
            }
            list
        }.onFailure {
            _syncProgress.update { it.copy(activeType = null) }
        }

    override suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry> =
        runCatchingCancellable { apiClient.patchEntry(entry) }
            .recoverCatching { throw mapPermanentSyncError(it) }

    override suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit> =
        runCatchingCancellable { apiClient.deleteEntry(malId, type) }
            .recoverCatching { throw mapPermanentSyncError(it) }

    private fun mapPermanentSyncError(error: Throwable): Throwable {
        if (error is MalApiException && error.statusCode in PERMANENT_SYNC_STATUS_CODES) {
            return PermanentSyncException(
                statusCode = error.statusCode,
                message = error.message,
                cause = error,
            )
        }
        return error
    }

    override suspend fun searchMedia(
        query: String,
        type: MediaType,
        limit: Int,
        offset: Int,
    ): Result<List<MediaItem>> = runCatchingCancellable {
        apiClient.searchMedia(query = query, type = type, limit = limit, offset = offset)
    }

    override suspend fun fetchSeasonalAnime(
        year: Int,
        season: String,
        limit: Int,
    ): Result<List<MediaItem>> = runCatchingCancellable {
        apiClient.fetchSeasonalAnime(year = year, season = season, limit = limit)
    }

    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> =
        runCatchingCancellable {
            apiClient.fetchSuggestions(limit = limit)
        }

    override suspend fun fetchRankings(
        type: MediaType,
        rankingType: String,
        limit: Int,
    ): Result<List<MediaItem>> = runCatchingCancellable {
        apiClient.fetchRankings(type = type, rankingType = rankingType, limit = limit)
    }

    override suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> =
        runCatchingCancellable {
            apiClient.fetchMediaDetail(malId, type)
        }

    private suspend inline fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }

    private companion object {
        val PERMANENT_SYNC_STATUS_CODES = setOf(400, 403, 404, 422)
    }
}
