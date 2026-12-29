package com.quantavil.aniarc.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.ThemeMode
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.network.github.ReleaseInfo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importBackup(uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                SettingsEvent.SignedOut -> onSignedOut()
                SettingsEvent.ShowReleaseDialog -> showReleaseDialog = true
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = AniArcSpacing.ScreenHorizontal,
                end = AniArcSpacing.ScreenHorizontal,
                top = 8.dp,
                bottom = 48.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item(key = "account") {
                SettingsSection(title = stringResource(R.string.settings_section_account)) {
                    AccountProfileCard(
                        username = uiState.preferences.username,
                        avatarUrl = uiState.preferences.avatarUrl,
                        isSignedIn = uiState.preferences.isSignedIn,
                        useDemoMode = uiState.preferences.useDemoMode,
                        lastSyncedEpochMs = uiState.preferences.lastSyncedEpochMs,
                        pendingSyncCount = uiState.pendingSyncCount,
                        isSyncing = uiState.isSyncing,
                        onSyncNow = viewModel::syncNow,
                        onSignOutClick = viewModel::requestSignOut,
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    DisabledAniListRow()
                }
            }

            item(key = "appearance") {
                SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_theme_mode),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        ThemeModeSelector(
                            selected = uiState.preferences.themeMode,
                            onSelect = viewModel::setThemeMode,
                        )
                    }
                    SectionDivider()
                    SwitchSettingRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.settings_dynamic_color),
                        subtitle = stringResource(R.string.settings_dynamic_color_subtitle),
                        checked = uiState.preferences.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor,
                    )
                    SectionDivider()
                    SwitchSettingRow(
                        icon = Icons.Rounded.Contrast,
                        title = stringResource(R.string.settings_oled_black),
                        subtitle = stringResource(R.string.settings_oled_black_subtitle),
                        checked = uiState.preferences.oledBlack,
                        onCheckedChange = viewModel::setOledBlack,
                    )
                    SectionDivider()
                    SwitchSettingRow(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.settings_per_title_accent),
                        subtitle = stringResource(R.string.settings_per_title_accent_subtitle),
                        checked = uiState.preferences.perTitleAccent,
                        onCheckedChange = viewModel::setPerTitleAccent,
                    )
                }
            }

            item(key = "language") {
                SettingsSection(title = stringResource(R.string.settings_section_language)) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_section_language),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        TitleLanguageSelector(
                            selected = uiState.preferences.titleLanguage,
                            onSelect = viewModel::setTitleLanguage,
                        )
                    }
                }
            }

            item(key = "tracking") {
                SettingsSection(title = stringResource(R.string.settings_section_tracking)) {
                    SwitchSettingRow(
                        icon = Icons.Rounded.PlayCircle,
                        title = stringResource(R.string.settings_auto_start_date),
                        subtitle = stringResource(R.string.settings_auto_start_date_subtitle),
                        checked = uiState.preferences.autoStartDate,
                        onCheckedChange = viewModel::setAutoStartDate,
                    )
                    SectionDivider()
                    SwitchSettingRow(
                        icon = Icons.Rounded.CheckCircle,
                        title = stringResource(R.string.settings_auto_complete),
                        subtitle = stringResource(R.string.settings_auto_complete_subtitle),
                        checked = uiState.preferences.autoComplete,
                        onCheckedChange = viewModel::setAutoComplete,
                    )
                    SectionDivider()
                    SwitchSettingRow(
                        icon = Icons.Rounded.Notifications,
                        title = stringResource(R.string.settings_airing_notifications),
                        subtitle = stringResource(R.string.settings_airing_notifications_subtitle),
                        checked = uiState.preferences.airingNotifications,
                        onCheckedChange = viewModel::setAiringNotifications,
                    )
                }
            }

            item(key = "data_updates") {
                SettingsSection(title = stringResource(R.string.settings_section_data)) {
                    ActionSettingRow(
                        icon = Icons.Rounded.CleaningServices,
                        title = stringResource(R.string.settings_cache_title),
                        subtitle = formatBytes(uiState.imageCacheSizeBytes),
                        actionLabel = stringResource(R.string.settings_cache_clear),
                        onAction = viewModel::clearImageCache,
                    )
                    SectionDivider()
                    ActionSettingRow(
                        icon = Icons.Rounded.Refresh,
                        title = stringResource(R.string.settings_enrichment_title),
                        subtitle = stringResource(R.string.settings_enrichment_subtitle),
                        actionLabel = stringResource(R.string.settings_enrichment_action),
                        isBusy = uiState.isRefreshingEnrichment,
                        onAction = viewModel::refreshEnrichment,
                    )
                    SectionDivider()
                    ActionSettingRow(
                        icon = Icons.Rounded.UploadFile,
                        title = stringResource(R.string.settings_export_backup),
                        subtitle = stringResource(R.string.settings_export_backup_subtitle),
                        onAction = {
                            val date = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                            exportLauncher.launch("aniarc-backup-$date.json")
                        },
                    )
                    SectionDivider()
                    ActionSettingRow(
                        icon = Icons.Rounded.Download,
                        title = stringResource(R.string.settings_import_backup),
                        subtitle = stringResource(R.string.settings_import_backup_subtitle),
                        onAction = {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                    )
                    SectionDivider()
                    ActionSettingRow(
                        icon = Icons.Rounded.SystemUpdate,
                        title = stringResource(R.string.settings_check_updates),
                        subtitle = stringResource(
                            R.string.settings_check_updates_subtitle,
                            BuildConfig.VERSION_NAME,
                        ),
                        actionLabel = if (uiState.isCheckingUpdate) {
                            stringResource(R.string.settings_checking_updates)
                        } else {
                            null
                        },
                        isBusy = uiState.isCheckingUpdate,
                        onAction = viewModel::checkForUpdates,
                    )
                }
            }
        }
    }

    if (uiState.showSignOutDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSignOutDialog,
            title = { Text(stringResource(R.string.settings_sign_out_title)) },
            text = { Text(stringResource(R.string.settings_sign_out_message)) },
            dismissButton = {
                TextButton(onClick = viewModel::dismissSignOutDialog) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmSignOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.settings_sign_out_confirm))
                }
            },
        )
    }

    if (showReleaseDialog) {
        val release = uiState.latestRelease
        ReleaseInfoDialog(
            release = release,
            updateAvailable = uiState.updateAvailable,
            onDismiss = { showReleaseDialog = false },
            onOpenUrl = { url ->
                showReleaseDialog = false
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            shape = AniArcShapeTokens.PosterCard,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun AccountProfileCard(
    username: String?,
    avatarUrl: String?,
    isSignedIn: Boolean,
    useDemoMode: Boolean,
    lastSyncedEpochMs: Long,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    onSyncNow: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    val displayName = username?.takeIf { it.isNotBlank() } ?: when {
        useDemoMode -> stringResource(R.string.settings_account_demo)
        else -> stringResource(R.string.settings_account_guest)
    }
    val statusText = when {
        isSignedIn -> stringResource(R.string.settings_account_connected)
        useDemoMode -> stringResource(R.string.settings_account_demo)
        else -> stringResource(R.string.settings_account_guest)
    }
    val lastSyncLabel = if (lastSyncedEpochMs > 0L) {
        stringResource(R.string.settings_account_last_synced, formatEpoch(lastSyncedEpochMs))
    } else {
        stringResource(R.string.settings_account_never_synced)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = lastSyncLabel,
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (pendingSyncCount > 0) {
                        Text(
                            text = stringResource(
                                R.string.settings_account_pending_sync,
                                pendingSyncCount,
                            ),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .clip(AniArcShapeTokens.Pill)
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalButton(
                onClick = onSyncNow,
                enabled = !isSyncing,
                shape = AniArcShapeTokens.Pill,
                modifier = Modifier.weight(1f),
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isSyncing) {
                        stringResource(R.string.settings_syncing)
                    } else {
                        stringResource(R.string.settings_sync_now)
                    },
                    maxLines = 1,
                )
            }

            OutlinedButton(
                onClick = onSignOutClick,
                shape = AniArcShapeTokens.Pill,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_sign_out_btn"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_sign_out),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun DisabledAniListRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .alpha(0.6f),
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.settings_anilist_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.settings_anilist_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = stringResource(R.string.settings_anilist_badge),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .clip(AniArcShapeTokens.Pill)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ThemeModeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
        ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
        ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun TitleLanguageSelector(
    selected: TitleLanguage,
    onSelect: (TitleLanguage) -> Unit,
) {
    val options = listOf(
        TitleLanguage.ENGLISH to stringResource(R.string.settings_lang_english),
        TitleLanguage.ROMAJI to stringResource(R.string.settings_lang_romaji),
        TitleLanguage.NATIVE to stringResource(R.string.settings_lang_native),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (language, label) ->
            SegmentedButton(
                selected = selected == language,
                onClick = { onSelect(language) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = { Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun SwitchSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun ActionSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onAction: () -> Unit,
    actionLabel: String? = null,
    isBusy: Boolean = false,
) {
    Surface(
        onClick = onAction,
        enabled = !isBusy,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                isBusy -> {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
                !actionLabel.isNullOrBlank() -> {
                    TextButton(onClick = onAction) {
                        Text(text = actionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        modifier = Modifier.padding(start = 48.dp, end = 16.dp),
    )
}

@Composable
private fun ReleaseInfoDialog(
    release: ReleaseInfo?,
    updateAvailable: Boolean,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    if (release == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.settings_up_to_date_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.settings_up_to_date_message,
                        BuildConfig.VERSION_NAME,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (updateAvailable) {
                    stringResource(R.string.settings_update_available_title, release.tagName)
                } else {
                    stringResource(R.string.settings_up_to_date_title)
                },
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                if (!updateAvailable) {
                    Text(
                        text = stringResource(
                            R.string.settings_up_to_date_message,
                            BuildConfig.VERSION_NAME,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (release.body.isNotBlank()) {
                    Text(
                        text = release.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
        confirmButton = {
            val targetUrl = release.apkDownloadUrl ?: release.htmlUrl.takeIf { it.isNotBlank() }
            if (targetUrl != null) {
                Button(onClick = { onOpenUrl(targetUrl) }) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (release.apkDownloadUrl != null) {
                            stringResource(R.string.settings_download_apk)
                        } else {
                            stringResource(R.string.settings_open_release)
                        },
                    )
                }
            }
        },
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

private val DATE_TIME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)

private fun formatEpoch(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(DATE_TIME_FORMATTER)
