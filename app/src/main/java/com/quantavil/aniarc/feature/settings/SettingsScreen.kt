package com.quantavil.aniarc.feature.settings

import android.content.Intent
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Upcoming
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.DubConfidence
import com.quantavil.aniarc.core.domain.model.DubLanguage
import com.quantavil.aniarc.core.domain.model.HomeSection
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showReleaseDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::exportBackup) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importBackup) }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                SettingsEvent.SignedOut -> onSignedOut()
                SettingsEvent.ShowReleaseDialog -> showReleaseDialog = true
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val prefs = uiState.preferences
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshImageCacheSize()
        onPauseOrDispose {}
    }
    val formattedCache = remember(uiState.imageCacheSizeBytes, context) {
        Formatter.formatShortFileSize(context, uiState.imageCacheSizeBytes)
    }
    val syncedLabel = if (prefs.lastSyncedEpochMs > 0L) {
        stringResource(
            R.string.settings_account_last_synced,
            DateUtils.getRelativeTimeSpanString(prefs.lastSyncedEpochMs).toString(),
        )
    } else {
        stringResource(R.string.settings_account_never_synced)
    }
    val syncSubtitle = if (uiState.pendingSyncCount > 0) {
        val pendingText = pluralStringResource(
            R.plurals.settings_account_pending_sync,
            uiState.pendingSyncCount,
            uiState.pendingSyncCount,
        )
        "$syncedLabel • $pendingText"
    } else {
        syncedLabel
    }
    val accountStatusText = when {
        !prefs.isSignedIn -> stringResource(R.string.settings_account_guest)
        prefs.useDemoMode -> stringResource(R.string.settings_account_demo)
        else -> stringResource(R.string.settings_account_connected)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = groupedPageBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = navBottomInset + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header") {
                ExpressivePageHeader(
                    title = stringResource(R.string.settings_title),
                    onBackClick = onBack,
                    backContentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }

            // OpenStream ProfileCard hero block
            item(key = "profile_card") {
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(MaterialShapes.Cookie9Sided.toShape()),
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxSize(),
                                ) {}
                                if (!prefs.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = prefs.avatarUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    val initial = prefs.username?.firstOrNull()?.uppercaseChar()?.toString()
                                    if (!initial.isNullOrBlank()) {
                                        Text(
                                            text = initial,
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Black,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(32.dp),
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = prefs.username?.takeIf { it.isNotBlank() } ?: accountStatusText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = accountStatusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = syncSubtitle,
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = viewModel::syncNow,
                                enabled = !uiState.isSyncing,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                if (uiState.isSyncing) {
                                    CircularWavyProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(if (uiState.isSyncing) R.string.settings_syncing else R.string.settings_sync_now),
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            FilledTonalButton(
                                onClick = viewModel::requestSignOut,
                                shapes = ButtonDefaults.shapes(),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_sign_out_btn"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_sign_out), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Integrations group (AniList coming soon)
            item(key = "group_trackers") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_trackers)) {
                    SettingsNavRow(
                        index = 0,
                        count = 1,
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.settings_anilist_title),
                        supporting = stringResource(R.string.settings_anilist_subtitle),
                        badge = stringResource(R.string.settings_anilist_badge),
                        enabled = false,
                        onClick = {},
                    )
                }
            }

            // Appearance group
            item(key = "group_appearance") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_appearance)) {
                    SettingsChoiceRow(
                        index = 0,
                        count = 5,
                        icon = Icons.Rounded.DarkMode,
                        title = stringResource(R.string.settings_theme_mode),
                        options = ThemeMode.entries,
                        selected = prefs.themeMode,
                        label = { mode ->
                            when (mode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
                                ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
                                ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
                            }
                        },
                        onSelect = viewModel::setThemeMode,
                    )
                    SettingsSwitchRow(
                        index = 1,
                        count = 5,
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.settings_dynamic_color),
                        supporting = stringResource(R.string.settings_dynamic_color_subtitle),
                        checked = prefs.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor,
                    )
                    SettingsSwitchRow(
                        index = 2,
                        count = 5,
                        icon = Icons.Rounded.Contrast,
                        title = stringResource(R.string.settings_oled_black),
                        supporting = stringResource(R.string.settings_oled_black_subtitle),
                        checked = prefs.oledBlack,
                        onCheckedChange = viewModel::setOledBlack,
                    )
                    SettingsSwitchRow(
                        index = 3,
                        count = 5,
                        icon = Icons.Rounded.ColorLens,
                        title = stringResource(R.string.settings_per_title_accent),
                        supporting = stringResource(R.string.settings_per_title_accent_subtitle),
                        checked = prefs.perTitleAccent,
                        onCheckedChange = viewModel::setPerTitleAccent,
                    )
                    SettingsChoiceRow(
                        index = 4,
                        count = 5,
                        icon = Icons.Rounded.Translate,
                        title = stringResource(R.string.settings_section_language),
                        supporting = when (prefs.titleLanguage) {
                            TitleLanguage.ENGLISH -> stringResource(R.string.settings_lang_preview_english)
                            TitleLanguage.ROMAJI -> stringResource(R.string.settings_lang_preview_romaji)
                            TitleLanguage.NATIVE -> stringResource(R.string.settings_lang_preview_native)
                        },
                        options = listOf(TitleLanguage.ENGLISH, TitleLanguage.ROMAJI, TitleLanguage.NATIVE),
                        selected = prefs.titleLanguage,
                        label = { lang ->
                            when (lang) {
                                TitleLanguage.ENGLISH -> stringResource(R.string.settings_lang_english)
                                TitleLanguage.ROMAJI -> stringResource(R.string.settings_lang_romaji)
                                TitleLanguage.NATIVE -> stringResource(R.string.settings_lang_native)
                            }
                        },
                        onSelect = viewModel::setTitleLanguage,
                    )
                }
            }

            // Home Feed customization group
            item(key = "group_home_feed") {
                val homeSections = HomeSection.entries
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_home_feed)) {
                    homeSections.forEachIndexed { index, section ->
                        val (icon, titleRes, subtitleRes) = when (section) {
                            HomeSection.HERO -> Triple(
                                Icons.Rounded.ViewCarousel,
                                R.string.settings_home_hero,
                                R.string.settings_home_hero_subtitle,
                            )
                            HomeSection.NEWS -> Triple(
                                Icons.Rounded.Newspaper,
                                R.string.settings_home_news,
                                R.string.settings_home_news_subtitle,
                            )
                            HomeSection.THIS_SEASON -> Triple(
                                Icons.Rounded.CalendarMonth,
                                R.string.settings_home_this_season,
                                R.string.settings_home_this_season_subtitle,
                            )
                            HomeSection.AIRING_THIS_WEEK -> Triple(
                                Icons.Rounded.Schedule,
                                R.string.settings_home_airing_this_week,
                                R.string.settings_home_airing_this_week_subtitle,
                            )
                            HomeSection.UPCOMING_ANIME -> Triple(
                                Icons.Rounded.Upcoming,
                                R.string.settings_home_upcoming_anime,
                                R.string.settings_home_upcoming_anime_subtitle,
                            )
                            HomeSection.POPULAR_ANIME -> Triple(
                                Icons.Rounded.LocalFireDepartment,
                                R.string.settings_home_popular_anime,
                                R.string.settings_home_popular_anime_subtitle,
                            )
                            HomeSection.POPULAR_MANGA -> Triple(
                                Icons.AutoMirrored.Rounded.MenuBook,
                                R.string.settings_home_popular_manga,
                                R.string.settings_home_popular_manga_subtitle,
                            )
                        }
                        SettingsSwitchRow(
                            index = index,
                            count = homeSections.size,
                            icon = icon,
                            title = stringResource(titleRes),
                            supporting = stringResource(subtitleRes),
                            checked = prefs.isHomeSectionEnabled(section),
                            onCheckedChange = { enabled ->
                                viewModel.setHomeSectionEnabled(section, enabled)
                            },
                        )
                    }
                }
            }

            // Dub / Sub Badges group
            item(key = "group_dub") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_dub)) {
                    SettingsSwitchRow(
                        index = 0,
                        count = 3,
                        icon = Icons.Rounded.Subtitles,
                        title = stringResource(R.string.settings_show_dub_badge),
                        supporting = stringResource(R.string.settings_show_dub_badge_subtitle),
                        checked = prefs.showDubBadge,
                        onCheckedChange = viewModel::setShowDubBadge,
                    )
                    SettingsFlowChoiceRow(
                        index = 1,
                        count = 3,
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = stringResource(R.string.settings_dub_language),
                        supporting = stringResource(R.string.settings_dub_language_subtitle),
                        options = DubLanguage.entries,
                        selected = prefs.dubLanguage,
                        enabled = prefs.showDubBadge,
                        label = { it.label },
                        onSelect = viewModel::setDubLanguage,
                    )
                    SettingsFlowChoiceRow(
                        index = 2,
                        count = 3,
                        icon = Icons.Rounded.VerifiedUser,
                        title = stringResource(R.string.settings_dub_confidence),
                        supporting = stringResource(R.string.settings_dub_confidence_subtitle),
                        options = DubConfidence.entries,
                        selected = prefs.dubConfidence,
                        enabled = prefs.showDubBadge,
                        label = { it.label },
                        onSelect = viewModel::setDubConfidence,
                    )
                }
            }

            // Tracking & Notifications group
            item(key = "group_tracking") {
                ExpressiveSettingsGroup(title = stringResource(R.string.settings_section_tracking)) {
                    SettingsSwitchRow(
                        index = 0,
                        count = 3,
                        icon = Icons.Rounded.EventAvailable,
                        title = stringResource(R.string.settings_auto_start_date),
                        supporting = stringResource(R.string.settings_auto_start_date_subtitle),
                        checked = prefs.autoStartDate,
                        onCheckedChange = viewModel::setAutoStartDate,
                    )
                    SettingsSwitchRow(
                        index = 1,
                        count = 3,
                        icon = Icons.Rounded.DoneAll,
                        title = stringResource(R.string.settings_auto_complete),
                        supporting = stringResource(R.string.settings_auto_complete_subtitle),
                        checked = prefs.autoComplete,
                        onCheckedChange = viewModel::setAutoComplete,
                    )
                    SettingsSwitchRow(
                        index = 2,
                        count = 3,
                        icon = Icons.Rounded.NotificationsActive,
                        title = stringResource(R.string.settings_airing_notifications),
                        supporting = stringResource(R.string.settings_airing_notifications_subtitle),
                        checked = prefs.airingNotifications,
                        onCheckedChange = viewModel::setAiringNotifications,
                    )
                }
            }

            // Data & Updates group
            item(key = "group_data") {
                ExpressiveSettingsGroup(
                    title = stringResource(R.string.settings_section_data),
                    busy = uiState.isRefreshingEnrichment || uiState.isCheckingUpdate,
                ) {
                    SettingsNavRow(
                        index = 0,
                        count = 5,
                        icon = Icons.Rounded.Refresh,
                        title = stringResource(R.string.settings_enrichment_title),
                        supporting = stringResource(R.string.settings_enrichment_subtitle),
                        enabled = !uiState.isRefreshingEnrichment,
                        onClick = viewModel::refreshEnrichment,
                    )
                    SettingsNavRow(
                        index = 1,
                        count = 5,
                        icon = Icons.Rounded.CleaningServices,
                        title = stringResource(R.string.settings_cache_title),
                        supporting = formattedCache,
                        onClick = viewModel::clearImageCache,
                    )
                    SettingsNavRow(
                        index = 2,
                        count = 5,
                        icon = Icons.Rounded.Backup,
                        title = stringResource(R.string.settings_export_backup),
                        supporting = stringResource(R.string.settings_export_backup_subtitle),
                        onClick = { exportLauncher.launch("aniarc-backup.json") },
                    )
                    SettingsNavRow(
                        index = 3,
                        count = 5,
                        icon = Icons.Rounded.Restore,
                        title = stringResource(R.string.settings_import_backup),
                        supporting = stringResource(R.string.settings_import_backup_subtitle),
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                    )
                    SettingsNavRow(
                        index = 4,
                        count = 5,
                        icon = Icons.Rounded.SystemUpdate,
                        title = stringResource(R.string.settings_check_updates),
                        supporting = stringResource(R.string.settings_check_updates_subtitle, BuildConfig.VERSION_NAME),
                        enabled = !uiState.isCheckingUpdate,
                        onClick = viewModel::checkForUpdates,
                    )
                }
            }
        }
    }

    if (uiState.showSignOutDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSignOutDialog,
            title = { Text(stringResource(R.string.settings_sign_out_title), fontWeight = FontWeight.Black) },
            text = { Text(stringResource(R.string.settings_sign_out_message)) },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmSignOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.settings_sign_out_confirm), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissSignOutDialog) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showReleaseDialog) {
        val release = uiState.latestRelease
        AlertDialog(
            onDismissRequest = { showReleaseDialog = false },
            title = {
                Text(
                    text = if (uiState.updateAvailable && release != null) {
                        stringResource(R.string.settings_update_available_title, release.tagName)
                    } else {
                        stringResource(R.string.settings_up_to_date_title)
                    },
                    fontWeight = FontWeight.Black,
                )
            },
            text = {
                Text(
                    text = if (uiState.updateAvailable && release != null) {
                        release.body.ifBlank { release.tagName }
                    } else {
                        stringResource(R.string.settings_up_to_date_message, BuildConfig.VERSION_NAME)
                    },
                )
            },
            confirmButton = {
                if (uiState.updateAvailable && release != null) {
                    val targetUrl = release.apkDownloadUrl ?: release.htmlUrl
                    Button(
                        onClick = {
                            showReleaseDialog = false
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, targetUrl.toUri()))
                            }
                        },
                    ) {
                        Text(
                            text = stringResource(
                                if (release.apkDownloadUrl != null) {
                                    R.string.settings_download_apk
                                } else {
                                    R.string.settings_open_release
                                },
                            ),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    TextButton(onClick = { showReleaseDialog = false }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            },
            dismissButton = if (uiState.updateAvailable) {
                {
                    TextButton(onClick = { showReleaseDialog = false }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            } else {
                null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpressiveSettingsGroup(
    title: String,
    busy: Boolean = false,
    rows: @Composable ColumnScope.() -> Unit,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            if (busy) LoadingIndicator(modifier = Modifier.size(20.dp))
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = rows,
        )
    }
}

/**
 * OpenStream's animated RowIcon: morphs from 20.dp circle into 13.dp squircle and fills
 * with primary color when active.
 */
@Composable
private fun MorphingRowIcon(
    icon: ImageVector,
    active: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (active) scheme.primary else scheme.secondaryContainer,
        animationSpec = ExpressiveMotion.effectsSpec(),
        label = "settingsIconBg",
    )
    val content by animateColorAsState(
        targetValue = if (active) scheme.onPrimary else scheme.onSecondaryContainer,
        animationSpec = ExpressiveMotion.effectsSpec(),
        label = "settingsIconFg",
    )
    val corner by animateDpAsState(
        targetValue = if (active) 13.dp else 20.dp,
        animationSpec = ExpressiveMotion.spatialSpec(),
        label = "settingsIconCorner",
    )
    Surface(
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        color = container,
        contentColor = content,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(9.dp)
                .size(22.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun settingsItemColors() = ListItemDefaults.segmentedColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsSwitchRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    supporting: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = settingsItemColors(),
        leadingContent = { MorphingRowIcon(icon, active = checked) },
        supportingContent = { Text(supporting) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsNavRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    supporting: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    badge: String? = null,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        enabled = enabled,
        colors = settingsItemColors(),
        leadingContent = { MorphingRowIcon(icon) },
        supportingContent = { Text(supporting) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                badge?.let { Badge { Text(it) } }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> SettingsChoiceRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    supporting: String? = null,
) {
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MorphingRowIcon(icon)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!supporting.isNullOrBlank()) {
                        Text(
                            text = supporting,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            ConnectedChoiceGroup(
                options = options,
                selected = selected,
                label = label,
                onSelect = onSelect,
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun <T> SettingsFlowChoiceRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    supporting: String? = null,
    enabled: Boolean = true,
) {
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MorphingRowIcon(icon, active = enabled)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!supporting.isNullOrBlank()) {
                        Text(
                            text = supporting,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = if (enabled) 1f else 0.6f,
                            ),
                        )
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { option ->
                    val isSelected = option == selected
                    ToggleButton(
                        checked = isSelected,
                        enabled = enabled,
                        onCheckedChange = { onSelect(option) },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(
                            text = label(option),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
