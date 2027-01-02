package com.quantavil.aniarc

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.quantavil.aniarc.core.data.TrackerRegistry
import com.quantavil.aniarc.core.database.AppDatabase
import com.quantavil.aniarc.core.database.MediaRepositoryImpl
import com.quantavil.aniarc.core.database.entity.MediaEntity
import com.quantavil.aniarc.core.database.entity.UserEntryEntity
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MainTab
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.SyncPartialFailureException
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerCapabilities
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import com.quantavil.aniarc.core.domain.model.capabilities
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.domain.repository.SyncScheduler
import com.quantavil.aniarc.core.domain.repository.TrackerService
import com.quantavil.aniarc.core.domain.repository.TrackerSyncProgress
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import com.quantavil.aniarc.core.security.TokenPair
import com.quantavil.aniarc.core.security.TokenReadResult
import com.quantavil.aniarc.core.security.TokenStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaRepositorySyncTest {
    private lateinit var db: AppDatabase
    private lateinit var prefs: FakePreferencesRepository
    private lateinit var scheduler: FakeSyncScheduler
    private lateinit var widgetRefresher: FakeWidgetRefresher

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        prefs = FakePreferencesRepository()
        scheduler = FakeSyncScheduler()
        widgetRefresher = FakeWidgetRefresher()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun addToLibrary_preservesExistingTrackedEntry() = runTest {
        val repo = repoWith(FakeTrackerService())
        val media = sampleMedia(42, MediaType.ANIME)
        val existing = UserEntry(
            malId = 42,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 9,
            score = 8,
            notes = "Keep me",
            startDate = "2026-01-01",
            updatedAtEpochMs = 500L,
            syncState = SyncState.SYNCED,
        )
        db.mediaDao().upsert(MediaEntity.fromDomain(media))
        db.userEntryDao().upsert(UserEntryEntity.fromDomain(existing))

        val result = repo.addToLibrary(media, ListStatus.PLANNING)
        assertTrue(result.isSuccess)
        val stored = checkNotNull(db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 42, MediaType.ANIME))
        assertEquals(ListStatus.CURRENT, stored.status)
        assertEquals(9, stored.progress)
        assertEquals(8, stored.score)
        assertEquals("Keep me", stored.notes)
        assertEquals(0, scheduler.enqueuedCount)
    }

    @Test
    fun syncWithTracker_reconcilesRemoteDeletionsAndReportsPartialFailures() = runTest {
        val tracker = FakeTrackerService(
            onPush = { _, _, entry ->
                if (entry.malId == 1) Result.success(entry) else Result.failure(RuntimeException("Offline"))
            },
            onDelete = { mediaKey, _, _, _ ->
                if (mediaKey.malIdOrNull() == 3) Result.success(Unit) else Result.failure(RuntimeException("Offline"))
            },
            remoteAnime = listOf(
                sampleMedia(1, MediaType.ANIME) to
                    UserEntry(1, MediaType.ANIME, ListStatus.CURRENT, progress = 7, syncState = SyncState.SYNCED),
                sampleMedia(2, MediaType.ANIME) to
                    UserEntry(2, MediaType.ANIME, ListStatus.CURRENT, progress = 3, syncState = SyncState.SYNCED),
                sampleMedia(5, MediaType.ANIME) to
                    UserEntry(5, MediaType.ANIME, ListStatus.CURRENT, progress = 2, syncState = SyncState.SYNCED),
            ),
            remoteManga = listOf(
                sampleMedia(4, MediaType.MANGA) to
                    UserEntry(4, MediaType.MANGA, ListStatus.PAUSED, progress = 4, syncState = SyncState.SYNCED),
            ),
        )
        val repo = repoWith(tracker)
        db.userEntryDao().upsertAll(
            listOf(
                UserEntry(
                    1,
                    MediaType.ANIME,
                    ListStatus.CURRENT,
                    progress = 7,
                    updatedAtEpochMs = 100L,
                    syncState = SyncState.PENDING_UPDATE,
                ),
                UserEntry(
                    2,
                    MediaType.ANIME,
                    ListStatus.CURRENT,
                    progress = 11,
                    updatedAtEpochMs = 101L,
                    syncState = SyncState.PENDING_UPDATE,
                ),
                UserEntry(
                    3,
                    MediaType.MANGA,
                    ListStatus.DROPPED,
                    progress = 2,
                    updatedAtEpochMs = 102L,
                    syncState = SyncState.PENDING_DELETE,
                ),
                UserEntry(
                    4,
                    MediaType.MANGA,
                    ListStatus.PAUSED,
                    progress = 4,
                    updatedAtEpochMs = 103L,
                    syncState = SyncState.PENDING_DELETE,
                ),
                UserEntry(5, MediaType.ANIME, ListStatus.PLANNING, progress = 0, updatedAtEpochMs = 50L, syncState = SyncState.SYNCED),
                // Remote-deleted SYNCED row (absent from remoteAnime) must be removed locally!
                UserEntry(99, MediaType.ANIME, ListStatus.COMPLETED, progress = 12, updatedAtEpochMs = 50L, syncState = SyncState.SYNCED),
            ).map(UserEntryEntity::fromDomain),
        )

        val result = repo.syncWithTracker()
        assertTrue(result.isFailure)
        val failure = result.exceptionOrNull() as SyncPartialFailureException
        assertEquals(1, failure.failedPushCount)
        assertEquals(1, failure.failedDeleteCount)

        assertEquals(SyncState.SYNCED, db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 1, MediaType.ANIME)?.syncState)
        assertEquals(11, db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 2, MediaType.ANIME)?.progress)
        assertEquals(
            SyncState.PENDING_UPDATE,
            db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 2, MediaType.ANIME)?.syncState,
        )
        assertNull(db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 3, MediaType.MANGA))
        assertEquals(
            SyncState.PENDING_DELETE,
            db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 4, MediaType.MANGA)?.syncState,
        )
        assertEquals(2, db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 5, MediaType.ANIME)?.progress)
        assertNull(
            "Remotely deleted SYNCED row should be removed",
            db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 99, MediaType.ANIME),
        )
        assertTrue(widgetRefresher.refreshCount > 0)
    }

    @Test
    fun restoreBackupAtomic_persistsMediaAsSyncedWithoutEnqueuingSync() = runTest {
        val repo = repoWith(FakeTrackerService())
        var prefsApplied = false
        val summary = repo.restoreBackupAtomic(
            media = listOf(sampleMedia(10, MediaType.ANIME), sampleMedia(11, MediaType.MANGA)),
            enrichments = emptyList(),
            entries = listOf(
                UserEntry(10, MediaType.ANIME, ListStatus.CURRENT, progress = 4),
                UserEntry(11, MediaType.MANGA, ListStatus.PLANNING, progress = 0),
            ),
            onBeforeApplyPreferences = { prefsApplied = true },
        ).getOrThrow()

        assertEquals(2, summary.restoredCount)
        assertEquals(0, summary.skippedCount)
        assertTrue(prefsApplied)
        assertEquals(0, scheduler.enqueuedCount)
        val library = repo.observeLibrary(null).first()
        assertEquals(2, library.size)
        assertTrue(library.all { it.entry.syncState == SyncState.SYNCED })
    }

    @Test
    fun clearProviderSession_clearsEntriesAndPreservesMediaCache() = runTest {
        val repo = repoWith(
            FakeTrackerService(
                remoteAnime = listOf(sampleMedia(1, MediaType.ANIME) to sampleEntry(1, MediaType.ANIME)),
            ),
        )
        repo.syncWithTracker().getOrThrow()
        assertTrue(db.userEntryDao().countAll() > 0)
        assertTrue(db.mediaDao().count() > 0)

        var authCleared = false
        repo.clearProviderSession(TrackerProvider.MAL) { authCleared = true }
        assertTrue(authCleared)
        assertEquals(1, scheduler.cancelledCount)
        assertEquals(0, db.userEntryDao().countAll())
        assertTrue(db.mediaDao().count() > 0)
    }

    @Test
    fun incrementProgress_rapidSameMsUpdates_doNotLetStalePushOverwriteNewerMutationVersion() = runTest {
        val firstPushStarted = CompletableDeferred<Unit>()
        val releaseFirstPush = CompletableDeferred<Unit>()
        var pushCount = 0
        val tracker = FakeTrackerService(
            onPush = { _, _, entry ->
                pushCount += 1
                if (pushCount == 1) {
                    firstPushStarted.complete(Unit)
                    releaseFirstPush.await()
                }
                Result.success(entry)
            },
        )
        val repo = repoWith(tracker)
        val media = sampleMedia(77, MediaType.ANIME)
        db.mediaDao().upsert(MediaEntity.fromDomain(media))
        db.userEntryDao().upsert(
            UserEntryEntity.fromDomain(
                UserEntry(
                    malId = 77,
                    mediaType = MediaType.ANIME,
                    status = ListStatus.CURRENT,
                    progress = 5,
                    updatedAtEpochMs = 1_000L,
                    syncState = SyncState.SYNCED,
                    mutationVersion = 1L,
                ),
            ),
        )

        val firstTap = async { repo.incrementProgress(77, MediaType.ANIME) }
        firstPushStarted.await()

        // Simulate a second local edit arriving while the first push (mutationVersion=2) is in flight,
        // even with an identical wall-clock updatedAtEpochMs.
        val firstStored = checkNotNull(db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 77, MediaType.ANIME))
        assertEquals(2L, firstStored.mutationVersion)
        db.userEntryDao().upsert(
            firstStored.copy(
                progress = 7,
                syncState = SyncState.PENDING_UPDATE,
                mutationVersion = firstStored.mutationVersion + 1L,
            ),
        )

        releaseFirstPush.complete(Unit)
        firstTap.await().getOrThrow()

        val afterStalePush = checkNotNull(db.userEntryDao().getByIdIncludingPending(TrackerProvider.MAL, 77, MediaType.ANIME))
        assertEquals(7, afterStalePush.progress)
        assertEquals(3L, afterStalePush.mutationVersion)
        assertEquals(SyncState.PENDING_UPDATE, afterStalePush.syncState)
    }

    @Test
    fun multiTracker_isolatesEntriesAndClearProviderSession() = runTest {
        val repo = repoWith(
            tracker = FakeTrackerService(provider = TrackerProvider.MAL),
            provider = TrackerProvider.MAL,
            extraServices = mapOf(
                TrackerProvider.ANILIST to FakeTrackerService(provider = TrackerProvider.ANILIST),
            ),
        )
        val media = sampleMedia(100, MediaType.ANIME)
        db.mediaDao().upsert(MediaEntity.fromDomain(media))
        val sharedMediaKey = "mal:100"
        val malEntry = UserEntry(
            malId = 100,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 3,
            score = 8,
            updatedAtEpochMs = 1_000L,
            syncState = SyncState.SYNCED,
            provider = TrackerProvider.MAL,
            mediaKey = sharedMediaKey,
        )
        val anilistEntry = UserEntry(
            malId = 100,
            mediaType = MediaType.ANIME,
            status = ListStatus.CURRENT,
            progress = 9,
            score = 9,
            scoreRaw = 85f,
            updatedAtEpochMs = 2_000L,
            syncState = SyncState.SYNCED,
            provider = TrackerProvider.ANILIST,
            remoteEntryId = "al-entry-100",
            mediaKey = sharedMediaKey,
        )
        db.userEntryDao().upsertAll(listOf(UserEntryEntity.fromDomain(malEntry), UserEntryEntity.fromDomain(anilistEntry)))

        assertEquals(2, db.userEntryDao().countAll())
        val storedMal = checkNotNull(
            db.userEntryDao().getByKeyIncludingPending(TrackerProvider.MAL, sharedMediaKey, MediaType.ANIME),
        )
        val storedAniList = checkNotNull(
            db.userEntryDao().getByKeyIncludingPending(TrackerProvider.ANILIST, sharedMediaKey, MediaType.ANIME),
        )
        assertEquals(3, storedMal.progress)
        assertEquals(9, storedAniList.progress)
        assertEquals("al-entry-100", storedAniList.remoteEntryId)

        prefs.setActiveTracker(TrackerProvider.MAL)
        val malLibrary = repo.observeLibrary(null).first()
        assertEquals(1, malLibrary.size)
        assertEquals(TrackerProvider.MAL, malLibrary.first().entry.provider)
        assertEquals(3, malLibrary.first().entry.progress)

        prefs.setActiveTracker(TrackerProvider.ANILIST)
        val anilistLibrary = repo.observeLibrary(null).first()
        assertEquals(1, anilistLibrary.size)
        assertEquals(TrackerProvider.ANILIST, anilistLibrary.first().entry.provider)
        assertEquals(9, anilistLibrary.first().entry.progress)

        var anilistAuthCleared = false
        repo.clearProviderSession(TrackerProvider.ANILIST) { anilistAuthCleared = true }
        assertTrue(anilistAuthCleared)
        assertNull(db.userEntryDao().getByKeyIncludingPending(TrackerProvider.ANILIST, sharedMediaKey, MediaType.ANIME))
        val survivingMal = checkNotNull(db.userEntryDao().getByKeyIncludingPending(TrackerProvider.MAL, sharedMediaKey, MediaType.ANIME))
        assertEquals(3, survivingMal.progress)
        assertTrue(db.mediaDao().count() > 0)
    }

    private fun repoWith(
        tracker: TrackerService,
        provider: TrackerProvider = TrackerProvider.MAL,
        extraServices: Map<TrackerProvider, TrackerService> = emptyMap(),
        authenticatedProviders: Set<TrackerProvider> = setOf(provider) + extraServices.keys,
    ): MediaRepositoryImpl {
        val services = buildMap {
            put(provider, tracker)
            putAll(extraServices)
        }
        val registry = TrackerRegistry(
            services = services,
            tokenStore = FakeTokenStore(authenticatedProviders),
        )
        return MediaRepositoryImpl(
            database = db,
            trackerRegistry = registry,
            preferencesRepository = prefs,
            syncScheduler = scheduler,
            widgetRefresher = widgetRefresher,
        )
    }

    private fun sampleMedia(malId: Int, type: MediaType) = MediaItem(
        malId = malId,
        mediaType = type,
        titleRomaji = "Sample $malId",
    )

    private fun sampleEntry(malId: Int, type: MediaType) = UserEntry(
        malId = malId,
        mediaType = type,
        status = ListStatus.CURRENT,
        progress = 1,
        updatedAtEpochMs = 1_000L,
    )

    private class FakeSyncScheduler : SyncScheduler {
        var enqueuedCount = 0
        var cancelledCount = 0
        override fun enqueuePendingSync() {
            enqueuedCount += 1
        }
        override fun cancelAllSyncWork() {
            cancelledCount += 1
        }
    }

    private class FakeWidgetRefresher : WidgetRefresher {
        var refreshCount = 0
        override suspend fun refreshContinueWidget() {
            refreshCount += 1
        }
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val flow = MutableStateFlow(AppPreferences())
        override val currentPreferences: AppPreferences get() = flow.value
        override val preferences: Flow<AppPreferences> = flow
        override suspend fun setThemeMode(mode: ThemeMode) {
            flow.value = flow.value.copy(themeMode = mode)
        }
        override suspend fun setDynamicColor(enabled: Boolean) {
            flow.value = flow.value.copy(dynamicColor = enabled)
        }
        override suspend fun setOledBlack(enabled: Boolean) {
            flow.value = flow.value.copy(oledBlack = enabled)
        }
        override suspend fun setPerTitleAccent(enabled: Boolean) {
            flow.value = flow.value.copy(perTitleAccent = enabled)
        }
        override suspend fun setTitleLanguage(language: TitleLanguage) {
            flow.value = flow.value.copy(titleLanguage = language)
        }
        override suspend fun setShowDubBadge(enabled: Boolean) {
            flow.value = flow.value.copy(showDubBadge = enabled)
        }
        override suspend fun setDubLanguage(language: DubLanguage) {
            flow.value = flow.value.copy(dubLanguage = language)
        }
        override suspend fun setDubConfidence(confidence: DubConfidence) {
            flow.value = flow.value.copy(dubConfidence = confidence)
        }
        override suspend fun setAutoStartDate(enabled: Boolean) {
            flow.value = flow.value.copy(autoStartDate = enabled)
        }
        override suspend fun setAutoComplete(enabled: Boolean) {
            flow.value = flow.value.copy(autoComplete = enabled)
        }
        override suspend fun setAiringNotifications(enabled: Boolean) {
            flow.value = flow.value.copy(airingNotifications = enabled)
        }
        override suspend fun setAllowNsfw(enabled: Boolean) {
            flow.value = flow.value.copy(allowNsfw = enabled)
        }
        override suspend fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean) {
            val updated = if (enabled) flow.value.disabledHomeSections - section.name else flow.value.disabledHomeSections + section.name
            flow.value = flow.value.copy(disabledHomeSections = updated)
        }
        override suspend fun setHomeSectionOrder(order: List<HomeSection>) {
            flow.value = flow.value.copy(homeSectionOrder = order.map { it.name })
        }
        override suspend fun resetHomeFeedSettings() {
            flow.value = flow.value.copy(
                disabledHomeSections = AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS,
                homeSectionOrder = emptyList(),
            )
        }
        override suspend fun setLastLibraryMediaType(type: MediaType) {
            flow.value = flow.value.copy(lastLibraryMediaType = type)
        }
        override suspend fun setLastActiveTab(tab: MainTab) {
            flow.value = flow.value.copy(lastActiveTab = tab)
        }
        override suspend fun setLibraryGridMode(gridMode: Boolean) {
            flow.value = flow.value.copy(libraryGridMode = gridMode)
        }
        override suspend fun setLibraryGridColumns(columns: Int) {
            flow.value = flow.value.copy(libraryGridColumns = if (columns == 2) 2 else 3)
        }
        override suspend fun setShowMalScoreBadge(enabled: Boolean) {
            flow.value = flow.value.copy(showMalScoreBadge = enabled)
        }
        override suspend fun setMalScoreBadgeCorner(corner: com.quantavil.aniarc.core.domain.model.BadgeCorner) {
            flow.value = flow.value.copy(malScoreBadgeCorner = corner)
        }
        override suspend fun setShowUserScoreBadge(enabled: Boolean) {
            flow.value = flow.value.copy(showUserScoreBadge = enabled)
        }
        override suspend fun setUserScoreBadgeCorner(corner: com.quantavil.aniarc.core.domain.model.BadgeCorner) {
            flow.value = flow.value.copy(userScoreBadgeCorner = corner)
        }
        override suspend fun setDubBadgeCorner(corner: com.quantavil.aniarc.core.domain.model.BadgeCorner) {
            flow.value = flow.value.copy(dubBadgeCorner = corner)
        }
        override suspend fun resetLibraryCardSettings() {
            flow.value = flow.value.copy(
                libraryGridColumns = AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS,
                showMalScoreBadge = true,
                malScoreBadgeCorner = com.quantavil.aniarc.core.domain.model.BadgeCorner.TOP_START,
                showUserScoreBadge = true,
                userScoreBadgeCorner = com.quantavil.aniarc.core.domain.model.BadgeCorner.TOP_END,
                showDubBadge = true,
                dubBadgeCorner = com.quantavil.aniarc.core.domain.model.BadgeCorner.BOTTOM_START,
            )
        }
        override suspend fun addRecentSearch(query: String) {}
        override suspend fun removeRecentSearch(query: String) {}
        override suspend fun clearRecentSearches() {}
        override suspend fun setAuthSession(username: String, avatarUrl: String?) {
            flow.value = flow.value.copy(isSignedIn = true, isGuestMode = false, username = username, avatarUrl = avatarUrl)
        }
        override suspend fun setGuestMode(enabled: Boolean) {
            flow.value = flow.value.copy(isGuestMode = enabled)
        }
        override suspend fun setLastSyncedEpochMs(epochMs: Long) {
            flow.value = flow.value.copy(lastSyncedEpochMs = epochMs)
        }
        override suspend fun applyBackupPreferences(imported: AppPreferences) {
            flow.value = imported
        }
        override suspend fun clearAuthSession() {
            flow.value = flow.value.copy(isSignedIn = false, isGuestMode = false, username = null, avatarUrl = null, lastSyncedEpochMs = 0L)
        }
        override suspend fun setActiveTracker(provider: TrackerProvider) {
            flow.value = flow.value.copy(activeTracker = provider)
        }
        override suspend fun setAniListAuthSession(username: String, avatarUrl: String?, scoreFormat: ScoreFormat) {
            flow.value = flow.value.copy(
                anilistSignedIn = true,
                isGuestMode = false,
                anilistUsername = username,
                anilistAvatarUrl = avatarUrl,
                anilistScoreFormat = scoreFormat,
            )
        }
        override suspend fun setAniListScoreFormat(format: ScoreFormat) {
            flow.value = flow.value.copy(anilistScoreFormat = format)
        }
        override suspend fun clearAniListAuthSession() {
            flow.value = flow.value.copy(
                anilistSignedIn = false,
                anilistUsername = null,
                anilistAvatarUrl = null,
            )
        }
    }

    private class FakeTokenStore(private val authenticatedProviders: Set<TrackerProvider>) : TokenStore {
        override suspend fun readTokens(providerId: String): TokenPair? {
            val provider = TrackerProvider.fromId(providerId) ?: return null
            if (provider !in authenticatedProviders) return null
            return TokenPair(
                accessToken = "fake-token-$providerId",
                refreshToken = if (provider.capabilities.supportsRefreshToken) "fake-refresh-$providerId" else null,
                expiresAtEpochMs = Long.MAX_VALUE,
            )
        }

        override suspend fun readTokenResult(providerId: String): TokenReadResult = readTokens(providerId)
            ?.let { TokenReadResult.Valid(it) }
            ?: TokenReadResult.Missing

        override fun observeHasTokens(providerId: String): Flow<Boolean?> {
            val provider = TrackerProvider.fromId(providerId)
            return flowOf(provider != null && provider in authenticatedProviders)
        }
    }

    private class FakeTrackerService(
        override val provider: TrackerProvider = TrackerProvider.MAL,
        override val capabilities: TrackerCapabilities = provider.capabilities,
        private val onPush: suspend (MediaKey, ExternalIds, UserEntry) -> Result<UserEntry> = { _, _, entry -> Result.success(entry) },
        private val onDelete: suspend (MediaKey, ExternalIds, String?, MediaType) -> Result<Unit> = { _, _, _, _ -> Result.success(Unit) },
        private val remoteAnime: List<Pair<MediaItem, UserEntry>> = emptyList(),
        private val remoteManga: List<Pair<MediaItem, UserEntry>> = emptyList(),
    ) : TrackerService {
        override val syncProgress: Flow<TrackerSyncProgress> = emptyFlow()

        override fun resetSyncProgress() {
            // No-op in fake tracker service.
        }

        override suspend fun fetchCurrentUser(): Result<UserProfile> = Result.success(UserProfile(1, "tester"))

        override suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>> = Result.success(
            if (type == MediaType.ANIME) remoteAnime else remoteManga,
        )

        override suspend fun pushEntryUpdate(mediaKey: MediaKey, externalIds: ExternalIds, entry: UserEntry): Result<UserEntry> =
            onPush(mediaKey, externalIds, entry)

        override suspend fun deleteEntry(
            mediaKey: MediaKey,
            externalIds: ExternalIds,
            remoteEntryId: String?,
            type: MediaType,
        ): Result<Unit> = onDelete(mediaKey, externalIds, remoteEntryId, type)

        override suspend fun searchMedia(query: String, type: MediaType, limit: Int, offset: Int): Result<List<MediaItem>> =
            Result.success(emptyList())

        override suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int): Result<List<MediaItem>> =
            Result.success(emptyList())

        override suspend fun fetchSuggestions(limit: Int): Result<List<MediaItem>> = Result.success(emptyList())

        override suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int): Result<List<MediaItem>> =
            Result.success(emptyList())

        override suspend fun fetchMediaDetail(mediaKey: MediaKey, externalIds: ExternalIds, type: MediaType): Result<MediaDetail> =
            Result.failure(UnsupportedOperationException())
    }
}
