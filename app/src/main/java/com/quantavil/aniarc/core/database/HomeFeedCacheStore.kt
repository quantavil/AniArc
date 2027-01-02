package com.quantavil.aniarc.core.database

import androidx.room.withTransaction
import com.quantavil.aniarc.core.database.dao.HomeFeedCacheDao
import com.quantavil.aniarc.core.database.entity.HomeFeedCacheEntity
import com.quantavil.aniarc.core.database.entity.resolveMediaKey
import com.quantavil.aniarc.core.database.entity.roomJson
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.CachedHomeRail
import com.quantavil.aniarc.core.domain.repository.HomeCatalogBatchResponse
import kotlinx.serialization.encodeToString
import timber.log.Timber

internal object HomeFeedCacheStore {
    suspend fun persistBatch(
        batch: HomeCatalogBatchResponse,
        database: AppDatabase,
        chunkedStore: MediaChunkedStore,
    ): HomeCatalogBatchResponse {
        val dedupedResults = batch.results.mapValues { (_, result) ->
            result.map { items -> items.distinctBy { resolveMediaKey(it.mediaKey, it.malId, it.anilistId) } }
        }
        val allMedia = dedupedResults.values
            .flatMap { it.getOrNull().orEmpty() }
            .distinctBy { resolveMediaKey(it.mediaKey, it.malId, it.anilistId) to it.mediaType }
        if (allMedia.isNotEmpty() || batch.enrichments.isNotEmpty()) {
            database.withTransaction {
                if (allMedia.isNotEmpty()) chunkedStore.mergeAndUpsertMedia(allMedia)
                if (batch.enrichments.isNotEmpty()) chunkedStore.mergeAndUpsertEnrichments(batch.enrichments)
            }
        }
        return HomeCatalogBatchResponse(
            results = dedupedResults,
            enrichments = batch.enrichments,
        )
    }
    suspend fun load(
        provider: TrackerProvider,
        homeFeedCacheDao: HomeFeedCacheDao,
        chunkedStore: MediaChunkedStore,
    ): Map<HomeCatalogKey, CachedHomeRail> {
        val rows = homeFeedCacheDao.getByProvider(provider.name)
        if (rows.isEmpty()) return emptyMap()
        val parsedRefsByGroup = HashMap<HomeCatalogKey, List<Pair<String, MediaType>>>(rows.size)
        val allRefs = mutableListOf<Pair<String, MediaType>>()
        val result = LinkedHashMap<HomeCatalogKey, CachedHomeRail>(rows.size)

        for (row in rows) {
            val group = runCatching { HomeCatalogKey.valueOf(row.groupKey) }
                .onFailure { Timber.w(it, "Unknown cached home groupKey: %s", row.groupKey) }
                .getOrNull() ?: continue
            if (group == HomeCatalogKey.NEWS) {
                val articles = row.payloadJson
                    ?.takeIf { it.isNotBlank() }
                    ?.let { raw ->
                        runCatching { roomJson.decodeFromString<List<NewsArticle>>(raw) }
                            .onFailure { Timber.w(it, "Failed to decode cached NEWS payload") }
                            .getOrNull()
                    }
                    .orEmpty()
                result[group] = CachedHomeRail(newsItems = articles, updatedAtEpochMs = row.updatedAtEpochMs)
            } else {
                val refs = decodeOrderedHomeRefs(row.orderedKeysJson)
                parsedRefsByGroup[group] = refs
                allRefs.addAll(refs)
                result[group] = CachedHomeRail(updatedAtEpochMs = row.updatedAtEpochMs)
            }
        }

        if (allRefs.isNotEmpty()) {
            val mediaMap = chunkedStore.loadMediaMapByKeys(allRefs)
            for ((group, refs) in parsedRefsByGroup) {
                val items = refs.mapNotNull { ref -> mediaMap[ref] }
                val existing = result[group] ?: continue
                result[group] = existing.copy(items = items)
            }
        }
        return result
    }

    suspend fun save(
        provider: TrackerProvider,
        group: HomeCatalogKey,
        items: List<MediaItem>,
        newsItems: List<NewsArticle>,
        updatedAtEpochMs: Long,
        homeFeedCacheDao: HomeFeedCacheDao,
    ) {
        val entity = if (group == HomeCatalogKey.NEWS) {
            HomeFeedCacheEntity(
                provider = provider.name,
                groupKey = group.name,
                orderedKeysJson = "[]",
                payloadJson = roomJson.encodeToString(newsItems),
                updatedAtEpochMs = updatedAtEpochMs,
            )
        } else {
            val encodedKeys = items.map { item ->
                "${resolveMediaKey(item.mediaKey, item.malId, item.anilistId)}|${item.mediaType.name}"
            }
            HomeFeedCacheEntity(
                provider = provider.name,
                groupKey = group.name,
                orderedKeysJson = roomJson.encodeToString(encodedKeys),
                payloadJson = null,
                updatedAtEpochMs = updatedAtEpochMs,
            )
        }
        homeFeedCacheDao.upsert(entity)
    }

    private fun decodeOrderedHomeRefs(raw: String): List<Pair<String, MediaType>> {
        if (raw.isBlank()) return emptyList()
        val entries = runCatching { roomJson.decodeFromString<List<String>>(raw) }
            .onFailure { Timber.w(it, "Failed to decode cached home refs") }
            .getOrNull() ?: return emptyList()
        return entries.mapNotNull { token ->
            val sep = token.lastIndexOf('|')
            if (sep <= 0 || sep >= token.lastIndex) return@mapNotNull null
            val key = token.substring(0, sep)
            val mediaType = runCatching { MediaType.valueOf(token.substring(sep + 1)) }
                .onFailure { Timber.w(it, "Unknown MediaType in cached home ref: %s", token) }
                .getOrNull()
                ?: return@mapNotNull null
            key to mediaType
        }
    }
}
