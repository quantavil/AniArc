package com.quantavil.aniarc.core.network.jikan

import com.quantavil.aniarc.core.domain.model.MalEntityDetail
import com.quantavil.aniarc.core.domain.model.MalEntityKind
import com.quantavil.aniarc.core.domain.model.MalEntityWork
import com.quantavil.aniarc.core.domain.model.MediaType
import java.util.Locale

private const val MAX_ENTITY_WORKS = 30

internal fun mapPersonEntityDetail(
    dto: JikanPersonFullDto,
    malId: Int,
    fallbackName: String,
): MalEntityDetail {
    val name = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackName.trim()
    val nativeName = listOfNotNull(
        dto.familyName?.trim()?.takeIf { it.isNotEmpty() },
        dto.givenName?.trim()?.takeIf { it.isNotEmpty() },
    ).joinToString(" ").takeIf { it.isNotEmpty() }
    val subtitle = buildList {
        nativeName?.let(::add)
        dto.birthday?.take(10)?.takeIf { it.isNotBlank() }?.let { add("Born $it") }
        dto.alternateNames.firstOrNull { it.isNotBlank() }?.takeIf { it != nativeName }?.let(::add)
    }.joinToString(" • ").takeIf { it.isNotEmpty() }

    val works = LinkedHashMap<Pair<MediaType, Int>, MalEntityWork>()
    dto.voices.forEach { voice ->
        val roleMeta = buildList {
            voice.character?.name?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            voice.role?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }.joinToString(" • ").takeIf { it.isNotEmpty() }
        works.addEntityWork(MediaType.ANIME, voice.anime, roleMeta)
    }
    dto.anime.forEach { credit ->
        works.addEntityWork(MediaType.ANIME, credit.anime, credit.position?.trim()?.takeIf { it.isNotEmpty() })
    }
    dto.manga.forEach { credit ->
        works.addEntityWork(MediaType.MANGA, credit.manga, credit.position?.trim()?.takeIf { it.isNotEmpty() })
    }

    return MalEntityDetail(
        kind = MalEntityKind.PERSON,
        malId = malId,
        name = name,
        imageUrl = dto.images?.bestUrl(),
        subtitle = subtitle,
        about = dto.about?.trim()?.takeIf { it.isNotEmpty() },
        works = works.values.take(MAX_ENTITY_WORKS),
    )
}

internal fun mapCharacterEntityDetail(
    dto: JikanCharacterFullDto,
    malId: Int,
    fallbackName: String,
): MalEntityDetail {
    val name = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackName.trim()
    val subtitle = buildList {
        dto.nameKanji?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        dto.nicknames.firstOrNull { it.isNotBlank() }?.let { add("aka $it") }
    }.joinToString(" • ").takeIf { it.isNotEmpty() }

    val works = LinkedHashMap<Pair<MediaType, Int>, MalEntityWork>()
    dto.anime.forEach { edge ->
        works.addEntityWork(MediaType.ANIME, edge.anime, edge.role?.trim()?.takeIf { it.isNotEmpty() })
    }
    dto.manga.forEach { edge ->
        works.addEntityWork(MediaType.MANGA, edge.manga, edge.role?.trim()?.takeIf { it.isNotEmpty() })
    }

    return MalEntityDetail(
        kind = MalEntityKind.CHARACTER,
        malId = malId,
        name = name,
        imageUrl = dto.images?.bestUrl(),
        subtitle = subtitle,
        about = dto.about?.trim()?.takeIf { it.isNotEmpty() },
        works = works.values.take(MAX_ENTITY_WORKS),
    )
}

internal fun mapProducerEntityDetail(
    info: JikanProducerFullDto?,
    animeList: List<JikanTopAnimeDto>,
    malId: Int,
    fallbackName: String,
): MalEntityDetail {
    val titles = info?.titles.orEmpty()
    val defaultTitle = titles.firstTitleOfType("Default")
        ?: titles.firstOrNull { !it.title.isNullOrBlank() }?.title
    val japaneseTitle = titles.firstTitleOfType("Japanese")
    val name = defaultTitle?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackName.trim()
    val subtitle = buildList {
        japaneseTitle?.trim()?.takeIf { it.isNotEmpty() && it != name }?.let(::add)
        info?.established?.take(10)?.takeIf { it.isNotBlank() }?.let { add("Est. $it") }
        info?.count?.takeIf { it > 0 }?.let { add("$it titles") }
    }.joinToString(" • ").takeIf { it.isNotEmpty() }

    val works = animeList.mapNotNull { anime ->
        toEntityWork(anime.malId, MediaType.ANIME, anime.title, anime.images?.bestUrl(), anime.type, anime.score)
    }.distinctBy { it.mediaType to it.malId }.take(MAX_ENTITY_WORKS)

    return MalEntityDetail(
        kind = MalEntityKind.PRODUCER,
        malId = malId,
        name = name,
        imageUrl = info?.images?.bestUrl(),
        subtitle = subtitle,
        about = info?.about?.trim()?.takeIf { it.isNotEmpty() },
        works = works,
    )
}

internal fun mapMagazineEntityDetail(
    mangaList: List<JikanMangaSummaryDto>,
    malId: Int,
    fallbackName: String,
): MalEntityDetail {
    val works = mangaList.mapNotNull { manga ->
        toEntityWork(manga.malId, MediaType.MANGA, manga.title, manga.images?.bestUrl(), manga.type, manga.score)
    }.distinctBy { it.mediaType to it.malId }.take(MAX_ENTITY_WORKS)
    val name = fallbackName.trim().ifEmpty { "Magazine #$malId" }
    return MalEntityDetail(
        kind = MalEntityKind.MAGAZINE,
        malId = malId,
        name = name,
        subtitle = if (works.isNotEmpty()) "${works.size} top serialized titles" else null,
        works = works,
    )
}

private fun MutableMap<Pair<MediaType, Int>, MalEntityWork>.addEntityWork(
    mediaType: MediaType,
    ref: JikanMediaRefDto?,
    roleOrMeta: String?,
) {
    if (ref == null || ref.malId <= 0) return
    val title = ref.title?.trim()?.takeIf { it.isNotEmpty() } ?: return
    putIfAbsent(
        mediaType to ref.malId,
        MalEntityWork(
            malId = ref.malId,
            mediaType = mediaType,
            title = title,
            imageUrl = ref.images?.bestUrl(),
            roleOrMeta = roleOrMeta,
        ),
    )
}

private fun List<JikanProducerTitleDto>.firstTitleOfType(type: String): String? = firstOrNull { entry ->
    entry.type.equals(type, ignoreCase = true) && !entry.title.isNullOrBlank()
}?.title

private fun toEntityWork(
    malId: Int,
    mediaType: MediaType,
    rawTitle: String?,
    imageUrl: String?,
    type: String?,
    score: Float?,
): MalEntityWork? {
    val title = rawTitle?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (malId <= 0) return null
    val meta = buildList {
        type?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        score?.takeIf { it > 0f }?.let { add(String.format(Locale.US, "%.1f", it)) }
    }.joinToString(" • ").takeIf { it.isNotEmpty() }
    return MalEntityWork(
        malId = malId,
        mediaType = mediaType,
        title = title,
        imageUrl = imageUrl,
        roleOrMeta = meta,
    )
}
