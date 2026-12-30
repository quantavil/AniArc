package com.quantavil.aniarc.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.components.PendingSyncDot
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimStart
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor

private class TopBarScrimBrushCache {
    var topColor: Color = Color.Unspecified
    var midColor: Color = Color.Unspecified
    var height: Float = -1f
    var brush: Brush? = null

    fun getOrCreate(top: Color, mid: Color, height: Float): Brush {
        val current = brush
        val unchanged = this.topColor == top && this.midColor == mid && this.height == height
        if (current != null && unchanged) {
            return current
        }
        return Brush.verticalGradient(
            0f to top,
            0.55f to mid,
            1f to HeroScrimStart,
            startY = 0f,
            endY = height,
        ).also {
            this.topColor = top
            this.midColor = mid
            this.height = height
            this.brush = it
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeOverlayTopBar(
    username: String?,
    avatarUrl: String?,
    pendingSyncCount: Int,
    isScrolled: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topColor = animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
        } else {
            HeroScrimEnd.copy(alpha = 0.62f)
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeTopBarTop",
    )
    val midColor = animateColorAsState(
        targetValue = if (isScrolled) {
            MaterialTheme.colorScheme.background.copy(alpha = 0.85f)
        } else {
            HeroScrimEnd.copy(alpha = 0.28f)
        },
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeTopBarMid",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isScrolled) MaterialTheme.colorScheme.onBackground else OnScrimColor,
        animationSpec = ExpressiveMotion.fastEffectsSpec(),
        label = "homeTopBarContent",
    )
    val avatarBorderColor = if (isScrolled) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        OnScrimColor.copy(alpha = 0.22f)
    }
    val settingsLabel = stringResource(R.string.home_cd_settings)
    val initial = remember(username) {
        username?.trim()?.firstOrNull()?.uppercaseChar()?.toString()
    }
    val scrimCache = remember { TopBarScrimBrushCache() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                if (size.height <= 0f) return@drawBehind
                val brush = scrimCache.getOrCreate(
                    top = topColor.value,
                    mid = midColor.value,
                    height = size.height,
                )
                drawRect(brush = brush)
            }
            .statusBarsPadding()
            .windowInsetsPadding(
                WindowInsets.navigationBars
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal),
            )
            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = contentColor,
            )

            // 48dp accessible hit target wrapping the 40dp visual avatar; inner Box stays
            // unclipped so PendingSyncDot renders cleanly above the avatar border.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = settingsLabel }
                    .clickable(onClick = onOpenSettings, role = Role.Button),
            ) {
                Box(modifier = Modifier.size(40.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(
                                if (isScrolled) {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                } else {
                                    HeroScrimEnd.copy(alpha = 0.48f)
                                },
                            )
                            .border(
                                width = 1.dp,
                                color = avatarBorderColor,
                                shape = CircleShape,
                            ),
                    ) {
                        if (!avatarUrl.isNullOrBlank()) {
                            val context = LocalContext.current
                            val avatarRequest = remember(context, avatarUrl) {
                                ImageRequest.Builder(context)
                                    .data(avatarUrl)
                                    .crossfade(false)
                                    .build()
                            }
                            AsyncImage(
                                model = avatarRequest,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (!initial.isNullOrBlank()) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = contentColor,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (pendingSyncCount > 0) {
                        PendingSyncDot(
                            size = 9.dp,
                            borderColor = if (isScrolled) {
                                MaterialTheme.colorScheme.background
                            } else {
                                HeroScrimEnd
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 1.dp, y = (-1).dp),
                        )
                    }
                }
            }
        }
    }
}
