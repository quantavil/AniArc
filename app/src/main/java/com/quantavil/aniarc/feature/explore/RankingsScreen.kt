package com.quantavil.aniarc.feature.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ConnectedChoiceGroup
import com.quantavil.aniarc.core.designsystem.components.ExpressiveChoicePills
import com.quantavil.aniarc.core.designsystem.components.ExpressiveEmptyState
import com.quantavil.aniarc.core.designsystem.components.ExpressivePageHeader
import com.quantavil.aniarc.core.designsystem.components.MediaArtwork
import com.quantavil.aniarc.core.designsystem.components.SkeletonBox
import com.quantavil.aniarc.core.designsystem.components.formatStatusLabel
import com.quantavil.aniarc.core.designsystem.components.statusColor
import com.quantavil.aniarc.core.designsystem.theme.tabular
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.ListStatus
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry
import com.quantavil.aniarc.core.domain.repository.MediaRepository
import com.quantavil.aniarc.core.domain.repository.PreferencesRepository
import com.quantavil.aniarc.core.sync.SyncCoordinator
import com.quantavil.aniarc.feature.library.formatMediaFormatLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@Immutable
data class RankingsUiState(
    val mediaType: MediaType = MediaType.ANIME,
    val selectedRanking: String = ExploreViewModel.RANKING_AIRING,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val libraryEntriesMap: Map<Int, UserEntry> = emptyMap(),
    val enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
) {
    fun enrichmentFor(item: MediaItem): AiringEnrichment? =
        enrichmentsMap[item.malId to item.mediaType]
}

sealed interface RankingsEvent {
    data class AddedToLibrary(
        val title: String,
        val malId: Int,
        val mediaType: MediaType,
    ) : RankingsEvent

