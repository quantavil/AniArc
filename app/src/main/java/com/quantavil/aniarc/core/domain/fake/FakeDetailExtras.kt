package com.quantavil.aniarc.core.domain.fake

import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubIndex
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.GenreMediaPage
import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MalEntityWork
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.NewsArticle
import com.quantavil.aniarc.core.domain.model.NewsArticleDetail
import com.quantavil.aniarc.core.domain.model.NewsBodyBlock
import com.quantavil.aniarc.core.domain.model.NewsInlineLink
import com.quantavil.aniarc.core.domain.model.NewsRelatedMedia
import com.quantavil.aniarc.core.domain.model.ScoreDistributionBucket
import com.quantavil.aniarc.core.domain.model.VoiceActorCredit
import java.util.Locale

/**
 * Deterministic supplemental detail data for Demo Mode so Reviews, Characters, Stats,
 * Videos, Themes, External Links, and Dub badges feel complete without network access.
 */
object FakeDetailExtras {
    private val dubbedAnimeIds = setOf(
        52991, // Frieren
        5114, // FMA:B
        9253, // Steins;Gate
        57334, // Dandadan
        54492, // Apothecary Diaries
        38000, // Demon Slayer
        55701, // Demon Slayer: Hashira Training
        40748, // Jujutsu Kaisen
        37521, // Vinland Saga
        44511, // Chainsaw Man
        32281, // Your Name.
        1535, // Death Note
        199, // Spirited Away
        11061, // Hunter x Hunter (2011)
        16498, // Attack on Titan
        52034, // Oshi no Ko
        50265, // Spy x Family
        20, // Naruto
        31964, // My Hero Academia
        22319, // Tokyo Ghoul
        30276, // One Punch Man
        33, // Berserk
        52299, // Solo Leveling
    )

    private val partialDubAnimeIds = setOf(
        21, // One Piece
        41467, // Bleach: TYBW
    )

    fun demoDubIndex(): DubIndex = DubIndex(
        language = DubLanguage.ENGLISH,
        confidence = DubConfidence.NORMAL,
        dubbedIds = dubbedAnimeIds,
        partialIds = partialDubAnimeIds,
        loaded = true,
    )

    fun reviewsFor(malId: Int, mediaType: MediaType): List<MediaReview> = when (malId) {
        52991 -> listOf(
            MediaReview(
                malId = 900101,
                username = "AureliaReads",
                avatarUrl = null,
                date = "2024-03-29T18:10:00+00:00",
                reviewText = "A remarkably patient fantasy story that treats memory and grief with quiet warmth. Every episode feels hand-crafted, and Evan Call's score carries the stillness between battles just as well as the action.",
                score = 10,
                tags = listOf("Recommended", "Well-Written"),
                isSpoiler = false,
                isPreliminary = false,
                helpfulCount = 1482,
                episodesWatched = 28,
                url = "https://myanimelist.net/reviews.php?id=900101",
            ),
            MediaReview(
                malId = 900102,
                username = "FrameByFrame",
                avatarUrl = null,
                date = "2024-04-04T09:30:00+00:00",
                reviewText = "Madhouse sets a new benchmark for mood and character acting. The pacing slows down during the northern journey, which gives the quiet character beats room to breathe—especially in the exam arc.",
                score = 9,
                tags = listOf("Recommended"),
                isSpoiler = true,
                isPreliminary = false,
                helpfulCount = 614,
                episodesWatched = 28,
                url = "https://myanimelist.net/reviews.php?id=900102",
            ),
            MediaReview(
                malId = 900103,
                username = "SlowBurnCritic",
                avatarUrl = null,
                date = "2024-02-12T14:22:00+00:00",
                reviewText = "Beautiful production values, though viewers expecting constant high-stakes shonen escalation should know this is primarily a reflective road story.",
                score = 8,
                tags = listOf("Mixed Feelings"),
                isSpoiler = false,
                isPreliminary = false,
                helpfulCount = 219,
                episodesWatched = 22,
                url = "https://myanimelist.net/reviews.php?id=900103",
            ),
        )

        else -> listOf(
            MediaReview(
                malId = malId * 10 + 1,
                username = "ArcObserver",
                avatarUrl = null,
                date = "2025-11-15T12:00:00+00:00",
                reviewText = if (mediaType == MediaType.ANIME) {
                    "Consistent direction, memorable framing, and a soundtrack that elevates every turning point. Well worth keeping on your rotation."
                } else {
                    "Sharp panel composition and confident pacing make this one of the easiest series to binge in a single weekend."
                },
                score = 9,
                tags = listOf("Recommended"),
                isSpoiler = false,
                isPreliminary = false,
                helpfulCount = 342,
                episodesWatched = if (mediaType == MediaType.ANIME) 12 else null,
                url = "https://myanimelist.net/${if (mediaType == MediaType.ANIME) "anime" else "manga"}/$malId/reviews",
            ),
            MediaReview(
                malId = malId * 10 + 2,
                username = "WeekendCatalog",
                avatarUrl = null,
                date = "2025-10-02T20:15:00+00:00",
                reviewText = "The midpoint twist reframes the earlier arcs nicely, even if a couple of side threads wrap up faster than expected.",
                score = 8,
                tags = listOf("Mixed Feelings", "Spoiler"),
                isSpoiler = true,
                isPreliminary = false,
                helpfulCount = 128,
                episodesWatched = if (mediaType == MediaType.ANIME) 10 else null,
                url = "https://myanimelist.net/${if (mediaType == MediaType.ANIME) "anime" else "manga"}/$malId/reviews",
            ),
        )
    }

