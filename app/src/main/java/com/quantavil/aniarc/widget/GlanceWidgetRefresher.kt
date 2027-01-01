package com.quantavil.aniarc.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GlanceWidgetRefresher @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetRefresher {
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Timber.w(throwable, "Uncaught error refreshing ContinueTrackingWidget")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    private val debounceMutex = Mutex()
    private var pendingRefresh: Job? = null

    override suspend fun refreshContinueWidget() {
        // Debounce and run off the caller's critical path so mutations never await bitmap fetches.
        debounceMutex.withLock {
            pendingRefresh?.cancel()
            pendingRefresh = scope.launch {
                delay(DEBOUNCE_MS)
                runCatchingNonCancel {
                    ContinueTrackingWidget().updateAll(context)
                }.onFailure { e ->
                    Timber.w(e, "Failed to refresh ContinueTrackingWidget")
                }
            }
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 150L
    }
}
