package com.quantavil.aniarc.feature.detail.tabs

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.theme.AniArcShapeTokens
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.VoiceActorCredit
import com.quantavil.aniarc.feature.detail.CharacterRoleFilter
import com.quantavil.aniarc.feature.detail.VaLanguageFilter
import com.quantavil.aniarc.feature.detail.components.CharacterCardSkeleton
import com.quantavil.aniarc.feature.detail.components.buildMalCastUrl
import com.quantavil.aniarc.feature.detail.components.buildMalCharacterUrl
import com.quantavil.aniarc.feature.detail.components.buildMalPersonUrl
import com.quantavil.aniarc.feature.detail.components.formatCompactCount
import java.util.Locale

internal const val INITIAL_CHARACTERS_PREVIEW = 8

internal fun computeFilteredCharacters(
    characters: List<MediaCharacter>,
    roleFilter: CharacterRoleFilter,
): List<MediaCharacter> = when (roleFilter) {
    CharacterRoleFilter.ALL -> characters
    CharacterRoleFilter.MAIN -> characters.filter { it.role.equals("Main", ignoreCase = true) }
    CharacterRoleFilter.SUPPORTING -> characters.filter { !it.role.equals("Main", ignoreCase = true) }
}

internal fun charactersSectionItemCount(
    charactersCount: Int,
    filteredCount: Int,
    isLoading: Boolean,
    error: String?,
    isGridMode: Boolean,
    expanded: Boolean,
    roleFilter: CharacterRoleFilter,
): Int = when {
    isLoading && charactersCount == 0 -> 1 + 4

    error != null && charactersCount == 0 -> 1 + 1

    charactersCount == 0 -> 1 + 1

    filteredCount == 0 -> 1 + 1

    else -> {
        val hasActiveFilter = roleFilter != CharacterRoleFilter.ALL
        val showAll = expanded || hasActiveFilter
        val visibleCount = if (showAll) filteredCount else minOf(filteredCount, INITIAL_CHARACTERS_PREVIEW)
        val bodyCount = if (isGridMode) (visibleCount + 1) / 2 else visibleCount
        val hasToggle = !hasActiveFilter && filteredCount > INITIAL_CHARACTERS_PREVIEW
        val hasMalFooter = charactersCount >= 40 && (showAll || filteredCount <= INITIAL_CHARACTERS_PREVIEW)
        1 + bodyCount + (if (hasToggle) 1 else 0) + (if (hasMalFooter) 1 else 0)
    }
}