    fun charactersFor(malId: Int, mediaType: MediaType): List<MediaCharacter> = when (malId) {
        52991 -> listOf(
            MediaCharacter(
                malId = 184947,
                name = "Frieren",
                imageUrl = null,
                role = "Main",
                favorites = 19842,
                voiceActors = listOf(
                    VoiceActorCredit(17215, "Tanezaki, Atsumi", null, "Japanese"),
                    VoiceActorCredit(15763, "Ray, Mallorie", null, "English"),
                ),
            ),
            MediaCharacter(
                malId = 185239,
                name = "Fern",
                imageUrl = null,
                role = "Main",
                favorites = 11204,
                voiceActors = listOf(
                    VoiceActorCredit(34194, "Ichinose, Kana", null, "Japanese"),
                    VoiceActorCredit(43433, "Whittle, Jill Harris", null, "English"),
                ),
            ),
            MediaCharacter(
                malId = 185240,
                name = "Stark",
                imageUrl = null,
                role = "Main",
                favorites = 7890,
                voiceActors = listOf(
                    VoiceActorCredit(21299, "Kobayashi, Chiaki", null, "Japanese"),
                    VoiceActorCredit(39812, "Gafford, Jordan Dash Cruz", null, "English"),
                ),
            ),
            MediaCharacter(
                malId = 185241,
                name = "Himmel",
                imageUrl = null,
                role = "Supporting",
                favorites = 9415,
                voiceActors = listOf(
                    VoiceActorCredit(270, "Okamoto, Nobuhiko", null, "Japanese"),
                    VoiceActorCredit(18456, "Wheeler, Clifford Chapin", null, "English"),
                ),
            ),
        )

        57334 -> listOf(
            MediaCharacter(
                malId = 199501,
                name = "Ayase, Momo",
                imageUrl = null,
                role = "Main",
                favorites = 8420,
                voiceActors = listOf(
                    VoiceActorCredit(46848, "Wakayama, Shion", null, "Japanese"),
                    VoiceActorCredit(47112, "Latham, Abby Trott", null, "English"),
                ),
            ),
            MediaCharacter(
                malId = 199502,
                name = "Takakura, Ken",
                imageUrl = null,
                role = "Main",
                favorites = 6310,
                voiceActors = listOf(
                    VoiceActorCredit(16635, "Hanae, Natsuki", null, "Japanese"),
                    VoiceActorCredit(39011, "Beck, AJ", null, "English"),
                ),
            ),
        )

        else -> {
            val includeVa = mediaType == MediaType.ANIME
            listOf(
                MediaCharacter(
                    malId = malId * 100 + 1,
                    name = "Protagonist",
                    imageUrl = null,
                    role = "Main",
                    favorites = 4200,
                    voiceActors = if (includeVa) {
                        listOf(
                            VoiceActorCredit(1, "Sato, Takumi", null, "Japanese"),
                            VoiceActorCredit(2, "Mercer, Alex", null, "English"),
                        )
                    } else {
                        emptyList()
                    },
                ),
                MediaCharacter(
                    malId = malId * 100 + 2,
                    name = "Rival / Partner",
                    imageUrl = null,
                    role = "Supporting",
                    favorites = 2150,
                    voiceActors = if (includeVa) {
                        listOf(VoiceActorCredit(3, "Takahashi, Hana", null, "Japanese"))
                    } else {
                        emptyList()
                    },
                ),
            )
        }
    }

