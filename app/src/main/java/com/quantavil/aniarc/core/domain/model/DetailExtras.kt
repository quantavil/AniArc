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
enum class DubConfidence(val slug: String, val label: String) {
    LOW("low", "Any source"),
    NORMAL("normal", "Normal (2+)"),
    HIGH("high", "High (3+)"),
}

@Serializable
enum class DubLanguage(val code: String, val label: String) {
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
    fun statusFor(malId: Int, mediaType: MediaType, language: DubLanguage? = null, confidence: DubConfidence? = null): DubStatus {
        if (mediaType != MediaType.ANIME || !loaded) return DubStatus.UNKNOWN
        if (language != null && language != this.language) return DubStatus.UNKNOWN
        if (confidence != null && confidence != this.confidence) return DubStatus.UNKNOWN
        return when (malId) {
            in dubbedIds -> DubStatus.DUBBED
            in partialIds -> DubStatus.PARTIAL_DUB
            else -> DubStatus.SUB_ONLY
        }
    }
}

@Immutable
data class ReviewReactions(
    val nice: Int = 0,
    val loveIt: Int = 0,
    val funny: Int = 0,
    val confusing: Int = 0,
    val informative: Int = 0,
    val wellWritten: Int = 0,
    val creative: Int = 0,
) {
    val hasAny: Boolean
        get() = nice > 0 || loveIt > 0 || funny > 0 || confusing > 0 ||
            informative > 0 || wellWritten > 0 || creative > 0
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
    val reactions: ReviewReactions = ReviewReactions(),
    val anilistId: Int? = null,
)

@Immutable
data class VoiceActorCredit(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val language: String,
    val url: String? = null,
    val anilistId: Int? = null,
)

@Immutable
data class MediaCharacter(
    val malId: Int,
    val name: String,
    val imageUrl: String?,
    val role: String,
    val favorites: Int,
    val voiceActors: List<VoiceActorCredit> = emptyList(),
    val url: String? = null,
    val anilistId: Int? = null,
)

@Immutable
data class MediaVideo(
    val title: String,
    val thumbnailUrl: String?,
    val watchUrl: String?,
    val kind: String,
    val youtubeId: String? = null,
    val durationIso: String? = null,
    val views: Long? = null,
)

@Immutable
data class MediaThemeSongs(val openings: List<String> = emptyList(), val endings: List<String> = emptyList())

@Immutable
data class ScoreDistributionBucket(val score: Int, val votes: Int, val percentage: Float)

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
@Serializable
data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val imageUrl: String?,
    val url: String,
    val publishedAt: String?,
    val category: String,
    val source: String = "MyAnimeList",
)

@Immutable
data class MediaTag(val id: Int, val name: String, val rank: Int = 0, val isAdult: Boolean = false, val isSpoiler: Boolean = false)

@Immutable
data class DetailExtrasBundle(
    val reviews: List<MediaReview> = emptyList(),
    val characters: List<MediaCharacter> = emptyList(),
    val scoreStats: MediaScoreStats = MediaScoreStats(),
    val videos: List<MediaVideo> = emptyList(),
    val tags: List<MediaTag> = emptyList(),
)

@Serializable
enum class MalEntityKind {
    PERSON,
    CHARACTER,
    PRODUCER,
    MAGAZINE,
}

@Immutable
sealed interface NewsLinkTarget {
    @Immutable
    data class Anime(val malId: Int) : NewsLinkTarget

    @Immutable
    data class Manga(val malId: Int) : NewsLinkTarget

    @Immutable
    data class News(val newsId: String?, val url: String) : NewsLinkTarget

    @Immutable
    data class Entity(val kind: MalEntityKind, val malId: Int, val name: String) : NewsLinkTarget

    @Immutable
    data class External(val url: String) : NewsLinkTarget
}

enum class NewsTextStyle {
    BOLD,
    ITALIC,
    UNDERLINE,
    STRIKETHROUGH,
}

@Immutable
data class NewsTextSpan(val style: NewsTextStyle, val start: Int, val end: Int)

@Immutable
data class MalEntityWork(
    val malId: Int,
    val mediaType: MediaType,
    val title: String,
    val imageUrl: String? = null,
    val roleOrMeta: String? = null,
)

@Immutable
data class MalEntityDetail(
    val kind: MalEntityKind,
    val malId: Int,
    val name: String,
    val imageUrl: String? = null,
    val subtitle: String? = null,
    val about: String? = null,
    val works: List<MalEntityWork> = emptyList(),
)

@Immutable
sealed interface NewsBodyBlock {
    @Immutable
    data class Paragraph(val text: String, val links: List<NewsInlineLink> = emptyList(), val spans: List<NewsTextSpan> = emptyList()) :
        NewsBodyBlock

    @Immutable
    data class Heading(
        val text: String,
        val level: Int = 2,
        val spans: List<NewsTextSpan> = emptyList(),
        val links: List<NewsInlineLink> = emptyList(),
    ) : NewsBodyBlock

    @Immutable
    data class ListItem(
        val text: String,
        val ordered: Boolean = false,
        val index: Int = 1,
        val spans: List<NewsTextSpan> = emptyList(),
        val links: List<NewsInlineLink> = emptyList(),
    ) : NewsBodyBlock

    @Immutable
    data class Quote(val text: String, val spans: List<NewsTextSpan> = emptyList(), val links: List<NewsInlineLink> = emptyList()) :
        NewsBodyBlock

    @Immutable
    data object Divider : NewsBodyBlock

    @Immutable
    data class Image(val url: String, val caption: String? = null) : NewsBodyBlock

    @Immutable
    data class Video(val youtubeId: String, val watchUrl: String) : NewsBodyBlock
}

@Immutable
data class NewsInlineLink(
    val label: String,
    val url: String,
    val start: Int,
    val end: Int,
    val malId: Int? = null,
    val mediaType: MediaType? = null,
    val target: NewsLinkTarget = when {
        malId != null && mediaType == MediaType.ANIME -> NewsLinkTarget.Anime(malId)
        malId != null && mediaType == MediaType.MANGA -> NewsLinkTarget.Manga(malId)
        else -> NewsLinkTarget.External(url)
    },
)

@Immutable
data class NewsRelatedMedia(val malId: Int, val mediaType: MediaType, val title: String)

@Immutable
data class NewsArticleDetail(
    val url: String,
    val title: String? = null,
    val author: String? = null,
    val publishedLabel: String? = null,
    val commentsCount: Int? = null,
    val heroImageUrl: String? = null,
    val blocks: List<NewsBodyBlock> = emptyList(),
    val relatedMedia: List<NewsRelatedMedia> = emptyList(),
)