internal fun LazyListScope.charactersSectionItems(
    malId: Int,
    mediaType: MediaType,
    characters: List<MediaCharacter>,
    filteredCharacters: List<MediaCharacter>,
    isLoading: Boolean,
    error: String?,
    roleFilter: CharacterRoleFilter,
    vaFilter: VaLanguageFilter,
    isGridMode: Boolean,
    expanded: Boolean,
    onRoleFilterChange: (CharacterRoleFilter) -> Unit,
    onVaFilterChange: (VaLanguageFilter) -> Unit,
    onToggleGridMode: () -> Unit,
    onToggleExpanded: () -> Unit,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val showVoiceActors = mediaType == MediaType.ANIME
    val hasActiveFilter = roleFilter != CharacterRoleFilter.ALL

    item(key = "anchor_characters") {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 12.dp),
        ) {
            DetailSectionHeading(
                title = stringResource(R.string.detail_tab_characters),
                count = characters.size.takeIf { it > 0 },
                showTopDivider = true,
            )
            if (characters.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        listOf(
                            CharacterRoleFilter.ALL to R.string.detail_characters_filter_all,
                            CharacterRoleFilter.MAIN to R.string.detail_characters_filter_main,
                            CharacterRoleFilter.SUPPORTING to R.string.detail_characters_filter_supporting,
                        ).forEach { (filter, labelRes) ->
                            FilterChip(
                                selected = roleFilter == filter,
                                onClick = { onRoleFilterChange(filter) },
                                label = { Text(stringResource(labelRes), maxLines = 1) },
                                shape = AniArcShapeTokens.Pill,
                            )
                        }
                        if (showVoiceActors) {
                            listOf(
                                VaLanguageFilter.JP to R.string.detail_va_lang_jp,
                                VaLanguageFilter.EN to R.string.detail_va_lang_en,
                                VaLanguageFilter.BOTH to R.string.detail_va_lang_both,
                            ).forEach { (lang, labelRes) ->
                                FilterChip(
                                    selected = vaFilter == lang,
                                    onClick = { onVaFilterChange(lang) },
                                    label = { Text(stringResource(labelRes), maxLines = 1) },
                                    shape = AniArcShapeTokens.Pill,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onToggleGridMode,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = stringResource(
                                if (isGridMode) R.string.detail_characters_view_list else R.string.detail_characters_view_grid,
                            ),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    when {
        isLoading && characters.isEmpty() -> {
            items(count = 4, key = { idx -> "characters_skeleton_$idx" }) {
                CharacterCardSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 12.dp),
                )
            }
        }

        error != null && characters.isEmpty() -> {
            item(key = "characters_error") {
                TabErrorStateCard(
                    title = stringResource(R.string.detail_characters_error_title),
                    message = error,
                    onRetry = onRetry,
                )
            }
        }

        characters.isEmpty() -> {
            item(key = "characters_empty") {
                ExpressiveEmptyState(
                    icon = Icons.Rounded.People,
                    title = stringResource(R.string.detail_characters_empty_title),
                    body = stringResource(R.string.detail_characters_empty_body),
                )
            }
        }

        filteredCharacters.isEmpty() -> {
            item(key = "characters_filtered_empty") {
                ExpressiveEmptyState(
                    icon = Icons.Rounded.People,
                    title = stringResource(R.string.detail_characters_filtered_empty_title),
                    body = stringResource(R.string.detail_characters_filtered_empty_body),
                    action = {
                        FilledTonalButton(
                            onClick = { onRoleFilterChange(CharacterRoleFilter.ALL) },
                            shape = AniArcShapeTokens.Pill,
                        ) {
                            Text(stringResource(R.string.detail_characters_filter_all))
                        }
                    },
                )
            }
        }

        else -> {
            val showAll = expanded || hasActiveFilter
            val visibleCharacters = if (showAll) {
                filteredCharacters
            } else {
                filteredCharacters.take(INITIAL_CHARACTERS_PREVIEW)
            }

            if (isGridMode) {
                val rows = visibleCharacters.chunked(2)
                itemsIndexed(
                    items = rows,
                    key = { idx, rowItems -> "char_row_${idx}_${rowItems.joinToString("_") { it.malId.toString() }}" },
                ) { _, rowItems ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        rowItems.forEach { character ->
                            CharacterGridCard(
                                character = character,
                                showVoiceActors = showVoiceActors,
                                vaFilter = vaFilter,
                                onCharacterClick = { onOpenUrl(buildMalCharacterUrl(character.malId)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = visibleCharacters,
                    key = { idx, character -> "char_${character.malId}_$idx" },
                ) { _, character ->
                    CharacterVaCard(
                        character = character,
                        showVoiceActors = showVoiceActors,
                        vaFilter = vaFilter,
                        onCharacterClick = { onOpenUrl(buildMalCharacterUrl(character.malId)) },
                        onPersonClick = { personId -> onOpenUrl(buildMalPersonUrl(personId)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 12.dp),
                    )
                }
            }

            if (!hasActiveFilter && filteredCharacters.size > INITIAL_CHARACTERS_PREVIEW) {
                item(key = "characters_expand_toggle") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = 8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onToggleExpanded,
                            shape = AniArcShapeTokens.Pill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp),
                        ) {
                            Text(
                                text = if (expanded) {
                                    stringResource(R.string.detail_characters_show_fewer)
                                } else {
                                    stringResource(R.string.detail_characters_show_all, filteredCharacters.size)
                                },
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (characters.size >= 40 && (showAll || filteredCharacters.size <= INITIAL_CHARACTERS_PREVIEW)) {
                item(key = "characters_mal_footer") {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenUrl(buildMalCastUrl(mediaType, malId)) },
                            shape = AniArcShapeTokens.Pill,
                        ) {
                            Text(stringResource(R.string.detail_characters_view_full_cast))
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CharactersTabContent(
    malId: Int,
    mediaType: MediaType,
    characters: List<MediaCharacter>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showVoiceActors = mediaType == MediaType.ANIME

    when {
        isLoading && characters.isEmpty() -> {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                repeat(5) {
                    CharacterCardSkeleton()
                }
            }
        }

        error != null && characters.isEmpty() -> {
            TabErrorStateCard(
                title = stringResource(R.string.detail_characters_error_title),
                message = error,
                onRetry = onRetry,
                modifier = modifier,
            )
        }

        characters.isEmpty() -> {
            ExpressiveEmptyState(
                icon = Icons.Rounded.People,
                title = stringResource(R.string.detail_characters_empty_title),
                body = stringResource(R.string.detail_characters_empty_body),
                modifier = modifier,
            )
        }

        else -> {
            var roleFilter by rememberSaveable { mutableStateOf(CharacterRoleFilter.ALL) }
            var vaFilter by rememberSaveable { mutableStateOf(VaLanguageFilter.JP) }
            var isGridMode by rememberSaveable { mutableStateOf(false) }

            val filteredCharacters = remember(characters, roleFilter) {
                when (roleFilter) {
                    CharacterRoleFilter.ALL -> characters
                    CharacterRoleFilter.MAIN -> characters.filter { it.role.equals("Main", ignoreCase = true) }
                    CharacterRoleFilter.SUPPORTING -> characters.filter { !it.role.equals("Main", ignoreCase = true) }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = modifier.fillMaxWidth(),
            ) {
                // Control row: role pills + VA language toggle (anime only) + Grid/List toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        listOf(
                            CharacterRoleFilter.ALL to R.string.detail_characters_filter_all,
                            CharacterRoleFilter.MAIN to R.string.detail_characters_filter_main,
                            CharacterRoleFilter.SUPPORTING to R.string.detail_characters_filter_supporting,
                        ).forEach { (filter, labelRes) ->
                            FilterChip(
                                selected = roleFilter == filter,
                                onClick = { roleFilter = filter },
                                label = { Text(stringResource(labelRes), maxLines = 1) },
                                shape = AniArcShapeTokens.Pill,
                            )
                        }
                        if (showVoiceActors) {
                            listOf(
                                VaLanguageFilter.JP to R.string.detail_va_lang_jp,
                                VaLanguageFilter.EN to R.string.detail_va_lang_en,
                                VaLanguageFilter.BOTH to R.string.detail_va_lang_both,
                            ).forEach { (lang, labelRes) ->
                                FilterChip(
                                    selected = vaFilter == lang,
                                    onClick = { vaFilter = lang },
                                    label = { Text(stringResource(labelRes), maxLines = 1) },
                                    shape = AniArcShapeTokens.Pill,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { isGridMode = !isGridMode },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = stringResource(
                                if (isGridMode) R.string.detail_characters_view_list else R.string.detail_characters_view_grid,
                            ),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (filteredCharacters.isEmpty()) {
                    ExpressiveEmptyState(
                        icon = Icons.Rounded.People,
                        title = stringResource(R.string.detail_characters_filtered_empty_title),
                        body = stringResource(R.string.detail_characters_filtered_empty_body),
                        action = {
                            FilledTonalButton(
                                onClick = { roleFilter = CharacterRoleFilter.ALL },
                                shape = AniArcShapeTokens.Pill,
                            ) {
                                Text(stringResource(R.string.detail_characters_filter_all))
                            }
                        },
                    )
                } else if (isGridMode) {
                    val rows = remember(filteredCharacters) { filteredCharacters.chunked(2) }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rowItems.forEach { character ->
                                    CharacterGridCard(
                                        character = character,
                                        showVoiceActors = showVoiceActors,
                                        vaFilter = vaFilter,
                                        onCharacterClick = { onOpenUrl(buildMalCharacterUrl(character.malId)) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                } else {
                    filteredCharacters.forEach { character ->
                        CharacterVaCard(
                            character = character,
                            showVoiceActors = showVoiceActors,
                            vaFilter = vaFilter,
                            onCharacterClick = { onOpenUrl(buildMalCharacterUrl(character.malId)) },
                            onPersonClick = { personId -> onOpenUrl(buildMalPersonUrl(personId)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                        )
                    }
                }

                // Footer button for large casts
                if (characters.size >= 40) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 12.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { onOpenUrl(buildMalCastUrl(mediaType, malId)) },
                            shape = AniArcShapeTokens.Pill,
                        ) {
                            Text(stringResource(R.string.detail_characters_view_full_cast))
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CharacterVaCard(
    character: MediaCharacter,
    showVoiceActors: Boolean,
    vaFilter: VaLanguageFilter,
    onCharacterClick: () -> Unit,
    onPersonClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val matchingVas = remember(character.voiceActors, vaFilter) {
        selectVoiceActors(character.voiceActors, vaFilter)
    }
    val primaryVa = matchingVas.firstOrNull()
    val extraVas = remember(matchingVas) {
        if (matchingVas.size > 1) matchingVas.drop(1) else emptyList()
    }
    var expandedExtraVas by remember(character.malId, vaFilter) { mutableStateOf(false) }

    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier.animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
            ) {
                // Left side: Character (portrait + name + role + favorites)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCharacterClick)
                        .padding(2.dp),
                ) {
                    PortraitThumbnail(
                        imageUrl = character.imageUrl,
                        name = character.name,
                        modifier = Modifier
                            .width(60.dp)
                            .height(84.dp),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = character.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (character.role.isNotBlank()) {
                            val isMain = character.role.equals("Main", ignoreCase = true)
                            Surface(
                                shape = AniArcShapeTokens.Chip,
                                color = if (isMain) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                contentColor = if (isMain) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            ) {
                                Text(
                                    text = character.role,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (character.favorites > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = formatCompactCount(character.favorites),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Right side: Paired VA (symmetric portrait + right-aligned name + lang pill)
                if (showVoiceActors && primaryVa != null) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPersonClick(primaryVa.malId) }
                                .padding(2.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = primaryVa.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                )
                                Surface(
                                    shape = AniArcShapeTokens.Chip,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ) {
                                    Text(
                                        text = compactLangLabel(primaryVa.language),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                if (extraVas.isNotEmpty()) {
                                    Surface(
                                        shape = AniArcShapeTokens.Pill,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier
                                            .clip(AniArcShapeTokens.Pill)
                                            .clickable { expandedExtraVas = !expandedExtraVas },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.detail_characters_more_va, extraVas.size),
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            PortraitThumbnail(
                                imageUrl = primaryVa.imageUrl,
                                name = primaryVa.name,
                                modifier = Modifier
                                    .width(60.dp)
                                    .height(84.dp),
                            )
                        }
                    }
                }
            }

            // Expandable inline extra VA rows
            if (showVoiceActors && expandedExtraVas && extraVas.isNotEmpty()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    extraVas.forEach { actor ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPersonClick(actor.malId) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = actor.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = actor.language,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            PortraitThumbnail(
                                imageUrl = actor.imageUrl,
                                name = actor.name,
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(50.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterGridCard(
    character: MediaCharacter,
    showVoiceActors: Boolean,
    vaFilter: VaLanguageFilter,
    onCharacterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryVa = remember(character.voiceActors, vaFilter) {
        selectVoiceActors(character.voiceActors, vaFilter).firstOrNull()
    }
    Surface(
        shape = AniArcShapeTokens.PosterCard,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
        modifier = modifier
            .clip(AniArcShapeTokens.PosterCard)
            .clickable(onClick = onCharacterClick),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (!character.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = character.imageUrl,
                        contentDescription = character.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = character.name.take(2).uppercase(Locale.US),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (character.role.isNotBlank()) {
                    val isMain = character.role.equals("Main", ignoreCase = true)
                    Surface(
                        shape = AniArcShapeTokens.Chip,
                        color = if (isMain) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f)
                        },
                        contentColor = if (isMain) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = character.role,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(10.dp),
            ) {
                Text(
                    text = character.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showVoiceActors && primaryVa != null) {
                    Text(
                        text = primaryVa.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (character.favorites > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = formatCompactCount(character.favorites),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PortraitThumbnail(
    imageUrl: String?,
    name: String,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Text(
            text = name.take(2).uppercase(Locale.US),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun selectVoiceActors(
    actors: List<VoiceActorCredit>,
    filter: VaLanguageFilter,
): List<VoiceActorCredit> {
    if (actors.isEmpty()) return emptyList()
    return when (filter) {
        VaLanguageFilter.JP -> actors.filter { it.language.equals("Japanese", ignoreCase = true) }

        VaLanguageFilter.EN -> actors.filter { it.language.equals("English", ignoreCase = true) }

        VaLanguageFilter.BOTH -> {
            val jp = actors.filter { it.language.equals("Japanese", ignoreCase = true) }
            val en = actors.filter { it.language.equals("English", ignoreCase = true) }
            val others = actors.filterNot {
                it.language.equals("Japanese", ignoreCase = true) ||
                    it.language.equals("English", ignoreCase = true)
            }
            jp + en + others
        }
    }
}

private fun compactLangLabel(language: String): String = when (language.lowercase(Locale.US)) {
    "japanese" -> "JP"
    "english" -> "EN"
    "spanish" -> "ES"
    "french" -> "FR"
    "german" -> "DE"
    "italian" -> "IT"
    "portuguese" -> "PT"
    "korean" -> "KR"
    "chinese" -> "ZH"
    else -> language.take(2).uppercase(Locale.US)
}
