package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.database.dao.EnrichmentDao
import com.quantavil.aniarc.core.database.dao.MediaDao
import com.quantavil.aniarc.core.database.dao.MediaDetailDao
import com.quantavil.aniarc.core.database.dao.RelationDao
import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaDetailEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.RelationEntity
import com.quantavil.aniarc.core.database.entity.resolveMediaKey
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider

internal class MediaDetailStore(
    private val database: AppDatabase,
    private val mediaDao: MediaDao,
    private val mediaDetailDao: MediaDetailDao,
    private val enrichmentDao: EnrichmentDao,
    private val relationDao: RelationDao,
    private val chunkedStore: MediaChunkedStore,
) {
    suspend fun loadCachedDetail(mediaKey: String, type: MediaType): MediaDetail? {
        val localMedia = mediaDao.getByKey(mediaKey, type)?.toDomain() ?: return null
        val localEnrich = enrichmentDao.getByKey(mediaKey, type)?.toDomain()
        val localRelations = relationDao.getForMediaKey(mediaKey, type).map { it.toDomain() }
        val cachedEntity = mediaDetailDao.getByKey(mediaKey, type)
        val cachedRecommendations = loadCachedRecommendations(cachedEntity)
        return cachedEntity?.toDomain(
            media = localMedia,
            enrichment = localEnrich,
            relations = localRelations,
            recommendations = cachedRecommendations,
        ) ?: MediaDetail(
            media = localMedia,
            enrichment = localEnrich,
            relations = localRelations,
            recommendations = cachedRecommendations,
        )
    }

    private suspend fun loadCachedRecommendations(entity: MediaDetailEntity?): List<MediaItem> {
        val refs = entity?.recommendationRefs().orEmpty()
        if (refs.isEmpty()) return emptyList()
        val cached = chunkedStore.loadMediaMapByKeys(refs)
        return refs.mapNotNull { ref -> cached[ref] }
    }

    fun resolveExternalIds(
        mediaKey: String,
        externalIds: ExternalIds,
        existingMedia: MediaItem?,
    ): ExternalIds {
        val parsedKey = MediaKey(mediaKey)
        return ExternalIds(
            malId = externalIds.malId ?: existingMedia?.malId?.takeIf { it > 0 } ?: parsedKey.malIdOrNull(),
            anilistId = externalIds.anilistId ?: existingMedia?.anilistId?.takeIf { it > 0 } ?: parsedKey.anilistIdOrNull(),
        )
    }

    fun resolveProvider(
        preferredProvider: TrackerProvider,
        resolvedIds: ExternalIds,
    ): TrackerProvider = if (preferredProvider == TrackerProvider.MAL && !resolvedIds.hasMalId() && resolvedIds.hasAniListId()) {
        TrackerProvider.ANILIST
    } else {
        preferredProvider
    }

    suspend fun persistRemoteDetail(type: MediaType, detail: MediaDetail): MediaDetail {
        val effectiveMediaKey = resolveMediaKey(detail.media.mediaKey, detail.media.malId, detail.media.anilistId)
        val existingEnrich = enrichmentDao.getByKey(effectiveMediaKey, type)?.toDomain()
        val effectiveEnrich = MediaMergePolicy.pickFresherEnrichment(existingEnrich, detail.enrichment)
        val mergedMedia = database.withTransaction {
            val existingMedia = mediaDao.getByKey(effectiveMediaKey, type)?.toDomain()
            val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existingMedia, detail.media)
                .copy(mediaKey = effectiveMediaKey)
            mediaDao.upsert(MediaEntity.fromDomain(merged))
            if (effectiveEnrich != null && effectiveEnrich !== existingEnrich) {
                enrichmentDao.upsertAll(
                    listOf(EnrichmentEntity.fromDomain(effectiveEnrich.copy(mediaKey = effectiveMediaKey))),
                )
            }
            relationDao.deleteForMediaKey(effectiveMediaKey, type)
            if (detail.relations.isNotEmpty()) {
                relationDao.upsertAll(detail.relations.map { RelationEntity.fromDomain(it) })
            }
            if (detail.recommendations.isNotEmpty()) {
                chunkedStore.mergeAndUpsertMedia(detail.recommendations)
            }
            mediaDetailDao.upsert(
                MediaDetailEntity.fromDomain(
                    mediaKey = effectiveMediaKey,
                    mediaType = type,
                    detail = detail,
                    cachedAtEpochMs = System.currentTimeMillis(),
                ),
            )
            merged
        }
        return detail.copy(media = mergedMedia, enrichment = effectiveEnrich)
    }
}
