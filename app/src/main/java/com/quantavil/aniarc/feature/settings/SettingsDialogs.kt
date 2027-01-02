package com.quantavil.aniarc.feature.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.quantavil.aniarc.BuildConfig
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.network.github.ReleaseInfo
import com.quantavil.aniarc.core.network.github.ReleaseUpdaterClient

@Composable
internal fun NotificationRationaleDialog(onAllow: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_airing_notifications_rationale_title),
                fontWeight = FontWeight.Black,
            )
        },
        text = { Text(stringResource(R.string.settings_airing_notifications_rationale_message)) },
        confirmButton = {
            Button(onClick = onAllow) {
                Text(
                    text = stringResource(R.string.settings_airing_notifications_allow),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
internal fun NotificationDeniedDialog(blocked: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (blocked) {
                        R.string.settings_airing_notifications_blocked_title
                    } else {
                        R.string.settings_airing_notifications_denied_title
                    },
                ),
                fontWeight = FontWeight.Black,
            )
        },
        text = {
            Text(
                stringResource(
                    if (blocked) {
                        R.string.settings_airing_notifications_blocked_message
                    } else {
                        R.string.settings_airing_notifications_denied_message
                    },
                ),
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(
                    text = stringResource(
                        if (blocked) {
                            R.string.settings_airing_notifications_open_settings
                        } else {
                            R.string.settings_airing_notifications_allow
                        },
                    ),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
internal fun SignOutConfirmDialog(
    providerDisplayName: String,
    isGuestMode: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isGuestMode) R.string.settings_leave_guest_title else R.string.settings_sign_out_title,
                ),
                fontWeight = FontWeight.Black,
            )
        },
        text = {
            Text(
                text = if (isGuestMode) {
                    stringResource(R.string.settings_leave_guest_message)
                } else {
                    stringResource(R.string.settings_sign_out_message, providerDisplayName)
                },
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(
                    text = stringResource(
                        if (isGuestMode) R.string.settings_leave_guest_confirm else R.string.settings_sign_out_confirm,
                    ),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
internal fun DisconnectConfirmDialog(providerDisplayName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_disconnect_title, providerDisplayName),
                fontWeight = FontWeight.Black,
            )
        },
        text = {
            Text(stringResource(R.string.settings_disconnect_message, providerDisplayName))
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(stringResource(R.string.settings_tracker_disconnect), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
internal fun ReleaseUpdateDialog(updateAvailable: Boolean, release: ReleaseInfo?, onOpenUrl: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (updateAvailable && release != null) {
                    stringResource(R.string.settings_update_available_title, release.tagName)
                } else {
                    stringResource(R.string.settings_up_to_date_title)
                },
                fontWeight = FontWeight.Black,
            )
        },
        text = {
            val releaseText = if (updateAvailable && release != null) {
                val notes = ReleaseUpdaterClient.formatReleaseBody(release.body).ifBlank { release.tagName }
                val digest = release.apkSha256
                if (digest != null) {
                    val digestLabel = stringResource(R.string.settings_release_sha256, digest)
                    "$notes\n\n$digestLabel"
                } else {
                    notes
                }
            } else {
                stringResource(R.string.settings_up_to_date_message, BuildConfig.VERSION_NAME)
            }
            Text(text = releaseText)
        },
        confirmButton = {
            if (updateAvailable && release != null) {
                val targetUrl = release.apkDownloadUrl ?: release.htmlUrl
                Button(
                    onClick = {
                        onDismiss()
                        onOpenUrl(targetUrl)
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
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        },
        dismissButton = if (updateAvailable) {
            {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
            }
        } else {
            null
        },
    )
}
