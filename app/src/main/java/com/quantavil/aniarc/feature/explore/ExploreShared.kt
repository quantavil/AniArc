@file:Suppress("MatchingDeclarationName")

package com.quantavil.aniarc.feature.explore

import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

internal const val EXPLORE_ARTWORK_POOL_LIMIT = 800

internal fun MediaRepository.observeEntriesByType(): Flow<Pair<Map<String, UserEntry>, Map<String, UserEntry>>> = combine(
    observeAllEntriesMap(MediaType.ANIME),
    observeAllEntriesMap(MediaType.MANGA),
) { animeMap, mangaMap ->
    animeMap to mangaMap
}

internal fun MediaRepository.observeArtworkPoolsByType(
    limit: Int = EXPLORE_ARTWORK_POOL_LIMIT,
): Flow<Pair<List<MediaItem>, List<MediaItem>>> = combine(
    observeCachedArtworkPool(MediaType.ANIME, limit),
    observeCachedArtworkPool(MediaType.MANGA, limit),
) { animePool, mangaPool ->
    animePool to mangaPool
}

internal class ExploreItemActions(
    private val scope: CoroutineScope,
    private val mediaRepository: MediaRepository,
    private val syncCoordinator: SyncCoordinator,
    private val logLabel: String,
) {
    private val _events = Channel<QuickAddEvent>(Channel.BUFFERED)
    val events: Flow<QuickAddEvent> = _events.receiveAsFlow()

    private val pendingAdds: MutableSet<Pair<String, MediaType>> = ConcurrentHashMap.newKeySet()

    fun quickAdd(media: MediaItem, titleLanguage: TitleLanguage) {
        val key = media.mediaKey to media.mediaType
        if (!pendingAdds.add(key)) return
        scope.launch {
            try {
                val title = media.displayTitle(titleLanguage)
                val result = mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                result
                    .onSuccess {
                        _events.send(
                            QuickAddEvent.AddedToLibrary(
                                title = title,
                                malId = media.malId,
                                mediaType = media.mediaType,
                                mediaKey = media.mediaKey,
                                anilistId = media.anilistId,
                            ),
                        )
                    }
                    .onFailure {
                        _events.send(QuickAddEvent.AddFailed(title))
                    }
            } finally {
                pendingAdds.remove(key)
            }
        }
    }

    fun enrichMissingItems(
        items: List<MediaItem>,
        type: MediaType,
        currentEnrichments: Map<Pair<String, MediaType>, AiringEnrichment>,
    ) {
        val missingIds = items
            .asSequence()
            .filter { it.mediaType == type && it.malId > 0 }
            .filter { item -> (item.mediaKey to type) !in currentEnrichments }
            .map { it.malId }
            .distinct()
            .take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            .toList()
        if (missingIds.isEmpty()) return
        scope.launch {
            runCatchingNonCancel {
                syncCoordinator.enrichMediaIds(missingIds, type)
            }.onFailure { e ->
                Timber.w(e, "Failed to enrich %s items for %s", logLabel, type)
            }
        }
    }
}
