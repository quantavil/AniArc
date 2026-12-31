package com.quantavil.aniarc.feature.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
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
import com.quantavil.aniarc.feature.detail.tabs.DetailSectionHeading
import com.quantavil.aniarc.feature.detail.tabs.OverviewTabContent
import com.quantavil.aniarc.feature.detail.tabs.StatsMediaTabContent
import com.quantavil.aniarc.feature.detail.tabs.charactersSectionItems
import com.quantavil.aniarc.feature.detail.tabs.reviewsSectionItems

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CompactDetailLayout(
    state: DetailUiState,
    media: MediaItem,
    displayTitle: String,
    heroHeight: Dp,
    heroHeightPx: Float,
    listState: LazyListState,
    selectedTab: DetailTab,
    showPinnedTabBar: Boolean,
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
    onInlineTabBarHeightMeasured: (Int) -> Unit,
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
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = 112.dp),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        // 0: Hero
        item(key = "hero_and_header") {
            DetailHeroHeader(
                media = media,
                enrichment = state.enrichment,
                displayTitle = displayTitle,
                effectiveTitleLanguage = state.effectiveTitleLanguage,
                dubStatus = state.dubStatus,
                showDubBadge = state.showDubBadge,
                heroHeight = heroHeight,
                wide = false,
                parallaxOffsetProvider = {
                    if (listState.firstVisibleItemIndex == 0) {
                        listState.firstVisibleItemScrollOffset * 0.36f
                    } else {
                        heroHeightPx * 0.36f
                    }
                },
                onCycleTitleLanguage = onCycleTitleLanguage,
                onOpenTitleLanguagePicker = onOpenTitleLanguagePicker,
                studios = state.studios,
                onStudioClick = onStudioClick,
            )
        }

        // 1: Actions bar
        item(key = "primary_actions") {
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
        }

        // 2: Inline anchor tab bar (hands off seamlessly to pinned bar below collapsed top bar)
        item(key = "detail_tabs") {
            DetailTabBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = if (showPinnedTabBar) 0f else 1f
                    }
                    .padding(top = 4.dp, bottom = 14.dp)
                    .onGloballyPositioned { coords ->
                        onInlineTabBarHeightMeasured(coords.size.height)
                    },
            )
        }

        // 3: Overview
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
                showMetadata = true,
                featuredTrailer = featuredTrailer,
                onPlayVideo = onPlayVideo,
            )
        }

        // Reviews section (anchor + bounded preview + expand toggle)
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

        // Characters section (anchor + bounded preview + expand toggle)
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
