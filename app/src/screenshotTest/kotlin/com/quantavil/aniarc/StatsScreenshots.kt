package com.quantavil.aniarc

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.StatsCalculator
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.SyncState
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.feature.stats.StatsContent
import com.quantavil.aniarc.feature.stats.StatsUiState
import kotlinx.collections.immutable.toImmutableList

private fun buildStatsFixture(): StatsUiState {
    val mediaMap = SeedFixtures.seedMediaItems().associateBy { it.malId to it.mediaType }
    val enrichMap = SeedFixtures.seedEnrichments().associateBy { it.malId to it.mediaType }
    val items = SeedFixtures.seedUserEntries()
        .filter { it.syncState != SyncState.PENDING_DELETE && it.mediaType == MediaType.ANIME }
        .mapNotNull { entry ->
            val media = mediaMap[entry.malId to entry.mediaType] ?: return@mapNotNull null
            LibraryItem(
                media = media,
                entry = entry,
                enrichment = enrichMap[entry.malId to entry.mediaType],
            )
        }
    return StatsUiState(
        selectedScope = MediaType.ANIME,
        stats = StatsCalculator.compute(items),
        topRatedItems = items.filter { it.entry.score > 0 }.sortedByDescending { it.entry.score }.take(10).toImmutableList(),
        titleLanguage = TitleLanguage.ENGLISH,
    )
}

@Composable
private fun StatsPreview(darkTheme: Boolean, oledBlack: Boolean) {
    AniArcTheme(
        darkTheme = darkTheme,
        dynamicColor = false,
        oledBlack = oledBlack,
    ) {
        StatsContent(
            uiState = buildStatsFixture(),
            onSelectScope = {},
            onToggleScoreBar = {},
            onSelectStatusMode = {},
            onSelectGenreMode = {},
            onSelectTasteMode = {},
            onOpenSettings = {},
            onOpenDetail = { _, _, _, _ -> },
        )
    }
}

@PreviewTest
@Preview(name = "stats_dark", showBackground = true, widthDp = 412, heightDp = 2400)
@Composable
fun StatsDarkPreview() {
    StatsPreview(darkTheme = true, oledBlack = false)
}

@PreviewTest
@Preview(name = "stats_oled", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun StatsOledPreview() {
    StatsPreview(darkTheme = true, oledBlack = true)
}
