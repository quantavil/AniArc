package com.quantavil.aniarc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.CardBadgeConfig
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.LibraryItem
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.feature.library.LibraryPosterGridCard
import com.quantavil.aniarc.feature.library.LibrarySegmentedListRow
import com.quantavil.aniarc.feature.library.LibraryTopSection

private fun fixtureItems(): List<LibraryItem> {
    val media = SeedFixtures.seedMediaItems()
    val entriesByKey = SeedFixtures.seedUserEntries().associateBy { it.malId to it.mediaType }
    val enrichByKey = SeedFixtures.seedEnrichments().associateBy { it.malId to it.mediaType }
    return media.mapNotNull { item ->
        val key = item.malId to item.mediaType
        val entry = entriesByKey[key] ?: return@mapNotNull null
        LibraryItem(
            media = item,
            entry = entry,
            enrichment = enrichByKey[key],
        )
    }
}

private fun pickGridSamples(): List<Pair<LibraryItem, DubStatus>> {
    val items = fixtureItems()
    val byKey = items.associateBy { it.media.malId to it.media.mediaType }
    return listOfNotNull(
        byKey[57334 to MediaType.ANIME]?.let { it to DubStatus.DUBBED }, // Dandadan (airing, current)
        byKey[52991 to MediaType.ANIME]?.let { it to DubStatus.DUBBED }, // Frieren (completed)
        byKey[21 to MediaType.ANIME]?.let { it to DubStatus.PARTIAL_DUB }, // One Piece (ongoing, null total)
        byKey[30276 to MediaType.ANIME]?.let { it to DubStatus.SUB_ONLY }, // One Punch Man (pending update)
    )
}

private fun pickListSamples(): List<Pair<LibraryItem, DubStatus>> {
    val items = fixtureItems()
    val byKey = items.associateBy { it.media.malId to it.media.mediaType }
    return listOfNotNull(
        byKey[57334 to MediaType.ANIME]?.let { it to DubStatus.DUBBED },
        byKey[54492 to MediaType.ANIME]?.let { it to DubStatus.PARTIAL_DUB },
        byKey[30276 to MediaType.ANIME]?.let { it to DubStatus.SUB_ONLY },
        byKey[2 to MediaType.MANGA]?.let { it to DubStatus.UNKNOWN },
    )
}

@Composable
private fun LibraryGridPreviewContent(
    darkTheme: Boolean,
    oledBlack: Boolean,
) {
    val samples = pickGridSamples()
    AniArcTheme(
        darkTheme = darkTheme,
        dynamicColor = false,
        oledBlack = oledBlack,
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                samples.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { (item, dub) ->
                            Box(modifier = Modifier.weight(1f)) {
                                LibraryPosterGridCard(
                                    item = item,
                                    titleLanguage = TitleLanguage.ENGLISH,
                                    badgeConfig = CardBadgeConfig(),
                                    dubStatus = dub,
                                    onClick = {},
                                    onLongClick = {},
                                    onDecrement = {},
                                    onPlusOne = {},
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryListPreviewContent(
    darkTheme: Boolean,
    oledBlack: Boolean,
) {
    val samples = pickListSamples()
    AniArcTheme(
        darkTheme = darkTheme,
        dynamicColor = false,
        oledBlack = oledBlack,
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                samples.forEachIndexed { index, (item, dub) ->
                    LibrarySegmentedListRow(
                        item = item,
                        index = index,
                        count = samples.size,
                        titleLanguage = TitleLanguage.ENGLISH,
                        badgeConfig = CardBadgeConfig(),
                        dubStatus = dub,
                        onClick = {},
                        onLongClick = {},
                        onDecrement = {},
                        onPlusOne = {},
                        onDecrementVolume = {},
                        onPlusOneVolume = {},
                    )
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "library_grid_dark", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
fun LibraryGridDarkPreview() {
    LibraryGridPreviewContent(darkTheme = true, oledBlack = false)
}

@PreviewTest
@Preview(name = "library_grid_oled", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
fun LibraryGridOledPreview() {
    LibraryGridPreviewContent(darkTheme = true, oledBlack = true)
}

@PreviewTest
@Preview(name = "library_grid_light", showBackground = true, widthDp = 412, heightDp = 760)
@Composable
fun LibraryGridLightPreview() {
    LibraryGridPreviewContent(darkTheme = false, oledBlack = false)
}

@PreviewTest
@Preview(name = "library_list_dark", showBackground = true, widthDp = 412, heightDp = 560)
@Composable
fun LibraryListDarkPreview() {
    LibraryListPreviewContent(darkTheme = true, oledBlack = false)
}

@PreviewTest
@Preview(name = "library_grid_3col_dark", showBackground = true, widthDp = 412, heightDp = 360)
@Composable
fun LibraryGrid3ColDarkPreview() {
    val samples = pickGridSamples().take(3)
    AniArcTheme(
        darkTheme = true,
        dynamicColor = false,
        oledBlack = false,
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                samples.forEach { (item, dub) ->
                    Box(modifier = Modifier.weight(1f)) {
                        LibraryPosterGridCard(
                            item = item,
                            titleLanguage = TitleLanguage.ENGLISH,
                            badgeConfig = CardBadgeConfig(),
                            dubStatus = dub,
                            onClick = {},
                            onLongClick = {},
                            onDecrement = {},
                            onPlusOne = {},
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTopSectionPreviewContent(
    darkTheme: Boolean,
    selectedStatus: ListStatus?,
    oledBlack: Boolean = false,
) {
    val statusCounts = mapOf(
        ListStatus.CURRENT to 12,
        ListStatus.PLANNING to 8,
        ListStatus.COMPLETED to 42,
        ListStatus.PAUSED to 3,
        ListStatus.DROPPED to 2,
        null to 67,
    )
    AniArcTheme(
        darkTheme = darkTheme,
        dynamicColor = false,
        oledBlack = oledBlack,
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            LibraryTopSection(
                subtitle = "67 entries",
                mediaType = MediaType.ANIME,
                gridMode = true,
                query = "",
                activeFilterCount = 0,
                selectedStatus = selectedStatus,
                statusCounts = statusCounts,
                onSelectMediaType = {},
                onToggleGridMode = {},
                onOpenFilters = {},
                onOpenSettings = {},
                onQueryChange = {},
                onSelectStatus = {},
                bleedHorizontal = 0.dp,
            )
        }
    }
}

@PreviewTest
@Preview(name = "library_top_current_dark", showBackground = true, widthDp = 412, heightDp = 340)
@Composable
fun LibraryTopCurrentDarkPreview() {
    LibraryTopSectionPreviewContent(darkTheme = true, selectedStatus = ListStatus.CURRENT)
}

@PreviewTest
@Preview(name = "library_top_current_light", showBackground = true, widthDp = 412, heightDp = 340)
@Composable
fun LibraryTopCurrentLightPreview() {
    LibraryTopSectionPreviewContent(darkTheme = false, selectedStatus = ListStatus.CURRENT)
}

@PreviewTest
@Preview(name = "library_top_dropped_dark", showBackground = true, widthDp = 820, heightDp = 340)
@Composable
fun LibraryTopDroppedDarkPreview() {
    LibraryTopSectionPreviewContent(darkTheme = true, selectedStatus = ListStatus.DROPPED)
}

@PreviewTest
@Preview(name = "library_top_dropped_light", showBackground = true, widthDp = 820, heightDp = 340)
@Composable
fun LibraryTopDroppedLightPreview() {
    LibraryTopSectionPreviewContent(darkTheme = false, selectedStatus = ListStatus.DROPPED)
}
