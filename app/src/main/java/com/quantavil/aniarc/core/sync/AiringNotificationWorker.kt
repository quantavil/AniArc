package com.quantavil.aniarc.core.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.quantavil.aniarc.AiringNotificationActivity
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import timber.log.Timber

@HiltWorker
class AiringNotificationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (runAttemptCount >= MAX_ATTEMPTS) {
            Timber.w("AiringNotificationWorker stopped after reaching max attempts (%d)", runAttemptCount)
            return Result.failure()
        }
        return try {
            val prefs = preferencesRepository.preferences.first()
            if (!prefs.airingNotifications) {
                return Result.success()
            }
            if (!canPostNotifications()) {
                return Result.success()
            }

            // Refresh stale airing schedules before checking upcoming episodes.
            runCatchingNonCancel {
                syncCoordinator.refreshEnrichment(force = false)
            }.onFailure { e ->
                Timber.w(e, "AiringNotificationWorker enrichment refresh failed; using cached schedule")
                // Fall back to cached enrichment timestamps when offline.
            }

            val nowSec = System.currentTimeMillis() / 1_000L
            val horizonSec = nowSec + EIGHT_HOURS_SECONDS

            val upcoming = mediaRepository.observeUpcomingAiringCandidates(
                nowEpochSec = nowSec,
                horizonEpochSec = horizonSec,
                limit = MAX_CANDIDATES,
            ).first()
                .filter { item ->
                    val airingAt = item.enrichment?.nextAiringAtEpochSec ?: return@filter false
                    item.entry.status == ListStatus.CURRENT &&
                        item.media.airingStatus == STATUS_CURRENTLY_AIRING &&
                        airingAt in (nowSec + 1L)..horizonSec
                }
                .sortedBy { it.enrichment?.nextAiringAtEpochSec ?: Long.MAX_VALUE }

            if (upcoming.isEmpty()) {
                return Result.success()
            }

            // Deduplicate alerts per (malId, episode, airingAt) like DailyAL's alert planner.
            val alertPrefs = applicationContext.getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE)
            val notifiedKeys = alertPrefs.getStringSet(KEY_NOTIFIED_ALERTS, emptySet()).orEmpty()
            val freshUpcoming = upcoming.filter { item ->
                alertKey(item) !in notifiedKeys
            }
            if (freshUpcoming.isEmpty()) {
                return Result.success()
            }

            ensureChannelExists()
            postGroupedNotifications(freshUpcoming, prefs.titleLanguage, nowSec)
            val activeKeys = upcoming.mapTo(mutableSetOf()) { alertKey(it) }
            val updatedKeys = (notifiedKeys.filter { it in activeKeys } + freshUpcoming.map(::alertKey))
                .takeLast(MAX_TRACKED_KEYS)
                .toSet()
            alertPrefs.edit { putStringSet(KEY_NOTIFIED_ALERTS, updatedKeys) }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "AiringNotificationWorker failed (attempt %d)", runAttemptCount + 1)
            if (runAttemptCount + 1 >= MAX_ATTEMPTS) Result.failure() else Result.retry()
        }
    }

    private fun canPostNotifications(): Boolean {
        val hasRuntimePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return hasRuntimePermission &&
            NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
    }

    private fun ensureChannelExists() {
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            applicationContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = applicationContext.getString(R.string.notification_channel_description)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    private fun postGroupedNotifications(items: List<LibraryItem>, titleLanguage: TitleLanguage, nowSec: Long) {
        val notificationManager = NotificationManagerCompat.from(applicationContext)
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
        val summaryContentIntent = launchIntent?.let { intent ->
            PendingIntent.getActivity(
                applicationContext,
                0,
                Intent(intent),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        try {
            val lines = mutableListOf<String>()
            for (item in items) {
                val title = item.media.displayTitle(titleLanguage)
                val episode = item.enrichment?.nextEpisodeNumber
                val airingAt = item.enrichment?.nextAiringAtEpochSec ?: continue
                val minutesUntil = ((airingAt - nowSec) / 60L).coerceAtLeast(1L)
                val timeLabel = formatCountdown(minutesUntil)
                val body = if (episode != null) {
                    applicationContext.getString(R.string.notification_episode_airs, episode, timeLabel)
                } else {
                    applicationContext.getString(R.string.notification_new_episode_airs, timeLabel)
                }
                lines.add("$title — $body")

                val notificationId = notificationIdFor(item.entry.provider, item.media.mediaKey)
                val detailIntent = Intent(applicationContext, AiringNotificationActivity::class.java).apply {
                    putExtra(EXTRA_MAL_ID, item.media.malId)
                    putExtra(EXTRA_MEDIA_KEY, item.media.mediaKey)
                    item.media.anilistId?.let { putExtra(EXTRA_ANILIST_ID, it) }
                    putExtra(EXTRA_MEDIA_TYPE, item.media.mediaType.name)
                }
                val itemContentIntent = PendingIntent.getActivity(
                    applicationContext,
                    notificationId,
                    detailIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_aniarc)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setGroup(GROUP_KEY)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .addExtras(Bundle().apply { putString(EXTRA_PROVIDER, item.entry.provider.name) })
                    .setContentIntent(itemContentIntent)
                    .build()

                notificationManager.notify(notificationId, notification)
            }

            if (items.size > 1) {
                val resources = applicationContext.resources
                val inboxStyle = NotificationCompat.InboxStyle()
                    .setBigContentTitle(
                        resources.getQuantityString(
                            R.plurals.notification_summary_title,
                            items.size,
                            items.size,
                        ),
                    )
                for (line in lines.take(MAX_SUMMARY_LINES)) {
                    inboxStyle.addLine(line)
                }

                val summary = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_aniarc)
                    .setContentTitle(applicationContext.getString(R.string.notification_summary_header))
                    .setContentText(
                        resources.getQuantityString(
                            R.plurals.notification_summary_text,
                            items.size,
                            items.size,
                        ),
                    )
                    .setStyle(inboxStyle)
                    .setGroup(GROUP_KEY)
                    .setGroupSummary(true)
                    .setAutoCancel(true)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .apply { summaryContentIntent?.let(::setContentIntent) }
                    .build()

                notificationManager.notify(SUMMARY_NOTIFICATION_ID, summary)
            }
        } catch (e: SecurityException) {
            Timber.w(e, "Notification permission revoked before posting airing alert")
            // Permission may have been revoked between check and notify call.
        }
    }

    private fun alertKey(item: LibraryItem): String {
        val ep = item.enrichment?.nextEpisodeNumber ?: 0
        val airingAt = item.enrichment?.nextAiringAtEpochSec ?: 0L
        return "${item.entry.provider.name}:${item.media.mediaKey}:$ep:$airingAt"
    }

    private fun formatCountdown(minutesUntil: Long): String = if (minutesUntil < 60L) {
        "${minutesUntil}m"
    } else {
        val hours = minutesUntil / 60L
        val minutes = minutesUntil % 60L
        if (minutes == 0L) "${hours}h" else "${hours}h ${minutes}m"
    }

    companion object {
        const val CHANNEL_ID = "aniarc_airing"
        const val EXTRA_MAL_ID = "com.quantavil.aniarc.extra.MAL_ID"
        const val EXTRA_MEDIA_KEY = "com.quantavil.aniarc.extra.MEDIA_KEY"
        const val EXTRA_ANILIST_ID = "com.quantavil.aniarc.extra.ANILIST_ID"
        const val EXTRA_MEDIA_TYPE = "com.quantavil.aniarc.extra.MEDIA_TYPE"
        const val EXTRA_PROVIDER = "com.quantavil.aniarc.extra.PROVIDER"
        private const val GROUP_KEY = "com.quantavil.aniarc.AIRING"
        private const val SUMMARY_NOTIFICATION_ID = 900_001
        private const val EIGHT_HOURS_SECONDS = 8L * 60L * 60L
        private const val MAX_CANDIDATES = 50
        private const val MAX_SUMMARY_LINES = 5
        private const val STATUS_CURRENTLY_AIRING = "currently_airing"
        const val ALERT_PREFS_NAME = "aniarc_airing_alerts"
        private const val KEY_NOTIFIED_ALERTS = "notified_keys"

        fun clearAlertState(context: Context) {
            context.getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        }

        fun clearAlertState(context: Context, provider: TrackerProvider) {
            val prefs = context.getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE)
            val prefix = "${provider.name}:"
            val existing = prefs.getStringSet(KEY_NOTIFIED_ALERTS, emptySet()).orEmpty()
            val remaining = existing.filterNot { it.startsWith(prefix) }.toSet()
            prefs.edit { putStringSet(KEY_NOTIFIED_ALERTS, remaining) }

            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val active = manager.activeNotifications.filter { it.notification.channelId == CHANNEL_ID }
            for (sbn in active) {
                if (sbn.id == SUMMARY_NOTIFICATION_ID) continue
                if (sbn.notification.extras?.getString(EXTRA_PROVIDER) == provider.name) {
                    manager.cancel(sbn.id)
                }
            }
            val remainingActive = manager.activeNotifications.filter {
                it.notification.channelId == CHANNEL_ID && it.id != SUMMARY_NOTIFICATION_ID
            }
            if (remainingActive.isEmpty()) {
                manager.cancel(SUMMARY_NOTIFICATION_ID)
            }
        }

        internal fun notificationIdFor(provider: TrackerProvider, mediaKey: String): Int = notificationIdFor("${provider.name}:$mediaKey")

        internal fun notificationIdFor(mediaKey: String): Int {
            val id = mediaKey.hashCode() and Int.MAX_VALUE
            return if (id == 0 || id == SUMMARY_NOTIFICATION_ID) id + 1 else id
        }
        private const val MAX_TRACKED_KEYS = 100
        private const val MAX_ATTEMPTS = 5
    }
}
