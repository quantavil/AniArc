package com.quantavil.aniarc.feature.detail

import androidx.compose.runtime.Immutable
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ExternalMediaLink
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.UserEntry

data class DetailKey(
    val malId: Int,
    val mediaType: MediaType,
)

enum class DetailTab {
    OVERVIEW,
    REVIEWS,
    CHARACTERS,
    MEDIA_STATS,
}

enum class ReviewSort {
    HELPFUL,
    NEWEST,
    HIGHEST_SCORE,
    LOWEST_SCORE,
}

enum class CharacterRoleFilter {
    ALL,
    MAIN,
    SUPPORTING,
}

enum class VaLanguageFilter {
    JP,
    EN,
    BOTH,
}

@Immutable
data class DetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val media: MediaItem? = null,
    val enrichment: AiringEnrichment? = null,
    val entry: UserEntry? = null,
    val relations: List<MediaRelation> = emptyList(),
    val recommendations: List<MediaItem> = emptyList(),
    val enrichmentsMap: Map<Pair<Int, MediaType>, AiringEnrichment> = emptyMap(),
    val broadcastInfo: String? = null,
    val sourceMaterial: String? = null,
    val serialization: String? = null,
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val activeTitleOverride: TitleLanguage? = null,
    val perTitleAccentEnabled: Boolean = true,
    val showDubBadge: Boolean = true,
    val selectedTab: DetailTab = DetailTab.OVERVIEW,
    val dubStatus: DubStatus = DubStatus.UNKNOWN,
    // Reviews
    val reviews: List<MediaReview> = emptyList(),
    val isReviewsLoading: Boolean = false,
    val reviewsError: String? = null,
    val reviewsLoaded: Boolean = false,
    // Characters
    val characters: List<MediaCharacter> = emptyList(),
    val isCharactersLoading: Boolean = false,
    val charactersError: String? = null,
    val charactersLoaded: Boolean = false,
    // Score stats
    val scoreStats: MediaScoreStats? = null,
    val isScoreStatsLoading: Boolean = false,
    val scoreStatsError: String? = null,
    val scoreStatsLoaded: Boolean = false,
    // Videos
    val videos: List<MediaVideo> = emptyList(),
    val isVideosLoading: Boolean = false,
    val videosError: String? = null,
    val videosLoaded: Boolean = false,
    // Themes
    val themes: MediaThemeSongs? = null,
    val isThemesLoading: Boolean = false,
    val themesError: String? = null,
    val themesLoaded: Boolean = false,
    // External links
    val externalLinks: List<ExternalMediaLink> = emptyList(),
    val isExternalLinksLoading: Boolean = false,
    val externalLinksError: String? = null,
    val externalLinksLoaded: Boolean = false,
    // Local UI state
    val isEditorOpen: Boolean = false,
    val isDeleteDialogOpen: Boolean = false,
    val isSynopsisExpanded: Boolean = false,
    val isTitleLangSheetOpen: Boolean = false,
) {
    val effectiveTitleLanguage: TitleLanguage
        get() = activeTitleOverride ?: titleLanguage

    val isMediaStatsLoading: Boolean
        get() = isScoreStatsLoading || isVideosLoading || isThemesLoading || isExternalLinksLoading

    val mediaStatsLoaded: Boolean
        get() = scoreStatsLoaded && videosLoaded && themesLoaded && externalLinksLoaded

    val mediaStatsError: String?
        get() = scoreStatsError ?: videosError ?: themesError ?: externalLinksError
}

sealed interface DetailEvent {
    data class AutoCompleted(val previousEntry: UserEntry) : DetailEvent
    data class MovedToCurrent(val mediaType: MediaType) : DetailEvent
    data class EntryDeleted(val previousEntry: UserEntry) : DetailEvent
    data object AddedToLibrary : DetailEvent
    data object EntrySaved : DetailEvent
    data object EntryRestored : DetailEvent
    data class Error(val message: String?) : DetailEvent
}
