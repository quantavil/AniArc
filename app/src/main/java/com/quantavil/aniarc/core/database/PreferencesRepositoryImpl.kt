package com.quantavil.aniarc.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.di.ApplicationScope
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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private val Context.aniArcPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aniarc_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { e ->
        Timber.w(e, "Preferences DataStore corrupted; resetting to empty preferences")
        emptyPreferences()
    },
)

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) : PreferencesRepository {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val OLED_BLACK = booleanPreferencesKey("oled_black")
        val PER_TITLE_ACCENT = booleanPreferencesKey("per_title_accent")
        val TITLE_LANGUAGE = stringPreferencesKey("title_language")
        val SHOW_DUB_BADGE = booleanPreferencesKey("show_dub_badge")
        val DUB_LANGUAGE = stringPreferencesKey("dub_language")
        val DUB_CONFIDENCE = stringPreferencesKey("dub_confidence")
        val AUTO_START_DATE = booleanPreferencesKey("auto_start_date")
        val AUTO_COMPLETE = booleanPreferencesKey("auto_complete")
        val AIRING_NOTIFICATIONS = booleanPreferencesKey("airing_notifications")
        val ALLOW_NSFW = booleanPreferencesKey("allow_nsfw")
        val LAST_LIBRARY_MEDIA_TYPE = stringPreferencesKey("last_library_media_type")
        val LAST_ACTIVE_TAB = stringPreferencesKey("last_active_tab")
        val LIBRARY_GRID_MODE = booleanPreferencesKey("library_grid_mode")
        val LIBRARY_GRID_COLUMNS = intPreferencesKey("library_grid_columns")
        val SHOW_MAL_SCORE_BADGE = booleanPreferencesKey("show_mal_score_badge")
        val MAL_SCORE_BADGE_CORNER = stringPreferencesKey("mal_score_badge_corner")
        val SHOW_USER_SCORE_BADGE = booleanPreferencesKey("show_user_score_badge")
        val USER_SCORE_BADGE_CORNER = stringPreferencesKey("user_score_badge_corner")
        val DUB_BADGE_CORNER = stringPreferencesKey("dub_badge_corner")
        val DISABLED_HOME_SECTIONS = stringPreferencesKey("disabled_home_sections")
        val HOME_SECTION_ORDER = stringPreferencesKey("home_section_order")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val USERNAME = stringPreferencesKey("username")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val LAST_SYNCED_MS = longPreferencesKey("last_synced_ms")
        val ACTIVE_TRACKER = stringPreferencesKey("active_tracker")
        val ANILIST_SIGNED_IN = booleanPreferencesKey("anilist_signed_in")
        val ANILIST_USERNAME = stringPreferencesKey("anilist_username")
        val ANILIST_AVATAR_URL = stringPreferencesKey("anilist_avatar_url")
        val ANILIST_SCORE_FORMAT = stringPreferencesKey("anilist_score_format")
    }

    private val prefsState: StateFlow<AppPreferences?> = context.aniArcPrefsDataStore.data
        .catch { e ->
            Timber.w(e, "Failed to read preferences DataStore; emitting defaults")
            emit(emptyPreferences())
        }
        .map { prefs ->
            AppPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                oledBlack = prefs[Keys.OLED_BLACK] ?: false,
                perTitleAccent = prefs[Keys.PER_TITLE_ACCENT] ?: true,
                titleLanguage =
                prefs[Keys.TITLE_LANGUAGE]?.let { runCatching { TitleLanguage.valueOf(it) }.getOrNull() } ?: TitleLanguage.ENGLISH,
                showDubBadge = prefs[Keys.SHOW_DUB_BADGE] ?: true,
                dubLanguage = prefs[Keys.DUB_LANGUAGE]?.let { runCatching { DubLanguage.valueOf(it) }.getOrNull() } ?: DubLanguage.ENGLISH,
                dubConfidence = when (val raw = prefs[Keys.DUB_CONFIDENCE]) {
                    "VERY_HIGH" -> DubConfidence.HIGH
                    null -> DubConfidence.NORMAL
                    else -> runCatching { DubConfidence.valueOf(raw) }.getOrNull() ?: DubConfidence.NORMAL
                },
                autoStartDate = prefs[Keys.AUTO_START_DATE] ?: true,
                autoComplete = prefs[Keys.AUTO_COMPLETE] ?: true,
                airingNotifications = prefs[Keys.AIRING_NOTIFICATIONS] ?: true,
                allowNsfw = prefs[Keys.ALLOW_NSFW] ?: true,
                lastLibraryMediaType =
                prefs[Keys.LAST_LIBRARY_MEDIA_TYPE]?.let { runCatching { MediaType.valueOf(it) }.getOrNull() } ?: MediaType.ANIME,
                lastActiveTab = prefs[Keys.LAST_ACTIVE_TAB]?.let { runCatching { MainTab.valueOf(it) }.getOrNull() } ?: MainTab.HOME,
                libraryGridMode = prefs[Keys.LIBRARY_GRID_MODE] ?: true,
                libraryGridColumns = prefs[Keys.LIBRARY_GRID_COLUMNS]
                    ?.let { if (it == 2) 2 else 3 }
                    ?: AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS,
                showMalScoreBadge = prefs[Keys.SHOW_MAL_SCORE_BADGE] ?: true,
                malScoreBadgeCorner = parseBadgeCorner(
                    raw = prefs[Keys.MAL_SCORE_BADGE_CORNER],
                    fallback = BadgeCorner.TOP_START,
                ),
                showUserScoreBadge = prefs[Keys.SHOW_USER_SCORE_BADGE] ?: true,
                userScoreBadgeCorner = parseBadgeCorner(
                    raw = prefs[Keys.USER_SCORE_BADGE_CORNER],
                    fallback = BadgeCorner.TOP_END,
                ),
                dubBadgeCorner = parseBadgeCorner(
                    raw = prefs[Keys.DUB_BADGE_CORNER],
                    fallback = BadgeCorner.BOTTOM_START,
                ),
                disabledHomeSections = decodePrefsJson(
                    raw = prefs[Keys.DISABLED_HOME_SECTIONS],
                    keyName = "disabled_home_sections",
                    fallback = AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS,
                ),
                homeSectionOrder = decodePrefsJson(
                    raw = prefs[Keys.HOME_SECTION_ORDER],
                    keyName = "home_section_order",
                    fallback = emptyList(),
                ),
                recentSearches = decodePrefsJson(
                    raw = prefs[Keys.RECENT_SEARCHES],
                    keyName = "recent_searches",
                    fallback = emptyList(),
                ),
                isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
                isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
                username = prefs[Keys.USERNAME],
                avatarUrl = prefs[Keys.AVATAR_URL],
                lastSyncedEpochMs = prefs[Keys.LAST_SYNCED_MS] ?: 0L,
                activeTracker = TrackerProvider.fromId(prefs[Keys.ACTIVE_TRACKER]) ?: TrackerProvider.MAL,
                anilistSignedIn = prefs[Keys.ANILIST_SIGNED_IN] ?: false,
                anilistUsername = prefs[Keys.ANILIST_USERNAME],
                anilistAvatarUrl = prefs[Keys.ANILIST_AVATAR_URL],
                anilistScoreFormat = prefs[Keys.ANILIST_SCORE_FORMAT]
                    ?.let { runCatching { ScoreFormat.valueOf(it) }.getOrNull() }
                    ?: ScoreFormat.POINT_10_DECIMAL,
            )
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    override val currentPreferences: AppPreferences?
        get() = prefsState.value

    override val preferences: Flow<AppPreferences> = prefsState.filterNotNull()

    override suspend fun setThemeMode(mode: ThemeMode) {
        safeEdit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        safeEdit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setOledBlack(enabled: Boolean) {
        safeEdit { it[Keys.OLED_BLACK] = enabled }
    }

    override suspend fun setPerTitleAccent(enabled: Boolean) {
        safeEdit { it[Keys.PER_TITLE_ACCENT] = enabled }
    }

    override suspend fun setTitleLanguage(language: TitleLanguage) {
        safeEdit { it[Keys.TITLE_LANGUAGE] = language.name }
    }

    override suspend fun setShowDubBadge(enabled: Boolean) {
        safeEdit { it[Keys.SHOW_DUB_BADGE] = enabled }
    }

    override suspend fun setDubLanguage(language: DubLanguage) {
        safeEdit { it[Keys.DUB_LANGUAGE] = language.name }
    }

    override suspend fun setDubConfidence(confidence: DubConfidence) {
        safeEdit { it[Keys.DUB_CONFIDENCE] = confidence.name }
    }

    override suspend fun setAutoStartDate(enabled: Boolean) {
        safeEdit { it[Keys.AUTO_START_DATE] = enabled }
    }

    override suspend fun setAutoComplete(enabled: Boolean) {
        safeEdit { it[Keys.AUTO_COMPLETE] = enabled }
    }

    override suspend fun setAiringNotifications(enabled: Boolean) {
        safeEdit { it[Keys.AIRING_NOTIFICATIONS] = enabled }
    }

    override suspend fun setAllowNsfw(enabled: Boolean) {
        safeEdit { it[Keys.ALLOW_NSFW] = enabled }
    }

    override suspend fun setLastLibraryMediaType(type: MediaType) {
        safeEdit { it[Keys.LAST_LIBRARY_MEDIA_TYPE] = type.name }
    }

    override suspend fun setLastActiveTab(tab: MainTab) {
        safeEdit { it[Keys.LAST_ACTIVE_TAB] = tab.name }
    }

    override suspend fun setLibraryGridMode(gridMode: Boolean) {
        safeEdit { it[Keys.LIBRARY_GRID_MODE] = gridMode }
    }

    override suspend fun setLibraryGridColumns(columns: Int) {
        val normalized = if (columns == 2) 2 else 3
        safeEdit { it[Keys.LIBRARY_GRID_COLUMNS] = normalized }
    }

    override suspend fun setShowMalScoreBadge(enabled: Boolean) {
        safeEdit { it[Keys.SHOW_MAL_SCORE_BADGE] = enabled }
    }

    override suspend fun setMalScoreBadgeCorner(corner: BadgeCorner) {
        safeEdit { it[Keys.MAL_SCORE_BADGE_CORNER] = corner.name }
    }

    override suspend fun setShowUserScoreBadge(enabled: Boolean) {
        safeEdit { it[Keys.SHOW_USER_SCORE_BADGE] = enabled }
    }

    override suspend fun setUserScoreBadgeCorner(corner: BadgeCorner) {
        safeEdit { it[Keys.USER_SCORE_BADGE_CORNER] = corner.name }
    }

    override suspend fun setDubBadgeCorner(corner: BadgeCorner) {
        safeEdit { it[Keys.DUB_BADGE_CORNER] = corner.name }
    }

    override suspend fun resetLibraryCardSettings() {
        safeEdit { prefs ->
            prefs[Keys.LIBRARY_GRID_COLUMNS] = AppPreferences.DEFAULT_LIBRARY_GRID_COLUMNS
            prefs[Keys.SHOW_MAL_SCORE_BADGE] = true
            prefs[Keys.MAL_SCORE_BADGE_CORNER] = BadgeCorner.TOP_START.name
            prefs[Keys.SHOW_USER_SCORE_BADGE] = true
            prefs[Keys.USER_SCORE_BADGE_CORNER] = BadgeCorner.TOP_END.name
            prefs[Keys.SHOW_DUB_BADGE] = true
            prefs[Keys.DUB_BADGE_CORNER] = BadgeCorner.BOTTOM_START.name
        }
    }

    override suspend fun setHomeSectionEnabled(section: HomeSection, enabled: Boolean) {
        safeEdit { prefs ->
            val current = decodePrefsJson(
                raw = prefs[Keys.DISABLED_HOME_SECTIONS],
                keyName = "disabled_home_sections",
                fallback = AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS,
            )
            val updated = if (enabled) current - section.name else current + section.name
            prefs[Keys.DISABLED_HOME_SECTIONS] = json.encodeToString(updated)
        }
    }

    override suspend fun setHomeSectionOrder(order: List<HomeSection>) {
        val normalized = (order.distinct() + HomeSection.entries.filterNot { it in order }).map { it.name }
        safeEdit { prefs ->
            prefs[Keys.HOME_SECTION_ORDER] = json.encodeToString(normalized)
        }
    }

    override suspend fun setHomeSectionOrderAndEnabled(order: List<HomeSection>, section: HomeSection, enabled: Boolean) {
        val normalized = (order.distinct() + HomeSection.entries.filterNot { it in order }).map { it.name }
        safeEdit { prefs ->
            prefs[Keys.HOME_SECTION_ORDER] = json.encodeToString(normalized)
            val current = decodePrefsJson(
                raw = prefs[Keys.DISABLED_HOME_SECTIONS],
                keyName = "disabled_home_sections",
                fallback = AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS,
            )
            val updated = if (enabled) current - section.name else current + section.name
            prefs[Keys.DISABLED_HOME_SECTIONS] = json.encodeToString(updated)
        }
    }

    override suspend fun resetHomeFeedSettings() {
        safeEdit { prefs ->
            prefs[Keys.DISABLED_HOME_SECTIONS] = json.encodeToString(AppPreferences.DEFAULT_DISABLED_HOME_SECTIONS)
            prefs.remove(Keys.HOME_SECTION_ORDER)
        }
    }

    override suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        safeEdit { prefs ->
            val current = decodePrefsJson<List<String>>(
                raw = prefs[Keys.RECENT_SEARCHES],
                keyName = "recent_searches",
                fallback = emptyList(),
            )
            val updated = (listOf(trimmed) + current.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(updated)
        }
    }

    override suspend fun removeRecentSearch(query: String) {
        safeEdit { prefs ->
            val current = decodePrefsJson<List<String>>(
                raw = prefs[Keys.RECENT_SEARCHES],
                keyName = "recent_searches",
                fallback = emptyList(),
            )
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(current.filterNot { it == query })
        }
    }

    override suspend fun clearRecentSearches() {
        safeEdit { it[Keys.RECENT_SEARCHES] = "[]" }
    }

    override suspend fun setAuthSession(username: String, avatarUrl: String?) {
        safeEdit {
            it[Keys.IS_SIGNED_IN] = true
            it[Keys.IS_GUEST_MODE] = false
            it[Keys.USERNAME] = username
            if (avatarUrl != null) it[Keys.AVATAR_URL] = avatarUrl else it.remove(Keys.AVATAR_URL)
            if (it[Keys.ANILIST_SIGNED_IN] != true) {
                it[Keys.ACTIVE_TRACKER] = TrackerProvider.MAL.id
            }
        }
    }

    override suspend fun setGuestMode(enabled: Boolean) {
        safeEdit {
            it[Keys.IS_GUEST_MODE] = enabled
            if (enabled) {
                it[Keys.IS_SIGNED_IN] = false
                it.remove(Keys.USERNAME)
                it.remove(Keys.AVATAR_URL)
                it[Keys.ANILIST_SIGNED_IN] = false
                it.remove(Keys.ANILIST_USERNAME)
                it.remove(Keys.ANILIST_AVATAR_URL)
                it.remove(Keys.LAST_ACTIVE_TAB)
                it.remove(Keys.RECENT_SEARCHES)
                it[Keys.LAST_SYNCED_MS] = 0L
            }
        }
    }

    override suspend fun setLastSyncedEpochMs(epochMs: Long) {
        safeEdit { it[Keys.LAST_SYNCED_MS] = epochMs }
    }

    override suspend fun applyBackupPreferences(imported: AppPreferences) {
        safeEdit { prefs ->
            prefs[Keys.THEME_MODE] = imported.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = imported.dynamicColor
            prefs[Keys.OLED_BLACK] = imported.oledBlack
            prefs[Keys.PER_TITLE_ACCENT] = imported.perTitleAccent
            prefs[Keys.TITLE_LANGUAGE] = imported.titleLanguage.name
            prefs[Keys.SHOW_DUB_BADGE] = imported.showDubBadge
            prefs[Keys.DUB_LANGUAGE] = imported.dubLanguage.name
            prefs[Keys.DUB_CONFIDENCE] = imported.dubConfidence.name
            prefs[Keys.AUTO_START_DATE] = imported.autoStartDate
            prefs[Keys.AUTO_COMPLETE] = imported.autoComplete
            prefs[Keys.AIRING_NOTIFICATIONS] = imported.airingNotifications
            prefs[Keys.ALLOW_NSFW] = imported.allowNsfw
            prefs[Keys.LAST_LIBRARY_MEDIA_TYPE] = imported.lastLibraryMediaType.name
            prefs[Keys.LIBRARY_GRID_MODE] = imported.libraryGridMode
            prefs[Keys.LIBRARY_GRID_COLUMNS] = if (imported.libraryGridColumns == 2) 2 else 3
            prefs[Keys.SHOW_MAL_SCORE_BADGE] = imported.showMalScoreBadge
            prefs[Keys.MAL_SCORE_BADGE_CORNER] = imported.malScoreBadgeCorner.name
            prefs[Keys.SHOW_USER_SCORE_BADGE] = imported.showUserScoreBadge
            prefs[Keys.USER_SCORE_BADGE_CORNER] = imported.userScoreBadgeCorner.name
            prefs[Keys.DUB_BADGE_CORNER] = imported.dubBadgeCorner.name
            val knownSectionNames = HomeSection.entries.map { it.name }.toSet()
            val validOrder = imported.homeSectionOrder.filter { it in knownSectionNames }.distinct()
            val normalizedOrder = validOrder + knownSectionNames.filterNot { it in validOrder }
            val validDisabled = imported.disabledHomeSections.filter { it in knownSectionNames }.toSet()
            prefs[Keys.DISABLED_HOME_SECTIONS] = json.encodeToString(validDisabled)
            prefs[Keys.HOME_SECTION_ORDER] = json.encodeToString(normalizedOrder)
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(imported.recentSearches.take(8))
        }
    }

    override suspend fun clearAuthSession() {
        safeEdit {
            it[Keys.IS_SIGNED_IN] = false
            it.remove(Keys.USERNAME)
            it.remove(Keys.AVATAR_URL)
            if (it[Keys.ANILIST_SIGNED_IN] != true) {
                it[Keys.IS_GUEST_MODE] = false
                it.remove(Keys.LAST_ACTIVE_TAB)
                it.remove(Keys.RECENT_SEARCHES)
                it[Keys.LAST_SYNCED_MS] = 0L
            }
        }
    }

    override suspend fun setActiveTracker(provider: TrackerProvider) {
        safeEdit { it[Keys.ACTIVE_TRACKER] = provider.id }
    }

    override suspend fun setAniListAuthSession(username: String, avatarUrl: String?, scoreFormat: ScoreFormat) {
        safeEdit {
            it[Keys.ANILIST_SIGNED_IN] = true
            it[Keys.IS_GUEST_MODE] = false
            it[Keys.ANILIST_USERNAME] = username
            it[Keys.ANILIST_SCORE_FORMAT] = scoreFormat.name
            if (avatarUrl != null) it[Keys.ANILIST_AVATAR_URL] = avatarUrl else it.remove(Keys.ANILIST_AVATAR_URL)
            if (it[Keys.IS_SIGNED_IN] != true) {
                it[Keys.ACTIVE_TRACKER] = TrackerProvider.ANILIST.id
            }
        }
    }

    override suspend fun setAniListScoreFormat(format: ScoreFormat) {
        safeEdit { it[Keys.ANILIST_SCORE_FORMAT] = format.name }
    }

    override suspend fun clearAniListAuthSession() {
        safeEdit {
            it[Keys.ANILIST_SIGNED_IN] = false
            it.remove(Keys.ANILIST_USERNAME)
            it.remove(Keys.ANILIST_AVATAR_URL)
            if (it[Keys.IS_SIGNED_IN] != true) {
                it[Keys.IS_GUEST_MODE] = false
                it.remove(Keys.LAST_ACTIVE_TAB)
                it.remove(Keys.RECENT_SEARCHES)
                it[Keys.LAST_SYNCED_MS] = 0L
            }
        }
    }

    private suspend fun safeEdit(action: suspend (MutablePreferences) -> Unit) {
        runCatchingNonCancel {
            context.aniArcPrefsDataStore.edit(action)
        }.onFailure { error ->
            Timber.w(error, "Failed to persist preference update")
        }
    }

    private inline fun <reified T> decodePrefsJson(raw: String?, keyName: String, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { json.decodeFromString<T>(raw) }
            .onFailure { Timber.w(it, "Failed to decode preference %s", keyName) }
            .getOrDefault(fallback)
    }

    private fun parseBadgeCorner(raw: String?, fallback: BadgeCorner): BadgeCorner = raw
        ?.let { runCatching { BadgeCorner.valueOf(it) }.getOrNull() }
        ?: fallback
}
