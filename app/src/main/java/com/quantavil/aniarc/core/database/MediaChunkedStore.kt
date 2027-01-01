package com.quantavil.aniarc.core.database

import com.quantavil.aniarc.core.database.entity.EnrichmentEntity
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.database.entity.resolveMediaKey
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider

/**
 * Chunked Room batch-lookup and merge-upsert helpers respecting SQLite's `IN` parameter limit.
 */
internal class MediaChunkedStore(database: AppDatabase) {
    private val mediaDao = database.mediaDao()
    private val enrichmentDao = database.enrichmentDao()
    private val userEntryDao = database.userEntryDao()

    suspend fun loadMediaMapByKeys(
        keys: List<Pair<String, MediaType>>,
    ): Map<Pair<String, MediaType>, MediaItem> = loadChunkedByKeys(
        keys = keys,
        query = { mediaType, chunk -> mediaDao.getByKeys(mediaType, chunk) },
        keyOf = { it.mediaKey to it.mediaType },
        valueOf = { it.toDomain() },
    )

    suspend fun loadEnrichmentMapByKeys(
        keys: List<Pair<String, MediaType>>,
    ): Map<Pair<String, MediaType>, AiringEnrichment> = loadChunkedByKeys(
        keys = keys,
        query = { mediaType, chunk -> enrichmentDao.getByKeys(mediaType, chunk) },
        keyOf = { it.mediaKey to it.mediaType },
        valueOf = { it.toDomain() },
    )

    suspend fun loadUserEntryMapByKeys(
        provider: TrackerProvider,
        keys: List<Pair<String, MediaType>>,
    ): Map<Pair<String, MediaType>, UserEntryEntity> = loadChunkedByKeys(
        keys = keys,
        query = { mediaType, chunk -> userEntryDao.getByKeysIncludingPending(provider, mediaType, chunk) },
        keyOf = { it.mediaKey to it.mediaType },
        valueOf = { it },
    )

    suspend fun mergeAndUpsertMedia(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val keyedItems = items.map { item ->
            val key = resolveMediaKey(item.mediaKey, item.malId, item.anilistId)
            key to item.copy(mediaKey = key)
        }
        val existingMap = loadMediaMapByKeys(keyedItems.map { (key, item) -> key to item.mediaType }).toMutableMap()
        val mergedByKey = LinkedHashMap<Pair<String, MediaType>, MediaEntity>(keyedItems.size)
        for ((mediaKey, incoming) in keyedItems) {
            val key = mediaKey to incoming.mediaType
            val merged = MediaMergePolicy.mergeMediaPreservingRichFields(existingMap[key], incoming)
                .copy(mediaKey = mediaKey)
            existingMap[key] = merged
            mergedByKey[key] = MediaEntity.fromDomain(merged)
        }
        mediaDao.upsertAll(mergedByKey.values.toList())
    }

    suspend fun mergeAndUpsertEnrichments(enrichments: List<AiringEnrichment>) {
        if (enrichments.isEmpty()) return
        val keyedEnrichments = enrichments.map { item ->
            val key = resolveMediaKey(item.mediaKey, item.malId, item.anilistId)
            key to item.copy(mediaKey = key)
        }
        val existingMap = loadEnrichmentMapByKeys(
            keyedEnrichments.map { (key, item) -> key to item.mediaType },
        ).toMutableMap()
        val mergedByKey = LinkedHashMap<Pair<String, MediaType>, EnrichmentEntity>(keyedEnrichments.size)
        for ((mediaKey, incoming) in keyedEnrichments) {
            val key = mediaKey to incoming.mediaType
            val chosen = MediaMergePolicy.pickFresherEnrichment(existingMap[key], incoming)
                ?.copy(mediaKey = mediaKey)
                ?: continue
            existingMap[key] = chosen
            mergedByKey[key] = EnrichmentEntity.fromDomain(chosen)
        }
        if (mergedByKey.isNotEmpty()) {
            enrichmentDao.upsertAll(mergedByKey.values.toList())
        }
    }

    private suspend fun <E, V> loadChunkedByKeys(
        keys: List<Pair<String, MediaType>>,
        query: suspend (MediaType, List<String>) -> List<E>,
        keyOf: (E) -> Pair<String, MediaType>,
        valueOf: (E) -> V,
    ): Map<Pair<String, MediaType>, V> {
        if (keys.isEmpty()) return emptyMap()
        val result = HashMap<Pair<String, MediaType>, V>(keys.size)
        keys.groupBy({ it.second }, { it.first }).forEach { (mediaType, mediaKeys) ->
            mediaKeys.distinct().chunked(MediaMergePolicy.SQLITE_IN_LIMIT).forEach { chunk ->
                query(mediaType, chunk).forEach { entity ->
                    result[keyOf(entity)] = valueOf(entity)
                }
            }
        }
        return result
    }
}
