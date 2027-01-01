@file:Suppress("MatchingDeclarationName")

package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.domain.model.MediaKey
import java.util.Locale

sealed interface AniListLinkTarget {
    data class Anime(
        val anilistId: Int,
        val mediaKey: MediaKey = MediaKey.forAniList(anilistId),
    ) : AniListLinkTarget

    data class Manga(
        val anilistId: Int,
        val mediaKey: MediaKey = MediaKey.forAniList(anilistId),
    ) : AniListLinkTarget

    data class Character(
        val anilistId: Int,
    ) : AniListLinkTarget

    data class Staff(
        val anilistId: Int,
    ) : AniListLinkTarget

    data class Studio(
        val anilistId: Int,
    ) : AniListLinkTarget

    data class External(
        val url: String,
    ) : AniListLinkTarget
}

private val ANILIST_ENTITY_URL_REGEX =
    Regex(
        pattern = """^https?://(?:www\.)?anilist\.co/(anime|manga|character|staff|studio)/(\d+)(?:/[^?#]*)?(?:[?#].*)?$""",
        option = RegexOption.IGNORE_CASE,
    )

fun parseAniListLinkTarget(url: String): AniListLinkTarget {
    val trimmed = url.trim()
    val match = ANILIST_ENTITY_URL_REGEX.matchEntire(trimmed) ?: return AniListLinkTarget.External(trimmed)
    val kind = match.groupValues[1].lowercase(Locale.ROOT)
    val id = match.groupValues[2].toIntOrNull()?.takeIf { it > 0 } ?: return AniListLinkTarget.External(trimmed)
    return when (kind) {
        "anime" -> AniListLinkTarget.Anime(anilistId = id)
        "manga" -> AniListLinkTarget.Manga(anilistId = id)
        "character" -> AniListLinkTarget.Character(anilistId = id)
        "staff" -> AniListLinkTarget.Staff(anilistId = id)
        "studio" -> AniListLinkTarget.Studio(anilistId = id)
        else -> AniListLinkTarget.External(trimmed)
    }
}
