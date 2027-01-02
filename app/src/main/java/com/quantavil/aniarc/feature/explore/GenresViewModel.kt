package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class GenresUiState(
    val mediaType: MediaType = MediaType.ANIME,
    val allowNsfw: Boolean = true,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val selectedCategory: GenreCategory = GenreCategory.GENRES,
    val selectedGenreKey: String? = null,
    val selectedGenreName: String? = null,
    val isResolvingGenre: Boolean = false,
    val genres: ImmutableList<MediaGenre> = persistentListOf(),
    val isLoadingGenres: Boolean = false,
    val isLoadingExplicitArtwork: Boolean = false,
    val hasGenresError: Boolean = false,
    val genresError: String? = null,
    val orderBy: String = GenresViewModel.ORDER_MEMBERS,
    val items: ImmutableList<MediaItem> = persistentListOf(),
    val currentPage: Int = 1,
    val hasNextPage: Boolean = false,
    val isLoadingItems: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasItemsError: Boolean = false,
    val itemsError: String? = null,
    val libraryEntriesMap: ImmutableMap<String, UserEntry> = persistentMapOf(),
    val enrichmentsMap: ImmutableMap<Pair<String, MediaType>, AiringEnrichment> = persistentMapOf(),
    val cachedArtworkItems: ImmutableList<MediaItem> = persistentListOf(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? = enrichmentsMap[item.mediaKey to item.mediaType]
}

@HiltViewModel
class GenresViewModel @Inject constructor(
    private val detailExtrasRepository: DetailExtrasRepository,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val initialPrefs = preferencesRepository.currentPreferences
    private val _localState = MutableStateFlow(
        GenresUiState(
            allowNsfw = initialPrefs?.allowNsfw ?: true,
            titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
        ),
    )

    private val itemActions = ExploreItemActions(
        scope = viewModelScope,
        mediaRepository = mediaRepository,
        syncCoordinator = syncCoordinator,
        logLabel = "genre",
    )
    val events: Flow<QuickAddEvent> = itemActions.events

    private val entriesByTypeFlow = mediaRepository.observeEntriesByType()

    private val prefsSliceFlow = preferencesRepository.preferences
        .map { prefs -> prefs.titleLanguage to prefs.allowNsfw }
        .distinctUntilChanged()

    private val enrichmentsFlow = mediaRepository.observeAllEnrichmentsMap()

    private val artworkPoolsByTypeFlow = mediaRepository.observeArtworkPoolsByType(ARTWORK_POOL_LIMIT)

    // Keeps prefetched genre items (e.g. Manga Kids/Shoujo/Explicit that fall outside the top-800 Room cutoff) in the resolver pool.
    private val artworkPrefetcher = GenreArtworkPrefetcher(
        scope = viewModelScope,
        detailExtrasRepository = detailExtrasRepository,
        onItemsFetched = ::upsertAndEnrich,
    )

    private val combinedArtworkFlow = combine(
        artworkPoolsByTypeFlow,
        artworkPrefetcher.prefetchedArtworkByKey,
        artworkPrefetcher.prefetchingArtworkKeys,
    ) { pools, prefetchedMap, prefetching -> Triple(pools, prefetchedMap, prefetching) }

    val uiState: StateFlow<GenresUiState> = combine(
        _localState,
        prefsSliceFlow,
        entriesByTypeFlow,
        enrichmentsFlow,
        combinedArtworkFlow,
    ) { local, (titleLang, allowNsfw), (animeMap, mangaMap), enrichments, (pools, prefetchedMap, prefetching) ->
        val activeMap = if (local.mediaType == MediaType.ANIME) animeMap else mangaMap
        val basePool = if (local.mediaType == MediaType.ANIME) pools.first else pools.second
        local.copy(
            allowNsfw = allowNsfw,
            titleLanguage = titleLang,
            isLoadingExplicitArtwork = prefetching.any { it.first == local.mediaType },
            libraryEntriesMap = activeMap.toImmutableMap(),
            enrichmentsMap = enrichments.toImmutableMap(),
            cachedArtworkItems = mergeGenreArtworkPool(basePool, prefetchedMap, local.mediaType, allowNsfw),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = _localState.value,
        )

    private val genreCache = mutableMapOf<Pair<MediaType, GenreCategory>, List<MediaGenre>>()
    private var genresJob: Job? = null
    private var itemsJob: Job? = null
    private var loadMoreJob: Job? = null
    private val genresRequestSeq = AtomicLong(0L)
    private val itemsRequestSeq = AtomicLong(0L)
    private val loadMoreRequestSeq = AtomicLong(0L)
    private var initializedKey: Triple<MediaType, Int?, String?>? = null
    private var lastObservedAllowNsfw: Boolean = initialPrefs?.allowNsfw ?: true
    private var lastObservedTracker = initialPrefs?.activeTracker

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.activeTracker }
                .distinctUntilChanged()
                .collect { tracker ->
                    if (lastObservedTracker == null) {
                        lastObservedTracker = tracker
                        return@collect
                    }
                    if (lastObservedTracker == tracker) return@collect
                    lastObservedTracker = tracker
                    handleProviderSwitch()
                }
        }

        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.allowNsfw }
                .distinctUntilChanged()
                .collect { allowNsfw ->
                    val changed = allowNsfw != lastObservedAllowNsfw
                    lastObservedAllowNsfw = allowNsfw
                    _localState.update { it.copy(allowNsfw = allowNsfw) }
                    if (!changed) return@collect

                    val current = _localState.value
                    if (!allowNsfw && current.selectedCategory == GenreCategory.EXPLICIT) {
                        _localState.update { it.copy(selectedCategory = GenreCategory.GENRES) }
                        if (current.selectedGenreKey == null) {
                            loadGenres(current.mediaType, GenreCategory.GENRES, forceRefresh = false)
                        }
                    }

                    val genreKey = current.selectedGenreKey
                    if (genreKey != null) {
                        loadGenreItems(
                            type = current.mediaType,
                            genreKey = genreKey,
                            orderBy = current.orderBy,
                            allowNsfw = allowNsfw,
                            forceRefresh = true,
                        )
                    }
                }
        }
    }

    private fun handleProviderSwitch() {
        genresJob?.cancel()
        itemsJob?.cancel()
        loadMoreJob?.cancel()
        genresRequestSeq.incrementAndGet()
        itemsRequestSeq.incrementAndGet()
        loadMoreRequestSeq.incrementAndGet()
        genreCache.clear()
        artworkPrefetcher.clear()

        val current = _localState.value
        val activeName = current.selectedGenreName?.takeIf { it.isNotBlank() }
        if (current.selectedGenreKey != null && activeName != null) {
            _localState.update { it.withResolvingState() }
            resolveGenreByName(current.mediaType, activeName, current.allowNsfw)
        } else {
            _localState.update { it.withClearedProviderState() }
            if (initializedKey != null) {
                loadGenres(current.mediaType, current.selectedCategory, forceRefresh = true)
            }
        }
    }

    fun initialize(mediaType: MediaType, initialGenreId: Int?, initialGenreName: String?) {
        val key = Triple(mediaType, initialGenreId, initialGenreName)
        if (initializedKey == key) return
        initializedKey = key

        val allowNsfw = _localState.value.allowNsfw
        val trimmedName = initialGenreName?.trim().orEmpty()
        if (initialGenreId != null) {
            val initialKey = initialGenreId.toString()
            _localState.update {
                it.copy(
                    mediaType = mediaType,
                    selectedGenreKey = initialKey,
                    selectedGenreName = initialGenreName,
                    isResolvingGenre = false,
                )
            }
            loadGenreItems(
                type = mediaType,
                genreKey = initialKey,
                orderBy = _localState.value.orderBy,
                allowNsfw = allowNsfw,
                forceRefresh = false,
            )
        } else if (trimmedName.isNotEmpty()) {
            _localState.update {
                it.copy(
                    mediaType = mediaType,
                    selectedGenreKey = null,
                    selectedGenreName = trimmedName,
                    isResolvingGenre = true,
                    isLoadingItems = true,
                    hasItemsError = false,
                    itemsError = null,
                )
            }
            resolveGenreByName(mediaType, trimmedName, allowNsfw)
        } else {
            _localState.update {
                it.copy(
                    mediaType = mediaType,
                    selectedGenreKey = null,
                    selectedGenreName = null,
                    isResolvingGenre = false,
                )
            }
            loadGenres(
                type = mediaType,
                category = _localState.value.selectedCategory,
                forceRefresh = false,
            )
        }
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _localState.value
        // Anime and Manga genre IDs diverge across MAL (e.g. Suspense 41 vs 45, Seinen 42 vs 41, Memoir manga-only).
        if (current.mediaType == newType || current.selectedGenreKey != null || current.isResolvingGenre) return
        val effectiveCategory = if (!current.allowNsfw && current.selectedCategory == GenreCategory.EXPLICIT) {
            GenreCategory.GENRES
        } else {
            current.selectedCategory
        }
        _localState.update {
            it.copy(
                mediaType = newType,
                selectedCategory = effectiveCategory,
            )
        }
        loadGenres(newType, effectiveCategory, forceRefresh = false)
    }

    fun onCategoryChange(category: GenreCategory) {
        val current = _localState.value
        if (category == GenreCategory.EXPLICIT && !current.allowNsfw) return
        if (current.selectedCategory == category && current.genres.isNotEmpty() && !current.hasGenresError) return
        _localState.update { it.copy(selectedCategory = category) }
        loadGenres(current.mediaType, category, forceRefresh = false)
    }

    fun selectGenre(genre: MediaGenre) {
        val current = _localState.value
        _localState.update {
            it.copy(
                selectedGenreKey = genre.key,
                selectedGenreName = genre.name,
                currentPage = 1,
                hasNextPage = false,
                items = persistentListOf(),
                hasItemsError = false,
                itemsError = null,
            )
        }
        loadGenreItems(
            type = current.mediaType,
            genreKey = genre.key,
            orderBy = current.orderBy,
            allowNsfw = current.allowNsfw,
            forceRefresh = false,
        )
    }

    fun clearSelectedGenre() {
        itemsJob?.cancel()
        loadMoreJob?.cancel()
        val current = _localState.value
        val effectiveCategory = effectiveCategoryFor(current.selectedCategory, current.allowNsfw)
        _localState.update { it.withClearedSelection(effectiveCategory) }
        val cached = genreCache[current.mediaType to effectiveCategory]
        if (cached != null) {
            _localState.update { it.withLoadedGenres(cached) }
        } else if (current.genres.isEmpty() || current.hasGenresError) {
            loadGenres(current.mediaType, effectiveCategory, forceRefresh = false)
        }
    }

    fun onOrderByChange(orderBy: String) {
        val current = _localState.value
        if (current.orderBy == orderBy) return
        _localState.update { it.copy(orderBy = orderBy) }
        val genreKey = current.selectedGenreKey ?: return
        loadGenreItems(
            type = current.mediaType,
            genreKey = genreKey,
            orderBy = orderBy,
            allowNsfw = current.allowNsfw,
            forceRefresh = false,
        )
    }

    fun loadNextPage() {
        val current = _localState.value
        val genreKey = current.selectedGenreKey ?: return
        if (current.isLoadingItems || current.isLoadingMore || !current.hasNextPage) return
        val nextPage = current.currentPage + 1
        val type = current.mediaType
        val orderBy = current.orderBy
        val allowNsfw = current.allowNsfw

        loadMoreJob?.cancel()
        val requestId = loadMoreRequestSeq.incrementAndGet()
        _localState.update { it.copy(isLoadingMore = true) }
        loadMoreJob = viewModelScope.launch {
            try {
                val result = detailExtrasRepository.fetchMediaByGenre(
                    type = type,
                    genreKey = genreKey,
                    page = nextPage,
                    orderBy = orderBy,
                    allowNsfw = allowNsfw,
                    forceRefresh = false,
                )
                if (requestId != loadMoreRequestSeq.get()) return@launch
                val latest = _localState.value
                if (latest.mediaType != type || latest.selectedGenreKey != genreKey || latest.orderBy != orderBy) {
                    return@launch
                }
                result
                    .onSuccess { page ->
                        val merged = (latest.items + page.items).distinctBy { it.mediaKey }
                        _localState.update {
                            it.copy(
                                items = merged.toImmutableList(),
                                currentPage = page.currentPage,
                                hasNextPage = page.hasNextPage,
                                isLoadingMore = false,
                            )
                        }
                        upsertAndEnrich(page.items, type)
                    }
                    .onFailure { err ->
                        Timber.w(err, "Failed to load next genre page %d for %s genre=%s", nextPage, type, genreKey)
                        _localState.update { it.copy(isLoadingMore = false) }
                    }
            } finally {
                if (requestId == loadMoreRequestSeq.get()) {
                    _localState.update { state ->
                        if (state.selectedGenreKey == genreKey && state.mediaType == type) {
                            state.copy(isLoadingMore = false)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    fun retryGenres() {
        val current = _localState.value
        loadGenres(current.mediaType, current.selectedCategory, forceRefresh = true)
    }

    fun retryItems() {
        val current = _localState.value
        val genreKey = current.selectedGenreKey ?: return
        loadGenreItems(
            type = current.mediaType,
            genreKey = genreKey,
            orderBy = current.orderBy,
            allowNsfw = current.allowNsfw,
            forceRefresh = true,
        )
    }

    fun quickAdd(media: MediaItem) {
        itemActions.quickAdd(media, uiState.value.titleLanguage)
    }

    private fun resolveGenreByName(type: MediaType, genreName: String, allowNsfw: Boolean) {
        genresJob?.cancel()
        val requestId = genresRequestSeq.incrementAndGet()
        genresJob = viewModelScope.launch {
            val resolved = findGenreByName(
                type = type,
                genreName = genreName,
                allowNsfw = allowNsfw,
                genreCache = genreCache,
                detailExtrasRepository = detailExtrasRepository,
            )
            if (requestId != genresRequestSeq.get()) return@launch
            applyResolvedGenre(type = type, resolved = resolved)
        }
    }

    private fun applyResolvedGenre(type: MediaType, resolved: MediaGenre?) {
        if (resolved != null) {
            _localState.update {
                it.copy(
                    selectedGenreKey = resolved.key,
                    selectedGenreName = resolved.name,
                    selectedCategory = resolved.category,
                    isResolvingGenre = false,
                )
            }
            loadGenreItems(
                type = type,
                genreKey = resolved.key,
                orderBy = _localState.value.orderBy,
                allowNsfw = _localState.value.allowNsfw,
                forceRefresh = false,
            )
        } else {
            _localState.update {
                it.copy(
                    selectedGenreKey = null,
                    selectedGenreName = null,
                    isResolvingGenre = false,
                    isLoadingItems = false,
                )
            }
            loadGenres(
                type = type,
                category = _localState.value.selectedCategory,
                forceRefresh = false,
            )
        }
    }

    private inline fun updateGenresStateIfActive(
        type: MediaType,
        category: GenreCategory,
        crossinline transform: (GenresUiState) -> GenresUiState,
    ) {
        _localState.update { state ->
            if (state.mediaType == type && state.selectedCategory == category) {
                transform(state)
            } else {
                state
            }
        }
    }

    private fun loadGenres(type: MediaType, category: GenreCategory, forceRefresh: Boolean) {
        val cacheKey = type to category
        val cached = if (!forceRefresh) genreCache[cacheKey] else null
        if (cached != null) {
            updateGenresStateIfActive(type, category) { state ->
                state.copy(
                    genres = cached.toImmutableList(),
                    isLoadingGenres = false,
                    hasGenresError = false,
                    genresError = null,
                )
            }
            prefetchMissingGenreArtwork(type, category, cached, forceRefresh = false)
            return
        }

        genresJob?.cancel()
        val requestId = genresRequestSeq.incrementAndGet()
        updateGenresStateIfActive(type, category) { state ->
            state.copy(
                // Clear stale genres on cache miss so old IDs cannot be tapped under a new media type.
                genres = if (forceRefresh) state.genres else persistentListOf(),
                isLoadingGenres = true,
                hasGenresError = false,
                genresError = null,
            )
        }
        genresJob = viewModelScope.launch {
            try {
                val result = detailExtrasRepository.fetchGenres(
                    type = type,
                    category = category,
                    forceRefresh = forceRefresh,
                )
                if (requestId != genresRequestSeq.get()) return@launch
                result
                    .onSuccess { list ->
                        genreCache[cacheKey] = list
                        updateGenresStateIfActive(type, category) { state ->
                            state.copy(
                                genres = list.toImmutableList(),
                                isLoadingGenres = false,
                                hasGenresError = false,
                                genresError = null,
                            )
                        }
                        prefetchMissingGenreArtwork(type, category, list, forceRefresh = forceRefresh)
                    }
                    .onFailure { err ->
                        Timber.w(err, "Failed to fetch genres for %s %s", type, category)
                        updateGenresStateIfActive(type, category) { state ->
                            state.copy(
                                isLoadingGenres = false,
                                hasGenresError = true,
                                genresError = err.message?.takeIf { msg -> msg.isNotBlank() },
                            )
                        }
                    }
            } finally {
                if (requestId == genresRequestSeq.get()) {
                    updateGenresStateIfActive(type, category) { state ->
                        state.copy(isLoadingGenres = false)
                    }
                }
            }
        }
    }

    private fun loadGenreItems(type: MediaType, genreKey: String, orderBy: String, allowNsfw: Boolean, forceRefresh: Boolean) {
        itemsJob?.cancel()
        loadMoreJob?.cancel()
        loadMoreRequestSeq.incrementAndGet()
        val requestId = itemsRequestSeq.incrementAndGet()
        _localState.update {
            it.copy(
                items = persistentListOf(),
                currentPage = 1,
                hasNextPage = false,
                isLoadingItems = true,
                isLoadingMore = false,
                hasItemsError = false,
                itemsError = null,
            )
        }
        itemsJob = viewModelScope.launch {
            try {
                val result = detailExtrasRepository.fetchMediaByGenre(
                    type = type,
                    genreKey = genreKey,
                    page = 1,
                    orderBy = orderBy,
                    allowNsfw = allowNsfw,
                    forceRefresh = forceRefresh,
                )
                if (requestId != itemsRequestSeq.get()) return@launch
                val latest = _localState.value
                if (latest.mediaType != type || latest.selectedGenreKey != genreKey || latest.orderBy != orderBy) {
                    return@launch
                }
                result
                    .onSuccess { page ->
                        _localState.update {
                            it.copy(
                                items = page.items.distinctBy { item -> item.mediaKey }.toImmutableList(),
                                currentPage = page.currentPage,
                                hasNextPage = page.hasNextPage,
                                isLoadingItems = false,
                                hasItemsError = false,
                                itemsError = null,
                            )
                        }
                        upsertAndEnrich(page.items, type)
                    }
                    .onFailure { err ->
                        Timber.w(err, "Failed to fetch media for %s genre=%s", type, genreKey)
                        _localState.update {
                            it.copy(
                                isLoadingItems = false,
                                hasItemsError = true,
                                itemsError = err.message?.takeIf { msg -> msg.isNotBlank() },
                            )
                        }
                    }
            } finally {
                if (requestId == itemsRequestSeq.get()) {
                    _localState.update { state ->
                        if (state.mediaType == type && state.selectedGenreKey == genreKey) {
                            state.copy(isLoadingItems = false)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    private fun prefetchMissingGenreArtwork(type: MediaType, category: GenreCategory, genres: List<MediaGenre>, forceRefresh: Boolean) {
        artworkPrefetcher.prefetchMissing(
            type = type,
            category = category,
            genres = genres,
            pool = uiState.value.cachedArtworkItems,
            allowNsfwPreference = _localState.value.allowNsfw,
            forceRefresh = forceRefresh,
        )
    }

    private suspend fun upsertAndEnrich(items: List<MediaItem>, type: MediaType) {
        if (items.isEmpty()) return
        runCatchingNonCancel {
            mediaRepository.upsertMediaItems(items)
        }.onFailure { err ->
            Timber.w(err, "Failed to upsert genre items for %s", type)
        }
        itemActions.enrichMissingItems(items, type, uiState.value.enrichmentsMap)
    }

    companion object {
        const val ORDER_MEMBERS = "members"
        const val ORDER_SCORE = "score"
        const val ORDER_NEWEST = "start_date"
        const val ARTWORK_POOL_LIMIT = EXPLORE_ARTWORK_POOL_LIMIT
    }
}

private fun effectiveCategoryFor(category: GenreCategory, allowNsfw: Boolean): GenreCategory =
    if (!allowNsfw && category == GenreCategory.EXPLICIT) GenreCategory.GENRES else category

private fun GenresUiState.withResolvingState(): GenresUiState = copy(
    selectedGenreKey = null,
    genres = persistentListOf(),
    items = persistentListOf(),
    isResolvingGenre = true,
    isLoadingItems = true,
    hasItemsError = false,
    itemsError = null,
)

private fun GenresUiState.withClearedProviderState(): GenresUiState = copy(
    genres = persistentListOf(),
    items = persistentListOf(),
    selectedGenreKey = null,
    isLoadingGenres = false,
    hasGenresError = false,
    genresError = null,
)

private fun GenresUiState.withClearedSelection(effectiveCategory: GenreCategory): GenresUiState = copy(
    selectedGenreKey = null,
    selectedGenreName = null,
    selectedCategory = effectiveCategory,
    items = persistentListOf(),
    currentPage = 1,
    hasNextPage = false,
    isLoadingItems = false,
    isLoadingMore = false,
    hasItemsError = false,
    itemsError = null,
)

private fun GenresUiState.withLoadedGenres(list: List<MediaGenre>): GenresUiState = copy(
    genres = list.toImmutableList(),
    isLoadingGenres = false,
    hasGenresError = false,
    genresError = null,
)

private val GENRE_NAME_ALIASES: Map<String, List<String>> = mapOf(
    "suspense" to listOf("thriller"),
    "thriller" to listOf("suspense"),
)

private suspend fun findGenreByName(
    type: MediaType,
    genreName: String,
    allowNsfw: Boolean,
    genreCache: MutableMap<Pair<MediaType, GenreCategory>, List<MediaGenre>>,
    detailExtrasRepository: DetailExtrasRepository,
): MediaGenre? {
    val categories = buildList {
        add(GenreCategory.GENRES)
        add(GenreCategory.THEMES)
        add(GenreCategory.DEMOGRAPHICS)
        if (allowNsfw) add(GenreCategory.EXPLICIT)
    }
    val candidateNames = buildList {
        add(genreName)
        GENRE_NAME_ALIASES[genreName.trim().lowercase()]?.let(::addAll)
    }
    val loadedLists = mutableListOf<List<MediaGenre>>()
    for (category in categories) {
        val cacheKey = type to category
        val list = genreCache[cacheKey] ?: detailExtrasRepository
            .fetchGenres(type = type, category = category, forceRefresh = false)
            .getOrNull()
            ?.also { fetched -> genreCache[cacheKey] = fetched }
            .orEmpty()
        loadedLists.add(list)
        val exactMatch = list.firstOrNull { it.name.equals(genreName, ignoreCase = true) }
        if (exactMatch != null) return exactMatch
    }
    for (alias in candidateNames.drop(1)) {
        for (list in loadedLists) {
            val aliasMatch = list.firstOrNull { it.name.equals(alias, ignoreCase = true) }
            if (aliasMatch != null) return aliasMatch
        }
    }
    return null
}
