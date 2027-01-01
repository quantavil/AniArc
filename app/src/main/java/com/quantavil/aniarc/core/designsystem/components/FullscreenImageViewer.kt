package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.HeroScrimEnd
import com.quantavil.aniarc.core.designsystem.theme.OnScrimColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import me.saket.telephoto.ExperimentalTelephotoApi
import me.saket.telephoto.flick.FlickToDismiss
import me.saket.telephoto.flick.FlickToDismissState
import me.saket.telephoto.flick.rememberFlickToDismissState
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState

/**
 * Fullscreen swipeable, pinch-to-zoom, flick-to-dismiss image viewer powered by Telephoto + Coil 3.
 */
@OptIn(ExperimentalTelephotoApi::class)
@Composable
fun FullscreenImageViewerDialog(
    imageUrls: List<String>,
    initialIndex: Int,
    closeContentDescription: String,
    imageContentDescription: @Composable (index: Int, total: Int) -> String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (imageUrls.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, imageUrls.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { imageUrls.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f)),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val url = imageUrls.getOrNull(page) ?: return@HorizontalPager
                val zoomState = rememberZoomableImageState()
                val flickState = rememberFlickToDismissState(
                    dismissThresholdRatio = 0.25f,
                )
                LaunchedEffect(flickState.gestureState) {
                    if (flickState.gestureState is FlickToDismissState.GestureState.Dismissed) {
                        onDismiss()
                    }
                }
                FlickToDismiss(
                    state = flickState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ZoomableAsyncImage(
                        model = url,
                        state = zoomState,
                        contentDescription = imageContentDescription(page + 1, imageUrls.size),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (imageUrls.size > 1) {
                    Surface(
                        shape = AniArcShapeTokens.Chip,
                        color = HeroScrimEnd.copy(alpha = 0.72f),
                        contentColor = OnScrimColor,
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${imageUrls.size}",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    Box(modifier = Modifier.padding(1.dp))
                }

                FilledTonalIconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = HeroScrimEnd.copy(alpha = 0.72f),
                        contentColor = OnScrimColor,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = closeContentDescription,
                    )
                }
            }
        }
    }
}
