package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.GenreMediaPage
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.availableGenreCategories
import com.quantavil.aniarc.core.domain.repository.DetailExtrasRepository
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.network.TokenBucketRateLimiter
import com.quantavil.aniarc.core.network.anilist.AniListEnrichmentClient
import com.quantavil.aniarc.core.sync.SyncCoordinator
import com.quantavil.aniarc.feature.explore.GenresViewModel
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private open class StubGenreExtrasRepository(private val genresGate: CompletableDeferred<Unit>? = null) : DetailExtrasRepository {
    val genreCalls = mutableListOf<Pair<MediaType, GenreCategory>>()
    val itemCalls = mutableListOf<Pair<MediaType, String>>()

    override suspend fun fetchReviews(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaReview>> = Result.success(emptyList())

    override suspend fun fetchCharacters(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaCharacter>> = Result.success(emptyList())

    override suspend fun fetchScoreStats(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        type: MediaType,
        forceRefresh: Boolean,
    ): Result<MediaScoreStats> = Result.failure(UnsupportedOperationException())

    override suspend fun fetchVideos(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        mediaType: MediaType,
        forceRefresh: Boolean,
    ): Result<List<MediaVideo>> = Result.success(emptyList())

    override suspend fun fetchThemes(
        mediaKey: MediaKey,
        externalIds: ExternalIds,
        mediaType: MediaType,
        forceRefresh: Boolean,
    ): Result<MediaThemeSongs> = Result.failure(UnsupportedOperationException())

    override suspend fun fetchGenres(type: MediaType, category: GenreCategory, forceRefresh: Boolean): Result<List<MediaGenre>> {
        genreCalls += type to category
        if (type == MediaType.MANGA) {
            genresGate?.await()
        }
        val suspenseId = if (type == MediaType.MANGA) 45 else 41
        return Result.success(listOf(MediaGenre(suspenseId, "Suspense", 500, category)))
    }

    override suspend fun fetchMediaByGenre(
        type: MediaType,
        genreKey: String,
        page: Int,
        orderBy: String,
        allowNsfw: Boolean,
        forceRefresh: Boolean,
    ): Result<GenreMediaPage> {
        itemCalls += type to genreKey
        return Result.success(
            GenreMediaPage(
                items = listOf(MediaItem(malId = genreKey.toIntOrNull() ?: 1, mediaType = type, titleRomaji = "Sample")),
                hasNextPage = false,
                currentPage = page,
            ),
        )
    }

    override suspend fun fetchEntityDetail(
        kind: MalEntityKind,
        malId: Int,
        fallbackName: String,
        forceRefresh: Boolean,
    ): Result<MalEntityDetail> = Result.failure(UnsupportedOperationException())
}

private class StubGenreMediaRepository : MediaRepository {
    override fun observeLibrary(type: MediaType?): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeContinueTracking(type: MediaType?, limit: Int): Flow<List<LibraryItem>> = emptyFlow()
    override fun observeUpcomingAiringCandidates(nowEpochSec: Long, horizonEpochSec: Long, limit: Int): Flow<List<LibraryItem>> =
        emptyFlow()
    override fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?> = emptyFlow()
    override fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?> = emptyFlow()
    override fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?> = emptyFlow()
    override fun observeAllEnrichmentsMap(): Flow<Map<Pair<String, MediaType>, AiringEnrichment>> = flowOf(emptyMap())
    override fun observeCachedArtworkPool(type: MediaType, limit: Int): Flow<List<MediaItem>> = flowOf(emptyList())
    override fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>> = emptyFlow()
    override fun observeAllEntriesMap(type: MediaType): Flow<Map<String, UserEntry>> = flowOf(emptyMap())
    override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
    override fun observeStats(type: MediaType?): Flow<StatsSnapshot> = flowOf(StatsSnapshot())
    override suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail> = unsupported()
    override suspend fun incrementProgress(malId: Int, type: MediaType): Result<ProgressUpdateResult> = unsupported()
    override suspend fun restoreEntry(entry: UserEntry): Result<Unit> = Result.success(Unit)
    override suspend fun saveEntry(entry: UserEntry): Result<UserEntry> = Result.success(entry)
    override suspend fun addToLibrary(media: MediaItem, status: ListStatus): Result<UserEntry> = unsupported()

    private fun <T> unsupported(): Result<T> = Result.failure(UnsupportedOperationException())
    override suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit> = Result.success(Unit)
    override suspend fun upsertMediaItems(items: List<MediaItem>) = Unit
    override suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>) = Unit
    override suspend fun getEntriesSnapshot(type: MediaType?): List<UserEntry> = emptyList()
    override suspend fun getMediaSnapshot(entries: List<UserEntry>): List<MediaItem> = emptyList()
    override suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment> = emptyList()
    override suspend fun restoreBackupAtomic(
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
        onBeforeApplyPreferences: (suspend () -> Unit)?,
    ): Result<BackupRestoreSummary> = Result.success(BackupRestoreSummary(0, 0))
    override suspend fun getMediaIdsNeedingEnrichment(type: MediaType, staleBeforeMs: Long, limit: Int): List<Int> = emptyList()
    override suspend fun getReleasingAnimeIdsNeedingAiring(staleBeforeMs: Long, limit: Int): List<Int> = emptyList()
    override suspend fun clearProviderSession(provider: TrackerProvider, clearAuthPrefs: suspend () -> Unit) = clearAuthPrefs()
    override suspend fun syncWithTracker(): Result<Unit> = Result.success(Unit)
    override suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = Result.success(emptyList())
    override suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>> = Result.success(emptyList())
}

@OptIn(ExperimentalCoroutinesApi::class)
class GenresViewModelTest {
    private fun createSyncCoordinator(mediaRepo: MediaRepository): SyncCoordinator {
        val json = Json { ignoreUnknownKeys = true }
        val mockClient = HttpClient(MockEngine { error("No network in unit test") }) {
            install(ContentNegotiation) { json(json) }
        }
        val noOpLimiter = TokenBucketRateLimiter(
            capacity = 100,
            refillWindowMs = 1_000L,
            clockMs = { 0L },
            delayFn = { },
        )
        return SyncCoordinator(
            mediaRepository = mediaRepo,
            aniListEnrichmentClient = AniListEnrichmentClient(
                httpClient = mockClient,
                rateLimiter = noOpLimiter,
                json = json,
            ),
        )
    }

    @Test
    fun onMediaTypeChange_switchesDirectoryGenresWithoutAffectingBrowseMode() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val extras = StubGenreExtrasRepository()
            val mediaRepo = StubGenreMediaRepository()
            val vm = GenresViewModel(
                detailExtrasRepository = extras,
                mediaRepository = mediaRepo,
                preferencesRepository = FakePreferencesRepository(),
                syncCoordinator = createSyncCoordinator(mediaRepo),
            )
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.initialize(MediaType.ANIME, initialGenreId = null, initialGenreName = null)
            advanceUntilIdle()
            assertEquals(listOf(MediaType.ANIME to GenreCategory.GENRES), extras.genreCalls)

            vm.onMediaTypeChange(MediaType.MANGA)
            advanceUntilIdle()
            val mangaState = vm.uiState.first { it.mediaType == MediaType.MANGA && it.genres.isNotEmpty() }
            assertEquals(MediaType.MANGA, mangaState.mediaType)
            assertEquals(45, mangaState.genres.single().id)
            assertEquals(
                listOf(MediaType.ANIME to GenreCategory.GENRES, MediaType.MANGA to GenreCategory.GENRES),
                extras.genreCalls,
            )

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onMediaTypeChange_ignoredWhileBrowsingSpecificGenre() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val extras = StubGenreExtrasRepository()
            val mediaRepo = StubGenreMediaRepository()
            val vm = GenresViewModel(
                detailExtrasRepository = extras,
                mediaRepository = mediaRepo,
                preferencesRepository = FakePreferencesRepository(),
                syncCoordinator = createSyncCoordinator(mediaRepo),
            )
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            // Enter browse mode directly for Anime Suspense (#41).
            vm.initialize(MediaType.ANIME, initialGenreId = 41, initialGenreName = "Suspense")
            advanceUntilIdle()
            assertEquals(listOf(MediaType.ANIME to "41"), extras.itemCalls)

            // Switching mediaType while a genre is active must be a no-op (never query Manga #41 = Seinen).
            vm.onMediaTypeChange(MediaType.MANGA)
            advanceUntilIdle()
            val settled = vm.uiState.first { !it.isLoadingItems }
            assertEquals(MediaType.ANIME, settled.mediaType)
            assertEquals(listOf(MediaType.ANIME to "41"), extras.itemCalls)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onMediaTypeChange_clearsStaleGenresWhileLoadingUncachedType() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val mangaGate = CompletableDeferred<Unit>()
            val extras = StubGenreExtrasRepository(genresGate = mangaGate)
            val mediaRepo = StubGenreMediaRepository()
            val vm = GenresViewModel(
                detailExtrasRepository = extras,
                mediaRepository = mediaRepo,
                preferencesRepository = FakePreferencesRepository(),
                syncCoordinator = createSyncCoordinator(mediaRepo),
            )
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.initialize(MediaType.ANIME, initialGenreId = null, initialGenreName = null)
            advanceUntilIdle()
            val animeState = vm.uiState.first { it.genres.isNotEmpty() }
            assertEquals(41, animeState.genres.single().id)

            vm.onMediaTypeChange(MediaType.MANGA)
            advanceUntilIdle()
            val loadingState = vm.uiState.first { it.mediaType == MediaType.MANGA && it.isLoadingGenres }
            assertTrue(loadingState.isLoadingGenres)
            assertTrue(loadingState.genres.isEmpty())

            mangaGate.complete(Unit)
            advanceUntilIdle()
            val mangaState = vm.uiState.first { !it.isLoadingGenres && it.genres.isNotEmpty() }
            assertFalse(mangaState.isLoadingGenres)
            assertEquals(45, mangaState.genres.single().id)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initializeWithGenreName_resolvesCorrectIdPerMediaType() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val mangaExtras = StubGenreExtrasRepository()
            val mangaMediaRepo = StubGenreMediaRepository()
            val mangaVm = GenresViewModel(
                detailExtrasRepository = mangaExtras,
                mediaRepository = mangaMediaRepo,
                preferencesRepository = FakePreferencesRepository(),
                syncCoordinator = createSyncCoordinator(mangaMediaRepo),
            )
            val mangaCollector = backgroundScope.launch { mangaVm.uiState.collect {} }

            mangaVm.initialize(MediaType.MANGA, initialGenreId = null, initialGenreName = "Suspense")
            advanceUntilIdle()
            val resolved = mangaVm.uiState.first { !it.isResolvingGenre && it.selectedGenreKey != null }
            assertFalse(resolved.isResolvingGenre)
            assertEquals("45", resolved.selectedGenreKey)
            assertEquals(listOf(MediaType.MANGA to "45"), mangaExtras.itemCalls)

            mangaCollector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun initializeWithGenreName_mapsSuspenseToThrillerWhenUnavailable() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val anilistLikeExtras = object : StubGenreExtrasRepository() {
                override suspend fun fetchGenres(
                    type: MediaType,
                    category: GenreCategory,
                    forceRefresh: Boolean,
                ): Result<List<MediaGenre>> = if (category == GenreCategory.GENRES) {
                    Result.success(
                        listOf(
                            MediaGenre(1, "Action", 0, GenreCategory.GENRES, key = "Action"),
                            MediaGenre(2, "Thriller", 0, GenreCategory.GENRES, key = "Thriller"),
                        ),
                    )
                } else {
                    Result.success(emptyList())
                }
            }
            val mediaRepo = StubGenreMediaRepository()
            val vm = GenresViewModel(
                detailExtrasRepository = anilistLikeExtras,
                mediaRepository = mediaRepo,
                preferencesRepository = FakePreferencesRepository(),
                syncCoordinator = createSyncCoordinator(mediaRepo),
            )
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.initialize(MediaType.MANGA, initialGenreId = null, initialGenreName = "Suspense")
            advanceUntilIdle()
            val resolved = vm.uiState.first { !it.isResolvingGenre && it.selectedGenreKey != null }
            assertEquals("Thriller", resolved.selectedGenreKey)
            assertEquals("Thriller", resolved.selectedGenreName)
            assertEquals(listOf(MediaType.MANGA to "Thriller"), anilistLikeExtras.itemCalls)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun availableGenreCategories_respectsProviderAndNsfw() {
        assertEquals(
            listOf(GenreCategory.GENRES, GenreCategory.THEMES, GenreCategory.DEMOGRAPHICS, GenreCategory.EXPLICIT),
            availableGenreCategories(TrackerProvider.MAL, allowNsfw = true),
        )
        assertEquals(
            listOf(GenreCategory.GENRES, GenreCategory.THEMES, GenreCategory.DEMOGRAPHICS),
            availableGenreCategories(TrackerProvider.MAL, allowNsfw = false),
        )
        assertEquals(
            listOf(GenreCategory.GENRES, GenreCategory.TAGS, GenreCategory.EXPLICIT),
            availableGenreCategories(TrackerProvider.ANILIST, allowNsfw = true),
        )
        assertEquals(
            listOf(GenreCategory.GENRES, GenreCategory.TAGS),
            availableGenreCategories(TrackerProvider.ANILIST, allowNsfw = false),
        )
    }

    @Test
    fun aniListMode_resolvesSuspenseDirectlyWithoutFetchingGenres() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val extras = StubGenreExtrasRepository()
            val mediaRepo = StubGenreMediaRepository()
            val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.ANILIST, allowNsfw = true))
            val vm = GenresViewModel(
                detailExtrasRepository = extras,
                mediaRepository = mediaRepo,
                preferencesRepository = prefs,
                syncCoordinator = createSyncCoordinator(mediaRepo),
            )
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.initialize(MediaType.MANGA, initialGenreId = null, initialGenreName = "Suspense")
            advanceUntilIdle()
            val resolved = vm.uiState.first { !it.isResolvingGenre && it.selectedGenreKey != null }
            assertEquals("Thriller", resolved.selectedGenreKey)
            assertEquals("Thriller", resolved.selectedGenreName)
            assertTrue(extras.genreCalls.isEmpty())
            assertEquals(listOf(MediaType.MANGA to "Thriller"), extras.itemCalls)

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun aniListMode_exposesTagsAndIgnoresThemesCategory() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val extras = StubGenreExtrasRepository()
            val mediaRepo = StubGenreMediaRepository()
            val prefs = FakePreferencesRepository(AppPreferences(activeTracker = TrackerProvider.ANILIST, allowNsfw = true))
            val vm = GenresViewModel(
                detailExtrasRepository = extras,
                mediaRepository = mediaRepo,
                preferencesRepository = prefs,
                syncCoordinator = createSyncCoordinator(mediaRepo),
            )
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.initialize(MediaType.ANIME, initialGenreId = null, initialGenreName = null)
            advanceUntilIdle()
            val initial = vm.uiState.first { it.activeTracker == TrackerProvider.ANILIST }
            assertEquals(
                listOf(GenreCategory.GENRES, GenreCategory.TAGS, GenreCategory.EXPLICIT),
                initial.availableCategories,
            )

            vm.onCategoryChange(GenreCategory.THEMES)
            advanceUntilIdle()
            assertEquals(GenreCategory.GENRES, vm.uiState.value.selectedCategory)

            vm.onCategoryChange(GenreCategory.TAGS)
            advanceUntilIdle()
            val tagsState = vm.uiState.first { it.selectedCategory == GenreCategory.TAGS }
            assertEquals(GenreCategory.TAGS, tagsState.selectedCategory)
            assertTrue(extras.genreCalls.contains(MediaType.ANIME to GenreCategory.TAGS))

            collector.cancel()
            advanceTimeBy(5_100L)
            advanceUntilIdle()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