    fun scoreStatsFor(malId: Int, mediaType: MediaType): MediaScoreStats {
        val base = when (malId) {
            52991 -> 900_000
            5114 -> 2_100_000
            9253 -> 1_650_000
            else -> if (mediaType == MediaType.ANIME) 420_000 else 185_000
        }
        val weights = listOf(
            10 to 0.34f,
            9 to 0.28f,
            8 to 0.20f,
            7 to 0.09f,
            6 to 0.04f,
            5 to 0.02f,
            4 to 0.01f,
            3 to 0.008f,
            2 to 0.006f,
            1 to 0.006f,
        )
        val buckets = weights.map { (score, fraction) ->
            ScoreDistributionBucket(
                score = score,
                votes = (base * fraction).toInt(),
                percentage = fraction * 100f,
            )
        }
        return MediaScoreStats(
            watching = (base * 0.14f).toInt(),
            completed = (base * 0.56f).toInt(),
            onHold = (base * 0.06f).toInt(),
            dropped = (base * 0.04f).toInt(),
            planToWatch = (base * 0.20f).toInt(),
            total = base,
            scores = buckets.sortedBy { it.score },
        )
    }

    fun videosFor(malId: Int, mediaType: MediaType): List<MediaVideo> {
        if (mediaType != MediaType.ANIME) return emptyList()
        return listOf(
            MediaVideo(
                title = "Main Trailer",
                thumbnailUrl = null,
                watchUrl = "https://myanimelist.net/anime/$malId/video",
                kind = "Trailer",
            ),
            MediaVideo(
                title = "PV 2 — Official Preview",
                thumbnailUrl = null,
                watchUrl = "https://myanimelist.net/anime/$malId/video",
                kind = "Trailer",
            ),
            MediaVideo(
                title = "Opening Theme Music Video",
                thumbnailUrl = null,
                watchUrl = "https://myanimelist.net/anime/$malId/video",
                kind = "Music Video",
            ),
        )
    }

    fun themesFor(malId: Int, mediaType: MediaType): MediaThemeSongs {
        if (mediaType != MediaType.ANIME) return MediaThemeSongs()
        return when (malId) {
            52991 -> MediaThemeSongs(
                openings = listOf(
                    "\"Yuusha (勇者)\" by YOASOBI (eps 1-16)",
                    "\"Haru (晴る)\" by Yorushika (eps 17-28)",
                ),
                endings = listOf(
                    "\"Anytime Anywhere\" by milet (eps 1-28)",
                    "\"bliss\" by milet (ep 1)",
                ),
            )

            57334 -> MediaThemeSongs(
                openings = listOf("\"Otonoke (オトノケ)\" by Creepy Nuts"),
                endings = listOf("\"TAIDADA\" by ZUTOMAYO"),
            )

            else -> MediaThemeSongs(
                openings = listOf("\"Opening Theme\" (Demo Track)"),
                endings = listOf("\"Ending Theme\" (Demo Track)"),
            )
        }
    }