    data class AddFailed(
        val title: String,
    ) : RankingsEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RankingsViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val preferencesRepository: PreferencesRepository,
    private val syncCoordinator: SyncCoordinator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RankingsUiState())
    val uiState: StateFlow<RankingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<RankingsEvent>(Channel.BUFFERED)
    val events: Flow<RankingsEvent> = _events.receiveAsFlow()

    private var loadJob: Job? = null
    private var initializedRoute: Pair<MediaType, String>? = null
    private val pendingAdds = mutableSetOf<Pair<Int, MediaType>>()

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(titleLanguage = prefs.titleLanguage) }
            }
        }

        viewModelScope.launch {
            _uiState
                .map { it.mediaType }
                .distinctUntilChanged()
                .flatMapLatest { type -> mediaRepository.observeAllEntriesMap(type) }
                .collect { entriesMap ->
                    _uiState.update { it.copy(libraryEntriesMap = entriesMap) }
                }
        }

        viewModelScope.launch {
            mediaRepository.observeAllEnrichmentsMap().collect { map ->
                _uiState.update { it.copy(enrichmentsMap = map) }
            }
        }
    }

    fun initialize(mediaType: MediaType, initialRanking: String) {
        val valid = ExploreViewModel.rankingIdsFor(mediaType)
        val effectiveRanking = if (initialRanking in valid) initialRanking else valid.first()
        val key = mediaType to effectiveRanking
        if (initializedRoute == key) return
        initializedRoute = key
        loadRankings(mediaType, effectiveRanking)
    }

    fun onMediaTypeChange(newType: MediaType) {
        val current = _uiState.value
        if (current.mediaType == newType) return
        val nextRanking = ExploreViewModel.rankingIdsFor(newType).first()
        loadRankings(newType, nextRanking)
    }

    fun selectRanking(rankingType: String) {
        val current = _uiState.value
        val valid = ExploreViewModel.rankingIdsFor(current.mediaType)
        val effective = if (rankingType in valid) rankingType else valid.first()
        if (current.selectedRanking == effective && current.items.isNotEmpty() && current.error == null) {
            return
        }
        loadRankings(current.mediaType, effective)
    }

    fun retry() {
        val current = _uiState.value
        loadRankings(current.mediaType, current.selectedRanking)
    }

    fun quickAdd(media: MediaItem) {
        val key = media.malId to media.mediaType
        if (!pendingAdds.add(key)) return
        viewModelScope.launch {
            try {
                val title = media.displayTitle(_uiState.value.titleLanguage)
                val result = mediaRepository.addToLibrary(media, ListStatus.PLANNING)
                result
                    .onSuccess {
                        _events.send(RankingsEvent.AddedToLibrary(title, media.malId, media.mediaType))
                    }
                    .onFailure {
                        _events.send(RankingsEvent.AddFailed(title))
                    }
            } finally {
                pendingAdds.remove(key)
            }
        }
    }

    private fun loadRankings(type: MediaType, rankingType: String) {
        loadJob?.cancel()
        _uiState.update { state ->
            state.copy(
                mediaType = type,
                selectedRanking = rankingType,
                items = if (state.mediaType == type && state.selectedRanking == rankingType) {
                    state.items
                } else {
                    emptyList()
                },
                isLoading = true,
                error = null,
            )
        }
        loadJob = viewModelScope.launch {
            try {
                val result = mediaRepository.fetchRankings(type, rankingType)
                val latest = _uiState.value
                if (latest.mediaType != type || latest.selectedRanking != rankingType) return@launch
                result
                    .onSuccess { items ->
                        _uiState.update {
                            it.copy(
                                items = items,
                                isLoading = false,
                                error = null,
                            )
                        }
                        enrichMissingItems(items, type)
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = err.message ?: "Unable to load rankings.",
                            )
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                _uiState.update { state ->
                    if (state.mediaType == type && state.selectedRanking == rankingType) {
                        state.copy(isLoading = false)
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun enrichMissingItems(items: List<MediaItem>, type: MediaType) {
        val currentMap = _uiState.value.enrichmentsMap
        val missingIds = items
            .asSequence()
            .filter { it.mediaType == type }
            .map { it.malId }
            .filter { id -> (id to type) !in currentMap }
            .distinct()
            .take(SyncCoordinator.MAX_EXPLORE_ENRICH_IDS)
            .toList()
        if (missingIds.isEmpty()) return
        viewModelScope.launch {
            try {
                syncCoordinator.enrichMediaIds(missingIds, type)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Best-effort enrichment.
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RankingsScreen(
    mediaType: MediaType,
    initialRanking: String,
    onBack: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: RankingsViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val resources = LocalResources.current

    LaunchedEffect(mediaType, initialRanking) {
        viewModel.initialize(mediaType, initialRanking)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is RankingsEvent.AddedToLibrary -> {
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_added_snackbar, event.title),
                        actionLabel = resources.getString(R.string.explore_open_action),
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onOpenDetail(event.malId, event.mediaType)
                    }
                }

                is RankingsEvent.AddFailed -> {
                    snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.explore_add_failed_snackbar, event.title),
                        duration = SnackbarDuration.Short,
                    )
                }
            }
        }
    }

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activeRankingLabel = rankingCategoryLabel(uiState.selectedRanking, uiState.mediaType)
    val subtitleText = if (uiState.isLoading && uiState.items.isEmpty()) {
        stringResource(R.string.rankings_subtitle_loading)
    } else {
        pluralStringResource(
            R.plurals.rankings_subtitle_count,
            uiState.items.size,
            activeRankingLabel,
            uiState.items.size,
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = navBottomInset + 16.dp),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = navBottomInset + 32.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ExpressivePageHeader(
                        title = stringResource(
                            if (uiState.mediaType == MediaType.ANIME) {
                                R.string.explore_rankings_anime_title
                            } else {
                                R.string.explore_rankings_manga_title
                            },
                        ),
                        subtitle = subtitleText,
                        onBackClick = onBack,
                        backContentDescription = stringResource(R.string.rankings_back_cd),
                    )

                    ConnectedChoiceGroup(
                        options = listOf(MediaType.ANIME, MediaType.MANGA),
                        selected = uiState.mediaType,
                        label = { type ->
                            stringResource(
                                if (type == MediaType.ANIME) {
                                    R.string.explore_scope_anime
                                } else {
                                    R.string.explore_scope_manga
                                },
                            )
                        },
                        onSelect = viewModel::onMediaTypeChange,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    Spacer(Modifier.height(12.dp))

                    ExpressiveChoicePills(
                        options = ExploreViewModel.rankingIdsFor(uiState.mediaType),
                        selected = uiState.selectedRanking,
                        label = { id -> rankingCategoryLabel(id, uiState.mediaType) },
                        onSelect = viewModel::selectRanking,
                    )

                    Spacer(Modifier.height(14.dp))
                }
            }

            when {
                uiState.isLoading && uiState.items.isEmpty() -> {
                    itemsIndexed(List(8) { it }, key = { _, idx -> "rank_skel_$idx" }) { index, _ ->
                        RankedSkeletonRow(
                            index = index,
                            count = 8,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = if (index == 0) 0.dp else ListItemDefaults.SegmentedGap),
                        )
                    }
                }

                uiState.error != null && uiState.items.isEmpty() -> {
                    item(key = "error") {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.ErrorOutline,
                            title = stringResource(R.string.rankings_error_title),
                            body = uiState.error.orEmpty(),
                            action = {
                                Button(
                                    onClick = viewModel::retry,
                                    shapes = ButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.explore_retry),
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            },
                        )
                    }
                }

                uiState.items.isEmpty() -> {
                    item(key = "empty") {
                        ExpressiveEmptyState(
                            icon = Icons.Rounded.Leaderboard,
                            title = stringResource(R.string.rankings_empty_title),
                            body = stringResource(R.string.rankings_empty_body),
                        )
                    }
                }

                else -> {
                    if (uiState.error != null) {
                        item(key = "inline_error") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.explore_rankings_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledTonalButton(onClick = viewModel::retry) {
                                    Text(stringResource(R.string.explore_retry))
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = uiState.items,
                        key = { _, item -> "ranked_${item.mediaType}_${item.malId}" },
                    ) { index, item ->
                        RankedMediaRow(
                            rank = index + 1,
                            item = item,
                            index = index,
                            count = uiState.items.size,
                            enrichment = uiState.enrichmentFor(item),
                            entry = uiState.libraryEntriesMap[item.malId],
                            titleLanguage = uiState.titleLanguage,
                            onClick = { onOpenDetail(item.malId, item.mediaType) },
                            onQuickAdd = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.quickAdd(item)
                            },
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(top = if (index == 0) 0.dp else ListItemDefaults.SegmentedGap),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RankedMediaRow(
    rank: Int,
    item: MediaItem,
    index: Int,
    count: Int,
    enrichment: AiringEnrichment?,
    entry: UserEntry?,
    titleLanguage: TitleLanguage,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayTitle = item.displayTitle(titleLanguage)
    val posterUrl = enrichment?.hdCoverUrl ?: item.posterUrl
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape
    val rankContainerColor = when (rank) {
        1 -> MaterialTheme.colorScheme.primaryContainer
        2 -> MaterialTheme.colorScheme.secondaryContainer
        3 -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val rankContentColor = when (rank) {
        1 -> MaterialTheme.colorScheme.onPrimaryContainer
        2 -> MaterialTheme.colorScheme.onSecondaryContainer
        3 -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = rankContainerColor,
                contentColor = rankContentColor,
                modifier = Modifier
                    .widthIn(min = 38.dp)
                    .height(30.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                MediaArtwork(
                    malId = item.malId,
                    imageUrl = posterUrl,
                    contentDescription = displayTitle,
                    coverAccentHex = enrichment?.coverAccentHex,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    if (item.format.isNotBlank()) add(formatMediaFormatLabel(item.format))
                    item.releaseYear?.let { add(it.toString()) }
                    item.totalUnits?.let { units ->
                        add(if (item.mediaType == MediaType.ANIME) "$units ep" else "$units ch")
                    }
                }.joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                item.meanScore?.takeIf { it > 0f }?.let { score ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", score),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            if (entry != null) {
                Surface(
                    shape = CircleShape,
                    color = statusColor(entry.status).copy(alpha = 0.16f),
                ) {
                    Text(
                        text = formatStatusLabel(entry.status, item.mediaType),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor(entry.status),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            } else {
                FilledTonalButton(
                    onClick = onQuickAdd,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("rankings_add_${item.malId}"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.explore_add_btn),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RankedSkeletonRow(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val shape = ListItemDefaults.segmentedShapes(index = index, count = count).shape
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            SkeletonBox(
                shape = CircleShape,
                modifier = Modifier
                    .width(38.dp)
                    .height(28.dp),
            )
            SkeletonBox(
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .height(14.dp),
                )
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height(11.dp),
                )
                SkeletonBox(
                    shape = CircleShape,
                    modifier = Modifier
                        .width(48.dp)
                        .height(11.dp),
                )
            }
        }
    }
}

@Composable
private fun rankingCategoryLabel(id: String, type: MediaType): String = when (id) {
    ExploreViewModel.RANKING_AIRING -> stringResource(R.string.explore_ranking_airing_anime)
    ExploreViewModel.RANKING_UPCOMING -> stringResource(R.string.explore_ranking_upcoming_anime)
    ExploreViewModel.RANKING_ALL -> stringResource(
        if (type == MediaType.ANIME) {
            R.string.explore_ranking_all_anime
        } else {
            R.string.explore_ranking_all_manga
        },
    )
    ExploreViewModel.RANKING_TV -> stringResource(R.string.explore_ranking_tv)
    ExploreViewModel.RANKING_MOVIE -> stringResource(R.string.explore_ranking_movie)
    ExploreViewModel.RANKING_OVA -> stringResource(R.string.explore_ranking_ova)
    ExploreViewModel.RANKING_SPECIAL -> stringResource(R.string.explore_ranking_special)
    ExploreViewModel.RANKING_MANGA -> stringResource(R.string.explore_ranking_top_manga)
    ExploreViewModel.RANKING_ONESHOTS -> stringResource(R.string.explore_ranking_oneshots)
    ExploreViewModel.RANKING_DOUJIN -> stringResource(R.string.explore_ranking_doujin)
    ExploreViewModel.RANKING_NOVELS -> stringResource(R.string.explore_ranking_novels)
    ExploreViewModel.RANKING_MANHWA -> stringResource(R.string.explore_ranking_manhwa)
    ExploreViewModel.RANKING_MANHUA -> stringResource(R.string.explore_ranking_manhua)
    ExploreViewModel.RANKING_FAVORITE -> stringResource(
        if (type == MediaType.ANIME) {
            R.string.explore_ranking_favorite_anime
        } else {
            R.string.explore_ranking_favorite_manga
        },
    )
    else -> stringResource(
        if (type == MediaType.ANIME) {
            R.string.explore_ranking_popular_anime
        } else {
            R.string.explore_ranking_popular_manga
        },
    )
}
