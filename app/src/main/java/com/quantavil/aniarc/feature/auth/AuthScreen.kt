package com.quantavil.aniarc.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.theme.AniArcSpacing
import com.quantavil.aniarc.core.designsystem.theme.AniArcTheme
import com.quantavil.aniarc.core.designsystem.theme.AuthGlowAccent
import com.quantavil.aniarc.core.designsystem.theme.AuthGlowSecondary
import com.quantavil.aniarc.core.designsystem.theme.AuthGradientBottom
import com.quantavil.aniarc.core.designsystem.theme.AuthGradientMid
import com.quantavil.aniarc.core.designsystem.theme.AuthGradientTop
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.OnScrimMutedColor
import com.quantavil.aniarc.core.domain.model.MediaType

@Composable
fun AuthScreen(
    onNavigateToHome: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val demoUsername = stringResource(R.string.auth_demo_username)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                AuthEvent.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onBrowserResumedWithoutCallback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AuthContent(
        uiState = uiState,
        onConnectClick = { viewModel.startMalLogin(context) },
        onDemoClick = { viewModel.continueWithDemo(demoUsername) },
        onRetryClick = { viewModel.retry(context) },
        modifier = modifier,
    )
}

@Composable
private fun AuthContent(
    uiState: AuthUiState,
    onConnectClick: () -> Unit,
    onDemoClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        AuthGradientTop,
                        AuthGradientMid,
                        AuthGradientBottom,
                    ),
                ),
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AuthGlowAccent, AuthGradientMid.copy(alpha = 0f)),
                        center = Offset(size.width * 0.5f, size.height * 0.24f),
                        radius = size.minDimension * 0.85f,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.24f),
                    radius = size.minDimension * 0.85f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AuthGlowSecondary, AuthGradientBottom.copy(alpha = 0f)),
                        center = Offset(size.width * 0.82f, size.height * 0.68f),
                        radius = size.minDimension * 0.65f,
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.68f),
                    radius = size.minDimension * 0.65f,
                )
            }
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 32.dp)
                .widthIn(max = 440.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1f))

            AuthBrandHeader()

            Spacer(modifier = Modifier.weight(0.9f))

            AnimatedContent(
                targetState = uiState.isBusy,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "auth_action_state",
            ) { busy ->
                if (busy) {
                    InitialSyncCard(
                        uiState = uiState,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    AuthActionSection(
                        uiState = uiState,
                        onConnectClick = onConnectClick,
                        onDemoClick = onDemoClick,
                        onRetryClick = onRetryClick,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = OnScrimMutedColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.auth_footer_security),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnScrimMutedColor.copy(alpha = 0.72f),
                )
            }
        }
    }
}

@Composable
private fun AuthBrandHeader() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(28.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = stringResource(R.string.auth_emblem_content_desc),
                modifier = Modifier.size(76.dp),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
            color = OnScrimColor,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.auth_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = OnScrimMutedColor,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AuthActionSection(
    uiState: AuthUiState,
    onConnectClick: () -> Unit,
    onDemoClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(visible = uiState.errorMessageRes != null) {
            val resId = uiState.errorMessageRes
            if (resId != null) {
                AuthErrorCard(
                    message = stringResource(resId),
                    canRetrySync = uiState.canRetryInitialSync,
                    showRetry = !uiState.isClientIdMissing || uiState.canRetryInitialSync,
                    onRetryClick = onRetryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                )
            }
        }

        Button(
            onClick = onConnectClick,
            enabled = uiState.phase == AuthPhase.IDLE,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("auth_connect_btn"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.auth_connect_mal),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        FilledTonalButton(
            onClick = onDemoClick,
            enabled = uiState.phase == AuthPhase.IDLE,
            shape = CircleShape,
            border = if (uiState.highlightDemo) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
            colors = if (uiState.highlightDemo) {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                    contentColor = OnScrimColor,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("auth_demo_btn"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.auth_explore_demo),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (uiState.highlightDemo) {
            Text(
                text = stringResource(R.string.auth_recommended_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AuthErrorCard(
    message: String,
    canRetrySync: Boolean,
    showRetry: Boolean,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(
            modifier = Modifier.padding(AniArcSpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.auth_error_title),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
            )
            if (showRetry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onRetryClick) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (canRetrySync) R.string.auth_retry_sync else R.string.action_retry,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun InitialSyncCard(
    uiState: AuthUiState,
    modifier: Modifier = Modifier,
) {
    val statusText = when (uiState.phase) {
        AuthPhase.EXCHANGING_TOKEN -> stringResource(R.string.auth_syncing_token)
        AuthPhase.PREPARING_DEMO -> stringResource(R.string.auth_syncing_demo)
        AuthPhase.SYNCING_MAL -> when (uiState.syncStage) {
            MediaType.MANGA -> stringResource(R.string.auth_syncing_manga)
            else -> stringResource(R.string.auth_syncing_anime)
        }
        else -> stringResource(R.string.auth_syncing_token)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LoadingIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )

            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )

            if (uiState.phase == AuthPhase.SYNCING_MAL) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    SyncCountColumn(
                        label = stringResource(R.string.auth_sync_count_label_anime),
                        count = uiState.animeCount,
                        isActive = uiState.syncStage == MediaType.ANIME,
                    )
                    SyncCountColumn(
                        label = stringResource(R.string.auth_sync_count_label_manga),
                        count = uiState.mangaCount,
                        isActive = uiState.syncStage == MediaType.MANGA,
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncCountColumn(
    label: String,
    count: Int,
    isActive: Boolean,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            ),
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthIdlePreview() {
    AniArcTheme(darkTheme = true, dynamicColor = false) {
        AuthContent(
            uiState = AuthUiState(isClientIdMissing = false),
            onConnectClick = {},
            onDemoClick = {},
            onRetryClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AuthSyncingPreview() {
    AniArcTheme(darkTheme = true, dynamicColor = false) {
        AuthContent(
            uiState = AuthUiState(
                phase = AuthPhase.SYNCING_MAL,
                syncStage = MediaType.MANGA,
                animeCount = 342,
                mangaCount = 87,
            ),
            onConnectClick = {},
            onDemoClick = {},
            onRetryClick = {},
        )
    }
}
