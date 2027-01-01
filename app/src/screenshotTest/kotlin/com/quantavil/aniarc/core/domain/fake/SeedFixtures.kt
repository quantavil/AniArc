package com.quantavil.aniarc.core.domain.fake

import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.UserEntry

/**
 * Deterministic 50-item fixture for debug/mock mode and qagent verification.
 * Covers:
 * - All 5 ListStatus values across Anime (30) and Manga (20)
 * - Ongoing titles with totalUnits == null (mapped from MAL 0)
 * - Entries missing AniList bannerImage and coverAccentHex
 * - Unrated entries (score == 0) to verify mean score exclusion
 * - Pre-seeded PENDING_UPDATE and PENDING_DELETE rows
 */
object SeedFixtures {
    const val BASE_NOW_MS: Long = 1_798_540_000_000L // Dec 29, 2026 baseline
    const val BASE_NOW_SEC: Long = 1_798_540_000L

    private val animeSeedData = listOf(
        SeedRow(
            52991, "Sousou no Frieren", "Frieren: Beyond Journey's End", "葬送のフリーレン", "TV", "finished_airing", 28, 24, 9.31f, 1,
            2023, "fall", listOf("Madhouse"), setOf("Adventure", "Drama", "Fantasy"), ListStatus.COMPLETED, 28, 10,
            0xFF7FA6C9.toInt(), true, null,
        ),
        SeedRow(
            5114, "Fullmetal Alchemist: Brotherhood", "Fullmetal Alchemist: Brotherhood", "鋼の錬金術師 FULLMETAL ALCHEMIST", "TV",
            "finished_airing", 64, 24, 9.09f, 2, 2009, "spring", listOf("Bones"),
            setOf("Action", "Adventure", "Drama", "Fantasy"), ListStatus.COMPLETED, 64, 10, 0xFFD96459.toInt(), true, null,
        ),
        SeedRow(
            9253, "Steins;Gate", "Steins;Gate", "シュタインズ・ゲート", "TV", "finished_airing", 24, 24, 9.07f, 3, 2011, "spring",
            listOf("White Fox"), setOf("Drama", "Sci-Fi", "Suspense"), ListStatus.COMPLETED, 24, 9, 0xFF4F7CAC.toInt(), true,
            null,
        ),
        SeedRow(
            57334, "Dandadan", "DAN DA DAN", "ダンダダン", "TV", "currently_airing", 12, 24, 8.62f, 84, 2026, "fall",
            listOf("Science SARU"), setOf("Action", "Comedy", "Supernatural"), ListStatus.CURRENT, 9, 9, 0xFFE85D75.toInt(), true,
            10 to (BASE_NOW_SEC + 15_600L),
        ),
        SeedRow(
            54492, "Kusuriya no Hitorigoto", "The Apothecary Diaries", "薬屋のひとりごと", "TV", "currently_airing", 24, 24, 8.89f, 22,
            2026, "fall", listOf("OLM"), setOf("Drama", "Mystery", "Historical"), ListStatus.CURRENT, 14, 9, 0xFF56A87D.toInt(),
            true, 15 to (BASE_NOW_SEC + 92_400L),
        ),
        SeedRow(
            21, "One Piece", "One Piece", "ONE PIECE", "TV", "currently_airing", null, 24, 8.72f, 52, 1999, "fall",
            listOf("Toei Animation"), setOf("Action", "Adventure", "Fantasy"), ListStatus.CURRENT, 1122, 9, 0xFF3E8EDE.toInt(),
            true, 1123 to (BASE_NOW_SEC + 190_000L),
        ),
        SeedRow(
            55701, "Kimetsu no Yaiba: Hashira Geiko-hen", "Demon Slayer: Hashira Training", "鬼滅の刃 柱稽古編", "TV", "finished_airing",
            8, 24, 8.15f, 410, 2024, "spring", listOf("ufotable"), setOf("Action", "Fantasy"), ListStatus.COMPLETED, 8, 8,
            0xFF8E44AD.toInt(), true, null,
        ),
        SeedRow(
            52299, "Ore dake Level Up na Ken", "Solo Leveling", "俺だけレベルアップな件", "TV", "currently_airing", 13, 24, 8.42f, 175, 2026,
            "fall", listOf("A-1 Pictures"), setOf("Action", "Adventure", "Fantasy"), ListStatus.CURRENT, 7, 8, 0xFF4A6FA5.toInt(),
            true, 8 to (BASE_NOW_SEC + 260_000L),
        ),
        SeedRow(
            40748, "Jujutsu Kaisen", "Jujutsu Kaisen", "呪術廻戦", "TV", "finished_airing", 24, 24, 8.59f, 92, 2020, "fall",
            listOf("MAPPA"), setOf("Action", "Supernatural"), ListStatus.COMPLETED, 24, 8, 0xFFC0392B.toInt(), true, null,
        ),
        SeedRow(
            37521, "Vinland Saga", "Vinland Saga", "ヴィンランド・サガ", "TV", "finished_airing", 24, 24, 8.76f, 42, 2019, "summer",
            listOf("Wit Studio"), setOf("Action", "Adventure", "Drama"), ListStatus.COMPLETED, 24, 9, 0xFF9C6B3B.toInt(), true,
            null,
        ),
        SeedRow(
            44511, "Chainsaw Man", "Chainsaw Man", "チェンソーマン", "TV", "finished_airing", 12, 24, 8.47f, 150, 2022, "fall",
            listOf("MAPPA"), setOf("Action", "Fantasy"), ListStatus.COMPLETED, 12, 8, 0xFFFF6B35.toInt(), true, null,
        ),
        SeedRow(
            32281, "Kimi no Na wa.", "Your Name.", "君の名は。", "MOVIE", "finished_airing", 1, 106, 8.84f, 29, 2016, "summer",
            listOf("CoMix Wave Films"), setOf("Drama", "Supernatural"), ListStatus.COMPLETED, 1, 9, 0xFF5DADE2.toInt(), true,
            null,
        ),
        SeedRow(
            41467, "Bleach: Sennen Kessen-hen", "Bleach: Thousand-Year Blood War", "BLEACH 千年血戦篇", "TV", "currently_airing", 13,
            24, 9.01f, 9, 2026, "fall", listOf("Pierrot Films"), setOf("Action", "Adventure", "Supernatural"), ListStatus.CURRENT,
            11, 0, null, false, 12 to (BASE_NOW_SEC + 340_000L),
        ),
        SeedRow(
            47917, "Bocchi the Rock!", "Bocchi the Rock!", "ぼっち・ざ・ろっく！", "TV", "finished_airing", 12, 24, 8.79f, 36, 2022, "fall",
            listOf("CloverWorks"), setOf("Comedy", "Music"), ListStatus.COMPLETED, 12, 9, 0xFFF48FB1.toInt(), true, null,
        ),
        SeedRow(
            38000, "Kimetsu no Yaiba", "Demon Slayer", "鬼滅の刃", "TV", "finished_airing", 26, 24, 8.45f, 165, 2019, "spring",
            listOf("ufotable"), setOf("Action", "Supernatural"), ListStatus.COMPLETED, 26, 8, null, false, null,
        ),
        SeedRow(
            1535, "Death Note", "Death Note", "DEATH NOTE", "TV", "finished_airing", 37, 23, 8.62f, 85, 2006, "fall",
            listOf("Madhouse"), setOf("Supernatural", "Suspense"), ListStatus.COMPLETED, 37, 9, 0xFF5C6BC0.toInt(), true, null,
        ),
        SeedRow(
            199, "Sen to Chihiro no Kamikakushi", "Spirited Away", "千と千尋の神隠し", "MOVIE", "finished_airing", 1, 124, 8.77f, 40,
            2001, "summer", listOf("Studio Ghibli"), setOf("Adventure", "Award Winning", "Supernatural"), ListStatus.COMPLETED, 1,
            10, 0xFF26A69A.toInt(), true, null,
        ),
        SeedRow(
            11061, "Hunter x Hunter (2011)", "Hunter x Hunter", "HUNTER×HUNTER", "TV", "finished_airing", 148, 23, 9.03f, 8, 2011,
            "fall", listOf("Madhouse"), setOf("Action", "Adventure", "Fantasy"), ListStatus.PAUSED, 76, 9, 0xFF66BB6A.toInt(),
            true, null,
        ),
        SeedRow(
            16498, "Shingeki no Kyojin", "Attack on Titan", "進撃の巨人", "TV", "finished_airing", 25, 24, 8.56f, 110, 2013, "spring",
            listOf("Wit Studio"), setOf("Action", "Award Winning", "Drama"), ListStatus.COMPLETED, 25, 9, 0xFF8D6E63.toInt(),
            true, null,
        ),
        SeedRow(
            52034, "Oshi no Ko", "Oshi no Ko", "推しの子", "TV", "finished_airing", 11, 30, 8.57f, 108, 2023, "spring",
            listOf("Doga Kobo"), setOf("Drama", "Supernatural"), ListStatus.COMPLETED, 11, 8, 0xFFEC407A.toInt(), true, null,
        ),
        SeedRow(
            56805, "Makeine", "Too Many Losing Heroines!", "負けヒロインが多すぎる！", "TV", "finished_airing", 12, 24, 8.18f, 385, 2024,
            "summer", listOf("A-1 Pictures"), setOf("Comedy", "Romance"), ListStatus.PLANNING, 0, 0, 0xFF42A5F5.toInt(), true,
            null,
        ),
        SeedRow(
            58001, "Kagurabachi", "Kagurabachi", "カグラバチ", "TV", "not_yet_aired", null, null, null, null, 2027, "winter",
            listOf("CygamesPictures"), setOf("Action", "Fantasy"), ListStatus.PLANNING, 0, 0, 0xFFB71C1C.toInt(), false, null,
        ),
        SeedRow(
            58002, "Witch Hat Atelier", "Witch Hat Atelier", "とんがり帽子のアトリエ", "TV", "not_yet_aired", null, null, null, null, 2027,
            "winter", listOf("BUG FILMS"), setOf("Adventure", "Fantasy"), ListStatus.PLANNING, 0, 0, 0xFF7E57C2.toInt(), true,
            null,
        ),
        SeedRow(
            50265, "Spy x Family", "SPY x FAMILY", "SPY×FAMILY", "TV", "finished_airing", 12, 24, 8.48f, 145, 2022, "spring",
            listOf("Wit Studio"), setOf("Action", "Comedy"), ListStatus.PAUSED, 5, 0, 0xFFEF5350.toInt(), true, null,
        ),
        SeedRow(
            20, "Naruto", "Naruto", "ナルト", "TV", "finished_airing", 220, 23, 8.01f, 640, 2002, "fall", listOf("Pierrot"),
            setOf("Action", "Adventure", "Fantasy"), ListStatus.PAUSED, 130, 7, null, false, null,
        ),
        SeedRow(
            31964, "Boku no Hero Academia", "My Hero Academia", "僕のヒーローアカデミア", "TV", "finished_airing", 13, 24, 7.84f, 920, 2016,
            "spring", listOf("Bones"), setOf("Action"), ListStatus.DROPPED, 4, 5, 0xFF4CAF50.toInt(), true, null,
        ),
        SeedRow(
            22319, "Tokyo Ghoul", "Tokyo Ghoul", "東京喰種", "TV", "finished_airing", 12, 24, 7.79f, 1020, 2014, "summer",
            listOf("Pierrot"), setOf("Action", "Fantasy", "Horror"), ListStatus.DROPPED, 6, 4, 0xFFD32F2F.toInt(), false, null,
        ),
        SeedRow(
            30276, "One Punch Man", "One Punch Man", "ワンパンマン", "TV", "finished_airing", 12, 24, 8.49f, 140, 2015, "fall",
            listOf("Madhouse"), setOf("Action", "Comedy"), ListStatus.CURRENT, 11, 8, 0xFFFFCA28.toInt(), true, null,
            SyncState.PENDING_UPDATE,
        ),
        SeedRow(
            33, "Kenpuu Denki Berserk", "Berserk", "剣風伝奇ベルセルク", "TV", "finished_airing", 25, 24, 8.59f, 95, 1997, "fall",
            listOf("OLM"), setOf("Action", "Adventure", "Drama", "Fantasy"), ListStatus.PLANNING, 0, 0, null, false, null,
        ),
        SeedRow(
            17074, "Monogatari Series: Second Season", "Monogatari Series", "物語シリーズ", "TV", "finished_airing", 26, 24, 8.76f, 44,
            2013, "summer", listOf("Shaft"), setOf("Comedy", "Mystery", "Romance", "Supernatural"), ListStatus.DROPPED, 2, 0,
            null, false, null, SyncState.PENDING_DELETE,
        ),
    )

