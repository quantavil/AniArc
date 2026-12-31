package com.quantavil.aniarc.feature.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.StudioRef
import com.quantavil.aniarc.feature.detail.components.DetailActionStack
import com.quantavil.aniarc.feature.detail.components.DetailHeroHeader
import com.quantavil.aniarc.feature.detail.tabs.DetailMetadataSection
import com.quantavil.aniarc.feature.detail.tabs.DetailSectionHeading
import com.quantavil.aniarc.feature.detail.tabs.OverviewTabContent
import com.quantavil.aniarc.feature.detail.tabs.StatsMediaTabContent
import com.quantavil.aniarc.feature.detail.tabs.charactersSectionItems
import com.quantavil.aniarc.feature.detail.tabs.reviewsSectionItems

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WideDetailLayout(
    state: DetailUiState,
    media: MediaItem,
    displayTitle: String,
    heroHeight: Dp,
    rightListState: LazyListState,
    selectedTab: DetailTab,
    filteredReviews: List<MediaReview>,
    reviewSort: ReviewSort,
    selectedReviewScore: Int?,
    selectedReviewTag: String?,
    reviewsExpanded: Boolean,
    preliminaryTag: String,
    filteredCharacters: List<MediaCharacter>,
    characterRoleFilter: CharacterRoleFilter,
    vaLanguageFilter: VaLanguageFilter,
    charactersGridMode: Boolean,
    charactersExpanded: Boolean,
    onSelectTab: (DetailTab) -> Unit,
    onCycleTitleLanguage: () -> Unit,
    onOpenTitleLanguagePicker: () -> Unit,
    onAddCurrent: () -> Unit,
    onAddPlanning: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onEditClick: () -> Unit,
    onToggleSynopsis: () -> Unit,
    onOpenDetail: (Int, MediaType) -> Unit,
    onGenreClick: (String) -> Unit,
    onStudioClick: (StudioRef) -> Unit,
    onReviewSortChange: (ReviewSort) -> Unit,
    onReviewScoreChange: (Int?) -> Unit,
    onReviewTagChange: (String?) -> Unit,
    onClearReviewFilters: () -> Unit,
    onToggleReviewsExpanded: () -> Unit,
    onRetryReviews: () -> Unit,
    onCharacterRoleFilterChange: (CharacterRoleFilter) -> Unit,
    onVaLanguageFilterChange: (VaLanguageFilter) -> Unit,
    onToggleCharactersGridMode: () -> Unit,
    onToggleCharactersExpanded: () -> Unit,
    onRetryCharacters: () -> Unit,
    onRetryScoreStats: () -> Unit,
    onRetryVideos: () -> Unit,
    onRetryThemes: () -> Unit,
    onRetryExternalLinks: () -> Unit,
    onRetryMediaStats: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenReviewReader: (List<MediaReview>, Int) -> Unit,
    onPlayVideo: (MediaVideo) -> Unit,
    onCopyText: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        // Left fixed scrollable summary pane
        Column(
            modifier = Modifier
                .width(376.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            DetailHeroHeader(
                media = media,
                enrichment = state.enrichment,
                displayTitle = displayTitle,
                effectiveTitleLanguage = state.effectiveTitleLanguage,
                dubStatus = state.dubStatus,
                showDubBadge = state.showDubBadge,
                heroHeight = heroHeight,
                wide = true,
                parallaxOffsetProvider = { 0f },
                onCycleTitleLanguage = onCycleTitleLanguage,
                onOpenTitleLanguagePicker = onOpenTitleLanguagePicker,
                studios = state.studios,
                onStudioClick = onStudioClick,
            )
            DetailActionStack(
                media = media,
                entry = state.entry,
                onAddCurrent = onAddCurrent,
                onAddPlanning = onAddPlanning,
                onIncrement = onIncrement,
                onDecrement = onDecrement,
                onEditClick = onEditClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            )
            DetailMetadataSection(
                media = media,
                sourceMaterial = state.sourceMaterial,
                broadcastInfo = state.broadcastInfo,
                serialization = state.serialization,
                membersCount = state.scoreStats?.total ?: media.memberCount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp),
            )
        }

        VerticalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
            modifier = Modifier.fillMaxHeight(),
        )

        // Right continuous vertical content pane with sticky anchor tabs above the scroll viewport
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding(),
        ) {
            Spacer(modifier = Modifier.height(52.dp))
            DetailTabBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 10.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))

            LazyColumn(
                state = rightListState,
                contentPadding = PaddingValues(top = 18.dp, bottom = 48.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                // 0: Overview
                item(key = "anchor_overview") {
                    val featuredTrailer = state.videos.firstOrNull {
                        !it.kind.equals("Music Video", ignoreCase = true) &&
                            !it.kind.equals("Episode", ignoreCase = true)
                    }
                    OverviewTabContent(
                        media = media,
                        sourceMaterial = state.sourceMaterial,
                        broadcastInfo = state.broadcastInfo,
                        serialization = state.serialization,
                        membersCount = state.scoreStats?.total ?: media.memberCount,
                        relations = state.relations,
                        recommendations = state.recommendations,
                        enrichmentsMap = state.enrichmentsMap,
                        effectiveTitleLanguage = state.effectiveTitleLanguage,
                        isSynopsisExpanded = state.isSynopsisExpanded,
                        onToggleSynopsis = onToggleSynopsis,
                        onOpenDetail = onOpenDetail,
                        onOpenGenre = onGenreClick,
                        showMetadata = false,
                        featuredTrailer = featuredTrailer,
                        onPlayVideo = onPlayVideo,
                    )
                }

                // Reviews section
                reviewsSectionItems(
                    reviews = state.reviews,
                    filteredReviews = filteredReviews,
                    isLoading = state.isReviewsLoading,
                    error = state.reviewsError,
                    sort = reviewSort,
                    selectedScore = selectedReviewScore,
                    selectedTag = selectedReviewTag,
                    expanded = reviewsExpanded,
                    preliminaryTag = preliminaryTag,
                    onSortChange = onReviewSortChange,
                    onScoreChange = onReviewScoreChange,
                    onTagChange = onReviewTagChange,
                    onClearFilters = onClearReviewFilters,
                    onToggleExpanded = onToggleReviewsExpanded,
                    onRetry = onRetryReviews,
                    onOpenUrl = onOpenUrl,
                    onOpenReader = onOpenReviewReader,
                )

                // Characters section
                charactersSectionItems(
                    malId = media.malId,
                    mediaType = media.mediaType,
                    characters = state.characters,
                    filteredCharacters = filteredCharacters,
                    isLoading = state.isCharactersLoading,
                    error = state.charactersError,
                    roleFilter = characterRoleFilter,
                    vaFilter = vaLanguageFilter,
                    isGridMode = charactersGridMode,
                    expanded = charactersExpanded,
                    onRoleFilterChange = onCharacterRoleFilterChange,
                    onVaFilterChange = onVaLanguageFilterChange,
                    onToggleGridMode = onToggleCharactersGridMode,
                    onToggleExpanded = onToggleCharactersExpanded,
                    onRetry = onRetryCharacters,
                    onOpenUrl = onOpenUrl,
                )

                // Stats & Media section
                item(key = "anchor_stats_media") {
                    DetailSectionHeading(
                        title = stringResource(R.string.detail_section_stats_media),
                        showTopDivider = true,
                        modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
                    )
                }
                item(key = "stats_media_body") {
                    StatsMediaTabContent(
                        mediaType = media.mediaType,
                        scoreStats = state.scoreStats,
                        isScoreStatsLoading = state.isScoreStatsLoading,
                        scoreStatsError = state.scoreStatsError,
                        onRetryScoreStats = onRetryScoreStats,
                        videos = state.videos,
                        isVideosLoading = state.isVideosLoading,
                        videosError = state.videosError,
                        onRetryVideos = onRetryVideos,
                        themes = state.themes,
                        isThemesLoading = state.isThemesLoading,
                        themesError = state.themesError,
                        onRetryThemes = onRetryThemes,
                        externalLinks = state.externalLinks,
                        isExternalLinksLoading = state.isExternalLinksLoading,
                        externalLinksError = state.externalLinksError,
                        onRetryExternalLinks = onRetryExternalLinks,
                        onRetryAllFailed = onRetryMediaStats,
                        onOpenUrl = onOpenUrl,
                        onPlayVideo = onPlayVideo,
                        onCopyText = onCopyText,
                    )
                }
            }
        }
    }
}
