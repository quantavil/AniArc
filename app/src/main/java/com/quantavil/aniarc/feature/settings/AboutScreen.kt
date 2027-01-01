package com.quantavil.aniarc.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.common.openUrlInCustomTabOrBrowser
import com.quantavil.aniarc.core.common.runCatchingNonCancel
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.groupedPageBackground
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ASSET_GPL_LICENSE = "licenses/GPL-3.0.txt"
private const val ASSET_GOOGLE_SANS_LICENSE = "licenses/google-sans-flex-OFL.txt"
private const val ASSET_SHRIKHAND_LICENSE = "licenses/shrikhand-OFL.txt"

private data class LicenseDocument(
    @StringRes val titleRes: Int,
    val assetPath: String,
)

private val bundledLicenseDocuments = listOf(
    LicenseDocument(R.string.about_license_title, ASSET_GPL_LICENSE),
    LicenseDocument(R.string.about_font_google_sans, ASSET_GOOGLE_SANS_LICENSE),
    LicenseDocument(R.string.about_font_shrikhand, ASSET_SHRIKHAND_LICENSE),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var selectedDocument by remember { mutableStateOf<LicenseDocument?>(null) }
    var showLibrariesDialog by remember { mutableStateOf(false) }

    val repoUrl = "https://github.com/${BuildConfig.GITHUB_REPO}"

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = groupedPageBackground(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                    title = stringResource(R.string.about_title),
                    onBackClick = onBack,
                    backContentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.padding(horizontal = 0.dp),
                )
            }

            item(key = "version_card") {
                Surface(
                    shape = RoundedCornerShape(36.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(20.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = stringResource(
                                R.string.about_version,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.about_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                        )
                        Text(
                            text = stringResource(R.string.about_license_summary),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }

            item(key = "group_links") {
                AboutSection(title = stringResource(R.string.about_section_links)) {
                    AboutLinkRow(
                        index = 0,
                        count = 4,
                        icon = Icons.Rounded.Code,
                        title = stringResource(R.string.about_source_title),
                        supporting = BuildConfig.GITHUB_REPO,
                        onClick = { openUrlInCustomTabOrBrowser(context, repoUrl) },
                    )
                    AboutLinkRow(
                        index = 1,
                        count = 4,
                        icon = Icons.Rounded.PrivacyTip,
                        title = stringResource(R.string.about_privacy_title),
                        supporting = stringResource(R.string.about_privacy_subtitle),
                        onClick = { openUrlInCustomTabOrBrowser(context, "$repoUrl/blob/main/PRIVACY.md") },
                    )
                    AboutLinkRow(
                        index = 2,
                        count = 4,
                        icon = Icons.Rounded.BugReport,
                        title = stringResource(R.string.about_issues_title),
                        supporting = stringResource(R.string.about_issues_subtitle),
                        onClick = { openUrlInCustomTabOrBrowser(context, "$repoUrl/issues") },
                    )
                    AboutLinkRow(
                        index = 3,
                        count = 4,
                        icon = Icons.Rounded.Description,
                        title = stringResource(R.string.about_license_title),
                        supporting = stringResource(R.string.about_license_subtitle),
                        onClick = { selectedDocument = bundledLicenseDocuments.first() },
                    )
                }
            }

            item(key = "group_licenses") {
                AboutSection(title = stringResource(R.string.about_section_licenses)) {
                    AboutLinkRow(
                        index = 0,
                        count = 3,
                        icon = Icons.Rounded.FontDownload,
                        title = stringResource(R.string.about_font_google_sans),
                        supporting = stringResource(R.string.about_font_ofl_subtitle),
                        onClick = { selectedDocument = bundledLicenseDocuments[1] },
                    )
                    AboutLinkRow(
                        index = 1,
                        count = 3,
                        icon = Icons.Rounded.FontDownload,
                        title = stringResource(R.string.about_font_shrikhand),
                        supporting = stringResource(R.string.about_font_ofl_subtitle),
                        onClick = { selectedDocument = bundledLicenseDocuments[2] },
                    )
                    AboutLinkRow(
                        index = 2,
                        count = 3,
                        icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                        title = stringResource(R.string.about_libraries_title),
                        supporting = stringResource(R.string.about_libraries_subtitle),
                        onClick = { showLibrariesDialog = true },
                    )
                }
            }
        }
    }

    selectedDocument?.let { document ->
        LicenseTextDialog(
            document = document,
            onDismiss = { selectedDocument = null },
        )
    }

    if (showLibrariesDialog) {
        AlertDialog(
            onDismissRequest = { showLibrariesDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.about_libraries_title),
                    fontWeight = FontWeight.Black,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.about_libraries_body),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { showLibrariesDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun AboutSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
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
                modifier = Modifier.semantics { heading() },
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutLinkRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    title: String,
    supporting: String,
    onClick: () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.heightIn(min = 48.dp),
        leadingContent = {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(22.dp),
                )
            }
        },
        supportingContent = {
            Text(
                text = supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenseTextDialog(
    document: LicenseDocument,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val licenseText by produceState<Result<String>?>(initialValue = null, document) {
        value = withContext(Dispatchers.IO) {
            runCatchingNonCancel {
                context.assets.open(document.assetPath)
                    .bufferedReader()
                    .use { it.readText() }
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(document.titleRes),
                fontWeight = FontWeight.Black,
            )
        },
        text = {
            when (val result = licenseText) {
                null -> LoadingIndicator(modifier = Modifier.size(32.dp))

                else -> {
                    val loaded = result.getOrNull()
                    if (loaded != null) {
                        Text(
                            text = loaded,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        )
                    } else {
                        Text(stringResource(R.string.about_license_load_error))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