    private val mangaSeedData = listOf(
        SeedRow(
            2, "Berserk", "Berserk", "ベルセルク", "MANGA", "currently_publishing", null, null, 9.47f, 1, 1989, null,
            listOf("Kentaro Miura"), setOf("Action", "Adventure", "Drama", "Fantasy"), ListStatus.CURRENT, 376, 10,
            0xFFB71C1C.toInt(), true, null,
        ),
        SeedRow(
            1706, "JoJo no Kimyou na Bouken Part 7", "Steel Ball Run", "ジョジョの奇妙な冒険 Part7", "MANGA", "finished", 95, null, 9.30f,
            2, 2004, null, listOf("Hirohiko Araki"), setOf("Action", "Adventure", "Mystery"), ListStatus.COMPLETED, 95, 10,
            0xFF00ACC1.toInt(), true, null,
        ),
        SeedRow(
            656, "Vagabond", "Vagabond", "バガボンド", "MANGA", "on_hiatus", 327, null, 9.24f, 3, 1998, null, listOf("Takehiko Inoue"),
            setOf("Action", "Adventure", "Historical"), ListStatus.PAUSED, 184, 9, 0xFF5D4037.toInt(), true, null,
        ),
        SeedRow(
            13, "One Piece", "One Piece", "ONE PIECE", "MANGA", "currently_publishing", null, null, 9.22f, 4, 1997, null,
            listOf("Eiichiro Oda"), setOf("Action", "Adventure", "Fantasy"), ListStatus.CURRENT, 1131, 9, 0xFF1E88E5.toInt(),
            true, null,
        ),
        SeedRow(
            1, "Monster", "Monster", "MONSTER", "MANGA", "finished", 162, null, 9.15f, 5, 1994, null, listOf("Naoki Urasawa"),
            setOf("Drama", "Mystery", "Suspense"), ListStatus.COMPLETED, 162, 10, 0xFF455A64.toInt(), true, null,
        ),
        SeedRow(
            51, "Slam Dunk", "Slam Dunk", "SLAM DUNK", "MANGA", "finished", 276, null, 9.08f, 6, 1990, null,
            listOf("Takehiko Inoue"), setOf("Sports", "Drama"), ListStatus.PLANNING, 0, 0, 0xFFE53935.toInt(), false, null,
        ),
        SeedRow(
            642, "Vinland Saga", "Vinland Saga", "ヴィンランド・サガ", "MANGA", "currently_publishing", null, null, 9.05f, 8, 2005, null,
            listOf("Makoto Yukimura"), setOf("Action", "Adventure", "Drama"), ListStatus.CURRENT, 214, 9, 0xFF8D6E63.toInt(),
            true, null,
        ),
        SeedRow(
            126287, "Sousou no Frieren", "Frieren: Beyond Journey's End", "葬送のフリーレン", "MANGA", "currently_publishing", null, null,
            8.85f, 25, 2020, null, listOf("Kanehito Yamada"), setOf("Adventure", "Drama", "Fantasy"), ListStatus.CURRENT, 134, 9,
            0xFF90CAF9.toInt(), true, null,
        ),
        SeedRow(
            116778, "Chainsaw Man", "Chainsaw Man", "チェンソーマン", "MANGA", "currently_publishing", null, null, 8.71f, 45, 2018, null,
            listOf("Tatsuki Fujimoto"), setOf("Action", "Fantasy"), ListStatus.CURRENT, 182, 8, 0xFFEF6C00.toInt(), true, null,
            SyncState.PENDING_UPDATE,
        ),
        SeedRow(
            121496, "Solo Leveling", "Solo Leveling", "나 혼자만 레벨업", "MANHWA", "finished", 201, null, 8.66f, 58, 2018, null,
            listOf("DUBU"), setOf("Action", "Adventure", "Fantasy"), ListStatus.COMPLETED, 201, 8, 0xFF5C6BC0.toInt(), true, null,
        ),
        SeedRow(
            148112, "Kagurabachi", "Kagurabachi", "カグラバチ", "MANGA", "currently_publishing", null, null, 8.44f, 155, 2023, null,
            listOf("Takeru Hokazono"), setOf("Action", "Fantasy"), ListStatus.CURRENT, 58, 0, null, false, null,
        ),
        SeedRow(
            4632, "Oyasumi Punpun", "Goodnight Punpun", "おやすみプンプン", "MANGA", "finished", 147, null, 9.01f, 12, 2007, null,
            listOf("Inio Asano"), setOf("Drama", "Slice of Life"), ListStatus.COMPLETED, 147, 9, 0xFF3949AB.toInt(), true, null,
        ),
        SeedRow(
            104213, "Tongari Boushi no Atelier", "Witch Hat Atelier", "とんがり帽子のアトリエ", "MANGA", "currently_publishing", null, null,
            8.59f, 90, 2016, null, listOf("Kamome Shirahama"), setOf("Adventure", "Fantasy"), ListStatus.PLANNING, 0, 0,
            0xFFAB47BC.toInt(), true, null,
        ),
        SeedRow(
            100028, "Dungeon Meshi", "Delicious in Dungeon", "ダンジョン飯", "MANGA", "finished", 97, null, 8.68f, 64, 2014, null,
            listOf("Ryoko Kui"), setOf("Adventure", "Comedy", "Fantasy", "Gourmet"), ListStatus.COMPLETED, 97, 9,
            0xFF8BC34A.toInt(), true, null,
        ),
        SeedRow(
            133769, "Dandadan", "DAN DA DAN", "ダンダダン", "MANGA", "currently_publishing", null, null, 8.52f, 120, 2021, null,
            listOf("Yukinobu Tatsu"), setOf("Action", "Comedy", "Supernatural"), ListStatus.CURRENT, 174, 9, 0xFFEC407A.toInt(),
            false, null,
        ),
        SeedRow(
            33327, "Tokyo Ghoul", "Tokyo Ghoul", "東京喰種", "MANGA", "finished", 144, null, 8.54f, 112, 2011, null,
            listOf("Sui Ishida"), setOf("Action", "Fantasy", "Horror"), ListStatus.PAUSED, 42, 7, null, false, null,
        ),
        SeedRow(
            122429, "Ao Ashi", "Aoashi", "アオアシ", "MANGA", "currently_publishing", null, null, 8.41f, 175, 2015, null,
            listOf("Yugo Kobayashi"), setOf("Sports", "Drama"), ListStatus.PLANNING, 0, 0, null, false, null,
        ),
        SeedRow(
            113138, "Jujutsu Kaisen", "Jujutsu Kaisen", "呪術廻戦", "MANGA", "finished", 271, null, 8.21f, 340, 2018, null,
            listOf("Gege Akutami"), setOf("Action", "Supernatural"), ListStatus.DROPPED, 140, 6, 0xFF757575.toInt(), false, null,
        ),
        SeedRow(
            96792, "Kimetsu no Yaiba", "Demon Slayer", "鬼滅の刃", "MANGA", "finished", 205, null, 8.19f, 360, 2016, null,
            listOf("Koyoharu Gotouge"), setOf("Action", "Supernatural"), ListStatus.DROPPED, 50, 0, null, false, null,
        ),
        SeedRow(
            121111, "Omniscient Reader's Viewpoint", "Omniscient Reader", "전지적 독자 시점", "MANHWA", "currently_publishing", null,
            null, 8.63f, 70, 2020, null, listOf("Sing Shong"), setOf("Action", "Adventure", "Fantasy"), ListStatus.PLANNING, 0, 0,
            0xFF29B6F6.toInt(), true, null, SyncState.PENDING_DELETE,
        ),
    )

