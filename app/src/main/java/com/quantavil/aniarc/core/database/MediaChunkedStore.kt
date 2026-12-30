package com.quantavil.aniarc.core.database

import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType

/**
 * Chunked Room batch-lookup and merge-upsert helpers respecting SQLite's `IN` parameter limit.
 */
internal class MediaChunkedStore(database: AppDatabase) {
    private val mediaDao = database.mediaDao()
    private val enrichmentDao = database.enrichmentDao()
    private val userEntryDao = database.userEntryDao()

    suspend fun loadMediaMapByKeys(
        keys: List<Pair<Int, MediaType>>,
    ): Map<Pair<Int, MediaType>, MediaItem> = loadChunkedByKeys(
        keys = keys,
        query = { mediaType, chunk -> mediaDao.getByIds(mediaType, chunk) },
        keyOf = { it.malId to it.mediaType },
        valueOf = { it.toDomain() },
    )

    suspend fun loadEnrichmentMapByKeys(
        keys: List<Pair<Int, MediaType>>,
    ): Map<Pair<Int, MediaType>, AiringEnrichment> = loadChunkedByKeys(
        keys = keys,
        query = { mediaType, chunk -> enrichmentDao.getByIds(mediaType, chunk) },
        keyOf = { it.malId to it.mediaType },
        valueOf = { it.toDomain() },
    )

    suspend fun loadUserEntryMapByKeys(
        keys: List<Pair<Int, MediaType>>,
    ): Map<Pair<Int, MediaType>, UserEntryEntity> = loadChunkedByKeys(
        keys = keys,
        query = { mediaType, chunk -> userEntryDao.getByIdsIncludingPending(mediaType, chunk) },
        keyOf = { it.malId to it.mediaType },
        valueOf = { it },
    )

    suspend fun mergeAndUpsertMedia(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val existingMap = loadMediaMapByKeys(items.map { it.malId to it.mediaType }).toMutableMap()
        val mergedByKey = LinkedHashMap<Pair<Int, MediaType>, MediaEntity>(items.size)
        for (incoming in items) {
            val key = incoming.malId to incoming.mediaType
            val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existingMap[key], incoming)
            existingMap[key] = merged
            mergedByKey[key] = MediaEntity.fromDomain(merged)
        }
        mediaDao.upsertAll(mergedByKey.values.toList())
    }

    suspend fun mergeAndUpsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        val existingMap = loadEnrichmentMapByKeys(enrichments.map { it.malId to it.mediaType }).toMutableMap()
        val mergedByKey = LinkedHashMap<Pair<Int, MediaType>, EnrichmentEntity>(enrichments.size)
        for (incoming in enrichments) {
            val key = incoming.malId to incoming.mediaType
            val chosen = MediaMergePolicy.pickFresherEnrichment(existingMap[key], incoming) ?: continue
            existingMap[key] = chosen
            mergedByKey[key] = EnrichmentEntity.fromDomain(chosen)
        }
        if (mergedByKey.isNotEmpty()) {
            enrichmentDao.upsertAll(mergedByKey.values.toList())
        }
    }

    private suspend fun <E, V> loadChunkedByKeys(
        keys: List<Pair<Int, MediaType>>,
        query: suspend (MediaType, List<Int>) -> List<E>,
        keyOf: (E) -> Pair<Int, MediaType>,
        valueOf: (E) -> V,
    ): Map<Pair<Int, MediaType>, V> {
        if (keys.isEmpty()) return emptyMap()
        val result = HashMap<Pair<Int, MediaType>, V>(keys.size)
        keys.groupBy({ it.second }, { it.first }).forEach { (mediaType, ids) ->
            ids.distinct().chunked(MediaMergePolicy.SQLITE_IN_LIMIT).forEach { chunk ->
                query(mediaType, chunk).forEach { entity ->
                    result[keyOf(entity)] = valueOf(entity)
                }
            }
        }
        return result
    }
}
