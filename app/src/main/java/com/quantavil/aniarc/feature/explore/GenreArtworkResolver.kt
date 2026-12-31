@file:Suppress("MatchingDeclarationName")

package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.core.designsystem.components.expressiveSquish
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedAction
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedAdventure
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedComedy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedDrama
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedFantasy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedHistorical
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedHorror
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedMecha
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedMusic
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedMystery
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedRomance
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSchool
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSciFi
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSeason
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSliceOfLife
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSports
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSupernatural
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSuspense
import com.quantavil.aniarc.core.designsystem.theme.artworkColorScheme
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.GenreCategory
import com.quantavil.aniarc.core.domain.model.MediaGenre
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap
import kotlin.math.abs

@Immutable
internal data class ExploreTileArtwork(
    val seasonalUrl: String?,
    val rankingsUrl: String?,
    val genreUrls: ImmutableMap<String, String>,
)

private data class ArtworkCandidate(
    val item: MediaItem,
    val url: String,
    val qualityTier: Int, // 0 = banner, 1 = hdCover, 2 = poster
    val sourceOrder: Int,
    val franchiseKeys: Set<String>,
)

// Ordered for maximum hue separation across sequential fallback indices.
internal val ALL_GENRE_SEEDS: List<Color> = listOf(
    GenreSeedAction,
    GenreSeedSciFi,
    GenreSeedRomance,
    GenreSeedAdventure,
    GenreSeedFantasy,
    GenreSeedComedy,
    GenreSeedSupernatural,
    GenreSeedSports,
    GenreSeedHorror,
    GenreSeedMecha,
    GenreSeedSchool,
    GenreSeedMystery,
    GenreSeedHistorical,
    GenreSeedMusic,
    GenreSeedSliceOfLife,
    GenreSeedSuspense,
    GenreSeedDrama,
    GenreSeedSeason,
)

private val lightGenreTileSchemes: Map<Color, ColorScheme> by lazy {
    ALL_GENRE_SEEDS.associateWith { artworkColorScheme(it, dark = false) }
}

private val darkGenreTileSchemes: Map<Color, ColorScheme> by lazy {
    ALL_GENRE_SEEDS.associateWith { artworkColorScheme(it, dark = true) }
}

internal fun genreTileColorScheme(seedColor: Color, dark: Boolean): ColorScheme {
    val cache = if (dark) darkGenreTileSchemes else lightGenreTileSchemes
    return cache[seedColor] ?: artworkColorScheme(seedColor, dark)
}

private val GENRE_SEED_RULES: List<Pair<List<String>, Color>> = listOf(
    listOf("action", "martial", "combat", "military", "war") to GenreSeedAction,
    listOf("adventure", "isekai", "survival") to GenreSeedAdventure,
    listOf("drama", "showbiz", "theat") to GenreSeedDrama,
    listOf("suspense", "thriller") to GenreSeedSuspense,
    listOf("supernatural", "vampire", "myth", "occult") to GenreSeedSupernatural,
    listOf("music", "idol", "performing") to GenreSeedMusic,
    listOf("school", "educational") to GenreSeedSchool,
    listOf("historical", "samurai", "period") to GenreSeedHistorical,
    listOf("mecha", "robot", "cyber") to GenreSeedMecha,
    listOf("fantasy", "magic", "mahou") to GenreSeedFantasy,
    listOf("sci-fi", "scifi", "space", "time") to GenreSeedSciFi,
    listOf("romance", "love", "shoujo", "josei", "harem", "ecchi") to GenreSeedRomance,
    listOf("mystery", "psych", "detective") to GenreSeedMystery,
    listOf("slice of life", "iyashikei", "gourmet", "pet", "child", "kids", "workplace") to GenreSeedSliceOfLife,
    listOf("sport", "racing", "strategy game", "video game", "game") to GenreSeedSports,
    listOf("comedy", "parody", "gag", "award") to GenreSeedComedy,
    listOf("horror", "gore", "erotica", "hentai") to GenreSeedHorror,
    listOf("seinen", "shounen", "avant garde") to GenreSeedSeason,
)

