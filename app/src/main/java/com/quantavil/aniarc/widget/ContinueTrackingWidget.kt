package com.quantavil.aniarc.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.quantavil.aniarc.MainActivity
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

class ContinueTrackingWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_COMPACT, SIZE_WIDE, SIZE_COMPACT_TALL, SIZE_WIDE_TALL),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java,
        )
        val items = entryPoint.mediaRepository()
            .observeContinueTracking(type = null, limit = MAX_ITEMS_WIDE)
            .first()
        val prefs = entryPoint.preferencesRepository()
            .preferences
            .first()
        val titleLanguage = prefs.titleLanguage
        val activeProvider = prefs.activeTracker
        val imageLoader = entryPoint.imageLoader()
        val posterBitmaps: Map<String, Bitmap> = coroutineScope {
            items.mapNotNull { item ->
                val url = item.enrichment?.hdCoverUrl?.takeIf { it.isNotBlank() }
                    ?: item.media.posterUrl?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                val key = item.media.mediaKey
                async {
                    val bitmap = withTimeoutOrNull(POSTER_LOAD_TIMEOUT_MS) {
                        loadPosterBitmap(context, imageLoader, url)
                    }
                    bitmap?.let { key to it }
                }
            }.awaitAll().filterNotNull().toMap()
        }
        val headerTitle = context.getString(R.string.widget_continue_title)
        val emptyTitle = context.getString(R.string.widget_continue_empty)
        val emptySubtitle = context.getString(R.string.widget_continue_empty_subtitle)
        val plusOneLabel = context.getString(R.string.widget_increment_label)

        provideContent {
            GlanceTheme {
                ContinueWidgetContent(
                    items = items,
                    posterBitmaps = posterBitmaps,
                    titleLanguage = titleLanguage,
                    activeProvider = activeProvider,
                    headerTitle = headerTitle,
                    emptyTitle = emptyTitle,
                    emptySubtitle = emptySubtitle,
                    plusOneLabel = plusOneLabel,
                )
            }
        }
    }

    private suspend fun loadPosterBitmap(context: Context, imageLoader: ImageLoader, url: String): Bitmap? = runCatchingNonCancel {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(96, 144)
            .allowHardware(false)
            .build()
        val result = imageLoader.execute(request)
        if (result is SuccessResult) result.image.toBitmap() else null
    }.getOrElse { e ->
        Timber.w(e, "Failed to load poster bitmap for widget")
        null
    }

    @Composable
    private fun ContinueWidgetContent(
        items: List<LibraryItem>,
        posterBitmaps: Map<String, Bitmap>,
        titleLanguage: TitleLanguage,
        activeProvider: TrackerProvider,
        headerTitle: String,
        emptyTitle: String,
        emptySubtitle: String,
        plusOneLabel: String,
    ) {
        val size = LocalSize.current
        val maxItems = when {
            size.height >= 220.dp -> MAX_ITEMS_WIDE
            size.height >= 160.dp -> MAX_ITEMS_COMPACT
            else -> 1
        }
        val visibleItems = items.take(maxItems)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.widgetBackground)
                .cornerRadius(24.dp)
                .padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Text(
                    text = headerTitle,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            if (visibleItems.isEmpty()) {
                Column(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(actionStartActivity<MainActivity>()),
                ) {
                    Text(
                        text = emptyTitle,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = emptySubtitle,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                        ),
                        maxLines = 2,
                    )
                }
            } else {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    visibleItems.forEachIndexed { index, item ->
                        if (index > 0) {
                            Spacer(modifier = GlanceModifier.height(8.dp))
                        }
                        TrackingItemRow(
                            item = item,
                            posterBitmap = posterBitmaps[item.media.mediaKey],
                            titleLanguage = titleLanguage,
                            activeProvider = activeProvider,
                            plusOneLabel = plusOneLabel,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun TrackingItemRow(
        item: LibraryItem,
        posterBitmap: Bitmap?,
        titleLanguage: TitleLanguage,
        activeProvider: TrackerProvider,
        plusOneLabel: String,
    ) {
        val progressLabel = formatWidgetProgress(item)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.surfaceVariant)
                .cornerRadius(14.dp)
                .padding(horizontal = 8.dp, vertical = 7.dp),
        ) {
            if (posterBitmap != null) {
                Image(
                    provider = ImageProvider(posterBitmap),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier
                        .width(30.dp)
                        .height(44.dp)
                        .cornerRadius(8.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
            }

            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Text(
                    text = item.media.displayTitle(titleLanguage),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
                Text(
                    text = progressLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                LinearProgressIndicator(
                    progress = item.progressFraction,
                    color = GlanceTheme.colors.primary,
                    backgroundColor = GlanceTheme.colors.secondaryContainer,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }

            Spacer(modifier = GlanceModifier.width(8.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = GlanceModifier
                    .background(GlanceTheme.colors.primary)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 14.dp, vertical = 11.dp)
                    .clickable(
                        actionRunCallback<IncrementProgressAction>(
                            parameters = actionParametersOf(
                                IncrementProgressAction.KEY_MEDIA_KEY to item.media.mediaKey,
                                IncrementProgressAction.KEY_MAL_ID to item.media.malId,
                                IncrementProgressAction.KEY_MEDIA_TYPE to item.media.mediaType.name,
                                IncrementProgressAction.KEY_PROVIDER to activeProvider.name,
                            ),
                        ),
                    ),
            ) {
                Text(
                    text = plusOneLabel,
                    style = TextStyle(
                        color = GlanceTheme.colors.onPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }

    private fun formatWidgetProgress(item: LibraryItem): String {
        val prefix = if (item.media.mediaType == MediaType.ANIME) "Ep" else "Ch"
        val total = item.media.totalUnits
        return if (total != null && total > 0) {
            "$prefix ${item.entry.progress} / $total"
        } else {
            "$prefix ${item.entry.progress}"
        }
    }

    companion object {
        val SIZE_COMPACT = DpSize(110.dp, 110.dp)
        val SIZE_WIDE = DpSize(250.dp, 110.dp)
        val SIZE_COMPACT_TALL = DpSize(110.dp, 180.dp)
        val SIZE_WIDE_TALL = DpSize(250.dp, 220.dp)
        private const val MAX_ITEMS_COMPACT = 2
        private const val MAX_ITEMS_WIDE = 3
        private const val POSTER_LOAD_TIMEOUT_MS = 3_000L
    }
}
