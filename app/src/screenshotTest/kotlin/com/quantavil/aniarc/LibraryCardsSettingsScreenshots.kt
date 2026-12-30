package com.quantavil.aniarc

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.feature.settings.LibraryCardsSettingsContent

@PreviewTest
@Preview(name = "library_cards_settings_dark", showBackground = true, widthDp = 412, heightDp = 960)
@Composable
fun LibraryCardsSettingsDarkPreview() {
    AniArcTheme(darkTheme = true, dynamicColor = false, oledBlack = false) {
        LibraryCardsSettingsContent(
            preferences = AppPreferences(
                libraryGridColumns = 3,
                showMalScoreBadge = true,
                malScoreBadgeCorner = BadgeCorner.TOP_START,
                showUserScoreBadge = true,
                userScoreBadgeCorner = BadgeCorner.TOP_END,
                showDubBadge = true,
                dubBadgeCorner = BadgeCorner.BOTTOM_START,
            ),
            onBack = {},
            onReset = {},
            onSelectColumns = {},
            onToggleMalScore = {},
            onSelectMalScoreCorner = {},
            onToggleUserScore = {},
            onSelectUserScoreCorner = {},
            onToggleDubBadge = {},
            onSelectDubBadgeCorner = {},
        )
    }
}