private val GENRE_ICON_RULES: List<Pair<List<String>, ImageVector>> = listOf(
    listOf("action", "survival", "gore") to Icons.Rounded.LocalFireDepartment,
    listOf("adventure", "isekai") to Icons.Rounded.Explore,
    listOf("mecha", "robot") to Icons.Rounded.PrecisionManufacturing,
    listOf("sci-fi", "scifi", "space") to Icons.Rounded.RocketLaunch,
    listOf("supernatural", "occult") to Icons.Rounded.NightlightRound,
    listOf("fantasy", "magic", "myth", "mahou") to Icons.Rounded.AutoAwesome,
    listOf("romance", "love", "harem") to Icons.Rounded.Favorite,
    listOf("mystery", "psych", "detective", "thriller") to Icons.Rounded.Psychology,
    listOf("slice of life", "gourmet", "iyashikei") to Icons.Rounded.Coffee,
    listOf("comedy", "gag", "parody") to Icons.Rounded.SentimentVerySatisfied,
    listOf("suspense") to Icons.Rounded.Visibility,
    listOf("horror", "vampire", "dark", "noire") to Icons.Rounded.DarkMode,
    listOf("martial", "combat", "samurai") to Icons.Rounded.SportsMartialArts,
    listOf("sport", "racing", "strategy game", "video game", "game") to Icons.Rounded.EmojiEvents,
    listOf("military", "war") to Icons.Rounded.MilitaryTech,
    listOf("historical") to Icons.Rounded.HistoryEdu,
    listOf("school", "educational") to Icons.Rounded.School,
    listOf("music", "idol", "performing") to Icons.Rounded.MusicNote,
    listOf("workplace") to Icons.Rounded.Work,
    listOf("award") to Icons.Rounded.WorkspacePremium,
    listOf("team", "shounen", "seinen", "shoujo", "josei") to Icons.Rounded.Groups,
    listOf("drama", "theat", "showbiz") to Icons.Rounded.TheaterComedy,
    listOf("science", "time", "medical") to Icons.Rounded.Science,
    listOf("pet", "anthropomorphic") to Icons.Rounded.Pets,
    listOf("kids", "child") to Icons.Rounded.ChildCare,
)

internal fun resolveGenreSeedColor(
    genreName: String,
    previousRowColors: Set<Color> = emptySet(),
    seedIndex: Int = 0,
): Color {
    val lower = genreName.trim().lowercase()
    val preferred = GENRE_SEED_RULES.firstOrNull { (keys, _) ->
        keys.any { key -> key in lower }
    }?.second ?: ALL_GENRE_SEEDS[(abs(lower.hashCode()) + seedIndex) % ALL_GENRE_SEEDS.size]

    if (preferred !in previousRowColors) return preferred

    val start = ALL_GENRE_SEEDS.indexOf(preferred).takeIf { it >= 0 } ?: (seedIndex % ALL_GENRE_SEEDS.size)
    for (offset in 1 until ALL_GENRE_SEEDS.size) {
        val candidate = ALL_GENRE_SEEDS[(start + offset) % ALL_GENRE_SEEDS.size]
        if (candidate !in previousRowColors) return candidate
    }
    return preferred
}

internal fun resolveGenreDirectoryColors(genres: List<MediaGenre>): List<Color> {
    if (genres.isEmpty()) return emptyList()
    val result = ArrayList<Color>(genres.size)

    // Featured tile at index 0.
    val featuredColor = resolveGenreSeedColor(genres[0].name, emptySet(), seedIndex = 0)
    result.add(featuredColor)

    var prevRowColors: Set<Color> = setOf(featuredColor)
    var index = 1
    while (index < genres.size) {
        val currentRowColors = HashSet<Color>(2)
        val rowEnd = (index + 2).coerceAtMost(genres.size)
        for (i in index until rowEnd) {
            val forbidden = HashSet<Color>(prevRowColors.size + currentRowColors.size)
            forbidden.addAll(prevRowColors)
            forbidden.addAll(currentRowColors)
            val chosen = resolveGenreSeedColor(genres[i].name, forbidden, seedIndex = i)
            result.add(chosen)
            currentRowColors.add(chosen)
        }
        prevRowColors = currentRowColors
        index = rowEnd
    }
    return result
}

