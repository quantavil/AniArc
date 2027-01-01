package com.quantavil.aniarc

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.WorkManagerSyncScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Timber.w(throwable, "Uncaught error in AniArcApp scope")
    }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + exceptionHandler)

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        appScope.launch {
            preferencesRepository.preferences
                .map { prefs -> prefs.airingNotifications to prefs.isSignedIn }
                .distinctUntilChanged()
                .collect { (airingNotifications, isSignedIn) ->
                    workManagerSyncScheduler.scheduleAiringNotifications(airingNotifications)
                    workManagerSyncScheduler.schedulePeriodicSync(isSignedIn)
                }
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
