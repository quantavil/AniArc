package com.quantavil.aniarc.feature.explore

import android.content.Context
import android.content.SharedPreferences
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class PersistedExploreArtwork(
    val savedAtMs: Long,
    val seasonKey: String,
    val seasonalUrl: String? = null,
    val rankingsUrl: String? = null,
    val genreUrls: Map<String, String> = emptyMap(),
)

/**
 * Persists resolved Explore tile image URLs per (MediaType, TrackerProvider) so cold start
 * renders artwork on frame 1 without waiting for Room or network, locked for 24h or the season.
 */
@Singleton
class ExploreTileArtworkCache internal constructor(
    private val readString: (String) -> String?,
    private val writeString: (String, String) -> Unit,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        readString = { key -> prefs(context).getString(key, null) },
        writeString = { key, value -> prefs(context).edit().putString(key, value).apply() },
    )

    internal fun load(mediaType: MediaType, tracker: TrackerProvider, seasonKey: String): ExploreTileArtwork? {
        val raw = readString(storageKey(mediaType, tracker)) ?: return null
        val payload = runCatching { json.decodeFromString<PersistedExploreArtwork>(raw) }
            .onFailure { Timber.w(it, "Failed to decode cached Explore artwork for %s/%s", mediaType, tracker) }
            .getOrNull() ?: return null

        val ageMs = nowMs() - payload.savedAtMs
        if (ageMs !in 0L..TTL_MS || payload.seasonKey != seasonKey) {
            return null
        }

        return ExploreTileArtwork(
            seasonal = payload.seasonalUrl?.takeIf { it.isNotBlank() }?.let { GenreTileArt(it) },
            rankings = payload.rankingsUrl?.takeIf { it.isNotBlank() }?.let { GenreTileArt(it) },
            genreArts = payload.genreUrls
                .filterValues { it.isNotBlank() }
                .mapValues { (_, url) -> GenreTileArt(url) }
                .toImmutableMap(),
        )
    }

    internal fun loadAll(seasonKey: String): Map<Pair<MediaType, TrackerProvider>, ExploreTileArtwork> {
        val map = LinkedHashMap<Pair<MediaType, TrackerProvider>, ExploreTileArtwork>(4)
        for (type in MediaType.entries) {
            for (tracker in TrackerProvider.entries) {
                load(type, tracker, seasonKey)?.let { art ->
                    map[type to tracker] = art
                }
            }
        }
        return map
    }

    internal fun save(mediaType: MediaType, tracker: TrackerProvider, seasonKey: String, artwork: ExploreTileArtwork) {
        val payload = PersistedExploreArtwork(
            savedAtMs = nowMs(),
            seasonKey = seasonKey,
            seasonalUrl = artwork.seasonal?.imageUrl,
            rankingsUrl = artwork.rankings?.imageUrl,
            genreUrls = artwork.genreArts.mapValues { (_, art) -> art.imageUrl },
        )
        runCatching {
            writeString(storageKey(mediaType, tracker), json.encodeToString(payload))
        }.onFailure {
            Timber.w(it, "Failed to persist Explore artwork for %s/%s", mediaType, tracker)
        }
    }

    companion object {
        internal const val TTL_MS: Long = 24L * 60L * 60L * 1_000L
        private const val PREFS_NAME = "explore_tile_artwork_cache"

        private val json = Json { ignoreUnknownKeys = true }

        private fun storageKey(mediaType: MediaType, tracker: TrackerProvider): String = "${mediaType.name}_${tracker.name}"

        private fun prefs(context: Context): SharedPreferences =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        fun inMemory(nowMs: () -> Long = { System.currentTimeMillis() }): ExploreTileArtworkCache {
            val map = HashMap<String, String>()
            return ExploreTileArtworkCache(
                readString = { key -> map[key] },
                writeString = { key, value -> map[key] = value },
                nowMs = nowMs,
            )
        }
    }
}
