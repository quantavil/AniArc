package com.quantavil.aniarc.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.domain.model.MediaType

/**
 * Shared Omnibox pill search bar with an inline `Anime | Manga` toggle that hides while
 * focused or typing and swaps smoothly to a clear button.
 */
@Composable
fun MediaOmnibox(
    query: String,
    mediaType: MediaType,
    placeholder: String,
    clearContentDescription: String,
    isFocused: Boolean,
    onFocusChange: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectMediaType: (MediaType) -> Unit,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    inputTestTag: String = "omnibox_search_input",
    animeSegmentTestTag: String = "omnibox_segment_anime",
    mangaSegmentTestTag: String = "omnibox_segment_manga",
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val interactionSource = remember { MutableInteractionSource() }
    val showMediaToggle = !isFocused && query.isEmpty()
    val currentOnFocusChange by rememberUpdatedState(onFocusChange)
    val currentIsFocused by rememberUpdatedState(isFocused)
    val textFieldState = rememberSyncedTextFieldState(
        value = query,
        onValueChange = onQueryChange,
    )

    DisposableEffect(Unit) {
        onDispose {
            if (currentIsFocused) {
                currentOnFocusChange(false)
            }
        }
    }

    Surface(
        shape = CircleShape,
        color = if (isFocused) scheme.surfaceContainerHighest else scheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { focusRequester.requestFocus() },
                    )
                    .padding(horizontal = 10.dp),
            ) {
                BasicTextField(
                    state = textFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = scheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = {
                        onSearch?.invoke()
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                    },
                    decorator = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (textFieldState.text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag(inputTestTag)
                        .onFocusChanged { focusState ->
                            onFocusChange(focusState.isFocused)
                        },
                )
            }

            AnimatedVisibility(
                visible = query.isNotEmpty() || isFocused,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                IconButton(
                    onClick = {
                        textFieldState.clearText()
                        onClearSearch()
                        keyboardController?.hide()
                        focusManager.clearFocus(force = true)
                        onFocusChange(false)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = clearContentDescription,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(
                visible = showMediaToggle,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest)
                        .padding(3.dp),
                ) {
                    CompactTogglePill(
                        label = stringResource(R.string.media_anime),
                        isSelected = mediaType == MediaType.ANIME,
                        onClick = { onSelectMediaType(MediaType.ANIME) },
                        minHeight = 38.dp,
                        textStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.testTag(animeSegmentTestTag),
                    )
                    CompactTogglePill(
                        label = stringResource(R.string.media_manga),
                        isSelected = mediaType == MediaType.MANGA,
                        onClick = { onSelectMediaType(MediaType.MANGA) },
                        minHeight = 38.dp,
                        textStyle = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.testTag(mangaSegmentTestTag),
                    )
                }
            }
        }
    }
}
