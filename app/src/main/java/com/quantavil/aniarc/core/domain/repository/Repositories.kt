package com.quantavil.aniarc.core.domain.repository

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BackupRestoreSummary
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MainTab
import com.quantavil.aniarc.core.domain.model.MediaDetail
import com.quantavil.aniarc.core.domain.model.MediaDetailLoadResult
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.ProgressUpdateResult
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.StatsSnapshot
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface TrackerRepository {
    val providerId: String
    suspend fun fetchCurrentUser(): Result<UserProfile>
    suspend fun syncFullUserList(type: MediaType): Result<List<Pair<MediaItem, UserEntry>>>
    suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry>
    suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit>
    suspend fun searchMedia(query: String, type: MediaType, limit: Int = 25, offset: Int = 0): Result<List<MediaItem>>
    suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int = 50): Result<List<MediaItem>>
    suspend fun fetchSuggestions(limit: Int = 20): Result<List<MediaItem>>
    suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int = 30): Result<List<MediaItem>>
    suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail>
}

interface MediaRepository {
    fun observeLibrary(type: MediaType? = null): Flow<List<LibraryItem>>
    fun observeContinueTracking(type: MediaType? = null, limit: Int = 20): Flow<List<LibraryItem>>
    fun observeUpcomingAiringCandidates(nowEpochSec: Long, horizonEpochSec: Long, limit: Int = 50): Flow<List<LibraryItem>>
    fun observeEntry(malId: Int, type: MediaType): Flow<UserEntry?>
    fun observeEntryByKey(mediaKey: String, type: MediaType): Flow<UserEntry?> {
        val malId = mediaKey.removePrefix("mal:").toIntOrNull() ?: 0
        return observeEntry(malId, type)
    }
    fun observeMediaItem(malId: Int, type: MediaType): Flow<MediaItem?>
    fun observeMediaItemByKey(mediaKey: String, type: MediaType): Flow<MediaItem?> {
        val malId = mediaKey.removePrefix("mal:").toIntOrNull() ?: 0
        return observeMediaItem(malId, type)
    }
    fun observeEnrichment(malId: Int, type: MediaType): Flow<AiringEnrichment?>
    fun observeEnrichmentByKey(mediaKey: String, type: MediaType): Flow<AiringEnrichment?> {
        val malId = mediaKey.removePrefix("mal:").toIntOrNull() ?: 0
        return observeEnrichment(malId, type)
    }
    fun observeAllEnrichmentsMap(): Flow<Map<Pair<String, MediaType>, AiringEnrichment>>
    fun observeCachedArtworkPool(type: MediaType, limit: Int = 800): Flow<List<MediaItem>>
    fun observeRelations(malId: Int, type: MediaType): Flow<List<MediaRelation>>
    fun observeRelationsByKey(mediaKey: String, type: MediaType): Flow<List<MediaRelation>> {
        val malId = mediaKey.removePrefix("mal:").toIntOrNull() ?: 0
        return observeRelations(malId, type)
    }
    fun observeAllEntriesMap(type: MediaType): Flow<Map<String, UserEntry>>
    fun observePendingSyncCount(): Flow<Int>
    fun observeFailedSyncCount(): Flow<Int> = flowOf(0)
    suspend fun retryFailedEntries(): Result<Int> = Result.success(0)
    fun observeStats(type: MediaType?): Flow<StatsSnapshot>

