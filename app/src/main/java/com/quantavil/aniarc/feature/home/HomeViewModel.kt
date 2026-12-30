package com.quantavil.aniarc.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.jikan.JikanApiClient
import com.quantavil.aniarc.core.network.mal.MalNewsClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val pendingSyncCount: Int = 0,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val enabledSections: Set<HomeSection> = HomeSection.entries.filter {
        it.name !in AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS
    }.toSet(),
    val sectionOrder: List<HomeSection> = HomeSection.entries,
    val heroItems: List<HeroBannerItem> = emptyList(),
    val newsItems: List<NewsArticle> = emptyList(),
    val airingCatalogItems: List<MediaItem> = emptyList(),
    val suggestedAnimeItems: List<MediaItem> = emptyList(),
    val topSeasonalItems: List<MediaItem> = emptyList(),
    val upcomingAnimeItems: List<MediaItem> = emptyList(),
    val topAnimeItems: List<MediaItem> = emptyList(),
    val popularAnimeItems: List<MediaItem> = emptyList(),
    val topMangaItems: List<MediaItem> = emptyList(),
    val popularMangaItems: List<MediaItem> = emptyList(),
    val extraRankingItems: Map<HomeSection, List<MediaItem>> = emptyMap(),
    val entriesByAnimeId: Map<Int, UserEntry> = emptyMap(),
    val entriesByMangaId: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsByKey: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
    val loadingTrailerMalId: Int? = null,
    val username: String? = null,
    val avatarUrl: String? = null,
)

sealed interface HomeEvent {
    data object ShowNoTrailer : HomeEvent
    data class OpenYouTube(val url: String) : HomeEvent
}

private enum class HomeCatalogGroup {
    SEASONAL,
    AIRING,
    SUGGESTED_ANIME,
    UPCOMING,
    TOP_ANIME,
    TOP_TV_SERIES,
    TOP_MOVIES,
    TOP_OVAS,
    TOP_ONAS,
    TOP_SPECIALS,
    POPULAR_ANIME,
    MOST_FAVORITED_ANIME,
    TOP_MANGA,
    TOP_ONESHOTS,
    TOP_DOUJINSHI,
    TOP_LIGHT_NOVELS,
    TOP_NOVELS,
    TOP_MANHWA,
    TOP_MANHUA,
    POPULAR_MANGA,
    MOST_FAVORITED_MANGA,
    NEWS,
}

private data class ExtraRankingSpec(
    val section: HomeSection,
    val group: HomeCatalogGroup,
    val mediaType: MediaType,
    val rankingType: String,
)

private data class HeroTrailerInfo(
    val youtubeId: String?,
    val watchUrl: String?,
)

private data class HomeRemoteState(
    val isInitialized: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val newsItems: List<NewsArticle> = emptyList(),
    val seasonalAnime: List<MediaItem> = emptyList(),
    val airingAnime: List<MediaItem> = emptyList(),
    val suggestedAnime: List<MediaItem> = emptyList(),
    val upcomingAnime: List<MediaItem> = emptyList(),
    val topAnime: List<MediaItem> = emptyList(),
    val popularAnime: List<MediaItem> = emptyList(),
    val topManga: List<MediaItem> = emptyList(),
    val popularManga: List<MediaItem> = emptyList(),
    val extraRankings: Map<HomeSection, List<MediaItem>> = emptyMap(),
)

private data class HomeMediaSnapshot(
    val libraryItems: List<LibraryItem>,
    val airingItems: List<LibraryItem>,
    val animeEntries: Map<Int, UserEntry>,
    val mangaEntries: Map<Int, UserEntry>,
    val allEnrichments: Map<Pair<Int, MediaType>, AiringEnrichment>,
)

