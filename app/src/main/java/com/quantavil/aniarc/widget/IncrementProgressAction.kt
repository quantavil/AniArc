package com.quantavil.aniarc.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import dagger.hilt.android.EntryPointAccessors

class IncrementProgressAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val mediaKey = parameters[KEY_MEDIA_KEY]?.takeIf { it.isNotBlank() }
        val malId = parameters[KEY_MAL_ID]
        val mediaTypeName = parameters[KEY_MEDIA_TYPE] ?: return
        val mediaType = MediaType.entries.firstOrNull { it.name == mediaTypeName } ?: return
        val provider = parameters[KEY_PROVIDER]?.let { name ->
            TrackerProvider.entries.firstOrNull { it.name == name }
        }

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val result = when {
            mediaKey != null -> entryPoint.mediaRepository().incrementProgressByKey(mediaKey, mediaType, provider)
            malId != null && malId > 0 -> entryPoint.mediaRepository().incrementProgress(malId, mediaType)
            else -> return
        }
        // MediaRepositoryImpl refreshes widgets on success; refresh on failure to reconcile stale rows.
        if (result.isFailure) {
            ContinueTrackingWidget().updateAll(context)
        }
    }

    companion object {
        val KEY_MEDIA_KEY = ActionParameters.Key<String>("media_key")
        val KEY_MAL_ID = ActionParameters.Key<Int>("mal_id")
        val KEY_MEDIA_TYPE = ActionParameters.Key<String>("media_type")
        val KEY_PROVIDER = ActionParameters.Key<String>("provider")
    }
}
