package com.quantavil.aniarc.feature.detail

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.quantavil.aniarc.core.domain.model.AiringEnrichment
import com.quantavil.aniarc.core.domain.model.DubStatus
import com.quantavil.aniarc.core.domain.model.ExternalIds
import com.quantavil.aniarc.core.domain.model.MediaCharacter
import com.quantavil.aniarc.core.domain.model.MediaItem
import com.quantavil.aniarc.core.domain.model.MediaKey
import com.quantavil.aniarc.core.domain.model.MediaRelation
import com.quantavil.aniarc.core.domain.model.MediaReview
import com.quantavil.aniarc.core.domain.model.MediaScoreStats
import com.quantavil.aniarc.core.domain.model.MediaTag
import com.quantavil.aniarc.core.domain.model.MediaThemeSongs
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.core.domain.model.MediaVideo
import com.quantavil.aniarc.core.domain.model.ScoreFormat
import com.quantavil.aniarc.core.domain.model.StudioRef
import com.quantavil.aniarc.core.domain.model.TitleLanguage
import com.quantavil.aniarc.core.domain.model.TrackerProvider
import com.quantavil.aniarc.core.domain.model.UserEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

data class DetailKey(
    val malId: Int,
    val mediaType: MediaType,
    val mediaKey: String = if (malId > 0) MediaKey.forMal(malId).value else "",
    val anilistId: Int? = null,
) {
    val hasMalId: Boolean get() = malId > 0

    val hasAnyProviderId: Boolean get() = malId > 0 || (anilistId != null && anilistId > 0)

    fun externalIds(): ExternalIds = ExternalIds(
        malId = malId.takeIf { it > 0 },
        anilistId = anilistId?.takeIf { it > 0 },
    )

    val effectiveMediaKey: String
        get() = mediaKey.ifBlank {
            MediaKey.forIds(malId = malId.takeIf { it > 0 }, anilistId = anilistId).value
        }
}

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
    @StringRes val errorRes: Int? = null,
    val isDetailStale: Boolean = false,
    val media: MediaItem? = null,
    val enrichment: AiringEnrichment? = null,
    val entry: UserEntry? = null,
    val relations: ImmutableList<MediaRelation> = persistentListOf(),
    val recommendations: ImmutableList<MediaItem> = persistentListOf(),
    val studios: ImmutableList<StudioRef> = persistentListOf(),
    val enrichmentsMap: ImmutableMap<Pair<String, MediaType>, AiringEnrichment> = persistentMapOf(),
    val broadcastInfo: String? = null,
    val sourceMaterial: String? = null,
    val serialization: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val numScoringUsers: Int? = null,
    val ageRating: String? = null,
    val background: String? = null,
    val pictures: ImmutableList<String> = persistentListOf(),
    val titleLanguage: TitleLanguage = TitleLanguage.ENGLISH,
    val activeTitleOverride: TitleLanguage? = null,
    val perTitleAccentEnabled: Boolean = true,
    val showDubBadge: Boolean = true,
    val activeTracker: TrackerProvider = TrackerProvider.MAL,
    val anilistScoreFormat: ScoreFormat = ScoreFormat.POINT_10,
    val selectedTab: DetailTab = DetailTab.OVERVIEW,
    val dubStatus: DubStatus = DubStatus.UNKNOWN,
    // Reviews
    val reviews: ImmutableList<MediaReview> = persistentListOf(),
    val isReviewsLoading: Boolean = false,
    @StringRes val reviewsError: Int? = null,
    val reviewsLoaded: Boolean = false,
    // Characters
    val characters: ImmutableList<MediaCharacter> = persistentListOf(),
    val isCharactersLoading: Boolean = false,
    @StringRes val charactersError: Int? = null,
    val charactersLoaded: Boolean = false,
    // Score stats
    val scoreStats: MediaScoreStats? = null,
    val isScoreStatsLoading: Boolean = false,
    @StringRes val scoreStatsError: Int? = null,
    val scoreStatsLoaded: Boolean = false,
    // Videos
    val videos: ImmutableList<MediaVideo> = persistentListOf(),
    val isVideosLoading: Boolean = false,
    @StringRes val videosError: Int? = null,
    val videosLoaded: Boolean = false,
    // Themes
    val themes: MediaThemeSongs? = null,
    val isThemesLoading: Boolean = false,
    @StringRes val themesError: Int? = null,
    val themesLoaded: Boolean = false,
    // Community tags (AniList)
    val mediaTags: ImmutableList<MediaTag> = persistentListOf(),
    val mediaTagsLoaded: Boolean = false,
    // Local UI state
    val isEditorOpen: Boolean = false,
    val isDeleteDialogOpen: Boolean = false,
    val isSynopsisExpanded: Boolean = false,
    val isTitleLangSheetOpen: Boolean = false,
) {
    val effectiveTitleLanguage: TitleLanguage
        get() = activeTitleOverride ?: titleLanguage
}

sealed interface DetailEvent {
    data class AutoCompleted(val previousEntry: UserEntry) : DetailEvent
    data class MovedToCurrent(val mediaType: MediaType) : DetailEvent
    data class EntryDeleted(val previousEntry: UserEntry) : DetailEvent
    data object AddedToLibrary : DetailEvent
    data object EntrySaved : DetailEvent
    data object EntryRestored : DetailEvent
    data object Error : DetailEvent
}
