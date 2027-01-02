package com.quantavil.aniarc

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.quantavil.aniarc.core.data.SessionRecoveryManager
import com.quantavil.aniarc.core.di.ApplicationScope
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.network.anilist.AniListAuthManager
import com.quantavil.aniarc.core.network.mal.MalAuthManager
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class AniArcApp :
    Application(),
    Configuration.Provider,
    SingletonImageLoader.Factory {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var imageLoader: Lazy<ImageLoader>

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var workManagerSyncScheduler: WorkManagerSyncScheduler

    @Inject
    lateinit var malAuthManager: MalAuthManager

    @Inject
    lateinit var aniListAuthManager: AniListAuthManager

    @Inject
    lateinit var sessionRecoveryManager: SessionRecoveryManager

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        appScope.launch {
            preferencesRepository.preferences
                .map { prefs -> prefs.airingNotifications to prefs.hasAnySignedInTracker }
                .distinctUntilChanged()
                .collect { (airingNotifications, isSignedIn) ->
                    workManagerSyncScheduler.scheduleAiringNotifications(airingNotifications)
                    workManagerSyncScheduler.schedulePeriodicSync(isSignedIn)
                }
        }
        appScope.launch {
            combine(
                preferencesRepository.preferences,
                malAuthManager.observeHasTokens().distinctUntilChanged(),
            ) { prefs, hasTokens -> prefs to hasTokens }
                .distinctUntilChanged()
                .collect { (prefs, hasTokens) ->
                    if (prefs.isSignedIn && hasTokens == false) {
                        sessionRecoveryManager.clearProviderSession(TrackerProvider.MAL)
                    }
                }
        }
        appScope.launch {
            combine(
                preferencesRepository.preferences,
                aniListAuthManager.observeHasTokens().distinctUntilChanged(),
            ) { prefs, hasTokens -> prefs to hasTokens }
                .distinctUntilChanged()
                .collect { (prefs, hasTokens) ->
                    if (prefs.anilistSignedIn && hasTokens == false) {
                        sessionRecoveryManager.clearProviderSession(TrackerProvider.ANILIST)
                    }
                }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