internal fun resolveGenreIcon(name: String, category: GenreCategory?): ImageVector {
    val lower = name.trim().lowercase()
    return GENRE_ICON_RULES.firstOrNull { (keys, _) ->
        keys.any { key -> key in lower }
    }?.second ?: when (category) {
        GenreCategory.GENRES -> Icons.Rounded.Category
        GenreCategory.THEMES -> Icons.Rounded.Style
        GenreCategory.DEMOGRAPHICS -> Icons.Rounded.Groups
        GenreCategory.EXPLICIT -> Icons.Rounded.WarningAmber
        null -> Icons.Rounded.Category
    }
}

private val SUBTITLE_SPLIT_REGEX = Regex("""(?::\s+|：|\s+[–—-]\s*)""")
private val PAREN_SUFFIX_REGEX = Regex("""\s*[\(\[].*?[\)\]]\s*$""")
private val TRAILING_NOISE_REGEX = Regex(
    """\s+(?:the\s+final\s+season|final\s+season|the\s+animation|the\s+movie|movie|ova|ona|specials?|recap|picture\s+drama|r\d+)$""",
)
private val TRAILING_PART_REGEX = Regex("""\s+(?:part|cour|season)\s+(?:\d+|i{1,3}|iv|v|vi{0,3})$""")
private val TRAILING_ORDINAL_SEASON_REGEX = Regex("""\s+\d+(?:st|nd|rd|th)\s+season$""")
private val TRAILING_SHORT_SEASON_REGEX = Regex("""\s+s\d+$""")
private val TRAILING_ROMAN_REGEX = Regex("""\s+(?:ii|iii|iv|v|vi|vii|viii)$""")
private val TRAILING_DIGIT_REGEX = Regex("""\s+[02-9]$""")
private val NON_ALNUM_SPACE_REGEX = Regex("""[^a-z0-9\s]+""")
private val MULTI_SPACE_REGEX = Regex("""\s+""")

