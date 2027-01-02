package com.quantavil.aniarc.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.AuthRequiredException
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
    private val catalogLoader: HomeCatalogLoader,
) : ViewModel() {

    private val remoteState = MutableStateFlow(HomeRemoteState())
    private val trailerCache = MutableStateFlow<Map<String, HeroTrailerInfo>>(emptyMap())
    private val loadingTrailerKey = MutableStateFlow<String?>(null)
    private val fetchedGroups: MutableSet<HomeCatalogKey> = ConcurrentHashMap.newKeySet()
    private val inFlightGroups: MutableSet<HomeCatalogKey> = ConcurrentHashMap.newKeySet()
    private val pendingAdds: MutableSet<Pair<String, MediaType>> = ConcurrentHashMap.newKeySet()
    private var trailersPrefetched = false
    private var activeProviderJob: Job? = null
    private var refreshJob: Job? = null
    private var trailerJob: Job? = null
    private var trailerPrefetchJob: Job? = null
    private var enrichmentJob: Job? = null
    private val trailerRequestSeq = AtomicLong(0L)
    private val providerGeneration = AtomicLong(0L)

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    // Derive anime/manga entry maps and airing candidates from the single library stream
    // so Home avoids 3 duplicate SQLite table scans on cold start.
    private val mediaSnapshotFlow = combine(
        mediaRepository.observeLibrary(type = null),
        mediaRepository.observeAllEnrichmentsMap(),
    ) { library, allEnrichments ->
        buildHomeMediaSnapshot(library = library, allEnrichments = allEnrichments)
    }.flowOn(Dispatchers.Default)

    private val trailerStateFlow = combine(
        trailerCache,
        loadingTrailerKey,
    ) { cache, key ->
        val loadingMalId = key?.removePrefix("mal:")?.toIntOrNull()
        HomeTrailerState(cache = cache, loadingKey = key, loadingMalId = loadingMalId)
    }

    private val initialPrefs = preferencesRepository.currentPreferences

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesRepository.preferences,
        mediaRepository.observePendingSyncCount(),
        remoteState,
        mediaSnapshotFlow,
        trailerStateFlow,
    ) { prefs, pendingCount, remote, snapshot, trailerState ->
        buildHomeUiState(
            prefs = prefs,
            pendingCount = pendingCount,
            remote = remote,
            snapshot = snapshot,
            trailerState = trailerState,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomeUiState(
                isLoading = true,
                titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
                enabledSections = (
                    initialPrefs?.let(::computeEnabledSections)
                        ?: HomeSection.entries.filter {
                            it.name !in AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS
                        }.toSet()
                    ).toImmutableSet(),
                sectionOrder = (initialPrefs?.resolvedHomeSectionOrder() ?: HomeSection.entries).toImmutableList(),
                username = initialPrefs?.activeUsername(),
                avatarUrl = initialPrefs?.activeAvatarUrl(),
            ),
        )

    init {
        viewModelScope.launch {
            preferencesRepository.preferences
                .map { it.activeTracker }
                .distinctUntilChanged()
                .collect { provider ->
                    restartForProvider(provider)
                }
        }
    }

    private fun restartForProvider(provider: TrackerProvider) {
        val gen = providerGeneration.incrementAndGet()
        activeProviderJob?.cancel()
        refreshJob?.cancel()
        enrichmentJob?.cancel()
        trailerJob?.cancel()
        trailerPrefetchJob?.cancel()
        fetchedGroups.clear()
        inFlightGroups.clear()
        trailersPrefetched = false
        trailerCache.value = emptyMap()
        loadingTrailerKey.value = null
        // Immediately clear stale state so items from the previous provider never flash.
        remoteState.value = HomeRemoteState()

        activeProviderJob = viewModelScope.launch {
            val prefs = runCatchingNonCancel {
                preferencesRepository.preferences.first()
            }.onFailure { e ->
                Timber.w(e, "Failed to read Home preferences for %s", provider)
            }.getOrElse { AppPreferences(activeTracker = provider) }

            val initialEnabled = computeEnabledSections(prefs)
            val cached = runCatchingNonCancel {
                mediaRepository.loadHomeFeedCache(provider)
            }.getOrDefault(emptyMap())
            if (providerGeneration.get() != gen) return@launch

            if (cached.isNotEmpty()) {
                remoteState.value = HomeCatalogLoader.hydrateFromCache(cached)
            }

            val nowMs = System.currentTimeMillis()
            val requiredGroups = HomeCatalogLoader.requiredGroupsFor(initialEnabled)
            val staleOrMissing = requiredGroups.filter { group ->
                val rail = cached[group]
                val hasData = if (group == HomeCatalogKey.NEWS) {
                    rail?.newsItems?.isNotEmpty() == true
                } else {
                    rail?.items?.isNotEmpty() == true
                }
                !hasData || rail == null || (nowMs - rail.updatedAtEpochMs) >= HOME_CACHE_TTL_MS
            }.toSet()

            // Fresh cached groups won't be re-fetched until pull-to-refresh.
            fetchedGroups.addAll(requiredGroups - staleOrMissing)

            try {
                if (staleOrMissing.isNotEmpty()) {
                    fetchHomeCatalogs(
                        provider = provider,
                        generation = gen,
                        enabledSections = initialEnabled,
                        markOfflineOnFailure = cached.isEmpty(),
                        onlyGroups = staleOrMissing,
                    )
                }
            } finally {
                if (providerGeneration.get() == gen) {
                    remoteState.update { it.copy(isInitialized = true) }
                }
            }

            if (providerGeneration.get() != gen) return@launch
            enrichmentJob = launch {
                runCatchingNonCancel {
                    syncCoordinator.refreshEnrichment(force = false)
                }.onFailure { e ->
                    Timber.w(e, "Best-effort Home artwork enrichment failed")
                }
            }
            if (HomeSection.HERO in initialEnabled) {
                prefetchHeroTrailers(gen)
            }

            // Observe section toggles so newly enabled sections fetch lazily without reloading others.
            preferencesRepository.preferences
                .map(::computeEnabledSections)
                .distinctUntilChanged()
                .drop(1)
                .collect { enabledSections ->
                    if (providerGeneration.get() != gen) return@collect
                    val missingGroups = HomeCatalogLoader.requiredGroupsFor(enabledSections) -
                        fetchedGroups - inFlightGroups
                    if (missingGroups.isNotEmpty()) {
                        fetchHomeCatalogs(
                            provider = provider,
                            generation = gen,
                            enabledSections = enabledSections,
                            markOfflineOnFailure = false,
                            onlyGroups = missingGroups,
                        )
                    }
                    if (!trailersPrefetched && HomeSection.HERO in enabledSections) {
                        prefetchHeroTrailers(gen)
                    }
                }
        }
    }

    fun onRefresh() {
        var acquired = false
        remoteState.update { current ->
            acquired = !current.isRefreshing
            if (acquired) current.copy(isRefreshing = true) else current
        }
        if (!acquired) return
        val gen = providerGeneration.get()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            try {
                runCatchingNonCancel {
                    val prefs = preferencesRepository.preferences.first()
                    val provider = prefs.activeTracker
                    val enabledSections = computeEnabledSections(prefs)
                    val syncResult = syncCoordinator.drainAndSync()
                    if (providerGeneration.get() != gen) return@runCatchingNonCancel
                    val allowCatalogRefresh = syncResult.isSuccess || syncResult.exceptionOrNull() is AuthRequiredException
                    if (allowCatalogRefresh) {
                        remoteState.update { it.copy(isOffline = false) }
                        fetchHomeCatalogs(
                            provider = provider,
                            generation = gen,
                            enabledSections = enabledSections,
                            markOfflineOnFailure = false,
                        )
                        if (HomeSection.HERO in enabledSections) {
                            trailersPrefetched = false
                            prefetchHeroTrailers(gen)
                        }
                    } else {
                        remoteState.update { it.copy(isOffline = syncResult.exceptionOrNull() is IOException) }
                    }
                }.onFailure { e ->
                    Timber.w(e, "Home refresh failed")
                    if (providerGeneration.get() == gen) {
                        remoteState.update { it.copy(isOffline = e is IOException) }
                    }
                }
            } finally {
                if (providerGeneration.get() == gen) {
                    remoteState.update { it.copy(isRefreshing = false) }
                }
            }
        }
    }

    fun quickAddToPlanning(media: MediaItem) {
        val key = media.mediaKey to media.mediaType
        if (!pendingAdds.add(key)) return
        viewModelScope.launch {
            try {
                val title = media.displayTitle(uiState.value.titleLanguage)
                mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                    .onSuccess {
                        _events.emit(HomeEvent.QuickAddSucceeded(title))
                    }
                    .onFailure { e ->
                        Timber.w(e, "Failed to quick-add %s %s to planning", media.mediaType, media.mediaKey)
                        _events.emit(HomeEvent.QuickAddFailed(title))
                    }
            } finally {
                pendingAdds.remove(key)
            }
        }
    }

    fun onTrailerClick(item: HeroBannerItem) {
        val directUrl = preferredTrailerUrl(item.trailerYoutubeId, item.trailerUrl)
        if (directUrl != null) {
            trailerRequestSeq.incrementAndGet()
            trailerJob?.cancel()
            loadingTrailerKey.value = null
            _events.tryEmit(HomeEvent.OpenYouTube(directUrl))
            return
        }

        val itemKey = item.mediaKey
        val cached = trailerCache.value[itemKey]
        if (cached != null) {
            trailerRequestSeq.incrementAndGet()
            trailerJob?.cancel()
            loadingTrailerKey.value = null
            val cachedUrl = preferredTrailerUrl(cached.youtubeId, cached.watchUrl)
            if (cachedUrl != null) {
                _events.tryEmit(HomeEvent.OpenYouTube(cachedUrl))
            } else {
                _events.tryEmit(HomeEvent.ShowNoTrailer)
            }
            return
        }

        if (loadingTrailerKey.value == itemKey && trailerJob?.isActive == true) {
            return
        }

        val requestId = trailerRequestSeq.incrementAndGet()
        trailerJob?.cancel()
        loadingTrailerKey.value = itemKey
        val externalIds = ExternalIds(
            malId = item.malId.takeIf { it > 0 },
            anilistId = item.anilistId?.takeIf { it > 0 },
        )
        trailerJob = viewModelScope.launch {
            val fetched = catalogLoader.fetchVideos(itemKey, externalIds)
            val trailerInfo = fetched.getOrNull()?.let(::extractTrailerInfo)
                ?: HeroTrailerInfo(youtubeId = null, watchUrl = item.trailerUrl)

            if (fetched.isSuccess) {
                trailerCache.update { it + (itemKey to trailerInfo) }
            }
            if (trailerRequestSeq.get() != requestId) {
                return@launch
            }
            loadingTrailerKey.value = null

            val resolvedUrl = preferredTrailerUrl(trailerInfo.youtubeId, trailerInfo.watchUrl)
            if (resolvedUrl != null) {
                _events.emit(HomeEvent.OpenYouTube(resolvedUrl))
            } else {
                _events.emit(HomeEvent.ShowNoTrailer)
            }
        }
    }

    private suspend fun fetchHomeCatalogs(
        provider: TrackerProvider,
        generation: Long,
        enabledSections: Set<HomeSection>,
        markOfflineOnFailure: Boolean,
        onlyGroups: Set<HomeCatalogKey>? = null,
    ) {
        val targetGroups = HomeCatalogLoader.requiredGroupsFor(enabledSections).let { required ->
            if (onlyGroups != null) required.intersect(onlyGroups) else required
        } - inFlightGroups
        if (targetGroups.isEmpty()) return

        inFlightGroups.addAll(targetGroups)
        val anySuccess = AtomicBoolean(false)
        try {
            catalogLoader.fetchGroupsStreaming(targetGroups) { group, result ->
                if (providerGeneration.get() != generation) return@fetchGroupsStreaming
                val payload = result.getOrNull() ?: return@fetchGroupsStreaming
                anySuccess.set(true)
                fetchedGroups.add(group)
                remoteState.update { current ->
                    HomeCatalogLoader.applyGroupResult(current, group, payload)
                }
                persistAndEnrichGroupResult(provider, group, payload)
            }
        } finally {
            inFlightGroups.removeAll(targetGroups)
            if (providerGeneration.get() == generation && markOfflineOnFailure && !anySuccess.get()) {
                remoteState.update { it.copy(isOffline = true) }
            }
        }
    }

    private suspend fun persistAndEnrichGroupResult(provider: TrackerProvider, group: HomeCatalogKey, payload: HomeCatalogGroupResult) {
        when (payload) {
            is HomeCatalogGroupResult.News -> {
                if (payload.articles.isEmpty()) return
                runCatchingNonCancel {
                    mediaRepository.saveHomeFeedCache(
                        provider = provider,
                        group = group,
                        newsItems = payload.articles,
                    )
                }
            }

            is HomeCatalogGroupResult.Media -> {
                if (payload.items.isEmpty()) return
                runCatchingNonCancel {
                    mediaRepository.saveHomeFeedCache(
                        provider = provider,
                        group = group,
                        items = payload.items,
                    )
                }
                val mediaType = HomeCatalogLoader.mediaTypeForGroup(group) ?: return
                // AniList batch responses already return all available banners/covers/colors/airing inline.
                if (provider == TrackerProvider.ANILIST) return
                val known = mediaRepository.observeAllEnrichmentsMap().first()
                val missing = HomeCatalogLoader.missingEnrichmentIdsForItems(
                    items = payload.items,
                    knownEnrichments = known,
                    mediaType = mediaType,
                    limit = SyncCoordinator.MAX_EXPLORE_ENRICH_IDS,
                )
                if (missing.isNotEmpty()) {
                    launchBestEffortEnrichment(missing, mediaType, mediaType.name.lowercase())
                }
            }
        }
    }

    private fun launchBestEffortEnrichment(mediaIds: List<Int>, mediaType: MediaType, logLabel: String) {
        viewModelScope.launch {
            runCatchingNonCancel {
                syncCoordinator.enrichMediaIds(mediaIds, mediaType)
            }.onFailure { e ->
                Timber.w(e, "Best-effort %s enrichment failed for Home rails", logLabel)
            }
        }
    }

    private suspend fun prefetchHeroTrailers(generation: Long) {
        val currentRemote = remoteState.value
        val allEnrichments = mediaRepository.observeAllEnrichmentsMap().first()
        val candidateItems = selectHeroCandidates(
            seasonalAnime = currentRemote.seasonalAnime,
            upcomingAnime = currentRemote.upcomingAnime,
            allEnrichments = allEnrichments,
        )
            .asSequence()
            .filter { it.mediaType == MediaType.ANIME }
            .distinctBy { it.mediaKey }
            .take(HERO_TRAILER_PREFETCH_COUNT)
            .filter { it.mediaKey !in trailerCache.value }
            .toList()

        if (candidateItems.isEmpty()) return
        trailersPrefetched = true

        trailerPrefetchJob?.cancel()
        trailerPrefetchJob = viewModelScope.launch {
            val fetched = mutableMapOf<String, HeroTrailerInfo>()
            candidateItems.forEach { item ->
                if (providerGeneration.get() != generation) return@launch
                if (item.mediaKey in trailerCache.value) return@forEach
                catalogLoader.fetchVideos(item.mediaKey, item.externalIds()).getOrNull()?.let { videos ->
                    fetched[item.mediaKey] = extractTrailerInfo(videos)
                }
            }
            if (fetched.isNotEmpty() && providerGeneration.get() == generation) {
                trailerCache.update { current -> fetched + current }
            }
        }
    }

    companion object {
        private const val HERO_TRAILER_PREFETCH_COUNT = 3
        internal const val HOME_CACHE_TTL_MS = 15L * 60L * 1_000L
        const val ALL_RANKING = "all"
        const val AIRING_RANKING = "airing"
        const val POPULAR_RANKING = "bypopularity"
        const val UPCOMING_RANKING = "upcoming"
        const val TV_RANKING = "tv"
        const val MOVIE_RANKING = "movie"
        const val OVA_RANKING = "ova"
        const val ONA_RANKING = "ona"
        const val SPECIAL_RANKING = "special"
        const val FAVORITE_RANKING = "favorite"
        const val ONESHOTS_RANKING = "oneshots"
        const val DOUJIN_RANKING = "doujin"
        const val LIGHTNOVELS_RANKING = "lightnovels"
        const val NOVELS_RANKING = "novels"
        const val MANHWA_RANKING = "manhwa"
        const val MANHUA_RANKING = "manhua"
    }
}