private data class HomeTrailerState(
    val cache: Map<Int, HeroTrailerInfo> = emptyMap(),
    val loadingMalId: Int? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
    private val malNewsClient: MalNewsClient,
    private val jikanApiClient: JikanApiClient,
) : ViewModel() {

    private val remoteState = MutableStateFlow(HomeRemoteState())
    private val trailerCache = MutableStateFlow<Map<Int, HeroTrailerInfo>>(emptyMap())
    private val loadingTrailerMalId = MutableStateFlow<Int?>(null)
    private val fetchedGroups = mutableSetOf<HomeCatalogGroup>()
    private val inFlightGroups = mutableSetOf<HomeCatalogGroup>()
    private var trailersPrefetched = false

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    // Derive anime/manga entry maps and airing candidates from the single library stream
    // so Home avoids 3 duplicate SQLite table scans on cold start.
    private val mediaSnapshotFlow = combine(
        mediaRepository.observeLibrary(type = null),
        mediaRepository.observeAllEnrichmentsMap(),
    ) { library, allEnrichments ->
        val nowSec = System.currentTimeMillis() / 1_000L
        val animeEntries = HashMap<Int, UserEntry>()
        val mangaEntries = HashMap<Int, UserEntry>()
        val airingCandidates = mutableListOf<LibraryItem>()
        for (item in library) {
            if (item.media.mediaType == MediaType.ANIME) {
                animeEntries[item.media.malId] = item.entry
                if (item.media.airingStatus == "currently_airing" ||
                    (item.enrichment?.nextAiringAtEpochSec ?: 0L) > nowSec
                ) {
                    airingCandidates.add(item)
                }
            } else {
                mangaEntries[item.media.malId] = item.entry
            }
        }
        val airingItems = airingCandidates
            .sortedWith(
                compareBy<LibraryItem> {
                    when (it.entry.status) {
                        ListStatus.CURRENT -> 0
                        ListStatus.PLANNING -> 1
                        else -> 2
                    }
                }.thenBy {
                    val airingAt = it.enrichment?.nextAiringAtEpochSec
                    if (airingAt != null && airingAt > nowSec) 0 else 1
                }.thenBy {
                    val airingAt = it.enrichment?.nextAiringAtEpochSec
                    if (airingAt != null && airingAt > nowSec) airingAt else Long.MAX_VALUE
                },
            )
            .take(RAIL_LIMIT)

        HomeMediaSnapshot(
            libraryItems = library,
            airingItems = airingItems,
            animeEntries = animeEntries,
            mangaEntries = mangaEntries,
            allEnrichments = allEnrichments,
        )
    }.flowOn(Dispatchers.Default)

    private val trailerStateFlow = combine(
        trailerCache,
        loadingTrailerMalId,
    ) { cache, loadingId ->
        HomeTrailerState(
            cache = cache,
            loadingMalId = loadingId,
        )
    }

    private val initialPrefs = preferencesRepository.currentPreferences

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesRepository.preferences,
        mediaRepository.observePendingSyncCount(),
        remoteState,
        mediaSnapshotFlow,
        trailerStateFlow,
    ) { prefs, pendingCount, remote, snapshot, trailerState ->
        val titleLang = prefs.titleLanguage
        val enabledSections = computeEnabledSections(prefs)
        val sectionOrder = prefs.resolvedHomeSectionOrder()
        val libraryByKey = snapshot.libraryItems.associateBy { it.media.malId to it.media.mediaType }

        val topSeasonal = remote.seasonalAnime
            .ifEmpty {
                snapshot.libraryItems
                    .asSequence()
                    .filter { it.media.mediaType == MediaType.ANIME }
                    .map { it.media }
                    .sortedByDescending { it.meanScore ?: 0f }
                    .take(RAIL_LIMIT)
                    .toList()
            }

        val nowSec = System.currentTimeMillis() / 1000L
        val airingCatalog = remote.airingAnime
            .ifEmpty {
                snapshot.airingItems.map { it.media }
            }
            .sortedWith(
                compareBy<MediaItem> { media ->
                    val nextAiring = snapshot.allEnrichments[media.malId to MediaType.ANIME]?.nextAiringAtEpochSec
                    if (nextAiring != null && nextAiring > nowSec) 0 else 1
                }.thenBy { media ->
                    val nextAiring = snapshot.allEnrichments[media.malId to MediaType.ANIME]?.nextAiringAtEpochSec
                    if (nextAiring != null && nextAiring > nowSec) nextAiring else Long.MAX_VALUE
                },
            )

        val upcomingAnime = remote.upcomingAnime
            .ifEmpty {
                snapshot.libraryItems
                    .asSequence()
                    .filter {
                        it.media.mediaType == MediaType.ANIME &&
                            (it.media.airingStatus == "not_yet_aired" || it.entry.status == ListStatus.PLANNING)
                    }
                    .map { it.media }
                    .sortedByDescending { it.meanScore ?: 0f }
                    .take(RAIL_LIMIT)
                    .toList()
            }

        val topAnime = remote.topAnime
            .ifEmpty {
                snapshot.libraryItems
                    .asSequence()
                    .filter { it.media.mediaType == MediaType.ANIME }
                    .map { it.media }
                    .sortedWith(
                        compareBy<MediaItem> { it.rank ?: Int.MAX_VALUE }
                            .thenByDescending { it.meanScore ?: 0f },
                    )
                    .take(RAIL_LIMIT)
                    .toList()
            }

        val popularAnime = remote.popularAnime
            .ifEmpty {
                snapshot.libraryItems
                    .asSequence()
                    .filter { it.media.mediaType == MediaType.ANIME }
                    .map { it.media }
                    .sortedWith(
                        compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                            .thenByDescending { it.meanScore ?: 0f },
                    )
                    .take(RAIL_LIMIT)
                    .toList()
            }

        val topManga = remote.topManga
            .ifEmpty {
                snapshot.libraryItems
                    .asSequence()
                    .filter { it.media.mediaType == MediaType.MANGA }
                    .map { it.media }
                    .sortedWith(
                        compareBy<MediaItem> { it.rank ?: Int.MAX_VALUE }
                            .thenByDescending { it.meanScore ?: 0f },
                    )
                    .take(RAIL_LIMIT)
                    .toList()
            }

        val popularManga = remote.popularManga
            .ifEmpty {
                snapshot.libraryItems
                    .asSequence()
                    .filter { it.media.mediaType == MediaType.MANGA }
                    .map { it.media }
                    .sortedWith(
                        compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                            .thenByDescending { it.meanScore ?: 0f },
                    )
                    .take(RAIL_LIMIT)
                    .toList()
            }

        val newsItems = if (prefs.useDemoMode) {
            remote.newsItems.ifEmpty { FakeDetailExtras.newsArticles() }
        } else {
            remote.newsItems
        }

        val heroItems = if (HomeSection.HERO in enabledSections) {
            buildHeroItems(
                seasonalAnime = topSeasonal,
                libraryItems = snapshot.libraryItems,
                libraryByKey = libraryByKey,
                allEnrichments = snapshot.allEnrichments,
                trailerInfoByMalId = trailerState.cache,
                titleLanguage = titleLang,
            )
        } else {
            emptyList()
        }

        val stillCold = enabledSections.isNotEmpty() &&
            !remote.isInitialized &&
            snapshot.libraryItems.isEmpty() &&
            remote.seasonalAnime.isEmpty() &&
            remote.airingAnime.isEmpty() &&
            newsItems.isEmpty()

        HomeUiState(
            isLoading = stillCold,
            isRefreshing = remote.isRefreshing,
            isOffline = remote.isOffline,
            pendingSyncCount = pendingCount,
            titleLanguage = titleLang,
            enabledSections = enabledSections,
            sectionOrder = sectionOrder,
            heroItems = heroItems,
            newsItems = newsItems,
            airingCatalogItems = airingCatalog,
            suggestedAnimeItems = remote.suggestedAnime,
            topSeasonalItems = topSeasonal,
            upcomingAnimeItems = upcomingAnime,
            topAnimeItems = topAnime,
            popularAnimeItems = popularAnime,
            topMangaItems = topManga,
            popularMangaItems = popularManga,
            extraRankingItems = remote.extraRankings,
            entriesByAnimeId = snapshot.animeEntries,
            entriesByMangaId = snapshot.mangaEntries,
            enrichmentsByKey = snapshot.allEnrichments,
            loadingTrailerMalId = trailerState.loadingMalId,
            username = prefs.username,
            avatarUrl = prefs.avatarUrl,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomeUiState(
                isLoading = true,
                titleLanguage = initialPrefs?.titleLanguage ?: TitleLanguage.ENGLISH,
                enabledSections = initialPrefs?.let(::computeEnabledSections)
                    ?: HomeSection.entries.filter {
                        it.name !in AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS
                    }.toSet(),
                sectionOrder = initialPrefs?.resolvedHomeSectionOrder() ?: HomeSection.entries,
                username = initialPrefs?.username,
                avatarUrl = initialPrefs?.avatarUrl,
            ),
        )

    init {
        viewModelScope.launch {
            var useDemoMode = false
            var initialEnabled = HomeSection.entries.toSet()
            try {
                val prefs = preferencesRepository.preferences.first()
                useDemoMode = prefs.useDemoMode
                initialEnabled = computeEnabledSections(prefs)
                if (useDemoMode) {
                    mediaRepository.seedDemoDataIfEmpty()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to seed initial Home data")
            } finally {
                remoteState.value = remoteState.value.copy(isInitialized = true)
            }
            fetchHomeCatalogs(
                useDemoMode = useDemoMode,
                enabledSections = initialEnabled,
                markOfflineOnFailure = true,
            )
            try {
                syncCoordinator.refreshEnrichment(force = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Best-effort Home artwork enrichment failed")
            }
            if (!useDemoMode && HomeSection.HERO in initialEnabled) {
                prefetchHeroTrailers()
            }

            // Observe section toggles so newly enabled sections fetch lazily without infinite loops.
            preferencesRepository.preferences
                .map { prefs -> computeEnabledSections(prefs) to prefs.useDemoMode }
                .distinctUntilChanged()
                .collect { (enabledSections, demoMode) ->
                    val missingGroups = requiredGroupsFor(enabledSections) - fetchedGroups - inFlightGroups
                    if (missingGroups.isNotEmpty()) {
                        fetchHomeCatalogs(
                            useDemoMode = demoMode,
                            enabledSections = enabledSections,
                            markOfflineOnFailure = false,
                            onlyGroups = missingGroups,
                        )
                    }
                    if (!demoMode && !trailersPrefetched && HomeSection.HERO in enabledSections) {
                        prefetchHeroTrailers()
                    }
                }
        }
    }

    fun onRefresh() {
        if (remoteState.value.isRefreshing) return
        viewModelScope.launch {
            remoteState.value = remoteState.value.copy(isRefreshing = true)
            try {
                val prefs = preferencesRepository.preferences.first()
                val useDemoMode = prefs.useDemoMode
                val enabledSections = computeEnabledSections(prefs)
                val syncResult = syncCoordinator.drainAndSync()
                if (syncResult.isSuccess) {
                    remoteState.value = remoteState.value.copy(isOffline = false)
                    fetchHomeCatalogs(
                        useDemoMode = useDemoMode,
                        enabledSections = enabledSections,
                        markOfflineOnFailure = false,
                    )
                    if (!useDemoMode && HomeSection.HERO in enabledSections) {
                        trailersPrefetched = false
                        prefetchHeroTrailers()
                    }
                } else {
                    remoteState.value = remoteState.value.copy(isOffline = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Home refresh failed")
                remoteState.value = remoteState.value.copy(isOffline = true)
            } finally {
                remoteState.value = remoteState.value.copy(isRefreshing = false)
            }
        }
    }

    fun onTrailerClick(item: HeroBannerItem) {
        val directUrl = preferredTrailerUrl(item.trailerYoutubeId, item.trailerUrl)
        if (directUrl != null) {
            loadingTrailerMalId.value = null
            _events.tryEmit(HomeEvent.OpenYouTube(directUrl))
            return
        }

        val cached = trailerCache.value[item.malId]
        if (cached != null) {
            val cachedUrl = preferredTrailerUrl(cached.youtubeId, cached.watchUrl)
            if (cachedUrl != null) {
                _events.tryEmit(HomeEvent.OpenYouTube(cachedUrl))
            } else {
                _events.tryEmit(HomeEvent.ShowNoTrailer)
            }
            return
        }

        viewModelScope.launch {
            val useDemoMode = try {
                preferencesRepository.preferences.first().useDemoMode
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to read demo mode preference for trailer lookup")
                false
            }
            if (useDemoMode) {
                _events.emit(HomeEvent.ShowNoTrailer)
                return@launch
            }

            loadingTrailerMalId.value = item.malId
            val fetched = runCatchingNonCancel {
                jikanApiClient.fetchVideos(item.malId).getOrThrow()
            }
            val trailerInfo = fetched.getOrNull()?.let(::extractTrailerInfo)
                ?: HeroTrailerInfo(youtubeId = null, watchUrl = item.trailerUrl)

            if (fetched.isSuccess) {
                trailerCache.value = trailerCache.value + (item.malId to trailerInfo)
            }

            if (loadingTrailerMalId.value == item.malId) {
                loadingTrailerMalId.value = null
            }

            val resolvedUrl = preferredTrailerUrl(trailerInfo.youtubeId, trailerInfo.watchUrl)
            if (resolvedUrl != null) {
                _events.emit(HomeEvent.OpenYouTube(resolvedUrl))
            } else {
                _events.emit(HomeEvent.ShowNoTrailer)
            }
        }
    }

    private suspend fun fetchHomeCatalogs(
        useDemoMode: Boolean,
        enabledSections: Set<HomeSection>,
        markOfflineOnFailure: Boolean,
        onlyGroups: Set<HomeCatalogGroup>? = null,
    ) {
        val targetGroups = requiredGroupsFor(enabledSections).let { required ->
            if (onlyGroups != null) required.intersect(onlyGroups) else required
        } - inFlightGroups
        if (targetGroups.isEmpty()) return

        val fetchSeasonal = HomeCatalogGroup.SEASONAL in targetGroups
        val fetchAiring = HomeCatalogGroup.AIRING in targetGroups
        val fetchSuggestedAnime = HomeCatalogGroup.SUGGESTED_ANIME in targetGroups
        val fetchUpcoming = HomeCatalogGroup.UPCOMING in targetGroups
        val fetchTopAnime = HomeCatalogGroup.TOP_ANIME in targetGroups
        val fetchPopularAnime = HomeCatalogGroup.POPULAR_ANIME in targetGroups
        val fetchTopManga = HomeCatalogGroup.TOP_MANGA in targetGroups
        val fetchPopularManga = HomeCatalogGroup.POPULAR_MANGA in targetGroups
        val fetchNews = HomeCatalogGroup.NEWS in targetGroups

        inFlightGroups.addAll(targetGroups)

        val currentSeason = AnimeSeason.current()
        val bundle = try {
            coroutineScope {
                val seasonalDeferred = if (fetchSeasonal) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchSeasonalAnime(currentSeason.year, currentSeason.season).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val airingDeferred = if (fetchAiring) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchRankings(MediaType.ANIME, AIRING_RANKING).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val suggestedAnimeDeferred = if (fetchSuggestedAnime) {
                    async {
                        if (useDemoMode) {
                            Result.success(emptyList())
                        } else {
                            runCatchingNonCancel {
                                mediaRepository.fetchSuggestions(limit = SUGGESTIONS_LIMIT).getOrThrow()
                            }
                        }
                    }
                } else {
                    null
                }
                val upcomingDeferred = if (fetchUpcoming) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchRankings(MediaType.ANIME, UPCOMING_RANKING).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val topAnimeDeferred = if (fetchTopAnime) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchRankings(MediaType.ANIME, ALL_RANKING).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val popularAnimeDeferred = if (fetchPopularAnime) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchRankings(MediaType.ANIME, POPULAR_RANKING).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val topMangaDeferred = if (fetchTopManga) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchRankings(MediaType.MANGA, ALL_RANKING).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val popularMangaDeferred = if (fetchPopularManga) {
                    async {
                        runCatchingNonCancel {
                            mediaRepository.fetchRankings(MediaType.MANGA, POPULAR_RANKING).getOrThrow()
                        }
                    }
                } else {
                    null
                }
                val extraSpecsToFetch = EXTRA_RANKING_SPECS.filter { it.group in targetGroups }
                val extraDeferreds = extraSpecsToFetch.map { spec ->
                    spec to async {
                        if (spec.section == HomeSection.TOP_ONAS) {
                            runCatchingNonCancel {
                                jikanApiClient.fetchTopOna(limit = RAIL_LIMIT).getOrThrow()
                            }
                        } else {
                            runCatchingNonCancel {
                                mediaRepository.fetchRankings(spec.mediaType, spec.rankingType).getOrThrow()
                            }
                        }
                    }
                }
                val newsDeferred = if (fetchNews) {
                    async {
                        if (useDemoMode) {
                            Result.success(FakeDetailExtras.newsArticles())
                        } else {
                            runCatchingNonCancel {
                                malNewsClient.fetchNews(limit = NEWS_LIMIT).getOrThrow()
                            }
                        }
                    }
                } else {
                    null
                }
                CatalogFetchBundle(
                    seasonal = seasonalDeferred?.await(),
                    airing = airingDeferred?.await(),
                    suggestedAnime = suggestedAnimeDeferred?.await(),
                    upcoming = upcomingDeferred?.await(),
                    topAnime = topAnimeDeferred?.await(),
                    popularAnime = popularAnimeDeferred?.await(),
                    topManga = topMangaDeferred?.await(),
                    popularManga = popularMangaDeferred?.await(),
                    news = newsDeferred?.await(),
                    extraRankings = extraDeferreds.map { (spec, deferred) ->
                        spec to deferred.await()
                    },
                )
            }
        } finally {
            inFlightGroups.removeAll(targetGroups)
        }

        // Only mark groups as fetched once their request succeeds so failed cold starts retry later.
        if (bundle.seasonal?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.SEASONAL)
        if (bundle.airing?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.AIRING)
        if (bundle.suggestedAnime?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.SUGGESTED_ANIME)
        if (bundle.upcoming?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.UPCOMING)
        if (bundle.topAnime?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.TOP_ANIME)
        if (bundle.popularAnime?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.POPULAR_ANIME)
        if (bundle.topManga?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.TOP_MANGA)
        if (bundle.popularManga?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.POPULAR_MANGA)
        if (bundle.news?.isSuccess == true) fetchedGroups.add(HomeCatalogGroup.NEWS)
        bundle.extraRankings.forEach { (spec, result) ->
            if (result.isSuccess) fetchedGroups.add(spec.group)
        }

        val current = remoteState.value
        val results = listOfNotNull(
            bundle.seasonal,
            bundle.airing,
            bundle.suggestedAnime,
            bundle.upcoming,
            bundle.topAnime,
            bundle.popularAnime,
            bundle.topManga,
            bundle.popularManga,
            bundle.news,
        ) + bundle.extraRankings.map { it.second }
        val anySuccess = results.any { it.isSuccess }
        val allFailed = results.isNotEmpty() && results.all { it.isFailure }

        val fetchedSeasonal = bundle.seasonal?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedAiring = bundle.airing?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedSuggestedAnime = bundle.suggestedAnime?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedUpcoming = bundle.upcoming?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedTopAnime = bundle.topAnime?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedPopularAnime = bundle.popularAnime?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedTopManga = bundle.topManga?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedPopularManga = bundle.popularManga?.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedNews = bundle.news?.getOrNull()?.takeIf { it.isNotEmpty() }

        val mergedExtraRankings = if (bundle.extraRankings.isEmpty()) {
            current.extraRankings
        } else {
            current.extraRankings.toMutableMap().apply {
                bundle.extraRankings.forEach { (spec, result) ->
                    result.getOrNull()?.takeIf { it.isNotEmpty() }?.let { items ->
                        put(spec.section, items)
                    }
                }
            }
        }

        remoteState.value = current.copy(
            newsItems = fetchedNews ?: current.newsItems,
            seasonalAnime = fetchedSeasonal ?: current.seasonalAnime,
            airingAnime = fetchedAiring ?: current.airingAnime,
            suggestedAnime = fetchedSuggestedAnime ?: current.suggestedAnime,
            upcomingAnime = fetchedUpcoming ?: current.upcomingAnime,
            topAnime = fetchedTopAnime ?: current.topAnime,
            popularAnime = fetchedPopularAnime ?: current.popularAnime,
            topManga = fetchedTopManga ?: current.topManga,
            popularManga = fetchedPopularManga ?: current.popularManga,
            extraRankings = mergedExtraRankings,
            isOffline = when {
                anySuccess -> false
                markOfflineOnFailure && allFailed -> true
                else -> current.isOffline
            },
        )

        // Best-effort enrichment for non-library catalog cards on Home.
        val knownEnrichments = mediaRepository.observeAllEnrichmentsMap().first()
        val missingAnimeIds = buildList {
            fetchedAiring?.forEach { add(it.malId) }
            fetchedSuggestedAnime?.forEach { add(it.malId) }
            fetchedSeasonal?.forEach { add(it.malId) }
            fetchedUpcoming?.forEach { add(it.malId) }
            fetchedTopAnime?.forEach { add(it.malId) }
            fetchedPopularAnime?.forEach { add(it.malId) }
            bundle.extraRankings.forEach { (spec, result) ->
                if (spec.mediaType == MediaType.ANIME) {
                    result.getOrNull()?.forEach { add(it.malId) }
                }
            }
        }
            .asSequence()
            .distinct()
            .filter { (it to MediaType.ANIME) !in knownEnrichments }
            .take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            .toList()

        if (missingAnimeIds.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    syncCoordinator.enrichMediaIds(missingAnimeIds, MediaType.ANIME)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Best-effort anime enrichment failed for Home rails")
                }
            }
        }

        val missingMangaIds = buildList {
            fetchedTopManga?.forEach { add(it.malId) }
            fetchedPopularManga?.forEach { add(it.malId) }
            bundle.extraRankings.forEach { (spec, result) ->
                if (spec.mediaType == MediaType.MANGA) {
                    result.getOrNull()?.forEach { add(it.malId) }
                }
            }
        }
            .asSequence()
            .distinct()
            .filter { (it to MediaType.MANGA) !in knownEnrichments }
            .take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            .toList()

        if (missingMangaIds.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    syncCoordinator.enrichMediaIds(missingMangaIds, MediaType.MANGA)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "Best-effort manga enrichment failed for Home rails")
                }
            }
        }
    }

    private suspend fun prefetchHeroTrailers() {
        val snapshot = mediaSnapshotFlow.first()
        val candidateIds = selectHeroCandidates(
            seasonalAnime = remoteState.value.seasonalAnime,
            libraryItems = snapshot.libraryItems,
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
            candidateIds.forEach { malId ->
                if (malId in trailerCache.value) return@forEach
                val result = runCatchingNonCancel {
                    jikanApiClient.fetchVideos(malId).getOrThrow()
                }
                result.getOrNull()?.let { videos ->
                    val info = extractTrailerInfo(videos)
                    trailerCache.value = trailerCache.value + (malId to info)
                }
            }
        }
    }

    private fun selectHeroCandidates(
        seasonalAnime: List<MediaItem>,
        libraryItems: List<LibraryItem>,
    ): List<MediaItem> {
        val candidates = mutableListOf<MediaItem>()
        val seen = HashSet<Pair<Int, MediaType>>()

        // Prefer enriched currently watching / airing items first so banners feel rich offline.
        libraryItems
            .asSequence()
            .filter { it.media.mediaType == MediaType.ANIME }
            .sortedWith(
                compareByDescending<LibraryItem> { !it.enrichment?.bannerUrl.isNullOrBlank() }
                    .thenBy { if (it.entry.status == ListStatus.CURRENT) 0 else 1 }
                    .thenByDescending { it.media.meanScore ?: 0f },
            )
            .forEach { libItem ->
                val key = libItem.media.malId to libItem.media.mediaType
                if (seen.add(key)) {
                    candidates.add(libItem.media)
                }
            }

        seasonalAnime.forEach { media ->
            val key = media.malId to media.mediaType
            if (seen.add(key)) {
                candidates.add(media)
            }
        }

        return candidates.take(MAX_HERO_ITEMS)
    }

    private fun buildHeroItems(
        seasonalAnime: List<MediaItem>,
        libraryItems: List<LibraryItem>,
        libraryByKey: Map<Pair<Int, MediaType>, LibraryItem>,
        allEnrichments: Map<Pair<Int, MediaType>, AiringEnrichment>,
        trailerInfoByMalId: Map<Int, HeroTrailerInfo>,
        titleLanguage: TitleLanguage,
    ): List<HeroBannerItem> {
        return selectHeroCandidates(seasonalAnime, libraryItems).map { media ->
            val libraryMatch = libraryByKey[media.malId to media.mediaType]
            val enrichment = libraryMatch?.enrichment ?: allEnrichments[media.malId to media.mediaType]
            val entry = libraryMatch?.entry
            val trailer = trailerInfoByMalId[media.malId]
            HeroBannerItem(
                malId = media.malId,
                mediaType = media.mediaType,
                title = media.displayTitle(titleLanguage),
                bannerUrl = enrichment?.bannerUrl,
                posterUrl = enrichment?.hdCoverUrl ?: media.posterUrl,
                coverAccentHex = enrichment?.coverAccentHex,
                meanScore = media.meanScore,
                format = media.format.takeIf { it.isNotBlank() },
                seasonLabel = formatSeasonLabel(media.season, media.releaseYear),
                nextEpisodeNumber = enrichment?.nextEpisodeNumber,
                nextAiringAtEpochSec = enrichment?.nextAiringAtEpochSec,
                status = entry?.status,
                progress = entry?.progress ?: 0,
                totalUnits = media.totalUnits,
                trailerYoutubeId = trailer?.youtubeId,
                trailerUrl = trailer?.watchUrl,
            )
        }
    }

    private data class CatalogFetchBundle(
        val seasonal: Result<List<MediaItem>>?,
        val airing: Result<List<MediaItem>>?,
        val suggestedAnime: Result<List<MediaItem>>?,
        val upcoming: Result<List<MediaItem>>?,
        val topAnime: Result<List<MediaItem>>?,
        val popularAnime: Result<List<MediaItem>>?,
        val topManga: Result<List<MediaItem>>?,
        val popularManga: Result<List<MediaItem>>?,
        val news: Result<List<NewsArticle>>?,
        val extraRankings: List<Pair<ExtraRankingSpec, Result<List<MediaItem>>>> = emptyList(),
    )

    companion object {
        private const val MAX_HERO_ITEMS = 6
        private const val HERO_TRAILER_PREFETCH_COUNT = 3
        private const val RAIL_LIMIT = 18
        private const val SUGGESTIONS_LIMIT = 20
        private const val NEWS_LIMIT = 15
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

        private val EXTRA_RANKING_SPECS: List<ExtraRankingSpec> = listOf(
            ExtraRankingSpec(HomeSection.TOP_TV_SERIES, HomeCatalogGroup.TOP_TV_SERIES, MediaType.ANIME, TV_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MOVIES, HomeCatalogGroup.TOP_MOVIES, MediaType.ANIME, MOVIE_RANKING),
            ExtraRankingSpec(HomeSection.TOP_OVAS, HomeCatalogGroup.TOP_OVAS, MediaType.ANIME, OVA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_ONAS, HomeCatalogGroup.TOP_ONAS, MediaType.ANIME, ONA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_SPECIALS, HomeCatalogGroup.TOP_SPECIALS, MediaType.ANIME, SPECIAL_RANKING),
            ExtraRankingSpec(HomeSection.MOST_FAVORITED_ANIME, HomeCatalogGroup.MOST_FAVORITED_ANIME, MediaType.ANIME, FAVORITE_RANKING),
            ExtraRankingSpec(HomeSection.TOP_ONESHOTS, HomeCatalogGroup.TOP_ONESHOTS, MediaType.MANGA, ONESHOTS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_DOUJINSHI, HomeCatalogGroup.TOP_DOUJINSHI, MediaType.MANGA, DOUJIN_RANKING),
            ExtraRankingSpec(HomeSection.TOP_LIGHT_NOVELS, HomeCatalogGroup.TOP_LIGHT_NOVELS, MediaType.MANGA, LIGHTNOVELS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_NOVELS, HomeCatalogGroup.TOP_NOVELS, MediaType.MANGA, NOVELS_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MANHWA, HomeCatalogGroup.TOP_MANHWA, MediaType.MANGA, MANHWA_RANKING),
            ExtraRankingSpec(HomeSection.TOP_MANHUA, HomeCatalogGroup.TOP_MANHUA, MediaType.MANGA, MANHUA_RANKING),
            ExtraRankingSpec(HomeSection.MOST_FAVORITED_MANGA, HomeCatalogGroup.MOST_FAVORITED_MANGA, MediaType.MANGA, FAVORITE_RANKING),
        )

        private fun computeEnabledSections(prefs: AppPreferences): Set<HomeSection> =
            HomeSection.entries.filter { prefs.isHomeSectionEnabled(it) }.toSet()

        private fun requiredGroupsFor(enabledSections: Set<HomeSection>): Set<HomeCatalogGroup> =
            buildSet {
                if (HomeSection.THIS_SEASON in enabledSections || HomeSection.HERO in enabledSections) {
                    add(HomeCatalogGroup.SEASONAL)
                }
                if (HomeSection.AIRING_THIS_WEEK in enabledSections) {
                    add(HomeCatalogGroup.AIRING)
                }
                if (HomeSection.SUGGESTED_ANIME in enabledSections) {
                    add(HomeCatalogGroup.SUGGESTED_ANIME)
                }
                if (HomeSection.UPCOMING_ANIME in enabledSections) {
                    add(HomeCatalogGroup.UPCOMING)
                }
                if (HomeSection.TOP_ANIME in enabledSections) {
                    add(HomeCatalogGroup.TOP_ANIME)
                }
                if (HomeSection.POPULAR_ANIME in enabledSections) {
                    add(HomeCatalogGroup.POPULAR_ANIME)
                }
                if (HomeSection.TOP_MANGA in enabledSections) {
                    add(HomeCatalogGroup.TOP_MANGA)
                }
                if (HomeSection.POPULAR_MANGA in enabledSections) {
                    add(HomeCatalogGroup.POPULAR_MANGA)
                }
                if (HomeSection.NEWS in enabledSections) {
                    add(HomeCatalogGroup.NEWS)
                }
                EXTRA_RANKING_SPECS.forEach { spec ->
                    if (spec.section in enabledSections) {
                        add(spec.group)
                    }
                }
            }

        private fun preferredTrailerUrl(youtubeId: String?, watchUrl: String?): String? {
            val cleanId = youtubeId?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanId != null) {
                return "https://www.youtube.com/watch?v=$cleanId"
            }
            return watchUrl?.trim()?.takeIf { it.isNotEmpty() }
        }

        private fun extractTrailerInfo(videos: List<MediaVideo>): HeroTrailerInfo {
            val preferredWithId = videos.firstOrNull {
                it.kind.equals("Trailer", ignoreCase = true) && !it.youtubeId.isNullOrBlank()
            } ?: videos.firstOrNull { !it.youtubeId.isNullOrBlank() }

            val fallbackWithUrl = preferredWithId
                ?: videos.firstOrNull {
                    it.kind.equals("Trailer", ignoreCase = true) && !it.watchUrl.isNullOrBlank()
                }
                ?: videos.firstOrNull { !it.watchUrl.isNullOrBlank() }

            return HeroTrailerInfo(
                youtubeId = preferredWithId?.youtubeId?.takeIf { it.isNotBlank() },
                watchUrl = fallbackWithUrl?.watchUrl?.takeIf { it.isNotBlank() },
            )
        }

        private fun formatSeasonLabel(season: String?, year: Int?): String? {
            val cleanSeason = season?.trim()?.takeIf { it.isNotEmpty() }
                ?.replaceFirstChar { it.titlecase(Locale.US) }
            return when {
                cleanSeason != null && year != null -> "$cleanSeason $year"
                cleanSeason != null -> cleanSeason
                year != null -> year.toString()
                else -> null
            }
        }
    }
}
