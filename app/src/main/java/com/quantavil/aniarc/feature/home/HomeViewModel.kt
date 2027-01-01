package com.quantavil.aniarc.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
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
    private val trailerCache = MutableStateFlow<Map<Int, HeroTrailerInfo>>(emptyMap())
    private val loadingTrailerMalId = MutableStateFlow<Int?>(null)
    private val fetchedGroups = mutableSetOf<HomeCatalogGroup>()
    private val inFlightGroups = mutableSetOf<HomeCatalogGroup>()
    private val pendingAdds = mutableSetOf<Pair<String, MediaType>>()
    private var trailersPrefetched = false
    private var trailerJob: kotlinx.coroutines.Job? = null
    private val trailerRequestSeq = AtomicLong(0L)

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
        loadingTrailerMalId,
    ) { cache, loadingId ->
        HomeTrailerState(cache = cache, loadingMalId = loadingId)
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
            val initialEnabled = try {
                val enabled = runCatchingNonCancel {
                    computeEnabledSections(preferencesRepository.preferences.first())
                }.onFailure { e ->
                    Timber.w(e, "Failed to read initial Home preferences")
                }.getOrElse {
                    HomeSection.entries.filter {
                        it.name !in AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS
                    }.toSet()
                }

                fetchHomeCatalogs(
                    enabledSections = enabled,
                    markOfflineOnFailure = true,
                )
                enabled
            } finally {
                remoteState.update { it.copy(isInitialized = true) }
            }
            runCatchingNonCancel {
                syncCoordinator.refreshEnrichment(force = false)
            }.onFailure { e ->
                Timber.w(e, "Best-effort Home artwork enrichment failed")
            }
            if (HomeSection.HERO in initialEnabled) {
                prefetchHeroTrailers()
            }

            // Observe section toggles so newly enabled sections fetch lazily without infinite loops.
            preferencesRepository.preferences
                .map(::computeEnabledSections)
                .distinctUntilChanged()
                .collect { enabledSections ->
                    val missingGroups = HomeCatalogLoader.requiredGroupsFor(enabledSections) -
                        fetchedGroups - inFlightGroups
                    if (missingGroups.isNotEmpty()) {
                        fetchHomeCatalogs(
                            enabledSections = enabledSections,
                            markOfflineOnFailure = false,
                            onlyGroups = missingGroups,
                        )
                    }
                    if (!trailersPrefetched && HomeSection.HERO in enabledSections) {
                        prefetchHeroTrailers()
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
        viewModelScope.launch {
            try {
                runCatchingNonCancel {
                    val enabledSections = computeEnabledSections(preferencesRepository.preferences.first())
                    val syncResult = syncCoordinator.drainAndSync()
                    if (syncResult.isSuccess) {
                        remoteState.update { it.copy(isOffline = false) }
                        fetchHomeCatalogs(
                            enabledSections = enabledSections,
                            markOfflineOnFailure = false,
                        )
                        if (HomeSection.HERO in enabledSections) {
                            trailersPrefetched = false
                            prefetchHeroTrailers()
                        }
                    } else {
                        remoteState.update { it.copy(isOffline = true) }
                    }
                }.onFailure { e ->
                    Timber.w(e, "Home refresh failed")
                    remoteState.update { it.copy(isOffline = true) }
                }
            } finally {
                remoteState.update { it.copy(isRefreshing = false) }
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
            loadingTrailerMalId.value = null
            _events.tryEmit(HomeEvent.OpenYouTube(directUrl))
            return
        }

        val cached = trailerCache.value[item.malId]
        if (cached != null) {
            trailerRequestSeq.incrementAndGet()
            trailerJob?.cancel()
            loadingTrailerMalId.value = null
            val cachedUrl = preferredTrailerUrl(cached.youtubeId, cached.watchUrl)
            if (cachedUrl != null) {
                _events.tryEmit(HomeEvent.OpenYouTube(cachedUrl))
            } else {
                _events.tryEmit(HomeEvent.ShowNoTrailer)
            }
            return
        }

        if (loadingTrailerMalId.value == item.malId && trailerJob?.isActive == true) {
            return
        }

        val requestId = trailerRequestSeq.incrementAndGet()
        trailerJob?.cancel()
        loadingTrailerMalId.value = item.malId
        trailerJob = viewModelScope.launch {
            val fetched = catalogLoader.fetchVideos(item.malId)
            val trailerInfo = fetched.getOrNull()?.let(::extractTrailerInfo)
                ?: HeroTrailerInfo(youtubeId = null, watchUrl = item.trailerUrl)

            if (fetched.isSuccess) {
                trailerCache.update { it + (item.malId to trailerInfo) }
            }
            if (trailerRequestSeq.get() != requestId) {
                return@launch
            }
            loadingTrailerMalId.value = null

            val resolvedUrl = preferredTrailerUrl(trailerInfo.youtubeId, trailerInfo.watchUrl)
            if (resolvedUrl != null) {
                _events.emit(HomeEvent.OpenYouTube(resolvedUrl))
            } else {
                _events.emit(HomeEvent.ShowNoTrailer)
            }
        }
    }

    private suspend fun fetchHomeCatalogs(
        enabledSections: Set<HomeSection>,
        markOfflineOnFailure: Boolean,
        onlyGroups: Set<HomeCatalogGroup>? = null,
    ) {
        val targetGroups = HomeCatalogLoader.requiredGroupsFor(enabledSections).let { required ->
            if (onlyGroups != null) required.intersect(onlyGroups) else required
        } - inFlightGroups
        if (targetGroups.isEmpty()) return

        inFlightGroups.addAll(targetGroups)
        val bundle = try {
            catalogLoader.fetchGroups(targetGroups)
        } finally {
            inFlightGroups.removeAll(targetGroups)
        }

        // Only mark groups as fetched once their request succeeds so failed cold starts retry later.
        fetchedGroups.addAll(HomeCatalogLoader.collectSucceededGroups(bundle))

        remoteState.update { current ->
            HomeCatalogLoader.mergeCatalogBundle(
                current = current,
                bundle = bundle,
                markOfflineOnFailure = markOfflineOnFailure,
            )
        }

        // Best-effort enrichment for non-library catalog cards on Home.
        val knownEnrichments = mediaRepository.observeAllEnrichmentsMap().first()
        val missingAnimeIds = HomeCatalogLoader.missingEnrichmentIds(
            bundle = bundle,
            knownEnrichments = knownEnrichments,
            mediaType = MediaType.ANIME,
            limit = SyncCoordinator.MAX_EXPLORE_ENRICH_IDS,
        )
        if (missingAnimeIds.isNotEmpty()) {
            launchBestEffortEnrichment(missingAnimeIds, MediaType.ANIME, "anime")
        }

        val missingMangaIds = HomeCatalogLoader.missingEnrichmentIds(
            bundle = bundle,
            knownEnrichments = knownEnrichments,
            mediaType = MediaType.MANGA,
            limit = SyncCoordinator.MAX_EXPLORE_ENRICH_IDS,
        )
        if (missingMangaIds.isNotEmpty()) {
            launchBestEffortEnrichment(missingMangaIds, MediaType.MANGA, "manga")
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

    private suspend fun prefetchHeroTrailers() {
        val currentRemote = remoteState.value
        val allEnrichments = mediaRepository.observeAllEnrichmentsMap().first()
        val candidateIds = selectHeroCandidates(
            seasonalAnime = currentRemote.seasonalAnime,
            upcomingAnime = currentRemote.upcomingAnime,
            allEnrichments = allEnrichments,
        )
            .asSequence()
            .filter { it.mediaType == MediaType.ANIME }
            .map { it.malId }
            .distinct()
            .take(HERO_TRAILER_PREFETCH_COUNT)
            .filter { it !in trailerCache.value }
            .toList()

        if (candidateIds.isEmpty()) return
        trailersPrefetched = true

        viewModelScope.launch {
            val fetched = mutableMapOf<Int, HeroTrailerInfo>()
            candidateIds.forEach { malId ->
                if (malId in trailerCache.value) return@forEach
                catalogLoader.fetchVideos(malId).getOrNull()?.let { videos ->
                    fetched[malId] = extractTrailerInfo(videos)
                }
            }
            if (fetched.isNotEmpty()) {
                trailerCache.update { current -> fetched + current }
            }
        }
    }

    companion object {
        private const val HERO_TRAILER_PREFETCH_COUNT = 3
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
