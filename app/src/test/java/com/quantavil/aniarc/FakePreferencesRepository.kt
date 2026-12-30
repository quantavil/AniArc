package com.quantavil.aniarc

import com.quantavil.aniarc.core.domain.model.AppPreferences
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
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
    override suspend fun setLastLibraryMediaType(type: MediaType) {
        flow.value = flow.value.copy(lastLibraryMediaType = type)
    }
    override suspend fun setLibraryGridMode(gridMode: Boolean) {
        flow.value = flow.value.copy(libraryGridMode = gridMode)
    }
    override suspend fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean) = Unit
    override suspend fun setHomeSectionOrder(order: List<HomeSection>) = Unit
    override suspend fun resetHomeFeedSettings() = Unit
    override suspend fun addRecentSearch(query: String) {
        flow.value = flow.value.copy(recentSearches = (listOf(query) + flow.value.recentSearches).distinct())
    }
    override suspend fun removeRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
    override suspend fun setAuthSession(username: String, avatarUrl: String?, demoMode: Boolean) {
        flow.value = flow.value.copy(username = username, avatarUrl = avatarUrl, useDemoMode = demoMode)
    }
    override suspend fun setLastSyncedEpochMs(epochMs: Long) = Unit
    override suspend fun applyBackupPreferences(imported: AppPreferences) {
        flow.value = imported
    }
    override suspend fun clearAuthSession() {
        flow.value = flow.value.copy(isSignedIn = false, useDemoMode = false)
    }
}