internal fun normalizeFranchiseKey(rawTitle: String): String {
    var s = rawTitle.trim().lowercase()
    if (s.isEmpty()) return ""

    // Split off subtitles (preserving prefixes like "Re:Zero" where ':' has no trailing space).
    val splitMatch = SUBTITLE_SPLIT_REGEX.find(s)
    if (splitMatch != null && splitMatch.range.first >= 2) {
        s = s.substring(0, splitMatch.range.first).trim()
    }

    // Iteratively strip trailing season / part / format suffixes (e.g. "Season 3 Part 2").
    var previous: String
    do {
        previous = s
        s = s.replace(PAREN_SUFFIX_REGEX, "").trim()
        s = s.replace(TRAILING_NOISE_REGEX, "").trim()
        s = s.replace(TRAILING_PART_REGEX, "").trim()
        s = s.replace(TRAILING_ORDINAL_SEASON_REGEX, "").trim()
        s = s.replace(TRAILING_SHORT_SEASON_REGEX, "").trim()
        s = s.replace(TRAILING_ROMAN_REGEX, "").trim()
        val withoutDigit = s.replace(TRAILING_DIGIT_REGEX, "").trim()
        if (withoutDigit.length >= 4) {
            s = withoutDigit
        }
        s = s.trimEnd('!', '?', '.', '\'', '°', ':', ';', '-', '–', '—', ',')
    } while (s != previous && s.isNotEmpty())

    val cleaned = s
        .replace(NON_ALNUM_SPACE_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
    if (cleaned.length >= 2) return cleaned

    return rawTitle.trim().lowercase()
        .replace(NON_ALNUM_SPACE_REGEX, " ")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
}

internal fun buildFranchiseKeys(item: MediaItem): Set<String> {
    val keys = LinkedHashSet<String>(2)
    item.titleEnglish?.takeIf { it.isNotBlank() }?.let { english ->
        val key = normalizeFranchiseKey(english)
        if (key.isNotEmpty()) keys.add(key)
    }
    if (item.titleRomaji.isNotBlank()) {
        val key = normalizeFranchiseKey(item.titleRomaji)
        if (key.isNotEmpty()) keys.add(key)
    }
    return keys
}

private class GenreArtworkPool(
    private val candidates: List<ArtworkCandidate>,
) {
    private val usedMalIds = HashSet<Int>()
    private val usedUrls = HashSet<String>()
    private val usedFranchiseKeys = HashSet<String>()

    fun claimBest(predicate: (ArtworkCandidate) -> Boolean = { true }): String? {
        val chosen = candidates.firstOrNull { candidate ->
            candidate.item.malId !in usedMalIds &&
                candidate.url !in usedUrls &&
                candidate.franchiseKeys.none { it in usedFranchiseKeys } &&
                predicate(candidate)
        } ?: return null

        usedMalIds.add(chosen.item.malId)
        usedUrls.add(chosen.url)
        usedFranchiseKeys.addAll(chosen.franchiseKeys)
        return chosen.url
    }

    companion object {
        fun create(
            primaryItems: List<MediaItem>,
            cachedItems: List<MediaItem>,
            enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment>,
        ): GenreArtworkPool {
            val seenIds = HashSet<Int>()
            val candidates = ArrayList<ArtworkCandidate>(primaryItems.size + cachedItems.size)
            var order = 0

            fun addAll(items: List<MediaItem>) {
                for (item in items) {
                    if (seenIds.add(item.malId)) {
                        val enrich = enrichmentsMap[item.malId to item.mediaType]
                        val banner = enrich?.bannerUrl?.takeIf { it.isNotBlank() }
                        val hdCover = enrich?.hdCoverUrl?.takeIf { it.isNotBlank() }
                        val poster = item.posterUrl?.takeIf { it.isNotBlank() }
                        val urlAndTier = when {
                            banner != null -> banner to 0
                            hdCover != null -> hdCover to 1
                            poster != null -> poster to 2
                            else -> null
                        }
                        if (urlAndTier != null) {
                            candidates.add(
                                ArtworkCandidate(
                                    item = item,
                                    url = urlAndTier.first,
                                    qualityTier = urlAndTier.second,
                                    sourceOrder = order++,
                                    franchiseKeys = buildFranchiseKeys(item),
                                ),
                            )
                        }
                    }
                }
            }

            addAll(primaryItems)
            addAll(cachedItems)

            candidates.sortWith(
                compareBy<ArtworkCandidate> { it.qualityTier }
                    .thenBy { it.sourceOrder },
            )
            return GenreArtworkPool(candidates)
        }
    }
}

private fun normalizeGenreMatchToken(name: String): String = name.trim().lowercase()
    .replace(NON_ALNUM_SPACE_REGEX, "")

private fun MediaItem.matchesGenreName(targetName: String, targetToken: String): Boolean = genres.any { genre ->
    genre.equals(targetName, ignoreCase = true) ||
        (targetToken.isNotEmpty() && normalizeGenreMatchToken(genre) == targetToken)
}

internal fun resolveExploreTileArtwork(
    mediaType: MediaType,
    seasonalItems: List<MediaItem>,
    cachedArtworkItems: List<MediaItem>,
    enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment>,
    genreMatchNames: List<String>,
): ExploreTileArtwork {
    val activePrimary = if (mediaType == MediaType.ANIME) seasonalItems else emptyList()
    val pool = GenreArtworkPool.create(
        primaryItems = activePrimary,
        cachedItems = cachedArtworkItems,
        enrichmentsMap = enrichmentsMap,
    )

    // Seasonal launcher always prefers an active seasonal anime when available.
    val seasonalUrl = if (mediaType == MediaType.ANIME && seasonalItems.isNotEmpty()) {
        val seasonalIds = seasonalItems.mapTo(HashSet(seasonalItems.size)) { it.malId }
        pool.claimBest { it.item.malId in seasonalIds } ?: pool.claimBest()
    } else if (mediaType == MediaType.MANGA && seasonalItems.isNotEmpty()) {
        val seasonalPool = GenreArtworkPool.create(
            primaryItems = seasonalItems,
            cachedItems = emptyList(),
            enrichmentsMap = enrichmentsMap,
        )
        seasonalPool.claimBest()
    } else {
        pool.claimBest()
    }

    val rankingsUrl = pool.claimBest()

    val genreUrls = LinkedHashMap<String, String>(genreMatchNames.size)
    for (matchName in genreMatchNames) {
        val token = normalizeGenreMatchToken(matchName)
        val matchedUrl = pool.claimBest { candidate ->
            candidate.item.matchesGenreName(matchName, token)
        }
        if (matchedUrl != null) {
            genreUrls[matchName] = matchedUrl
        }
    }

    return ExploreTileArtwork(
        seasonalUrl = seasonalUrl,
        rankingsUrl = rankingsUrl,
        genreUrls = genreUrls.toImmutableMap(),
    )
}

internal fun resolveGenreDirectoryArtwork(
    genres: List<MediaGenre>,
    cachedArtworkItems: List<MediaItem>,
    enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment>,
): ImmutableMap<Int, String> {
    if (genres.isEmpty() || cachedArtworkItems.isEmpty()) {
        return emptyMap<Int, String>().toImmutableMap()
    }
    val pool = GenreArtworkPool.create(
        primaryItems = emptyList(),
        cachedItems = cachedArtworkItems,
        enrichmentsMap = enrichmentsMap,
    )
    val result = LinkedHashMap<Int, String>(genres.size)
    for (genre in genres) {
        val token = normalizeGenreMatchToken(genre.name)
        val matchedUrl = pool.claimBest { candidate ->
            candidate.item.matchesGenreName(genre.name, token)
        }
        if (matchedUrl != null) {
            result[genre.id] = matchedUrl
        }
    }
    return result.toImmutableMap()
}

@Composable
internal fun GenreBentoTile(
    title: String,
    icon: ImageVector,
    seedColor: Color,
    dark: Boolean,
    imageUrl: String?,
    height: Dp,
    cornerRadius: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    topEndLabel: String? = null,
    isFeatured: Boolean = false,
    titleStyle: TextStyle = MaterialTheme.typography.titleLarge,
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val scheme = remember(seedColor, dark) { genreTileColorScheme(seedColor, dark) }
    val container = scheme.primaryContainer
    val content = scheme.onPrimaryContainer
    val secondarySheen = scheme.secondaryContainer.copy(alpha = 0.34f)
    val containerGradient = remember(container, secondarySheen) {
        Brush.linearGradient(
            colors = listOf(
                container,
                container.copy(alpha = 0.88f),
                secondarySheen,
            ),
        )
    }

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(cornerRadius),
        color = container,
        contentColor = content,
        modifier = modifier
            .height(height)
            .expressiveSquish(interaction, 0.96f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(containerGradient),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                val imageRequest = remember(context, imageUrl) {
                    ImageRequest.Builder(context)
                        .data(imageUrl)
                        .crossfade(200)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .fillMaxWidth(if (isFeatured) 0.68f else 0.72f)
                        .drawWithCache {
                            val horizontalScrim = Brush.horizontalGradient(
                                0f to container,
                                0.72f to Color.Transparent,
                            )
                            val verticalScrim = Brush.verticalGradient(
                                0.25f to Color.Transparent,
                                1f to container.copy(alpha = 0.88f),
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(horizontalScrim)
                                drawRect(verticalScrim)
                            }
                        },
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content.copy(alpha = 0.11f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 8.dp, y = 10.dp)
                        .size(if (isFeatured) 82.dp else 56.dp),
                )
            }

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .size(22.dp),
            )

            if (!topEndLabel.isNullOrBlank()) {
                Surface(
                    shape = CircleShape,
                    color = container.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                ) {
                    Text(
                        text = topEndLabel,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = content.copy(alpha = 0.86f),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(
                    text = title,
                    style = titleStyle,
                    fontWeight = if (isFeatured) FontWeight.Black else FontWeight.ExtraBold,
                    color = content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = content.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
