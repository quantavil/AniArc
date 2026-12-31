package com.quantavil.aniarc.feature.explore

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.ListStatus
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class GenresUiState(
    val mediaType: MediaType = MediaType.ANIME,
    val allowNsfw: Boolean = true,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val selectedCategory: GenreCategory = GenreCategory.GENRES,
    val selectedGenreId: Int? = null,
    val selectedGenreName: String? = null,
    val isResolvingGenre: Boolean = false,
    val filterQuery: String = "",
    val genres: ImmutableList<MediaGenre> = persistentListOf(),
    val isLoadingGenres: Boolean = false,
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
    val libraryEntriesMap: ImmutableMap<Int, UserEntry> = persistentMapOf(),
    val enrichmentsMap: ImmutableMap<Pair<Int, MediaType>, AiringEnrichment> = persistentMapOf(),
    val cachedArtworkItems: ImmutableList<MediaItem> = persistentListOf(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? = enrichmentsMap[item.malId to item.mediaType]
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

    private val _events = Channel<QuickAddEvent>(Channel.BUFFERED)
    val events: Flow<QuickAddEvent> = _events.receiveAsFlow()

    private val entriesByTypeFlow = combine(
        mediaRepository.observeAllEntriesMap(MediaType.ANIME),
        mediaRepository.observeAllEntriesMap(MediaType.MANGA),
    ) { animeMap, mangaMap ->
        animeMap to mangaMap
    }

    private val prefsSliceFlow = preferencesRepository.preferences
        .map { prefs -> prefs.titleLanguage to prefs.allowNsfw }
        .distinctUntilChanged()

    private val enrichmentsFlow = mediaRepository.observeAllEnrichmentsMap()

    private val artworkPoolsByTypeFlow = combine(
        mediaRepository.observeCachedArtworkPool(MediaType.ANIME, ARTWORK_POOL_LIMIT),
        mediaRepository.observeCachedArtworkPool(MediaType.MANGA, ARTWORK_POOL_LIMIT),
    ) { animePool, mangaPool ->
        animePool to mangaPool
    }

    val uiState: StateFlow<GenresUiState> = combine(
        _localState,
        prefsSliceFlow,
        entriesByTypeFlow,
        enrichmentsFlow,
        artworkPoolsByTypeFlow,
    ) { local, (titleLang, allowNsfw), (animeMap, mangaMap), enrichments, (animePool, mangaPool) ->
        val activeMap = if (local.mediaType == MediaType.ANIME) animeMap else mangaMap
        val activePool = if (local.mediaType == MediaType.ANIME) animePool else mangaPool
        local.copy(
            allowNsfw = allowNsfw,
            titleLanguage = titleLang,
            libraryEntriesMap = activeMap.toImmutableMap(),
            enrichmentsMap = enrichments.toImmutableMap(),
            cachedArtworkItems = activePool.toImmutableList(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = _localState.value,
        )

    private val genreCache = mutableMapOf<Pair<MediaType, GenreCategory>, List<MediaGenre>>()
    private val pendingAdds: MutableSet<Pair<Int, MediaType>> = ConcurrentHashMap.newKeySet()
    private var genresJob: Job? = null
    private var itemsJob: Job? = null
    private var loadMoreJob: Job? = null
    private val genresRequestSeq = AtomicLong(0L)
    private val itemsRequestSeq = AtomicLong(0L)
    private val loadMoreRequestSeq = AtomicLong(0L)
    private var initializedKey: Triple<MediaType, Int?, String?>? = null
    private var lastObservedAllowNsfw: Boolean = initialPrefs?.allowNsfw ?: true

    init {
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
                        if (current.selectedGenreId == null) {
                            loadGenres(current.mediaType, GenreCategory.GENRES, forceRefresh = false)
                        }
                    }

                    val genreId = current.selectedGenreId
                    if (genreId != null) {
                        loadGenreItems(
                            type = current.mediaType,
                            genreId = genreId,
                            orderBy = current.orderBy,
                            allowNsfw = allowNsfw,
                            forceRefresh = true,
                        )
                    }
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
            _localState.update {
                it.copy(
                    mediaType = mediaType,
                    selectedGenreId = initialGenreId,
                    selectedGenreName = initialGenreName,
                    isResolvingGenre = false,
                )
            }
            loadGenreItems(
                type = mediaType,
                genreId = initialGenreId,
                orderBy = _localState.value.orderBy,
                allowNsfw = allowNsfw,
                forceRefresh = false,
            )
        } else if (trimmedName.isNotEmpty()) {
            _localState.update {
                it.copy(
                    mediaType = mediaType,
                    selectedGenreId = null,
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
                    selectedGenreId = null,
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
        if (current.mediaType == newType || current.selectedGenreId != null || current.isResolvingGenre) return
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

    fun onFilterQueryChange(query: String) {
        _localState.update { it.copy(filterQuery = query) }
    }

    fun selectGenre(genre: MediaGenre) {
        val current = _localState.value
        _localState.update {
            it.copy(
                selectedGenreId = genre.id,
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
            genreId = genre.id,
            orderBy = current.orderBy,
            allowNsfw = current.allowNsfw,
            forceRefresh = false,
        )
    }

    fun clearSelectedGenre() {
        itemsJob?.cancel()
        loadMoreJob?.cancel()
        val current = _localState.value
        val effectiveCategory = if (!current.allowNsfw && current.selectedCategory == GenreCategory.EXPLICIT) {
            GenreCategory.GENRES
        } else {
            current.selectedCategory
        }
        _localState.update {
            it.copy(
                selectedGenreId = null,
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
        }
        val cached = genreCache[current.mediaType to effectiveCategory]
        if (cached != null) {
            _localState.update {
                it.copy(
                    genres = cached.toImmutableList(),
                    isLoadingGenres = false,
                    hasGenresError = false,
                    genresError = null,
                )
            }
        } else if (current.genres.isEmpty() || current.hasGenresError) {
            loadGenres(current.mediaType, effectiveCategory, forceRefresh = false)
        }
    }

    fun onOrderByChange(orderBy: String) {
        val current = _localState.value
        if (current.orderBy == orderBy) return
        _localState.update { it.copy(orderBy = orderBy) }
        val genreId = current.selectedGenreId ?: return
        loadGenreItems(
            type = current.mediaType,
            genreId = genreId,
            orderBy = orderBy,
            allowNsfw = current.allowNsfw,
            forceRefresh = false,
        )
    }

    fun loadNextPage() {
        val current = _localState.value
        val genreId = current.selectedGenreId ?: return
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
                    genreId = genreId,
                    page = nextPage,
                    orderBy = orderBy,
                    allowNsfw = allowNsfw,
                    forceRefresh = false,
                )
                if (requestId != loadMoreRequestSeq.get()) return@launch
                val latest = _localState.value
                if (latest.mediaType != type || latest.selectedGenreId != genreId || latest.orderBy != orderBy) {
                    return@launch
                }
                result
                    .onSuccess { page ->
                        val merged = (latest.items + page.items).distinctBy { it.malId }
                        _localState.update {
                            it.copy(
                                items = merged.toImmutableList(),
                                currentPage = page.currentPage,
                                hasNextPage = page.hasNextPage,
                                isLoadingMore = false,
                            )
                        }
                        enrichMissingItems(page.items, type)
                    }
                    .onFailure { err ->
                        Timber.w(err, "Failed to load next genre page %d for %s genre=%d", nextPage, type, genreId)
                        _localState.update { it.copy(isLoadingMore = false) }
                    }
            } finally {
                if (requestId == loadMoreRequestSeq.get()) {
                    _localState.update { state ->
                        if (state.selectedGenreId == genreId && state.mediaType == type) {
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
        val genreId = current.selectedGenreId ?: return
        loadGenreItems(
            type = current.mediaType,
            genreId = genreId,
            orderBy = current.orderBy,
            allowNsfw = current.allowNsfw,
            forceRefresh = true,
        )
    }

    fun quickAdd(media: MediaItem) {
        val key = media.malId to media.mediaType
        if (!pendingAdds.add(key)) return
        viewModelScope.launch {
            try {
                val title = media.displayTitle(uiState.value.titleLanguage)
                val result = mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                result
                    .onSuccess {
                        _events.send(QuickAddEvent.AddedToLibrary(title, media.malId, media.mediaType))
                    }
                    .onFailure {
                        _events.send(QuickAddEvent.AddFailed(title))
                    }
            } finally {
                pendingAdds.remove(key)
            }
        }
    }

    private fun resolveGenreByName(
        type: MediaType,
        genreName: String,
        allowNsfw: Boolean,
    ) {
        genresJob?.cancel()
        val requestId = genresRequestSeq.incrementAndGet()
        genresJob = viewModelScope.launch {
            val categories = buildList {
                add(GenreCategory.GENRES)
                add(GenreCategory.THEMES)
                add(GenreCategory.DEMOGRAPHICS)
                if (allowNsfw) add(GenreCategory.EXPLICIT)
            }
            var resolved: MediaGenre? = null
            for (category in categories) {
                val cacheKey = type to category
                val list = genreCache[cacheKey] ?: detailExtrasRepository
                    .fetchGenres(type = type, category = category, forceRefresh = false)
                    .getOrNull()
                    ?.also { fetched -> genreCache[cacheKey] = fetched }
                    .orEmpty()
                resolved = list.firstOrNull { it.name.equals(genreName, ignoreCase = true) }
                if (resolved != null) break
            }
            if (requestId != genresRequestSeq.get()) return@launch
            if (resolved != null) {
                _localState.update {
                    it.copy(
                        selectedGenreId = resolved.id,
                        selectedGenreName = resolved.name,
                        selectedCategory = resolved.category,
                        isResolvingGenre = false,
                    )
                }
                loadGenreItems(
                    type = type,
                    genreId = resolved.id,
                    orderBy = _localState.value.orderBy,
                    allowNsfw = _localState.value.allowNsfw,
                    forceRefresh = false,
                )
            } else {
                _localState.update {
                    it.copy(
                        selectedGenreId = null,
                        selectedGenreName = null,
                        isResolvingGenre = false,
                        isLoadingItems = false,
                        filterQuery = genreName,
                    )
                }
                loadGenres(
                    type = type,
                    category = _localState.value.selectedCategory,
                    forceRefresh = false,
                )
            }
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

    private fun loadGenres(
        type: MediaType,
        category: GenreCategory,
        forceRefresh: Boolean,
    ) {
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

    private fun loadGenreItems(
        type: MediaType,
        genreId: Int,
        orderBy: String,
        allowNsfw: Boolean,
        forceRefresh: Boolean,
    ) {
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
                    genreId = genreId,
                    page = 1,
                    orderBy = orderBy,
                    allowNsfw = allowNsfw,
                    forceRefresh = forceRefresh,
                )
                if (requestId != itemsRequestSeq.get()) return@launch
                val latest = _localState.value
                if (latest.mediaType != type || latest.selectedGenreId != genreId || latest.orderBy != orderBy) {
                    return@launch
                }
                result
                    .onSuccess { page ->
                        _localState.update {
                            it.copy(
                                items = page.items.distinctBy { item -> item.malId }.toImmutableList(),
                                currentPage = page.currentPage,
                                hasNextPage = page.hasNextPage,
                                isLoadingItems = false,
                                hasItemsError = false,
                                itemsError = null,
                            )
                        }
                        enrichMissingItems(page.items, type)
                    }
                    .onFailure { err ->
                        Timber.w(err, "Failed to fetch media for %s genre=%d", type, genreId)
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
                        if (state.mediaType == type && state.selectedGenreId == genreId) {
                            state.copy(isLoadingItems = false)
                        } else {
                            state
                        }
                    }
                }
            }
        }
    }

    private fun enrichMissingItems(items: List<MediaItem>, type: MediaType) {
        val currentMap = uiState.value.enrichmentsMap
        val missingIds = items
            .asSequence()
            .filter { it.mediaType == type }
            .map { it.malId }
            .filter { id -> (id to type) !in currentMap }
            .distinct()
            .take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            .toList()
        if (missingIds.isEmpty()) return
        viewModelScope.launch {
            runCatchingNonCancel {
                syncCoordinator.enrichMediaIds(missingIds, type)
            }.onFailure { e ->
                Timber.w(e, "Failed to enrich genre items for %s", type)
            }
        }
    }

    companion object {
        const val ORDER_MEMBERS = "members"
        const val ORDER_SCORE = "score"
        const val ARTWORK_POOL_LIMIT = 120
    }
}
