package com.quantavil.aniarc.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AnimeSeason
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val pendingSyncCount: Int = 0,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val continueFilter: MediaType? = null,
    val heroItems: List<HeroBannerItem> = emptyList(),
    val continueItems: List<LibraryItem> = emptyList(),
    val airingItems: List<LibraryItem> = emptyList(),
    val topSeasonalItems: List<MediaItem> = emptyList(),
    val popularMangaItems: List<MediaItem> = emptyList(),
    val entriesByAnimeId: Map<Int, UserEntry> = emptyMap(),
    val entriesByMangaId: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsByKey: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
    val username: String? = null,
    val avatarUrl: String? = null,
)

sealed interface HomeEvent {
    data class ShowUndoProgress(
        val title: String,
        val previousEntry: UserEntry,
        val autoCompleted: Boolean,
        val movedToCurrent: Boolean,
    ) : HomeEvent

    data class ShowAddedToPlan(val title: String) : HomeEvent

    data object ShowUpdateError : HomeEvent
}

private data class HomeRemoteState(
    val isInitialized: Boolean = false,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val seasonalAnime: List<MediaItem> = emptyList(),
    val popularManga: List<MediaItem> = emptyList(),
)

private data class HomeLibrarySnapshot(
    val libraryItems: List<LibraryItem>,
    val continueItems: List<LibraryItem>,
    val airingItems: List<LibraryItem>,
    val animeEntries: Map<Int, UserEntry>,
    val mangaEntries: Map<Int, UserEntry>,
    val allEnrichments: Map<Pair<Int, MediaType>, AiringEnrichment>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val continueFilter = MutableStateFlow<MediaType?>(null)
    private val remoteState = MutableStateFlow(HomeRemoteState())

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    private val continueItemsFlow = continueFilter.flatMapLatest { filter ->
        mediaRepository.observeContinueTracking(type = filter, limit = RAIL_LIMIT)
    }

    private val entriesSnapshotFlow = combine(
        mediaRepository.observeAllEntriesMap(MediaType.ANIME),
        mediaRepository.observeAllEntriesMap(MediaType.MANGA),
        mediaRepository.observeAllEnrichmentsMap(),
    ) { animeEntries, mangaEntries, allEnrichments ->
        Triple(animeEntries, mangaEntries, allEnrichments)
    }

    private val librarySnapshotFlow = combine(
        mediaRepository.observeLibrary(type = null),
        continueItemsFlow,
        mediaRepository.observeAiringThisWeek(limit = RAIL_LIMIT),
        entriesSnapshotFlow,
    ) { library, continueItems, airingItems, (animeEntries, mangaEntries, allEnrichments) ->
        HomeLibrarySnapshot(
            libraryItems = library,
            continueItems = continueItems,
            airingItems = airingItems,
            animeEntries = animeEntries,
            mangaEntries = mangaEntries,
            allEnrichments = allEnrichments,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesRepository.preferences,
        mediaRepository.observePendingSyncCount(),
        continueFilter,
        remoteState,
        librarySnapshotFlow,
    ) { prefs, pendingCount, activeFilter, remote, snapshot ->
        val titleLang = prefs.titleLanguage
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

        val heroItems = buildHeroItems(
            seasonalAnime = topSeasonal,
            libraryItems = snapshot.libraryItems,
            libraryByKey = libraryByKey,
            allEnrichments = snapshot.allEnrichments,
            titleLanguage = titleLang,
        )

        val stillCold = !remote.isInitialized &&
            snapshot.libraryItems.isEmpty() &&
            remote.seasonalAnime.isEmpty()

        HomeUiState(
            isLoading = stillCold,
            isRefreshing = remote.isRefreshing,
            isOffline = remote.isOffline,
            pendingSyncCount = pendingCount,
            titleLanguage = titleLang,
            continueFilter = activeFilter,
            heroItems = heroItems,
            continueItems = snapshot.continueItems,
            airingItems = snapshot.airingItems,
            topSeasonalItems = topSeasonal,
            popularMangaItems = popularManga,
            entriesByAnimeId = snapshot.animeEntries,
            entriesByMangaId = snapshot.mangaEntries,
            enrichmentsByKey = snapshot.allEnrichments,
            username = prefs.username,
            avatarUrl = prefs.avatarUrl,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch {
            try {
                val prefs = preferencesRepository.preferences.first()
                if (prefs.useDemoMode) {
                    mediaRepository.seedDemoDataIfEmpty()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep UI alive even if seeding encounters a transient issue.
            } finally {
                remoteState.value = remoteState.value.copy(isInitialized = true)
            }
            fetchHomeCatalogs(markOfflineOnFailure = true)
            // Always fetch missing AniList banners/covers in the background (unauthenticated API),
            // so both signed-in and demo libraries render crisp high-res artwork immediately.
            try {
                syncCoordinator.refreshEnrichment(force = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Best-effort artwork enrichment.
            }
        }
    }

    fun onContinueFilterChanged(type: MediaType?) {
        continueFilter.value = type
    }

    fun onRefresh() {
        if (remoteState.value.isRefreshing) return
        viewModelScope.launch {
            remoteState.value = remoteState.value.copy(isRefreshing = true)
            try {
                val syncResult = syncCoordinator.drainAndSync()
                if (syncResult.isSuccess) {
                    remoteState.value = remoteState.value.copy(isOffline = false)
                    fetchHomeCatalogs(markOfflineOnFailure = false)
                } else {
                    remoteState.value = remoteState.value.copy(isOffline = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                remoteState.value = remoteState.value.copy(isOffline = true)
            } finally {
                remoteState.value = remoteState.value.copy(isRefreshing = false)
            }
        }
    }

    fun onIncrementProgress(malId: Int, type: MediaType) {
        viewModelScope.launch {
            val result = mediaRepository.incrementProgress(malId, type)
            result.onSuccess { update ->
                if (update.autoCompleted || update.movedToCurrent) {
                    val title = resolveTitle(malId, type)
                    _events.emit(
                        HomeEvent.ShowUndoProgress(
                            title = title,
                            previousEntry = update.previousEntry,
                            autoCompleted = update.autoCompleted,
                            movedToCurrent = update.movedToCurrent,
                        ),
                    )
                }
            }.onFailure {
                _events.emit(HomeEvent.ShowUpdateError)
            }
        }
    }

    fun onUndo(previousEntry: UserEntry) {
        viewModelScope.launch {
            mediaRepository.restoreEntry(previousEntry)
                .onFailure { _events.emit(HomeEvent.ShowUpdateError) }
        }
    }

    fun onHeroQuickAction(item: HeroBannerItem) {
        val currentState = uiState.value
        val existingEntry = when (item.mediaType) {
            MediaType.ANIME -> currentState.entriesByAnimeId[item.malId]
            MediaType.MANGA -> currentState.entriesByMangaId[item.malId]
        }
        if (existingEntry != null) {
            onIncrementProgress(item.malId, item.mediaType)
            return
        }

        viewModelScope.launch {
            val media = findMediaItem(item.malId, item.mediaType, currentState) ?: MediaItem(
                malId = item.malId,
                mediaType = item.mediaType,
                titleRomaji = item.title,
                titleEnglish = item.title,
                posterUrl = item.posterUrl,
                format = item.format.orEmpty(),
                totalUnits = item.totalUnits,
                meanScore = item.meanScore,
            )
            mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                .onSuccess {
                    _events.emit(HomeEvent.ShowAddedToPlan(item.title))
                }
                .onFailure {
                    _events.emit(HomeEvent.ShowUpdateError)
                }
        }
    }

    private suspend fun fetchHomeCatalogs(markOfflineOnFailure: Boolean) {
        val currentSeason = AnimeSeason.current()
        val seasonalResult = try {
            mediaRepository.fetchSeasonalAnime(currentSeason.year, currentSeason.season)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

        val mangaResult = try {
            mediaRepository.fetchRankings(MediaType.MANGA, POPULAR_RANKING)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

        val current = remoteState.value
        val anySuccess = seasonalResult.isSuccess || mangaResult.isSuccess
        val allFailed = seasonalResult.isFailure && mangaResult.isFailure
        val fetchedAnime = seasonalResult.getOrNull()?.takeIf { it.isNotEmpty() }
        val fetchedManga = mangaResult.getOrNull()?.takeIf { it.isNotEmpty() }

        remoteState.value = current.copy(
            seasonalAnime = fetchedAnime ?: current.seasonalAnime,
            popularManga = fetchedManga ?: current.popularManga,
            isOffline = when {
                anySuccess -> false
                markOfflineOnFailure && allFailed -> true
                else -> current.isOffline
            },
        )

        // Best-effort enrichment for non-library catalog cards on Home.
        val knownEnrichments = uiState.value.enrichmentsByKey
        fetchedAnime?.map { it.malId }
            ?.filter { (it to MediaType.ANIME) !in knownEnrichments }
            ?.distinct()
            ?.take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            ?.takeIf { it.isNotEmpty() }
            ?.let { missing ->
                viewModelScope.launch {
                    try {
                        syncCoordinator.enrichMediaIds(missing, MediaType.ANIME)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Best-effort enrichment.
                    }
                }
            }
        fetchedManga?.map { it.malId }
            ?.filter { (it to MediaType.MANGA) !in knownEnrichments }
            ?.distinct()
            ?.take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            ?.takeIf { it.isNotEmpty() }
            ?.let { missing ->
                viewModelScope.launch {
                    try {
                        syncCoordinator.enrichMediaIds(missing, MediaType.MANGA)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Best-effort enrichment.
                    }
                }
            }
    }

    private fun buildHeroItems(
        seasonalAnime: List<MediaItem>,
        libraryItems: List<LibraryItem>,
        libraryByKey: Map<Pair<Int, MediaType>, LibraryItem>,
        allEnrichments: Map<Pair<Int, MediaType>, AiringEnrichment>,
        titleLanguage: TitleLanguage,
    ): List<HeroBannerItem> {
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

        return candidates.take(MAX_HERO_ITEMS).map { media ->
            val libraryMatch = libraryByKey[media.malId to media.mediaType]
            val enrichment = libraryMatch?.enrichment ?: allEnrichments[media.malId to media.mediaType]
            val entry = libraryMatch?.entry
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
            )
        }
    }

    private fun resolveTitle(malId: Int, type: MediaType): String {
        val state = uiState.value
        val lang = state.titleLanguage
        state.continueItems.firstOrNull { it.media.malId == malId && it.media.mediaType == type }
            ?.let { return it.media.displayTitle(lang) }
        state.airingItems.firstOrNull { it.media.malId == malId && it.media.mediaType == type }
            ?.let { return it.media.displayTitle(lang) }
        state.heroItems.firstOrNull { it.malId == malId && it.mediaType == type }
            ?.let { return it.title }
        return if (type == MediaType.ANIME) "Anime #$malId" else "Manga #$malId"
    }

    private fun findMediaItem(malId: Int, type: MediaType, state: HomeUiState): MediaItem? {
        return when (type) {
            MediaType.ANIME -> state.topSeasonalItems.firstOrNull { it.malId == malId }
                ?: state.continueItems.firstOrNull { it.media.malId == malId && it.media.mediaType == type }?.media
                ?: state.airingItems.firstOrNull { it.media.malId == malId && it.media.mediaType == type }?.media
            MediaType.MANGA -> state.popularMangaItems.firstOrNull { it.malId == malId }
                ?: state.continueItems.firstOrNull { it.media.malId == malId && it.media.mediaType == type }?.media
        }
    }

    companion object {
        private const val MAX_HERO_ITEMS = 6
        private const val RAIL_LIMIT = 18
        private const val POPULAR_RANKING = "bypopularity"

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