    fun externalLinksFor(malId: Int, mediaType: MediaType): List<ExternalMediaLink> {
        val segment = if (mediaType == MediaType.ANIME) "anime" else "manga"
        return buildList {
            add(ExternalMediaLink("MyAnimeList", "https://myanimelist.net/$segment/$malId"))
            add(ExternalMediaLink("Official Site", "https://myanimelist.net/$segment/$malId"))
            if (mediaType == MediaType.ANIME) {
                add(ExternalMediaLink("Crunchyroll", "https://www.crunchyroll.com/"))
            }
            add(ExternalMediaLink("Wikipedia", "https://en.wikipedia.org/"))
        }
    }

    fun newsArticles(): List<NewsArticle> = listOf(
        NewsArticle(
            id = "demo-news-1",
            title = "Frieren: Beyond Journey's End Season 2 Reveals Main Visual & Premiere Window",
            summary = "Madhouse returns for the next northern expedition arc with returning leads and a newly previewed orchestral score.",
            imageUrl = null,
            url = "https://myanimelist.net/news",
            publishedAt = "2h ago",
            category = "Sequel",
            source = "MyAnimeList",
        ),
        NewsArticle(
            id = "demo-news-2",
            title = "Original Sci-Fi Thriller Unveils Full-Length Official Trailer",
            summary = "The teaser introduces the main cast, opening theme preview, and a dual-cour broadcast schedule ahead of launch.",
            imageUrl = null,
            url = "https://myanimelist.net/news",
            publishedAt = "5h ago",
            category = "Trailer",
            source = "MyAnimeList",
        ),
        NewsArticle(
            id = "demo-news-3",
            title = "Award-Winning Mystery Manga Announces TV Anime Adaptation",
            summary = "The publisher confirmed the adaptation alongside commemorative illustrations from the original creator and character designer.",
            imageUrl = null,
            url = "https://myanimelist.net/news",
            publishedAt = "1d ago",
            category = "Anime",
            source = "MyAnimeList",
        ),
        NewsArticle(
            id = "demo-news-4",
            title = "Theatrical Feature Film Sets International Screening Dates",
            summary = "Following a strong domestic opening weekend, distributors detailed subtitled and dubbed cinema rollouts.",
            imageUrl = null,
            url = "https://myanimelist.net/news",
            publishedAt = "2d ago",
            category = "Movie",
            source = "MyAnimeList",
        ),
        NewsArticle(
            id = "demo-news-5",
            title = "Historical Fantasy Light Novel Reaches 10 Million Copies in Print",
            summary = "A new bonus volume and short-story booklet were unveiled to celebrate the series milestone.",
            imageUrl = null,
            url = "https://myanimelist.net/news",
            publishedAt = "3d ago",
            category = "Manga",
            source = "MyAnimeList",
        ),
    )

    fun demoArticleDetail(
        url: String,
        title: String,
        summary: String,
        imageUrl: String?,
        publishedAt: String?,
    ): NewsArticleDetail {
        val linkLabel = "Sousou no Frieren"
        val secondParagraph = "In this demo preview, inline references such as $linkLabel open directly inside AniArc's native detail screen."
        val linkStart = secondParagraph.indexOf(linkLabel)
        return NewsArticleDetail(
            url = url,
            title = title,
            author = "AniArc Demo Desk",
            publishedLabel = publishedAt ?: "Demo preview",
            commentsCount = 42,
            heroImageUrl = imageUrl,
            blocks = listOf(
                NewsBodyBlock.Paragraph(text = summary),
                NewsBodyBlock.Paragraph(
                    text = secondParagraph,
                    links = listOf(
                        NewsInlineLink(
                            label = linkLabel,
                            url = "https://myanimelist.net/anime/52991/Sousou_no_Frieren",
                            start = linkStart,
                            end = linkStart + linkLabel.length,
                            malId = 52991,
                            mediaType = MediaType.ANIME,
                        ),
                    ),
                ),
            ),
            relatedMedia = listOf(
                NewsRelatedMedia(
                    malId = 52991,
                    mediaType = MediaType.ANIME,
                    title = linkLabel,
                ),
            ),
        )
    }

