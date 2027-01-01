package com.quantavil.aniarc.core.sync

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import kotlinx.coroutines.flow.first
import timber.log.Timber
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
        var syncResult = mediaRepository.syncWithTracker()
        if (syncResult.isFailure) return syncResult

        // Drain mutations queued while the full-list pull was in flight before exiting.
        var pass = 0
        while (pass < MAX_DRAIN_PASSES &&
            runCatchingNonCancel { mediaRepository.observePendingSyncCount().first() > 0 }
                .getOrDefault(false)
        ) {
            pass += 1
            syncResult = mediaRepository.syncWithTracker()
            if (syncResult.isFailure) return syncResult
        }

        runCatchingNonCancel {
            refreshEnrichment(force = false)
        }.onFailure { e ->
            Timber.w(e, "Best-effort enrichment refresh failed during sync")
            // Best-effort enrichment must never fail list sync.
        }
        return Result.success(Unit)
    }

    /**
     * Refreshes stale banner/cover enrichment and releasing anime airing schedules independently
     * of tracker list synchronization. Writes negative marker rows for IDs not returned by
     * AniList so unmapped titles respect the 7-day TTL instead of looping forever.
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
        var failedCount = 0
        var lastError: Throwable? = null

        val animeIds = runCatchingNonCancel {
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
        }.getOrElse { e ->
            Timber.w(e, "Failed to query anime IDs needing enrichment")
            lastError = e
            emptyList()
        }

        if (animeIds.isNotEmpty()) {
            val result = enrichAndRecord(animeIds, MediaType.ANIME, nowMs)
            updatedCount += result.first
            failedCount += result.second
            if (result.third != null) lastError = result.third
        }

        val mangaIds = runCatchingNonCancel {
            mediaRepository.getMediaIdsNeedingEnrichment(
                type = MediaType.MANGA,
                staleBeforeMs = bannerStaleBeforeMs,
                limit = MAX_ENRICH_IDS_PER_PASS,
            )
        }.getOrElse { e ->
            Timber.w(e, "Failed to query manga IDs needing enrichment")
            lastError = e
            emptyList()
        }

        if (mangaIds.isNotEmpty()) {
            val result = enrichAndRecord(mangaIds, MediaType.MANGA, nowMs)
            updatedCount += result.first
            failedCount += result.second
            if (result.third != null) lastError = result.third
        }

        return if (updatedCount == 0 && failedCount > 0 && lastError != null) {
            Result.failure(lastError)
        } else {
            Result.success(updatedCount)
        }
    }

    /**
     * Enriches an arbitrary list of IDs (e.g. non-library Explore search/ranking/seasonal cards)
     * best-effort and persists them to Room so all screens render HD covers and accents.
     */
    suspend fun enrichMediaIds(ids: List<Int>, type: MediaType): Result<Int> {
        val uniqueIds = ids.filter { it > 0 }.distinct()
        if (uniqueIds.isEmpty()) return Result.success(0)
        val nowMs = System.currentTimeMillis()
        val (updated, failed, error) = enrichAndRecord(uniqueIds.take(MAX_EXPLORE_ENRICH_IDS), type, nowMs)
        return if (updated == 0 && failed > 0 && error != null) {
            Result.failure(error)
        } else {
            Result.success(updated)
        }
    }

    private suspend fun enrichAndRecord(
        ids: List<Int>,
        type: MediaType,
        nowMs: Long,
    ): Triple<Int, Int, Throwable?> {
        val batch = aniListEnrichmentClient.fetchEnrichmentsDetailed(ids, type)
        val returnedIds = batch.enrichments.map { it.malId }.toSet()
        // Record negative enrichment entries for succeeded IDs absent from AniList so they wait for TTL.
        val missingMarkers = batch.succeededIds
            .filter { it !in returnedIds }
            .map { malId ->
                AiringEnrichment(
                    malId = malId,
                    mediaType = type,
                    fetchedAtEpochMs = nowMs,
                )
            }
        val toStore = batch.enrichments + missingMarkers
        if (toStore.isNotEmpty()) {
            mediaRepository.upsertEnrichments(toStore)
        }
        return Triple(batch.enrichments.size, batch.failedIds.size, batch.lastError)
    }

    companion object {
        const val MAX_ENRICH_IDS_PER_PASS = 150
        const val MAX_EXPLORE_ENRICH_IDS = 50
        const val MAX_DRAIN_PASSES = 2
    }
}
