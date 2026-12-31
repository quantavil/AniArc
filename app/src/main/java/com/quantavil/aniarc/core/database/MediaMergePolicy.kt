package com.quantavil.aniarc.core.database

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.PermanentSyncException
import com.quantavil.aniarc.core.domain.model.SyncState

internal object MediaMergePolicy {
    const val SQLITE_IN_LIMIT = 900
    const val MAX_SYNC_ERROR_LEN = 250

    fun shouldDeleteAllSyncedOnEmptyRemote(localSyncedCount: Int): Boolean = localSyncedCount <= 1

    fun computeNextSyncFailure(
        previousRetryCount: Int,
        pendingState: SyncState,
        error: Throwable?,
    ): Pair<Int, SyncState> {
        val nextRetry = previousRetryCount + 1
        val isPermanent = error is PermanentSyncException
        val nextState = if (isPermanent || nextRetry >= MediaRepositoryImpl.MAX_ENTRY_SYNC_RETRIES) {
            SyncState.SYNC_FAILED
        } else {
            pendingState
        }
        return nextRetry to nextState
    }

    fun mergeMediaPreservingRichFields(
        existing: MediaItem?,
        incoming: MediaItem,
    ): MediaItem {
        if (existing == null) return incoming
        return incoming.copy(
            anilistId = incoming.anilistId ?: existing.anilistId,
            titleRomaji = incoming.titleRomaji.ifBlank { existing.titleRomaji },
            titleEnglish = incoming.titleEnglish?.takeIf { it.isNotBlank() } ?: existing.titleEnglish,
            titleNative = incoming.titleNative?.takeIf { it.isNotBlank() } ?: existing.titleNative,
            posterUrl = incoming.posterUrl?.takeIf { it.isNotBlank() } ?: existing.posterUrl,
            format = incoming.format.ifBlank { existing.format },
            airingStatus = incoming.airingStatus.ifBlank { existing.airingStatus },
            totalUnits = incoming.totalUnits ?: existing.totalUnits,
            totalVolumes = incoming.totalVolumes ?: existing.totalVolumes,
            averageDurationMin = incoming.averageDurationMin ?: existing.averageDurationMin,
            meanScore = incoming.meanScore ?: existing.meanScore,
            rank = incoming.rank ?: existing.rank,
            popularity = incoming.popularity ?: existing.popularity,
            memberCount = incoming.memberCount ?: existing.memberCount,
            releaseYear = incoming.releaseYear ?: existing.releaseYear,
            season = incoming.season?.takeIf { it.isNotBlank() } ?: existing.season,
            studiosOrAuthors = incoming.studiosOrAuthors.ifEmpty { existing.studiosOrAuthors },
            genres = incoming.genres.ifEmpty { existing.genres },
            synopsis = incoming.synopsis?.takeIf { it.isNotBlank() } ?: existing.synopsis,
            updatedAtEpochMs = maxOf(incoming.updatedAtEpochMs, existing.updatedAtEpochMs),
        )
    }

    fun pickFresherEnrichment(
        existing: AiringEnrichment?,
        incoming: AiringEnrichment?,
    ): AiringEnrichment? {
        if (existing == null) return incoming
        if (incoming == null) return existing
        val existingHasArt = !existing.hdCoverUrl.isNullOrBlank() || !existing.bannerUrl.isNullOrBlank()
        val incomingHasArt = !incoming.hdCoverUrl.isNullOrBlank() || !incoming.bannerUrl.isNullOrBlank()
        return when {
            existingHasArt && !incomingHasArt -> existing.copy(
                fetchedAtEpochMs = maxOf(existing.fetchedAtEpochMs, incoming.fetchedAtEpochMs),
            )

            incomingHasArt && !existingHasArt -> incoming

            incoming.fetchedAtEpochMs >= existing.fetchedAtEpochMs -> incoming

            else -> existing
        }
    }
}
