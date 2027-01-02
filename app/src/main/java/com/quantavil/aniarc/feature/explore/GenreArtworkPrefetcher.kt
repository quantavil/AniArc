package com.quantavil.aniarc.feature.explore

import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

internal class GenreArtworkPrefetcher(
    private val scope: CoroutineScope,
    private val detailExtrasRepository: DetailExtrasRepository,
    private val onItemsFetched: suspend (List<MediaItem>, MediaType) -> Unit,
) {
    private val _prefetchedArtworkByKey = MutableStateFlow<Map<Pair<MediaType, String>, List<MediaItem>>>(emptyMap())
    val prefetchedArtworkByKey: StateFlow<Map<Pair<MediaType, String>, List<MediaItem>>> = _prefetchedArtworkByKey.asStateFlow()

    private val _prefetchingArtworkKeys = MutableStateFlow<Set<Pair<MediaType, String>>>(emptySet())
    val prefetchingArtworkKeys: StateFlow<Set<Pair<MediaType, String>>> = _prefetchingArtworkKeys.asStateFlow()

    private val prefetchedGenres: MutableSet<Pair<MediaType, String>> = ConcurrentHashMap.newKeySet()
    private val semaphore = Semaphore(MAX_CONCURRENT_ARTWORK_PREFETCH)
    private var prefetchParentJob: Job = SupervisorJob(scope.coroutineContext[Job])
    private var prefetchScope: CoroutineScope = CoroutineScope(scope.coroutineContext + prefetchParentJob)

    fun clear() {
        prefetchParentJob.cancel()
        prefetchParentJob = SupervisorJob(scope.coroutineContext[Job])
        prefetchScope = CoroutineScope(scope.coroutineContext + prefetchParentJob)
        prefetchedGenres.clear()
        _prefetchedArtworkByKey.value = emptyMap()
        _prefetchingArtworkKeys.value = emptySet()
    }

    fun prefetchMissing(
        type: MediaType,
        category: GenreCategory,
        genres: List<MediaGenre>,
        pool: List<MediaItem>,
        allowNsfwPreference: Boolean,
        forceRefresh: Boolean,
    ) {
        if (genres.isEmpty()) return
        if (category == GenreCategory.EXPLICIT && !allowNsfwPreference) return
        val effectiveAllowNsfw = if (category == GenreCategory.EXPLICIT) true else allowNsfwPreference
        val missingGenres = genres
            .filter { genre ->
                val token = normalizeGenreMatchToken(genre.name)
                val hasMatch = pool.any { it.matchesGenreName(genre.name, token) }
                val key = type to genre.key
                !hasMatch && (forceRefresh || key !in prefetchedGenres)
            }
            .take(MAX_ARTWORK_PREFETCH_PER_TAB)
        if (missingGenres.isEmpty()) return

        missingGenres.forEach { genre ->
            val key = type to genre.key
            prefetchedGenres.add(key)
            _prefetchingArtworkKeys.update { it + key }
            prefetchScope.launch {
                try {
                    semaphore.withPermit {
                        val result = detailExtrasRepository.fetchMediaByGenre(
                            type = type,
                            genreKey = genre.key,
                            page = 1,
                            orderBy = GenresViewModel.ORDER_MEMBERS,
                            allowNsfw = effectiveAllowNsfw,
                            forceRefresh = forceRefresh,
                        )
                        result
                            .onSuccess { page ->
                                if (page.items.isNotEmpty()) {
                                    _prefetchedArtworkByKey.update { current ->
                                        current + (key to page.items)
                                    }
                                    onItemsFetched(page.items, type)
                                }
                            }
                            .onFailure { err ->
                                prefetchedGenres.remove(key)
                                Timber.w(err, "Failed to prefetch genre artwork for %s genre=%s", type, genre.key)
                            }
                    }
                } catch (e: CancellationException) {
                    prefetchedGenres.remove(key)
                    throw e
                } finally {
                    _prefetchingArtworkKeys.update { it - key }
                }
            }
        }
    }

    private companion object {
        private const val MAX_CONCURRENT_ARTWORK_PREFETCH = 3
        private const val MAX_ARTWORK_PREFETCH_PER_TAB = 12
    }
}

internal fun mergeGenreArtworkPool(
    basePool: List<MediaItem>,
    prefetchedMap: Map<Pair<MediaType, String>, List<MediaItem>>,
    mediaType: MediaType,
    allowNsfw: Boolean,
): ImmutableList<MediaItem> {
    if (prefetchedMap.isEmpty()) return basePool.toImmutableList()
    val extras = prefetchedMap.entries
        .asSequence()
        .filter { (key, _) -> key.first == mediaType }
        .flatMap { it.value.asSequence() }
        .filter { item ->
            allowNsfw || item.genres.none {
                it.equals("Hentai", ignoreCase = true) || it.equals("Erotica", ignoreCase = true)
            }
        }
    return (basePool + extras).distinctBy { it.mediaKey }.toImmutableList()
}
