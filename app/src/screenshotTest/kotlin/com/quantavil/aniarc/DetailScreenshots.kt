package com.quantavil.aniarc

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.quantavil.aniarc.core.designsystem.components.rememberArtworkScheme
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.fake.SeedFixtures
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.feature.detail.DetailTab
import com.quantavil.aniarc.feature.detail.DetailTabBar
import com.quantavil.aniarc.feature.detail.EntryEditorSheetContent
import com.quantavil.aniarc.feature.detail.components.DetailActionStack
import com.quantavil.aniarc.feature.detail.components.DetailHeroHeader
import com.quantavil.aniarc.feature.detail.tabs.OverviewTabContent

private fun detailSample() = Triple(
    SeedFixtures.seedMediaItems()
        .first { it.malId == 52991 && it.mediaType == MediaType.ANIME }
        .copy(
            popularity = 142,
            memberCount = 1_240_000,
            synopsis = "After a ten-year quest to defeat the Demon King, the elf mage bids farewell to her " +
                "aging companions and sets out on a quiet pilgrimage north to understand human memory.",
        ),
    SeedFixtures.seedUserEntries()
        .first { it.malId == 52991 && it.mediaType == MediaType.ANIME }
        .copy(
            status = ListStatus.CURRENT,
            progress = 12,
            score = 9,
            startDate = "2026-10-04",
            finishDate = null,
            repeatCount = 0,
            notes = "Stunning soundtrack and quiet pacing.",
        ),
    SeedFixtures.seedEnrichments()
        .first { it.malId == 52991 && it.mediaType == MediaType.ANIME },
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@PreviewTest
@Preview(name = "detail_dark", showBackground = true, widthDp = 412, heightDp = 1460)
@Composable
fun DetailDarkPreview() {
    val (media, entry, enrichment) = detailSample()
    AniArcTheme(darkTheme = true, dynamicColor = false, oledBlack = false) {
        val scheme = rememberArtworkScheme(accentHex = enrichment.coverAccentHex, dark = true)
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            motionScheme = MaterialTheme.motionScheme,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    DetailHeroHeader(
                        media = media,
                        enrichment = enrichment,
                        displayTitle = media.displayTitle(TitleLanguage.ENGLISH),
                        effectiveTitleLanguage = TitleLanguage.ENGLISH,
                        dubStatus = DubStatus.DUBBED,
                        showDubBadge = true,
                        heroHeight = 512.dp,
                        wide = false,
                        parallaxOffsetProvider = { 0f },
                        onCycleTitleLanguage = {},
                        onOpenTitleLanguagePicker = {},
                    )
                    DetailActionStack(
                        media = media,
                        entry = entry,
                        onAddCurrent = {},
                        onAddPlanning = {},
                        onIncrement = {},
                        onDecrement = {},
                        onEditClick = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                    DetailTabBar(
                        selectedTab = DetailTab.OVERVIEW,
                        onSelectTab = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 14.dp),
                    )
                    OverviewTabContent(
                        media = media,
                        sourceMaterial = "manga",
                        broadcastInfo = "Fri 23:00 JST",
                        serialization = null,
                        membersCount = media.memberCount,
                        relations = emptyList(),
                        recommendations = emptyList(),
                        enrichmentsMap = emptyMap(),
                        effectiveTitleLanguage = TitleLanguage.ENGLISH,
                        isSynopsisExpanded = false,
                        onToggleSynopsis = {},
                        onOpenDetail = { _, _, _, _ -> },
                        showMetadata = true,
                        videos = listOf(
                            MediaVideo(
                                title = "Official Trailer #2",
                                thumbnailUrl = null,
                                watchUrl = "https://www.youtube.com/watch?v=Iwr1aLEDpe4",
                                kind = "Trailer",
                                youtubeId = "Iwr1aLEDpe4",
                                durationIso = "PT2M18S",
                                views = 2_400_000L,
                            ),
                        ),
                        onPlayVideo = {},
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@PreviewTest
@Preview(name = "entry_editor_dark", showBackground = true, widthDp = 412, heightDp = 880)
@Composable
fun EntryEditorDarkPreview() {
    val (media, entry, enrichment) = detailSample()
    AniArcTheme(darkTheme = true, dynamicColor = false, oledBlack = false) {
        val scheme = rememberArtworkScheme(accentHex = enrichment.coverAccentHex, dark = true)
        MaterialExpressiveTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            motionScheme = MaterialTheme.motionScheme,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxSize(),
            ) {
                EntryEditorSheetContent(
                    media = media,
                    entry = entry,
                    displayTitle = media.displayTitle(TitleLanguage.ENGLISH),
                    bannerUrl = null,
                    posterUrl = null,
                    coverAccentHex = enrichment.coverAccentHex,
                    onSave = {},
                    onRequestDelete = {},
                    onDismiss = {},
                )
            }
        }
    }
}
