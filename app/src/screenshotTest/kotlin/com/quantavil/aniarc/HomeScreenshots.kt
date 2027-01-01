package com.quantavil.aniarc

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.quantavil.aniarc.core.designsystem.components.HeroBannerItem
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.fake.FakeDetailExtras
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.feature.home.HomeScreenContent
import com.quantavil.aniarc.feature.home.HomeUiState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet

private fun buildHomeFixtureState(): HomeUiState {
    val allMedia = SeedFixtures.seedMediaItems()
    val allEntries = SeedFixtures.seedUserEntries()
    val allEnrichments = SeedFixtures.seedEnrichments()
    val entriesByAnime = allEntries.filter { it.mediaType == MediaType.ANIME }.associateBy { it.mediaKey }
    val entriesByManga = allEntries.filter { it.mediaType == MediaType.MANGA }.associateBy { it.mediaKey }
    val enrichByKey = allEnrichments.associateBy { it.mediaKey to it.mediaType }

    val libraryItems = allMedia.mapNotNull { media ->
        val entry = when (media.mediaType) {
            MediaType.ANIME -> entriesByAnime[media.mediaKey]
            MediaType.MANGA -> entriesByManga[media.mediaKey]
        } ?: return@mapNotNull null
        LibraryItem(
            media = media,
            entry = entry,
            enrichment = enrichByKey[media.mediaKey to media.mediaType],
        )
    }

    val animeMedia = allMedia.filter { it.mediaType == MediaType.ANIME }
    val mangaMedia = allMedia.filter { it.mediaType == MediaType.MANGA }
    val airingCatalogItems = animeMedia
        .filter { enrichByKey[it.mediaKey to MediaType.ANIME]?.nextEpisodeNumber != null }
        .ifEmpty { animeMedia.filter { it.airingStatus == "currently_airing" } }
        .take(5)
    val suggestedAnimeItems = animeMedia
        .sortedByDescending { it.meanScore ?: 0f }
        .drop(2)
        .take(4)
    val upcomingAnimeItems = animeMedia
        .filter { it.airingStatus == "not_yet_aired" }
        .ifEmpty { animeMedia.reversed() }
        .take(8)
    val popularAnimeItems = animeMedia
        .sortedWith(
            compareBy<MediaItem> { it.popularity ?: Int.MAX_VALUE }
                .thenByDescending { it.meanScore ?: 0f },
        )
        .take(10)

    val heroItems = animeMedia
        .filter { enrichByKey[it.mediaKey to MediaType.ANIME]?.coverAccentHex != null }
        .take(5)
        .map { media ->
            val enrich = enrichByKey[media.mediaKey to MediaType.ANIME]
            val entry = entriesByAnime[media.mediaKey]
            HeroBannerItem(
                malId = media.malId,
                mediaType = MediaType.ANIME,
                mediaKey = media.mediaKey,
                anilistId = media.anilistId,
                title = media.displayTitle(TitleLanguage.ENGLISH),
                bannerUrl = enrich?.bannerUrl,
                posterUrl = enrich?.hdCoverUrl ?: media.posterUrl,
                coverAccentHex = enrich?.coverAccentHex,
                meanScore = media.meanScore,
                format = media.format,
                seasonLabel = listOfNotNull(
                    media.season?.replaceFirstChar(Char::uppercaseChar),
                    media.releaseYear?.toString(),
                ).joinToString(" ").ifBlank { null },
                nextEpisodeNumber = enrich?.nextEpisodeNumber,
                nextAiringAtEpochSec = enrich?.nextAiringAtEpochSec,
                status = entry?.status,
                progress = entry?.progress ?: 0,
                totalUnits = media.totalUnits,
            )
        }

    return HomeUiState(
        isLoading = false,
        isRefreshing = false,
        isOffline = false,
        pendingSyncCount = 2,
        titleLanguage = TitleLanguage.ENGLISH,
        heroItems = heroItems.toImmutableList(),
        newsItems = FakeDetailExtras.newsArticles().toImmutableList(),
        airingCatalogItems = airingCatalogItems.toImmutableList(),
        suggestedAnimeItems = suggestedAnimeItems.toImmutableList(),
        topSeasonalItems = animeMedia.sortedByDescending { it.meanScore ?: 0f }.take(10).toImmutableList(),
        upcomingAnimeItems = upcomingAnimeItems.toImmutableList(),
        popularAnimeItems = popularAnimeItems.toImmutableList(),
        popularMangaItems = mangaMedia.sortedByDescending { it.meanScore ?: 0f }.take(8).toImmutableList(),
        enabledSections = HomeSection.entries.filterNot {
            it == HomeSection.TOP_ANIME || it == HomeSection.TOP_MANGA
        }.toImmutableSet(),
        sectionOrder = HomeSection.entries.toImmutableList(),
        entriesByAnimeKey = entriesByAnime.toImmutableMap(),
        entriesByMangaKey = entriesByManga.toImmutableMap(),
        enrichmentsByKey = enrichByKey.toImmutableMap(),
        username = "Quantavil",
        avatarUrl = null,
    )
}

@Composable
private fun HomePreview(
    darkTheme: Boolean,
    oledBlack: Boolean,
) {
    AniArcTheme(
        darkTheme = darkTheme,
        dynamicColor = false,
        oledBlack = oledBlack,
    ) {
        HomeScreenContent(
            uiState = buildHomeFixtureState(),
            onRefresh = {},
            onOpenDetail = { _, _, _, _ -> },
            onOpenSettings = {},
            onCustomizeHome = {},
            onOpenExplore = {},
            onOpenSeasonalChart = { _, _ -> },
            onOpenRankings = { _, _ -> },
            onOpenNews = {},
            onTrailerClick = {},
        )
    }
}

@PreviewTest
@Preview(name = "home_dark", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun HomeDarkPreview() {
    HomePreview(darkTheme = true, oledBlack = false)
}

@PreviewTest
@Preview(name = "home_oled", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun HomeOledPreview() {
    HomePreview(darkTheme = true, oledBlack = true)
}

@PreviewTest
@Preview(name = "home_full_dark", showBackground = true, widthDp = 412, heightDp = 3000)
@Composable
fun HomeFullDarkPreview() {
    HomePreview(darkTheme = true, oledBlack = false)
}