    fun seedMediaItems(): List<MediaItem> = animeSeedData.mapIndexed { i, row -> row.toMediaItem(MediaType.ANIME, i) } +
        mangaSeedData.mapIndexed { i, row -> row.toMediaItem(MediaType.MANGA, i + 100) }

    fun seedUserEntries(): List<UserEntry> = animeSeedData.mapIndexed { i, row -> row.toUserEntry(MediaType.ANIME, i) } +
        mangaSeedData.mapIndexed { i, row -> row.toUserEntry(MediaType.MANGA, i + 100) }

    fun seedEnrichments(): List<AiringEnrichment> = animeSeedData.mapNotNull { it.toEnrichment(MediaType.ANIME) } +
        mangaSeedData.mapNotNull { it.toEnrichment(MediaType.MANGA) }

    fun seedRelations(): List<MediaRelation> = listOf(
        MediaRelation(52991, MediaType.ANIME, 126287, MediaType.MANGA, "ADAPTATION", "Frieren: Beyond Journey's End", null),
        MediaRelation(126287, MediaType.MANGA, 52991, MediaType.ANIME, "ADAPTATION", "Frieren: Beyond Journey's End (Anime)", null),
        MediaRelation(57334, MediaType.ANIME, 133769, MediaType.MANGA, "ADAPTATION", "DAN DA DAN (Manga)", null),
        MediaRelation(133769, MediaType.MANGA, 57334, MediaType.ANIME, "ADAPTATION", "DAN DA DAN (Anime)", null),
        MediaRelation(44511, MediaType.ANIME, 116778, MediaType.MANGA, "ADAPTATION", "Chainsaw Man (Manga)", null),
        MediaRelation(37521, MediaType.ANIME, 642, MediaType.MANGA, "ADAPTATION", "Vinland Saga (Manga)", null),
        MediaRelation(55701, MediaType.ANIME, 38000, MediaType.ANIME, "PREQUEL", "Demon Slayer", null),
        MediaRelation(38000, MediaType.ANIME, 55701, MediaType.ANIME, "SEQUEL", "Demon Slayer: Hashira Training", null),
        MediaRelation(33, MediaType.ANIME, 2, MediaType.MANGA, "ADAPTATION", "Berserk (Manga)", null),
        MediaRelation(21, MediaType.ANIME, 13, MediaType.MANGA, "ADAPTATION", "One Piece (Manga)", null),
    )

