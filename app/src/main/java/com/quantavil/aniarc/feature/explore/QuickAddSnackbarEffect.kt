package com.quantavil.aniarc.feature.explore

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.OpenDetailCallback
import kotlinx.coroutines.flow.Flow

sealed interface QuickAddEvent {
    data class AddedToLibrary(
        val title: String,
        val malId: Int,
        val mediaType: MediaType,
        val mediaKey: String? = null,
        val anilistId: Int? = null,
    ) : QuickAddEvent

    data class AddFailed(
        val title: String,
    ) : QuickAddEvent
}

@Composable
fun QuickAddSnackbarEffect(
    events: Flow<QuickAddEvent>,
    snackbarHostState: SnackbarHostState,
    onOpenDetail: OpenDetailCallback,
) {
    val resources = LocalResources.current
    val currentOnOpenDetail by rememberUpdatedState(onOpenDetail)

    LaunchedEffect(events, snackbarHostState) {
        events.collect { event ->
            when (event) {
                is QuickAddEvent.AddedToLibrary -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_added_snackbar, event.title),
                        actionLabel = resources.getString(R.string.explore_open_action),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        currentOnOpenDetail(event.malId, event.mediaType, event.mediaKey, event.anilistId)
                    }
                }

                is QuickAddEvent.AddFailed -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_add_failed_snackbar, event.title),
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }
}