    fun entityDetailFor(
        kind: MalEntityKind,
        malId: Int,
        fallbackName: String,
    ): MalEntityDetail {
        val displayName = fallbackName.trim().ifEmpty {
            when (kind) {
                MalEntityKind.PERSON -> "Tanezaki, Atsumi"
                MalEntityKind.CHARACTER -> "Frieren"
                MalEntityKind.PRODUCER -> "Madhouse"
                MalEntityKind.MAGAZINE -> "Shounen Sunday"
            }
        }
        return when (kind) {
            MalEntityKind.PERSON -> MalEntityDetail(
                kind = kind,
                malId = malId,
                name = displayName,
                subtitle = "Japanese Voice Actor • Demo preview",
                about = "Acclaimed voice actor known for nuanced, expressive lead performances " +
                    "across fantasy, slice-of-life, and thriller productions.",
                works = listOf(
                    MalEntityWork(
                        malId = 52991,
                        mediaType = MediaType.ANIME,
                        title = "Sousou no Frieren",
                        roleOrMeta = "Frieren (Main)",
                    ),
                    MalEntityWork(
                        malId = 50265,
                        mediaType = MediaType.ANIME,
                        title = "Spy x Family",
                        roleOrMeta = "Anya Forger (Main)",
                    ),
                ),
            )

            MalEntityKind.CHARACTER -> MalEntityDetail(
                kind = kind,
                malId = malId,
                name = displayName,
                subtitle = "フリーレン • Demo preview",
                about = "An elven mage who journeyed alongside the Hero's Party to defeat the Demon King " +
                    "and now travels the continent to better understand humanity.",
                works = listOf(
                    MalEntityWork(
                        malId = 52991,
                        mediaType = MediaType.ANIME,
                        title = "Sousou no Frieren",
                        roleOrMeta = "Main",
                    ),
                    MalEntityWork(
                        malId = 126287,
                        mediaType = MediaType.MANGA,
                        title = "Sousou no Frieren",
                        roleOrMeta = "Main",
                    ),
                ),
            )

            MalEntityKind.PRODUCER -> MalEntityDetail(
                kind = kind,
                malId = malId,
                name = displayName,
                subtitle = "Studio / Producer • Demo preview",
                about = "Renowned Japanese animation studio celebrated for high-craft television series " +
                    "and theatrical features spanning action, drama, and fantasy.",
                works = listOf(
                    MalEntityWork(
                        malId = 52991,
                        mediaType = MediaType.ANIME,
                        title = "Sousou no Frieren",
                        roleOrMeta = "TV • 9.3",
                    ),
                    MalEntityWork(
                        malId = 11061,
                        mediaType = MediaType.ANIME,
                        title = "Hunter x Hunter (2011)",
                        roleOrMeta = "TV • 9.0",
                    ),
                    MalEntityWork(
                        malId = 1535,
                        mediaType = MediaType.ANIME,
                        title = "Death Note",
                        roleOrMeta = "TV • 8.6",
                    ),
                ),
            )

            MalEntityKind.MAGAZINE -> MalEntityDetail(
                kind = kind,
                malId = malId,
                name = displayName,
                subtitle = "Manga Magazine • Demo preview",
                about = "Serialization anthology featured in Demo Mode. Top-ranked titles serialized here open directly in AniArc.",
                works = listOf(
                    MalEntityWork(
                        malId = 126287,
                        mediaType = MediaType.MANGA,
                        title = "Sousou no Frieren",
                        roleOrMeta = "Manga • 8.9",
                    ),
                ),
            )
        }
    }

    // Matches GenreCategory.EXPLICIT (Ecchi=9, Hentai=12, Erotica=49) in Demo Mode.
    private val explicitGenreIds = setOf(9, 12, 49)

