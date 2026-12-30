package com.quantavil.aniarc.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.quantavil.aniarc.core.domain.repository.WidgetRefresher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GlanceWidgetRefresher @Inject constructor(
    @ApplicationContext private val context: Context,
) : WidgetRefresher {
    override suspend fun refreshContinueWidget() {
        try {
            ContinueTrackingWidget().updateAll(context)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Timber.w(e, "Failed to refresh ContinueTrackingWidget")
            // Widget refresh is best-effort and must never break database mutations.
        }
    }
}