    private data class SeedRow(
        val malId: Int,
        val romaji: String,
        val english: String?,
        val native: String?,
        val format: String,
        val airingStatus: String,
        val totalUnits: Int?,
        val avgDuration: Int?,
        val meanScore: Float?,
        val rank: Int?,
        val year: Int?,
        val season: String?,
        val creators: List<String>,
        val genres: Set<String>,
        val status: ListStatus,
        val progress: Int,
        val score: Int,
        val accentHex: Int?,
        val hasBanner: Boolean,
        val nextAiring: Pair<Int, Long>?,
        val syncState: SyncState = SyncState.SYNCED,
    ) {
        fun toMediaItem(type: MediaType, index: Int): MediaItem = MediaItem(
            malId = malId,
            anilistId = if (hasBanner) 100_000 + malId else null,
            mediaType = type,
            titleRomaji = romaji,
            titleEnglish = english,
            titleNative = native,
            posterUrl = null,
            format = format,
            airingStatus = airingStatus,
            totalUnits = totalUnits,
            totalVolumes = if (type == MediaType.MANGA) totalUnits?.let { (it / 10).coerceAtLeast(1) } else null,
            averageDurationMin = avgDuration,
            meanScore = meanScore,
            rank = rank,
            popularity = 10 + index * 17,
            releaseYear = year,
            season = season,
            studiosOrAuthors = creators,
            genres = genres,
            synopsis = "A critically acclaimed $format entry in the AniArc demo catalog showcasing " +
                "live MyAnimeList sync, expressive typography, and instant list tracking for ${english ?: romaji}.",
            updatedAtEpochMs = BASE_NOW_MS - index * 3_600_000L,
        )

        fun toUserEntry(type: MediaType, index: Int): UserEntry = UserEntry(
            malId = malId,
            mediaType = type,
            status = status,
            progress = progress,
            volumesProgress = if (type == MediaType.MANGA) progress / 10 else 0,
            score = score,
            repeatCount = 0,
            startDate = if (status != ListStatus.PLANNING) "2026-01-12" else null,
            finishDate = if (status == ListStatus.COMPLETED) "2026-09-28" else null,
            notes = if (index == 0) "Masterpiece pacing and soundtrack." else null,
            isFavorite = score == 10,
            updatedAtEpochMs = BASE_NOW_MS - index * 1_800_000L,
            syncState = syncState,
        )

        fun toEnrichment(type: MediaType): AiringEnrichment? {
            if (!hasBanner && accentHex == null && nextAiring == null) return null
            return AiringEnrichment(
                malId = malId,
                mediaType = type,
                anilistId = 100_000 + malId,
                bannerUrl = null,
                hdCoverUrl = null,
                coverAccentHex = accentHex,
                nextEpisodeNumber = nextAiring?.first,
                nextAiringAtEpochSec = nextAiring?.second,
                fetchedAtEpochMs = 0L, // Trigger live AniList enrichment for crisp artwork in demo mode.
            )
        }
    }
}