    fun genresFor(type: MediaType, category: GenreCategory): List<MediaGenre> {
        val countOffset = if (type == MediaType.MANGA) 1200 else 0
        val items = when (category) {
            GenreCategory.GENRES -> listOf(
                MediaGenre(1, "Action", 5111 + countOffset, category),
                MediaGenre(2, "Adventure", 4082 + countOffset, category),
                MediaGenre(46, "Award Winning", 254 + countOffset, category),
                MediaGenre(4, "Comedy", 7321 + countOffset, category),
                MediaGenre(8, "Drama", 2954 + countOffset, category),
                MediaGenre(10, "Fantasy", 5642 + countOffset, category),
                MediaGenre(47, "Gourmet", 192 + countOffset, category),
                MediaGenre(14, "Horror", 561 + countOffset, category),
                MediaGenre(7, "Mystery", 936 + countOffset, category),
                MediaGenre(22, "Romance", 2145 + countOffset, category),
                MediaGenre(24, "Sci-Fi", 3210 + countOffset, category),
                MediaGenre(36, "Slice of Life", 1689 + countOffset, category),
                MediaGenre(30, "Sports", 785 + countOffset, category),
                MediaGenre(37, "Supernatural", 1532 + countOffset, category),
                MediaGenre(if (type == MediaType.MANGA) 45 else 41, "Suspense", 432 + countOffset, category),
            )

            GenreCategory.EXPLICIT -> listOf(
                MediaGenre(9, "Ecchi", 812 + countOffset, category),
                MediaGenre(49, "Erotica", 68 + countOffset, category),
                MediaGenre(12, "Hentai", 1659 + countOffset, category),
            )

            GenreCategory.THEMES -> listOf(
                MediaGenre(13, "Historical", 1598 + countOffset, category),
                MediaGenre(62, "Isekai", 412 + countOffset, category),
                MediaGenre(18, "Mecha", 1291 + countOffset, category),
                MediaGenre(19, "Music", 4320 + countOffset, category),
                MediaGenre(40, "Psychological", 434 + countOffset, category),
                MediaGenre(23, "School", 2114 + countOffset, category),
            )

            GenreCategory.DEMOGRAPHICS -> listOf(
                MediaGenre(if (type == MediaType.MANGA) 42 else 43, "Josei", 164 + countOffset, category),
                MediaGenre(15, "Kids", 6520 + countOffset, category),
                MediaGenre(if (type == MediaType.MANGA) 41 else 42, "Seinen", 1043 + countOffset, category),
                MediaGenre(25, "Shoujo", 679 + countOffset, category),
                MediaGenre(27, "Shounen", 2045 + countOffset, category),
            )
        }
        return items.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun mediaByGenre(
        type: MediaType,
        genreId: Int,
        page: Int,
        orderBy: String,
        allowNsfw: Boolean,
    ): GenreMediaPage {
        val safePage = page.coerceAtLeast(1)
        if (safePage > 1) {
            return GenreMediaPage(items = emptyList(), hasNextPage = false, currentPage = safePage)
        }
        if (!allowNsfw && genreId in explicitGenreIds) {
            return GenreMediaPage(items = emptyList(), hasNextPage = false, currentPage = safePage)
        }
        val targetGenreName = GenreCategory.entries
            .flatMap { category -> genresFor(type, category) }
            .firstOrNull { it.id == genreId }
            ?.name
            ?: return GenreMediaPage(items = emptyList(), hasNextPage = false, currentPage = safePage)

        val matched = SeedFixtures.seedMediaItems()
            .filter { item ->
                item.mediaType == type &&
                    item.genres.any { g -> g.equals(targetGenreName, ignoreCase = true) }
            }
        val sorted = if (orderBy == "score") {
            matched.sortedByDescending { it.meanScore ?: 0f }
        } else {
            matched.sortedWith(
                compareBy<MediaItem>(
                    { it.rank ?: Int.MAX_VALUE },
                    { -(it.memberCount ?: 0) },
                ),
            )
        }
        return GenreMediaPage(items = sorted, hasNextPage = false, currentPage = safePage)
    }
}
