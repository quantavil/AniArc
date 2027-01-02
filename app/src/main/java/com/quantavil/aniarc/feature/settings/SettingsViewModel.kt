package com.quantavil.aniarc.feature.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.ImageLoader
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.data.SessionRecoveryManager
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.github.ReleaseInfo
import com.quantavil.aniarc.core.network.github.ReleaseUpdaterClient
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.sync.AiringNotificationWorker
import com.quantavil.aniarc.core.sync.SyncCoordinator
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import com.quantavil.aniarc.widget.GlanceWidgetRefresher
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val pendingSyncCount: Int = 0,
    val failedSyncCount: Int = 0,
    val isSyncing: Boolean = false,
    val isRefreshingEnrichment: Boolean = false,
    val isConnectingMal: Boolean = false,
    val isMalClientIdConfigured: Boolean = BuildConfig.MAL_CLIENT_ID.isNotBlank(),
    val isConnectingAniList: Boolean = false,
    val isAniListClientIdConfigured: Boolean = BuildConfig.ANILIST_CLIENT_ID.isNotBlank(),
    val imageCacheSizeBytes: Long = 0L,
    val latestRelease: ReleaseInfo? = null,
    val updateAvailable: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val statusMessage: String? = null,
    val showSignOutDialog: Boolean = false,
    val pendingDisconnectProvider: TrackerProvider? = null,
)

sealed interface SettingsEvent {
    data object SignedOut : SettingsEvent
    data object ShowReleaseDialog : SettingsEvent
}

