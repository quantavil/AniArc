package com.quantavil.aniarc.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedAction
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedFantasy
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedRomance
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSciFi
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSliceOfLife
import com.quantavil.aniarc.core.designsystem.theme.GenreSeedSports
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.sync.AiringNotificationWorker
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AuthScreen(
    onNavigateToHome: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                AuthEvent.NavigateToHome -> onNavigateToHome()
            }
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.onBrowserResumedWithoutCallback()
        }
    }

    val errorRes = uiState.errorMessageRes

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Spacer(Modifier.weight(1f))

            val fade = ExpressiveMotion.finiteEffectsSpec()
            AnimatedContent(
                targetState = when {
                    uiState.isBusy -> "sync"
                    errorRes != null -> "error"
                    else -> "welcome"
                },
                transitionSpec = {
                    (fadeIn(fade) + scaleIn(fade, initialScale = 0.94f)) togetherWith fadeOut(fade)
                },
                label = "authContent",
            ) { mode ->
                when (mode) {
                    "sync" -> AuthSyncingContent(uiState = uiState)

                    "error" -> AuthErrorContent(
                        errorRes = errorRes ?: R.string.auth_error_token_exchange,
                        canRetrySync = uiState.canRetryInitialSync,
                        lastAttemptedProvider = uiState.lastAttemptedProvider,
                        onRetry = { viewModel.retry(context) },
                        onSkip = {
                            AiringNotificationWorker.clearAlertState(context)
                            NotificationManagerCompat.from(context).cancelAll()
                            viewModel.continueAsGuest()
                        },
                    )

                    else -> AuthWelcomeHero()
                }
            }

            Spacer(Modifier.weight(1f))

            if (!uiState.isBusy && errorRes == null) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.widthIn(max = 460.dp),
                ) {
                    Button(
                        onClick = { viewModel.startMalLogin(context) },
                        enabled = !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .testTag("auth_connect_btn"),
                    ) {
                        Text(
                            text = stringResource(R.string.auth_connect_mal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                        )
                    }

                    FilledTonalButton(
                        onClick = { viewModel.startAniListLogin(context) },
                        enabled = !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("auth_connect_anilist_btn"),
                    ) {
                        Text(
                            text = stringResource(R.string.auth_connect_anilist),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            AiringNotificationWorker.clearAlertState(context)
                            NotificationManagerCompat.from(context).cancelAll()
                            viewModel.continueAsGuest()
                        },
                        enabled = !uiState.isBusy,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("auth_skip_btn"),
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.auth_skip_guest),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = stringResource(R.string.auth_footer_security),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

private data class OrbitBadge(
    val icon: ImageVector,
    val tint: Color,
    val shape: @Composable () -> Shape,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthWelcomeHero() {
    val still = ExpressiveMotion.reducedMotion()
    val arrive = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) arrive.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = 85f))
    }

    val badges = listOf(
        OrbitBadge(Icons.Rounded.Tv, GenreSeedFantasy) { MaterialShapes.Cookie9Sided.toShape() },
        OrbitBadge(Icons.Rounded.AutoStories, GenreSeedRomance) { MaterialShapes.Flower.toShape() },
        OrbitBadge(Icons.Rounded.Schedule, GenreSeedSciFi) { MaterialShapes.Sunny.toShape() },
        OrbitBadge(Icons.Rounded.Favorite, GenreSeedAction) { MaterialShapes.SoftBurst.toShape() },
        OrbitBadge(Icons.Rounded.BarChart, GenreSeedSliceOfLife) { MaterialShapes.Pentagon.toShape() },
        OrbitBadge(Icons.Rounded.Bookmark, GenreSeedSports) { MaterialShapes.Cookie12Sided.toShape() },
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(300.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        val s = 0.55f + 0.45f * arrive.value
                        scaleX = s
                        scaleY = s
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_background),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_foreground),
                        contentDescription = stringResource(R.string.auth_emblem_content_desc),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 1.38f
                                scaleY = 1.38f
                            },
                    )
                }
            }

            badges.forEachIndexed { index, badge ->
                val pop = remember { Animatable(if (still) 1f else 0f) }
                LaunchedEffect(Unit) {
                    if (!still) {
                        delay(160L + index * 80L)
                        pop.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = 240f))
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset {
                            val angle = (index * 2f / badges.size - 0.5f - 0.45f * (1f - arrive.value)) * PI.toFloat()
                            val r = 114.dp.toPx()
                            IntOffset((cos(angle) * r).toInt(), (sin(angle) * r).toInt())
                        }
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .size(58.dp)
                        .clip(badge.shape())
                        .background(badge.tint),
                ) {
                    Icon(
                        imageVector = badge.icon,
                        contentDescription = null,
                        tint = OnScrimColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.auth_tagline),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthSyncingContent(uiState: AuthUiState) {
    Surface(
        shape = RoundedCornerShape(36.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.padding(28.dp),
        ) {
            val label = when {
                uiState.phase == AuthPhase.SYNCING_ANILIST ->
                    stringResource(R.string.auth_syncing_anilist)

                uiState.phase == AuthPhase.SYNCING_MAL && uiState.syncStage == MediaType.MANGA ->
                    stringResource(R.string.auth_syncing_manga)

                uiState.phase == AuthPhase.SYNCING_MAL -> stringResource(R.string.auth_syncing_anime)

                else -> stringResource(R.string.auth_syncing_token)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (uiState.phase == AuthPhase.SYNCING_MAL) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SyncCountPill(
                        label = pluralStringResource(R.plurals.auth_sync_anime_count, uiState.animeCount, uiState.animeCount),
                        done = uiState.syncStage == MediaType.MANGA,
                    )
                    SyncCountPill(
                        label = pluralStringResource(R.plurals.auth_sync_manga_count, uiState.mangaCount, uiState.mangaCount),
                        done = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncCountPill(label: String, done: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthErrorContent(
    errorRes: Int,
    canRetrySync: Boolean,
    lastAttemptedProvider: TrackerProvider,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(36.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(28.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = stringResource(R.string.auth_error_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onRetry,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                val retryLabelRes = when {
                    canRetrySync -> R.string.auth_retry_sync
                    lastAttemptedProvider == TrackerProvider.ANILIST -> R.string.auth_connect_anilist
                    else -> R.string.auth_connect_mal
                }
                Text(
                    text = stringResource(retryLabelRes),
                    fontWeight = FontWeight.Bold,
                )
            }
            FilledTonalButton(
                onClick = onSkip,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.auth_skip_guest), fontWeight = FontWeight.Bold)
            }
        }
    }
}