    suspend fun getMediaDetail(malId: Int, type: MediaType): Result<MediaDetail>
    suspend fun getMediaDetailByKey(mediaKey: String, externalIds: ExternalIds, type: MediaType): Result<MediaDetail> =
        getMediaDetail(externalIds.malId ?: 0, type)
    suspend fun getMediaDetailResultByKey(mediaKey: String, externalIds: ExternalIds, type: MediaType): Result<MediaDetailLoadResult> =
        getMediaDetailByKey(mediaKey, externalIds, type).map { detail ->
            MediaDetailLoadResult(detail = detail)
        }
    suspend fun incrementProgress(malId: Int, type: MediaType): Result<ProgressUpdateResult>
    suspend fun incrementProgressByKey(mediaKey: String, type: MediaType): Result<ProgressUpdateResult> {
        val malId = mediaKey.removePrefix("mal:").toIntOrNull() ?: 0
        return incrementProgress(malId, type)
    }
    suspend fun incrementProgressByKey(mediaKey: String, type: MediaType, provider: TrackerProvider?): Result<ProgressUpdateResult> =
        incrementProgressByKey(mediaKey, type)
    suspend fun restoreEntry(entry: UserEntry): Result<Unit>
    suspend fun saveEntry(entry: UserEntry): Result<UserEntry>
    suspend fun addToLibrary(media: MediaItem, status: ListStatus = ListStatus.PLANNING): Result<UserEntry>
    suspend fun markForDeletion(malId: Int, type: MediaType): Result<Unit>
    suspend fun markForDeletionByKey(mediaKey: String, type: MediaType): Result<Unit> {
        val malId = mediaKey.removePrefix("mal:").toIntOrNull() ?: 0
        return markForDeletion(malId, type)
    }
    suspend fun upsertMediaItems(items: List<MediaItem>)
    suspend fun upsertEnrichments(enrichments: List<AiringEnrichment>)
    suspend fun getEntriesSnapshot(type: MediaType? = null): List<UserEntry>
    suspend fun getAllEntriesSnapshot(): List<UserEntry> = getEntriesSnapshot(null)
    suspend fun getMediaSnapshot(entries: List<UserEntry>): List<MediaItem>
    suspend fun getEnrichmentsSnapshot(entries: List<UserEntry>): List<AiringEnrichment>
    suspend fun restoreBackupAtomic(
        media: List<MediaItem>,
        enrichments: List<AiringEnrichment>,
        entries: List<UserEntry>,
        onBeforeApplyPreferences: (suspend () -> Unit)? = null,
    ): Result<BackupRestoreSummary>
    suspend fun getMediaIdsNeedingEnrichment(type: MediaType, staleBeforeMs: Long, limit: Int = 50): List<Int>
    suspend fun getReleasingAnimeIdsNeedingAiring(staleBeforeMs: Long, limit: Int = 50): List<Int>
    suspend fun clearProviderSession(provider: TrackerProvider, clearAuthPrefs: suspend () -> Unit)
    suspend fun syncWithTracker(): Result<Unit>
    suspend fun syncWithTracker(provider: TrackerProvider): Result<Unit> = syncWithTracker()
    suspend fun searchMedia(query: String, type: MediaType): Result<List<MediaItem>>
    suspend fun fetchSeasonalAnime(year: Int, season: String): Result<List<MediaItem>>
    suspend fun fetchSuggestions(limit: Int = 20): Result<List<MediaItem>>
    suspend fun fetchRankings(type: MediaType, rankingType: String): Result<List<MediaItem>>
    suspend fun fetchHomeCatalogBatch(groups: Set<HomeCatalogKey>, year: Int, season: String, limit: Int = 20): HomeCatalogBatchResponse? =
        null
    suspend fun loadHomeFeedCache(provider: TrackerProvider): Map<HomeCatalogKey, CachedHomeRail> = emptyMap()
    suspend fun saveHomeFeedCache(
        provider: TrackerProvider,
        group: HomeCatalogKey,
        items: List<MediaItem> = emptyList(),
        newsItems: List<NewsArticle> = emptyList(),
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ) = Unit
}

data class CachedHomeRail(
    val items: List<MediaItem> = emptyList(),
    val newsItems: List<NewsArticle> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
)

interface PreferencesRepository {
    val currentPreferences: AppPreferences?
    val preferences: Flow<AppPreferences>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setOledBlack(enabled: Boolean)
    suspend fun setPerTitleAccent(enabled: Boolean)
    suspend fun setTitleLanguage(language: TitleLanguage)
    suspend fun setShowDubBadge(enabled: Boolean)
    suspend fun setDubLanguage(language: DubLanguage)
    suspend fun setDubConfidence(confidence: DubConfidence)
    suspend fun setAutoStartDate(enabled: Boolean)
    suspend fun setAutoComplete(enabled: Boolean)
    suspend fun setAiringNotifications(enabled: Boolean)
    suspend fun setAllowNsfw(enabled: Boolean)
    suspend fun setLastActiveTab(tab: MainTab)
    suspend fun setLastLibraryMediaType(type: MediaType)
    suspend fun setLibraryGridMode(gridMode: Boolean)
    suspend fun setLibraryGridColumns(columns: Int)
    suspend fun setShowMalScoreBadge(enabled: Boolean)
    suspend fun setMalScoreBadgeCorner(corner: BadgeCorner)
    suspend fun setShowUserScoreBadge(enabled: Boolean)
    suspend fun setUserScoreBadgeCorner(corner: BadgeCorner)
    suspend fun setDubBadgeCorner(corner: BadgeCorner)
    suspend fun resetLibraryCardSettings()
    suspend fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean)
    suspend fun setHomeSectionOrder(order: List<HomeSection>)
    suspend fun setHomeSectionOrderAndEnabled(order: List<HomeSection>, section: HomeSection, enabled: Boolean) {
        setHomeSectionOrder(order)
        setHomeSectionEnabled(section, enabled)
    }
    suspend fun resetHomeFeedSettings()
    suspend fun addRecentSearch(query: String)
    suspend fun removeRecentSearch(query: String)
    suspend fun clearRecentSearches()
    suspend fun setAuthSession(username: String, avatarUrl: String?)
    suspend fun setGuestMode(enabled: Boolean)
    suspend fun setLastSyncedEpochMs(epochMs: Long)
    suspend fun applyBackupPreferences(imported: AppPreferences)
    suspend fun clearAuthSession()
    suspend fun setActiveTracker(provider: TrackerProvider)
    suspend fun setAniListAuthSession(username: String, avatarUrl: String?, scoreFormat: ScoreFormat)
    suspend fun setAniListScoreFormat(format: ScoreFormat)
    suspend fun clearAniListAuthSession()
}

interface SyncScheduler {
    fun enqueuePendingSync()
    fun cancelAllSyncWork()
}

interface WidgetRefresher {
    suspend fun refreshContinueWidget()
}
