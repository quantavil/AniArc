package com.quantavil.aniarc

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.feature.settings.HomeFeedSettingsContent

private fun buildHomeFeedSettingsFixture(): AppPreferences = AppPreferences(
    homeSectionOrder = HomeSection.entries.map { it.name },
    disabledHomeSections = setOf(
        HomeSection.TOP_ANIME.name,
        HomeSection.TOP_MANGA.name,
    ),
)

@Composable
private fun HomeFeedSettingsPreview(
    darkTheme: Boolean,
    oledBlack: Boolean,
) {
    AniArcTheme(
        darkTheme = darkTheme,
        dynamicColor = false,
        oledBlack = oledBlack,
    ) {
        HomeFeedSettingsContent(
            preferences = buildHomeFeedSettingsFixture(),
            onBack = {},
            onReset = {},
            onToggleSection = { _, _ -> },
            onReorder = {},
        )
    }
}

@PreviewTest
@Preview(name = "home_feed_settings_dark", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun HomeFeedSettingsDarkPreview() {
    HomeFeedSettingsPreview(darkTheme = true, oledBlack = false)
}

@PreviewTest
@Preview(name = "home_feed_settings_oled", showBackground = true, widthDp = 412, heightDp = 915)
@Composable
fun HomeFeedSettingsOledPreview() {
    HomeFeedSettingsPreview(darkTheme = true, oledBlack = true)
}