private data class SettingsTransientState(
    val isSyncing: Boolean = false,
    val isRefreshingEnrichment: Boolean = false,
    val isConnectingMal: Boolean = false,
    val isConnectingAniList: Boolean = false,
    val imageCacheSizeBytes: Long = 0L,
    val latestRelease: ReleaseInfo? = null,
    val updateAvailable: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val statusMessage: String? = null,
    val showSignOutDialog: Boolean = false,
    val pendingDisconnectProvider: TrackerProvider? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val mediaRepository: MediaRepository,
    private val syncCoordinator: SyncCoordinator,
    private val workManagerSyncScheduler: WorkManagerSyncScheduler,
    private val sessionRecoveryManager: SessionRecoveryManager,
    private val widgetRefresher: GlanceWidgetRefresher,
    private val malAuthManager: MalAuthManager,
    private val aniListAuthManager: AniListAuthManager,
    private val trackerAuthHandler: SettingsTrackerAuthHandler,
    private val releaseUpdaterClient: ReleaseUpdaterClient,
    private val backupManager: BackupManager,
    private val imageLoader: ImageLoader,
) : ViewModel() {

    private val transientState = MutableStateFlow(SettingsTransientState())
    private val isBackupInFlight = AtomicBoolean(false)

    private val eventChannel = Channel<SettingsEvent>(Channel.BUFFERED)
    val events: Flow<SettingsEvent> = eventChannel.receiveAsFlow()

    private val initialPrefs = preferencesRepository.currentPreferences

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        mediaRepository.observePendingSyncCount(),
        mediaRepository.observeFailedSyncCount(),
        transientState,
    ) { prefs, pendingCount, failedCount, transient ->
        SettingsUiState(
            preferences = prefs,
            pendingSyncCount = pendingCount,
            failedSyncCount = failedCount,
            isSyncing = transient.isSyncing,
            isRefreshingEnrichment = transient.isRefreshingEnrichment,
            isConnectingMal = transient.isConnectingMal,
            isMalClientIdConfigured = malAuthManager.isClientIdConfigured,
            isConnectingAniList = transient.isConnectingAniList,
            isAniListClientIdConfigured = aniListAuthManager.isClientIdConfigured,
            imageCacheSizeBytes = transient.imageCacheSizeBytes,
            latestRelease = transient.latestRelease,
            updateAvailable = transient.updateAvailable,
            isCheckingUpdate = transient.isCheckingUpdate,
            statusMessage = transient.statusMessage,
            showSignOutDialog = transient.showSignOutDialog,
            pendingDisconnectProvider = transient.pendingDisconnectProvider,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            preferences = initialPrefs ?: AppPreferences(),
            isMalClientIdConfigured = malAuthManager.isClientIdConfigured,
            isAniListClientIdConfigured = aniListAuthManager.isClientIdConfigured,
        ),
    )

    init {
        refreshImageCacheSize()
        observeMalCallbacks()
        observeAniListCallbacks()
    }

    private fun observeMalCallbacks() {
        viewModelScope.launch {
            malAuthManager.pendingCallbackUri
                .filterNotNull()
                .collect {
                    val uri = malAuthManager.consumePendingCallbackUri() ?: return@collect
                    handleMalCallbackUri(uri)
                }
        }
    }

    fun startMalLogin(context: Context) {
        if (transientState.value.isConnectingMal || !malAuthManager.isClientIdConfigured) return
        viewModelScope.launch {
            trackerAuthHandler.launchMalLogin(context)?.let { message ->
                transientState.update { it.copy(statusMessage = message) }
            }
        }
    }

    private suspend fun handleMalCallbackUri(uri: Uri) {
        if (transientState.value.isConnectingMal) return
        transientState.update { it.copy(isConnectingMal = true) }
        try {
            trackerAuthHandler.completeMalCallback(context, uri)?.let { message ->
                transientState.update { it.copy(statusMessage = message) }
            }
        } finally {
            transientState.update { it.copy(isConnectingMal = false) }
        }
    }

    fun requestDisconnect(provider: TrackerProvider) {
        transientState.update { it.copy(pendingDisconnectProvider = provider) }
    }

    fun dismissDisconnectDialog() {
        transientState.update { it.copy(pendingDisconnectProvider = null) }
    }

    fun confirmDisconnect() {
        val provider = transientState.value.pendingDisconnectProvider ?: return
        transientState.update { it.copy(pendingDisconnectProvider = null) }
        when (provider) {
            TrackerProvider.MAL -> disconnectMal()
            TrackerProvider.ANILIST -> disconnectAniList()
        }
    }

    fun disconnectMal() {
        viewModelScope.launch {
            sessionRecoveryManager.clearProviderSession(TrackerProvider.MAL)
            transientState.update {
                it.copy(statusMessage = context.getString(R.string.settings_msg_mal_disconnected))
            }
        }
    }

    private fun observeAniListCallbacks() {
        viewModelScope.launch {
            aniListAuthManager.pendingCallbackUri
                .filterNotNull()
                .collect {
                    val uri = aniListAuthManager.consumePendingCallbackUri() ?: return@collect
                    handleAniListCallbackUri(uri)
                }
        }
    }

    fun startAniListLogin(context: Context) {
        if (transientState.value.isConnectingAniList || !aniListAuthManager.isClientIdConfigured) return
        viewModelScope.launch {
            trackerAuthHandler.launchAniListLogin(context)?.let { message ->
                transientState.update { it.copy(statusMessage = message) }
            }
        }
    }

    private suspend fun handleAniListCallbackUri(uri: Uri) {
        if (transientState.value.isConnectingAniList) return
        transientState.update { it.copy(isConnectingAniList = true) }
        try {
            trackerAuthHandler.completeAniListCallback(context, uri)?.let { message ->
                transientState.update { it.copy(statusMessage = message) }
            }
        } finally {
            transientState.update { it.copy(isConnectingAniList = false) }
        }
    }

    fun disconnectAniList() {
        viewModelScope.launch {
            sessionRecoveryManager.clearProviderSession(TrackerProvider.ANILIST)
            transientState.update {
                it.copy(statusMessage = context.getString(R.string.settings_msg_anilist_disconnected))
            }
        }
    }

    fun setActiveTracker(provider: TrackerProvider) {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            val isProviderSignedIn = when (provider) {
                TrackerProvider.MAL -> prefs.isSignedIn
                TrackerProvider.ANILIST -> prefs.anilistSignedIn
            }
            if (!isProviderSignedIn && prefs.hasAnySignedInTracker) return@launch
            preferencesRepository.setActiveTracker(provider)
            widgetRefresher.refreshContinueWidget()
            if (!isProviderSignedIn) return@launch
            workManagerSyncScheduler.enqueuePendingSync()
            runCatchingNonCancel {
                mediaRepository.syncWithTracker(provider)
            }.onFailure { error ->
                Timber.w(error, "Sync after switching active tracker to %s failed", provider)
            }
        }
    }

    fun setAniListScoreFormat(format: ScoreFormat) {
        viewModelScope.launch {
            preferencesRepository.setAniListScoreFormat(format)
        }
    }

    fun syncNow() {
        if (transientState.value.isSyncing) return
        viewModelScope.launch {
            transientState.update { it.copy(isSyncing = true) }
            try {
                syncCoordinator.drainAndSync()
                    .onSuccess {
                        transientState.update {
                            it.copy(statusMessage = context.getString(R.string.settings_msg_synced))
                        }
                    }
                    .onFailure { error ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.getString(
                                    R.string.settings_msg_sync_failed,
                                    error.message ?: error.javaClass.simpleName,
                                ),
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                transientState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun retryFailedSync() {
        if (transientState.value.isSyncing) return
        viewModelScope.launch {
            transientState.update { it.copy(isSyncing = true) }
            val outcome = runCatchingNonCancel {
                mediaRepository.retryFailedEntries().getOrThrow()
            }
            outcome
                .onSuccess { count ->
                    transientState.update {
                        it.copy(
                            statusMessage = if (count > 0) {
                                context.resources.getQuantityString(
                                    R.plurals.settings_msg_retry_queued,
                                    count,
                                    count,
                                )
                            } else {
                                context.getString(R.string.settings_msg_synced)
                            },
                        )
                    }
                }
                .onFailure { error ->
                    transientState.update {
                        it.copy(
                            statusMessage = context.getString(
                                R.string.settings_msg_sync_failed,
                                error.message ?: error.javaClass.simpleName,
                            ),
                        )
                    }
                }
            transientState.update { state -> state.copy(isSyncing = false) }
        }
    }

    fun refreshEnrichment() {
        if (transientState.value.isRefreshingEnrichment) return
        viewModelScope.launch {
            transientState.update { it.copy(isRefreshingEnrichment = true) }
            try {
                syncCoordinator.refreshEnrichment(force = true)
                    .onSuccess { count ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.resources.getQuantityString(
                                    R.plurals.settings_msg_enrichment_done,
                                    count,
                                    count,
                                ),
                            )
                        }
                    }
                    .onFailure { error ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.getString(
                                    R.string.settings_msg_enrichment_failed,
                                    error.message ?: error.javaClass.simpleName,
                                ),
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                transientState.update { it.copy(isRefreshingEnrichment = false) }
            }
        }
    }

    fun clearImageCache() {
        viewModelScope.launch {
            val remainingBytes = withContext(Dispatchers.IO) {
                imageLoader.diskCache?.clear()
                imageLoader.memoryCache?.clear()
                imageLoader.diskCache?.size ?: 0L
            }
            transientState.update {
                it.copy(
                    imageCacheSizeBytes = remainingBytes,
                    statusMessage = context.getString(R.string.settings_msg_cache_cleared),
                )
            }
        }
    }

    fun requestSignOut() {
        transientState.update { it.copy(showSignOutDialog = true) }
    }

    fun dismissSignOutDialog() {
        transientState.update { it.copy(showSignOutDialog = false) }
    }

    fun confirmSignOut() {
        viewModelScope.launch {
            transientState.update { it.copy(showSignOutDialog = false) }
            val prefs = preferencesRepository.preferences.first()
            val providerToSignOut = when {
                prefs.activeTracker == TrackerProvider.ANILIST && prefs.anilistSignedIn -> TrackerProvider.ANILIST
                prefs.isSignedIn -> TrackerProvider.MAL
                prefs.anilistSignedIn -> TrackerProvider.ANILIST
                else -> null
            }
            if (providerToSignOut == null) {
                preferencesRepository.setGuestMode(false)
                AiringNotificationWorker.clearAlertState(context)
                NotificationManagerCompat.from(context).cancelAll()
                eventChannel.send(SettingsEvent.SignedOut)
                return@launch
            }
            val remainingProvider = when (providerToSignOut) {
                TrackerProvider.MAL -> TrackerProvider.ANILIST.takeIf { prefs.anilistSignedIn }
                TrackerProvider.ANILIST -> TrackerProvider.MAL.takeIf { prefs.isSignedIn }
            }
            val clearAuth: suspend () -> Unit = {
                when (providerToSignOut) {
                    TrackerProvider.MAL -> {
                        malAuthManager.clearSession()
                        preferencesRepository.clearAuthSession()
                    }

                    TrackerProvider.ANILIST -> {
                        aniListAuthManager.signOut()
                        preferencesRepository.clearAniListAuthSession()
                    }
                }
                if (remainingProvider != null && prefs.activeTracker == providerToSignOut) {
                    preferencesRepository.setActiveTracker(remainingProvider)
                }
            }
            runCatchingNonCancel {
                mediaRepository.clearProviderSession(providerToSignOut, clearAuth)
            }.onFailure { e ->
                Timber.w(e, "Database cleanup failed during sign-out; clearing session prefs")
                runCatchingNonCancel { clearAuth() }
            }
            if (remainingProvider == null) {
                AiringNotificationWorker.clearAlertState(context)
                NotificationManagerCompat.from(context).cancelAll()
                eventChannel.send(SettingsEvent.SignedOut)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDynamicColor(enabled) }
    }

    fun setOledBlack(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setOledBlack(enabled) }
    }

    fun setPerTitleAccent(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setPerTitleAccent(enabled) }
    }

    fun setTitleLanguage(language: TitleLanguage) {
        viewModelScope.launch { preferencesRepository.setTitleLanguage(language) }
    }

    fun setShowDubBadge(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setShowDubBadge(enabled) }
    }

    fun setDubLanguage(language: DubLanguage) {
        viewModelScope.launch { preferencesRepository.setDubLanguage(language) }
    }

    fun setDubConfidence(confidence: DubConfidence) {
        viewModelScope.launch { preferencesRepository.setDubConfidence(confidence) }
    }

    fun setAutoStartDate(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoStartDate(enabled) }
    }

    fun setAutoComplete(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoComplete(enabled) }
    }

    fun setAiringNotifications(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAiringNotifications(enabled)
            workManagerSyncScheduler.scheduleAiringNotifications(enabled)
        }
    }

    fun setAllowNsfw(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAllowNsfw(enabled) }
    }

    fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHomeSectionEnabled(section, enabled)
        }
    }

    fun setHomeSectionOrder(order: List<HomeSection>) {
        viewModelScope.launch {
            preferencesRepository.setHomeSectionOrder(order)
        }
    }

    fun setHomeSectionOrderAndEnabled(order: List<HomeSection>, section: HomeSection, enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHomeSectionOrderAndEnabled(order, section, enabled)
        }
    }

    fun setLibraryGridColumns(columns: Int) {
        viewModelScope.launch {
            preferencesRepository.setLibraryGridColumns(columns)
        }
    }

    fun setShowMalScoreBadge(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowMalScoreBadge(enabled)
        }
    }

    fun setMalScoreBadgeCorner(corner: BadgeCorner) {
        viewModelScope.launch {
            preferencesRepository.setMalScoreBadgeCorner(corner)
        }
    }

    fun setShowUserScoreBadge(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowUserScoreBadge(enabled)
        }
    }

    fun setUserScoreBadgeCorner(corner: BadgeCorner) {
        viewModelScope.launch {
            preferencesRepository.setUserScoreBadgeCorner(corner)
        }
    }

    fun setDubBadgeCorner(corner: BadgeCorner) {
        viewModelScope.launch {
            preferencesRepository.setDubBadgeCorner(corner)
        }
    }

    fun resetLibraryCardSettings() {
        viewModelScope.launch {
            preferencesRepository.resetLibraryCardSettings()
            transientState.update {
                it.copy(statusMessage = context.getString(R.string.settings_library_cards_reset_done))
            }
        }
    }

    fun resetHomeFeedSettings() {
        viewModelScope.launch {
            preferencesRepository.resetHomeFeedSettings()
            transientState.update {
                it.copy(statusMessage = context.getString(R.string.settings_home_reset_done))
            }
        }
    }

    fun checkForUpdates() {
        if (transientState.value.isCheckingUpdate) return
        viewModelScope.launch {
            transientState.update { it.copy(isCheckingUpdate = true) }
            try {
                releaseUpdaterClient.fetchLatestRelease()
                    .onSuccess { release ->
                        val isNewer = ReleaseUpdaterClient.isNewerVersion(
                            current = BuildConfig.VERSION_NAME,
                            latest = release.tagName,
                        )
                        transientState.update {
                            it.copy(
                                latestRelease = release,
                                updateAvailable = isNewer,
                            )
                        }
                        eventChannel.send(SettingsEvent.ShowReleaseDialog)
                    }
                    .onFailure { error ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.getString(
                                    R.string.settings_msg_update_failed,
                                    error.message ?: error.javaClass.simpleName,
                                ),
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                transientState.update { it.copy(isCheckingUpdate = false) }
            }
        }
    }

    fun exportBackup(uri: Uri) {
        if (!isBackupInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val prefs = preferencesRepository.preferences.first()
                val entries = mediaRepository.getAllEntriesSnapshot()
                val media = mediaRepository.getMediaSnapshot(entries)
                val enrichments = mediaRepository.getEnrichmentsSnapshot(entries)
                backupManager.exportToUri(uri, prefs, media, enrichments, entries)
                    .onSuccess { count ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.resources.getQuantityString(
                                    R.plurals.settings_msg_backup_exported,
                                    count,
                                    count,
                                ),
                            )
                        }
                    }
                    .onFailure { error ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.getString(
                                    R.string.settings_msg_backup_failed,
                                    error.message ?: error.javaClass.simpleName,
                                ),
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                isBackupInFlight.set(false)
            }
        }
    }

    fun importBackup(uri: Uri) {
        if (!isBackupInFlight.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val currentPrefs = preferencesRepository.preferences.first()
                backupManager.importFromUri(uri, currentPrefs)
                    .onSuccess { payload ->
                        val restoreResult = mediaRepository.restoreBackupAtomic(
                            media = payload.media,
                            enrichments = payload.enrichments,
                            entries = payload.entries,
                            onBeforeApplyPreferences = payload.preferences?.let { imported ->
                                {
                                    preferencesRepository.applyBackupPreferences(imported)
                                    workManagerSyncScheduler.scheduleAiringNotifications(imported.airingNotifications)
                                }
                            },
                        )
                        restoreResult
                            .onSuccess { summary ->
                                val message = if (summary.skippedCount > 0) {
                                    context.resources.getQuantityString(
                                        R.plurals.settings_msg_backup_imported_partial,
                                        summary.restoredCount,
                                        summary.restoredCount,
                                        summary.skippedCount,
                                    )
                                } else {
                                    context.resources.getQuantityString(
                                        R.plurals.settings_msg_backup_imported,
                                        summary.restoredCount,
                                        summary.restoredCount,
                                    )
                                }
                                transientState.update { it.copy(statusMessage = message) }
                            }
                            .onFailure { error ->
                                transientState.update {
                                    it.copy(
                                        statusMessage = context.getString(
                                            R.string.settings_msg_backup_failed,
                                            error.message ?: error.javaClass.simpleName,
                                        ),
                                    )
                                }
                            }
                    }
                    .onFailure { error ->
                        transientState.update {
                            it.copy(
                                statusMessage = context.getString(
                                    R.string.settings_msg_backup_failed,
                                    error.message ?: error.javaClass.simpleName,
                                ),
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                isBackupInFlight.set(false)
            }
        }
    }

    fun clearStatusMessage() {
        transientState.update { it.copy(statusMessage = null) }
    }

    fun refreshImageCacheSize() {
        viewModelScope.launch {
            val size = withContext(Dispatchers.IO) {
                imageLoader.diskCache?.size ?: 0L
            }
            transientState.update { it.copy(imageCacheSizeBytes = size) }
        }
    }
}
