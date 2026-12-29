package com.quantavil.aniarc.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.quantavil.aniarc.core.domain.model.MediaType
import dagger.hilt.android.EntryPointAccessors

class IncrementProgressAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val malId = parameters[KEY_MAL_ID] ?: return
        val mediaTypeName = parameters[KEY_MEDIA_TYPE] ?: return
        val mediaType = MediaType.entries.firstOrNull { it.name == mediaTypeName } ?: return

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val result = entryPoint.mediaRepository().incrementProgress(malId, mediaType)
        // MediaRepositoryImpl refreshes widgets on success; refresh on failure to reconcile stale rows.
        if (result.isFailure) {
            ContinueTrackingWidget().updateAll(context)
        }
    }

    companion object {
        val KEY_MAL_ID = ActionParameters.Key<Int>("mal_id")
        val KEY_MEDIA_TYPE = ActionParameters.Key<String>("media_type")
    }
}
