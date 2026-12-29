package com.quantavil.aniarc.core.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class DubStatus {
    UNKNOWN,
    SUB_ONLY,
    PARTIAL_DUB,
    DUBBED,
}

@Serializable
enum class DubConfidence(
    val slug: String,
    val minSources: Int,
    val label: String,
) {
    LOW("low", 1, "Any source"),
    NORMAL("normal", 2, "Normal (2+)"),
    HIGH("high", 3, "High (3+)"),
    VERY_HIGH("very-high", 4, "Very High (4+)"),
}

@Serializable
enum class DubLanguage(
    val code: String,
    val label: String,
) {
    ENGLISH("english", "English"),
    SPANISH("spanish", "Spanish"),
    FRENCH("french", "French"),
    GERMAN("german", "German"),
    PORTUGUESE("portuguese", "Portuguese"),
    ITALIAN("italian", "Italian"),
    RUSSIAN("russian", "Russian"),
}

@Immutable
data class DubIndex(
    val language: DubLanguage = DubLanguage.ENGLISH,
    val confidence: DubConfidence = DubConfidence.NORMAL,
    val dubbedIds: Set<Int> = emptySet(),
    val partialIds: Set<Int> = emptySet(),
    val loaded: Boolean = false,
) {
    fun statusFor(malId: Int, mediaType: MediaType): DubStatus {
        if (mediaType != MediaType.ANIME || !loaded) return DubStatus.UNKNOWN
        return when (malId) {
            in dubbedIds -> DubStatus.DUBBED
            in partialIds -> DubStatus.PARTIAL_DUB
            else -> DubStatus.SUB_ONLY
        }
    }
}

@Immutable
data class MediaReview(
    val malId: Int,
    val username: String,
    val avatarUrl: String?,
    val date: String?,
    val reviewText: String,
    val score: Int,
    val tags: List<String>,
    val isSpoiler: Boolean,
    val isPreliminary: Boolean,
    val helpfulCount: Int,
    val episodesWatched: Int?,
    val url: String?,
)

@Immutable
data class VoiceActorCredit(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val language: String,
)

@Immutable
data class MediaCharacter(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val role: String,
    val favorites: Int,
    val voiceActors: List<VoiceActorCredit> = emptyList(),
)

@Immutable
data class MediaVideo(
    val title: String,
    val thumbnailUrl: String?,
    val watchUrl: String?,
    val kind: String,
)

@Immutable
data class MediaThemeSongs(
    val openings: List<String> = emptyList(),
    val endings: List<String> = emptyList(),
)

@Immutable
data class ScoreDistributionBucket(
    val score: Int,
    val votes: Int,
    val percentage: Float,
)

@Immutable
data class MediaScoreStats(
    val watching: Int = 0,
    val completed: Int = 0,
    val onHold: Int = 0,
    val dropped: Int = 0,
    val planToWatch: Int = 0,
    val total: Int = 0,
    val scores: List<ScoreDistributionBucket> = emptyList(),
)

@Immutable
data class ExternalMediaLink(
    val name: String,
    val url: String,
)
