package com.quantavil.aniarc

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.sync.AiringNotificationWorker
import com.quantavil.aniarc.navigation.AppRoute
import com.quantavil.aniarc.navigation.NotificationDeepLinkBus

/**
 * Non-exported trampoline targeted by the airing notification PendingIntents.
 * Validates extras before routing to MainActivity through [NotificationDeepLinkBus].
 */
class AiringNotificationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val route = intent?.toDetailRoute()
        if (route != null) {
            NotificationDeepLinkBus.publish(route)
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
            )
        }
        finish()
    }

    private fun Intent.toDetailRoute(): AppRoute.Detail? {
        val malId = getIntExtra(AiringNotificationWorker.EXTRA_MAL_ID, -1)
        val mediaKey = getStringExtra(AiringNotificationWorker.EXTRA_MEDIA_KEY)?.takeIf { it.isNotBlank() }
        if (malId <= 0 && mediaKey == null) return null
        val anilistId = getIntExtra(AiringNotificationWorker.EXTRA_ANILIST_ID, -1).takeIf { it > 0 }
        val mediaType = getStringExtra(AiringNotificationWorker.EXTRA_MEDIA_TYPE)
            ?.let { raw -> runCatching { MediaType.valueOf(raw) }.getOrNull() }
            ?: MediaType.ANIME
        return AppRoute.Detail(
            malId = malId.coerceAtLeast(0),
            mediaType = mediaType,
            mediaKey = mediaKey,
            anilistId = anilistId,
        )
    }
}
