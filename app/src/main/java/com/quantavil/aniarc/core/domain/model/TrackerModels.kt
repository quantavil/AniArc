package com.quantavil.aniarc.core.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.roundToInt

@Serializable
enum class TrackerProvider(val id: String, val displayName: String) {
    MAL("mal", "MyAnimeList"),
    ANILIST("anilist", "AniList"),
    ;

    companion object {
        fun fromId(id: String?): TrackerProvider? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }
        }
    }
}

@Serializable
@JvmInline
value class MediaKey(val value: String) {
    init {
        require(value.isNotBlank()) { "MediaKey must not be blank" }
    }

    val providerPrefix: String?
        get() {
            val separatorIndex = value.indexOf(':')
            if (separatorIndex <= 0) return null
            return value.substring(0, separatorIndex).takeIf { it.isNotBlank() }
        }

    val rawId: Int?
        get() {
            val separatorIndex = value.indexOf(':')
            if (separatorIndex <= 0 || separatorIndex == value.lastIndex) return null
            return value.substring(separatorIndex + 1).toIntOrNull()?.takeIf { it > 0 }
        }

    fun malIdOrNull(): Int? = if (providerPrefix == MAL_PREFIX) rawId else null

    fun anilistIdOrNull(): Int? = if (providerPrefix == ANILIST_PREFIX) rawId else null

    companion object {
        const val MAL_PREFIX: String = "mal"
        const val ANILIST_PREFIX: String = "al"

        fun forMal(malId: Int): MediaKey {
            require(malId > 0) { "MAL ID must be positive, got $malId" }
            return MediaKey("$MAL_PREFIX:$malId")
        }

        fun forAniList(anilistId: Int): MediaKey {
            require(anilistId > 0) { "AniList ID must be positive, got $anilistId" }
            return MediaKey("$ANILIST_PREFIX:$anilistId")
        }

        fun forIds(malId: Int?, anilistId: Int?): MediaKey = when {
            malId != null && malId > 0 -> forMal(malId)
            anilistId != null && anilistId > 0 -> forAniList(anilistId)
            else -> throw IllegalArgumentException("At least one positive external ID is required (malId=$malId, anilistId=$anilistId)")
        }

        fun parseOrNull(value: String?): MediaKey? = value
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let(::MediaKey)
    }
}

@Immutable
@Serializable
data class ExternalIds(val malId: Int? = null, val anilistId: Int? = null) {
    fun primaryKey(): MediaKey = MediaKey.forIds(malId = malId, anilistId = anilistId)

    fun hasMalId(): Boolean = malId != null && malId > 0

    fun hasAniListId(): Boolean = anilistId != null && anilistId > 0
}

@Serializable
enum class ScoreFormat {
    POINT_100,
    POINT_10_DECIMAL,
    POINT_10,
    POINT_5,
    POINT_3,
    ;

    fun formatScore100(scoreRaw: Float?): String {
        if (scoreRaw == null || scoreRaw <= 0f) return ""
        return when (this) {
            POINT_100 -> scoreRaw.roundToInt().coerceIn(1, 100).toString()

            POINT_10_DECIMAL -> String.format(Locale.US, "%.1f", (scoreRaw / 10f).coerceIn(0.1f, 10f))

            POINT_10 -> (scoreRaw / 10f).roundToInt().coerceIn(1, 10).toString()

            POINT_5 -> (scoreRaw / 20f).roundToInt().coerceIn(1, 5).toString()

            POINT_3 -> when {
                scoreRaw >= SMILEY_POSITIVE_THRESHOLD -> ":)"
                scoreRaw >= SMILEY_NEUTRAL_THRESHOLD -> ":|"
                else -> ":("
            }
        }
    }

    companion object {
        private const val SMILEY_POSITIVE_THRESHOLD: Float = 75f
        private const val SMILEY_NEUTRAL_THRESHOLD: Float = 35f

        fun toMalInt10(scoreRaw: Float?): Int {
            if (scoreRaw == null || scoreRaw <= 0f) return 0
            return (scoreRaw / 10f).roundToInt().coerceIn(1, 10)
        }

        fun fromMalInt10(score10: Int): Float? {
            if (score10 <= 0) return null
            return (score10.coerceIn(1, 10) * 10).toFloat()
        }
    }
}

@Immutable
data class TrackerCapabilities(
    val supportsAnime: Boolean,
    val supportsManga: Boolean,
    val supportsSuggestions: Boolean,
    val supportsRepeatingStatus: Boolean,
    val supportsPrivateEntries: Boolean,
    val supportsRefreshToken: Boolean,
    val supportsPublicCatalogWithoutAuth: Boolean,
    val usesRemoteEntryIdForDelete: Boolean,
    val supportsNativeNews: Boolean,
)

val TrackerProvider.displayName: String
    get() = when (this) {
        TrackerProvider.MAL -> "MyAnimeList"
        TrackerProvider.ANILIST -> "AniList"
    }

val TrackerProvider.shortName: String
    get() = when (this) {
        TrackerProvider.MAL -> "MAL"
        TrackerProvider.ANILIST -> "AniList"
    }

val TrackerProvider.capabilities: TrackerCapabilities
    get() = when (this) {
        TrackerProvider.MAL -> TrackerCapabilities(
            supportsAnime = true,
            supportsManga = true,
            supportsSuggestions = true,
            supportsRepeatingStatus = false,
            supportsPrivateEntries = false,
            supportsRefreshToken = true,
            supportsPublicCatalogWithoutAuth = false,
            usesRemoteEntryIdForDelete = false,
            supportsNativeNews = true,
        )

        TrackerProvider.ANILIST -> TrackerCapabilities(
            supportsAnime = true,
            supportsManga = true,
            supportsSuggestions = false,
            supportsRepeatingStatus = true,
            supportsPrivateEntries = true,
            supportsRefreshToken = false,
            supportsPublicCatalogWithoutAuth = true,
            usesRemoteEntryIdForDelete = true,
            supportsNativeNews = false,
        )
    }

fun HomeSection.isSupportedOn(provider: TrackerProvider): Boolean {
    val caps = provider.capabilities
    return when (this) {
        HomeSection.NEWS -> caps.supportsNativeNews
        HomeSection.SUGGESTED_ANIME -> caps.supportsSuggestions
        HomeSection.TOP_DOUJINSHI, HomeSection.TOP_NOVELS -> provider != TrackerProvider.ANILIST
        else -> true
    }
}

enum class HomeCatalogKey {
    SEASONAL,
    AIRING,
    SUGGESTED_ANIME,
    UPCOMING,
    TOP_ANIME,
    TOP_TV_SERIES,
    TOP_MOVIES,
    TOP_OVAS,
    TOP_ONAS,
    TOP_SPECIALS,
    POPULAR_ANIME,
    MOST_FAVORITED_ANIME,
    TOP_MANGA,
    TOP_ONESHOTS,
    TOP_DOUJINSHI,
    TOP_LIGHT_NOVELS,
    TOP_NOVELS,
    TOP_MANHWA,
    TOP_MANHUA,
    POPULAR_MANGA,
    MOST_FAVORITED_MANGA,
    NEWS,
}
