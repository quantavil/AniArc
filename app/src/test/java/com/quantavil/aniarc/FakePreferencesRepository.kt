package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.BadgeCorner
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MainTab
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakePreferencesRepository(
    initial: AppPreferences = AppPreferences(),
) : PreferencesRepository {
    private val flow = MutableStateFlow(initial)
    override val currentPreferences: AppPreferences
        get() = flow.value
    override val preferences: Flow<AppPreferences> = flow
    override suspend fun setThemeMode(mode: ThemeMode) {
        flow.value = flow.value.copy(themeMode = mode)
    }
    override suspend fun setDynamicColor(enabled: Boolean) {
        flow.value = flow.value.copy(dynamicColor = enabled)
    }
    override suspend fun setOledBlack(enabled: Boolean) {
        flow.value = flow.value.copy(oledBlack = enabled)
    }
    override suspend fun setPerTitleAccent(enabled: Boolean) {
        flow.value = flow.value.copy(perTitleAccent = enabled)
    }
    override suspend fun setTitleLanguage(language: TitleLanguage) {
        flow.value = flow.value.copy(titleLanguage = language)
    }
    override suspend fun setShowDubBadge(enabled: Boolean) {
        flow.value = flow.value.copy(showDubBadge = enabled)
    }
    override suspend fun setDubLanguage(language: DubLanguage) {
        flow.value = flow.value.copy(dubLanguage = language)
    }
    override suspend fun setDubConfidence(confidence: DubConfidence) {
        flow.value = flow.value.copy(dubConfidence = confidence)
    }
    override suspend fun setAutoStartDate(enabled: Boolean) {
        flow.value = flow.value.copy(autoStartDate = enabled)
    }
    override suspend fun setAutoComplete(enabled: Boolean) {
        flow.value = flow.value.copy(autoComplete = enabled)
    }
    override suspend fun setAiringNotifications(enabled: Boolean) {
        flow.value = flow.value.copy(airingNotifications = enabled)
    }
    override suspend fun setAllowNsfw(enabled: Boolean) {
        flow.value = flow.value.copy(allowNsfw = enabled)
    }
    override suspend fun setLastLibraryMediaType(type: MediaType) {
        flow.value = flow.value.copy(lastLibraryMediaType = type)
    }
    override suspend fun setLastActiveTab(tab: MainTab) {
        flow.value = flow.value.copy(lastActiveTab = tab)
    }
    override suspend fun setLibraryGridMode(gridMode: Boolean) {
        flow.value = flow.value.copy(libraryGridMode = gridMode)
    }
    override suspend fun setLibraryGridColumns(columns: Int) {
        flow.value = flow.value.copy(libraryGridColumns = if (columns == 2) 2 else 3)
    }
    override suspend fun setShowMalScoreBadge(enabled: Boolean) {
        flow.value = flow.value.copy(showMalScoreBadge = enabled)
    }
    override suspend fun setMalScoreBadgeCorner(corner: BadgeCorner) {
        flow.value = flow.value.copy(malScoreBadgeCorner = corner)
    }
    override suspend fun setShowUserScoreBadge(enabled: Boolean) {
        flow.value = flow.value.copy(showUserScoreBadge = enabled)
    }
    override suspend fun setUserScoreBadgeCorner(corner: BadgeCorner) {
        flow.value = flow.value.copy(userScoreBadgeCorner = corner)
    }
    override suspend fun setDubBadgeCorner(corner: BadgeCorner) {
        flow.value = flow.value.copy(dubBadgeCorner = corner)
    }
    override suspend fun resetLibraryCardSettings() {
        flow.value = flow.value.copy(
            libraryGridColumns = AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS,
            showMalScoreBadge = true,
            malScoreBadgeCorner = BadgeCorner.TOP_START,
            showUserScoreBadge = true,
            userScoreBadgeCorner = BadgeCorner.TOP_END,
            showDubBadge = true,
            dubBadgeCorner = BadgeCorner.BOTTOM_START,
        )
    }
    override suspend fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean) = Unit
    override suspend fun setHomeSectionOrder(order: List<HomeSection>) = Unit
    override suspend fun resetHomeFeedSettings() = Unit
    override suspend fun addRecentSearch(query: String) {
        flow.value = flow.value.copy(recentSearches = (listOf(query) + flow.value.recentSearches).distinct())
    }
    override suspend fun removeRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
    override suspend fun setAuthSession(username: String, avatarUrl: String?) {
        flow.value = flow.value.copy(isSignedIn = true, isGuestMode = false, username = username, avatarUrl = avatarUrl)
    }
    override suspend fun setGuestMode(enabled: Boolean) {
        flow.value = flow.value.copy(isGuestMode = enabled)
    }
    override suspend fun setLastSyncedEpochMs(epochMs: Long) = Unit
    override suspend fun applyBackupPreferences(imported: AppPreferences) {
        flow.value = imported
    }
    override suspend fun clearAuthSession() {
        flow.value = flow.value.copy(isSignedIn = false, isGuestMode = false)
    }
    override suspend fun setActiveTracker(provider: TrackerProvider) {
        flow.value = flow.value.copy(activeTracker = provider)
    }
    override suspend fun setAniListAuthSession(
        username: String,
        avatarUrl: String?,
        scoreFormat: ScoreFormat,
    ) {
        flow.value = flow.value.copy(
            anilistSignedIn = true,
            isGuestMode = false,
            anilistUsername = username,
            anilistAvatarUrl = avatarUrl,
            anilistScoreFormat = scoreFormat,
        )
    }
    override suspend fun setAniListScoreFormat(format: ScoreFormat) {
        flow.value = flow.value.copy(anilistScoreFormat = format)
    }
    override suspend fun clearAniListAuthSession() {
        flow.value = flow.value.copy(
            anilistSignedIn = false,
            anilistUsername = null,
            anilistAvatarUrl = null,
        )
    }
}
