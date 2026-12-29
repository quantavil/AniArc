package com.quantavil.aniarc.core.sync

import com.quantavil.aniarc.core.database.dao.MediaDao
import com.quantavil.aniarc.core.database.dao.UserEntryDao
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.TrackerRepository
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates tracker sync (drain outgoing mutations before pulling remote state) and
 * best-effort AniList enrichment refreshes.
 */
@Singleton
class SyncCoordinator @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val aniListEnrichmentClient: AniListEnrichmentClient,
) {
    /**
     * Runs drain-before-pull tracker synchronization and then triggers a best-effort enrichment
     * refresh. Enrichment errors never cause this call to fail.
     */
    suspend fun drainAndSync(): Result<Unit> {
        val syncResult = mediaRepository.syncWithTracker()
        if (syncResult.isFailure) return syncResult

        try {
            refreshEnrichment(force = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort enrichment must never fail list sync.
        }
        return Result.success(Unit)
    }

    /**
     * Refreshes stale banner/cover enrichment and releasing anime airing schedules independently
     * of tracker list synchronization.
     */
    suspend fun refreshEnrichment(force: Boolean = false): Result<Int> {
        val nowMs = System.currentTimeMillis()
        val bannerStaleBeforeMs = if (force) {
            Long.MAX_VALUE
        } else {
            nowMs - AniListEnrichmentClient.BANNER_TTL_MS
        }
        val airingStaleBeforeMs = if (force) {
            Long.MAX_VALUE
        } else {
            nowMs - AniListEnrichmentClient.AIRING_TTL_MS
        }

        var updatedCount = 0
        var attemptedCalls = 0
        var lastError: Throwable? = null

        val animeIds = try {
            val staleBanners = mediaRepository.getMediaIdsNeedingEnrichment(
                type = MediaType.ANIME,
                staleBeforeMs = bannerStaleBeforeMs,
                limit = MAX_ENRICH_IDS_PER_PASS,
            )
            val staleAiring = mediaRepository.getReleasingAnimeIdsNeedingAiring(
                staleBeforeMs = airingStaleBeforeMs,
                limit = MAX_ENRICH_IDS_PER_PASS,
            )
            (staleBanners + staleAiring).distinct()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
            emptyList()
        }

        if (animeIds.isNotEmpty()) {
            attemptedCalls += 1
            aniListEnrichmentClient.fetchEnrichments(animeIds, MediaType.ANIME)
                .onSuccess { enrichments ->
                    if (enrichments.isNotEmpty()) {
                        mediaRepository.upsertEnrichments(enrichments)
                        updatedCount += enrichments.size
                    }
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    lastError = error
                }
        }

        val mangaIds = try {
            mediaRepository.getMediaIdsNeedingEnrichment(
                type = MediaType.MANGA,
                staleBeforeMs = bannerStaleBeforeMs,
                limit = MAX_ENRICH_IDS_PER_PASS,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
            emptyList()
        }

        if (mangaIds.isNotEmpty()) {
            attemptedCalls += 1
            aniListEnrichmentClient.fetchEnrichments(mangaIds, MediaType.MANGA)
                .onSuccess { enrichments ->
                    if (enrichments.isNotEmpty()) {
                        mediaRepository.upsertEnrichments(enrichments)
                        updatedCount += enrichments.size
                    }
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    lastError = error
                }
        }

        return if (attemptedCalls > 0 && updatedCount == 0 && lastError != null) {
            Result.failure(lastError)
        } else {
            Result.success(updatedCount)
        }
    }

    companion object {
        const val MAX_ENRICH_IDS_PER_PASS = 150

        /**
         * Executes drain-before-pull semantics directly against [UserEntryDao] and
         * [TrackerRepository]. Pending local edits and deletes are pushed first; if a push fails
         * or a local row remains pending, the subsequent pull never overwrites it.
         */
        suspend fun syncSinglePendingCheck(
            userEntryDao: UserEntryDao,
            trackerRepository: TrackerRepository,
            mediaDao: MediaDao? = null,
        ): Result<Unit> {
            val pending = userEntryDao.getPendingSyncEntries()
            for (entity in pending) {
                when (entity.syncState) {
                    SyncState.PENDING_UPDATE -> {
                        val push = trackerRepository.pushEntryUpdate(entity.toDomain())
                        if (push.isSuccess) {
                            val synced = push.getOrNull()?.copy(syncState = SyncState.SYNCED)
                            if (synced != null) {
                                userEntryDao.upsert(UserEntryEntity.fromDomain(synced))
                            }
                        }
                    }

                    SyncState.PENDING_DELETE -> {
                        val deleted = trackerRepository.deleteEntry(entity.malId, entity.mediaType)
                        if (deleted.isSuccess) {
                            userEntryDao.hardDelete(entity.malId, entity.mediaType)
                        }
                    }

                    SyncState.SYNCED -> Unit
                }
            }

            val animePull = trackerRepository.syncFullUserList(MediaType.ANIME)
            if (animePull.isFailure) {
                return Result.failure(
                    animePull.exceptionOrNull() ?: IllegalStateException("Anime sync failed"),
                )
            }
            val mangaPull = trackerRepository.syncFullUserList(MediaType.MANGA)
            if (mangaPull.isFailure) {
                return Result.failure(
                    mangaPull.exceptionOrNull() ?: IllegalStateException("Manga sync failed"),
                )
            }

            val allPairs = animePull.getOrNull().orEmpty() + mangaPull.getOrNull().orEmpty()
            mediaDao?.upsertAll(allPairs.map { MediaEntity.fromDomain(it.first) })

            for ((_, remoteEntry) in allPairs) {
                val local = userEntryDao.getByIdIncludingPending(remoteEntry.malId, remoteEntry.mediaType)
                if (local == null || local.syncState == SyncState.SYNCED) {
                    userEntryDao.upsert(
                        UserEntryEntity.fromDomain(remoteEntry.copy(syncState = SyncState.SYNCED)),
                    )
                }
            }

            return Result.success(Unit)
        }
    }
}
