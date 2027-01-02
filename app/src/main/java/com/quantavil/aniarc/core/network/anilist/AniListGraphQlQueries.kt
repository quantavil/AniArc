package com.quantavil.aniarc.core.network.anilist

import com.quantavil.aniarc.core.domain.model.HomeCatalogKey
import com.quantavil.aniarc.core.domain.model.MediaType

internal data class HomeBatchSpec(
    val alias: String,
    val mediaType: MediaType,
    val sort: String,
    val status: String? = null,
    val format: String? = null,
    val countryOfOrigin: String? = null,
    val assignRank: Boolean = false,
)

internal object AniListGraphQlQueries {
    val VALID_SEASONS = setOf("WINTER", "SPRING", "SUMMER", "FALL")

    val RANKING_FORMAT_MAP = mapOf(
        "tv" to "TV",
        "movie" to "MOVIE",
        "ova" to "OVA",
        "ona" to "ONA",
        "special" to "SPECIAL",
        "manga" to "MANGA",
        "manhwa" to "MANGA",
        "manhua" to "MANGA",
        "novels" to "NOVEL",
        "lightnovels" to "NOVEL",
        "oneshots" to "ONE_SHOT",
    )

    val RANKING_COUNTRY_MAP = mapOf(
        "manhwa" to "KR",
        "manhua" to "CN",
    )

    val HOME_BATCH_SPECS: Map<HomeCatalogKey, HomeBatchSpec> = mapOf(
        HomeCatalogKey.SEASONAL to HomeBatchSpec("seasonal", MediaType.ANIME, "POPULARITY_DESC"),
        HomeCatalogKey.UPCOMING to HomeBatchSpec("upcoming", MediaType.ANIME, "POPULARITY_DESC", status = "NOT_YET_RELEASED"),
        HomeCatalogKey.AIRING to HomeBatchSpec("airing", MediaType.ANIME, "SCORE_DESC", status = "RELEASING"),
        HomeCatalogKey.TOP_ANIME to HomeBatchSpec("topAnime", MediaType.ANIME, "SCORE_DESC", assignRank = true),
        HomeCatalogKey.TOP_TV_SERIES to HomeBatchSpec("topTvSeries", MediaType.ANIME, "SCORE_DESC", format = "TV", assignRank = true),
        HomeCatalogKey.TOP_MOVIES to HomeBatchSpec("topMovies", MediaType.ANIME, "SCORE_DESC", format = "MOVIE", assignRank = true),
        HomeCatalogKey.TOP_OVAS to HomeBatchSpec("topOvas", MediaType.ANIME, "SCORE_DESC", format = "OVA", assignRank = true),
        HomeCatalogKey.TOP_ONAS to HomeBatchSpec("topOnas", MediaType.ANIME, "SCORE_DESC", format = "ONA", assignRank = true),
        HomeCatalogKey.TOP_SPECIALS to HomeBatchSpec(
            "topSpecials",
            MediaType.ANIME,
            "SCORE_DESC",
            format = "SPECIAL",
            assignRank = true,
        ),
        HomeCatalogKey.POPULAR_ANIME to HomeBatchSpec("popularAnime", MediaType.ANIME, "POPULARITY_DESC"),
        HomeCatalogKey.MOST_FAVORITED_ANIME to HomeBatchSpec("mostFavoritedAnime", MediaType.ANIME, "FAVOURITES_DESC"),
        HomeCatalogKey.TOP_MANGA to HomeBatchSpec("topManga", MediaType.MANGA, "SCORE_DESC", assignRank = true),
        HomeCatalogKey.TOP_ONESHOTS to HomeBatchSpec(
            "topOneshots",
            MediaType.MANGA,
            "SCORE_DESC",
            format = "ONE_SHOT",
            assignRank = true,
        ),
        HomeCatalogKey.TOP_LIGHT_NOVELS to HomeBatchSpec(
            "topNovels",
            MediaType.MANGA,
            "SCORE_DESC",
            format = "NOVEL",
            assignRank = true,
        ),
        HomeCatalogKey.TOP_NOVELS to HomeBatchSpec("topNovels", MediaType.MANGA, "SCORE_DESC", format = "NOVEL", assignRank = true),
        HomeCatalogKey.TOP_MANHWA to HomeBatchSpec(
            "topManhwa",
            MediaType.MANGA,
            "SCORE_DESC",
            format = "MANGA",
            countryOfOrigin = "KR",
            assignRank = true,
        ),
        HomeCatalogKey.TOP_MANHUA to HomeBatchSpec(
            "topManhua",
            MediaType.MANGA,
            "SCORE_DESC",
            format = "MANGA",
            countryOfOrigin = "CN",
            assignRank = true,
        ),
        HomeCatalogKey.POPULAR_MANGA to HomeBatchSpec("popularManga", MediaType.MANGA, "POPULARITY_DESC"),
        HomeCatalogKey.MOST_FAVORITED_MANGA to HomeBatchSpec("mostFavoritedManga", MediaType.MANGA, "FAVOURITES_DESC"),
    )

    fun buildHomeCatalogBatchQuery(groups: Set<HomeCatalogKey>, year: Int, season: String, limit: Int, allowNsfw: Boolean): String {
        val header = if (allowNsfw) "query" else "query (${'$'}isAdult: Boolean)"
        val adultArg = if (allowNsfw) "" else ", isAdult: ${'$'}isAdult"
        val emittedAliases = mutableSetOf<String>()
        val body = buildString {
            groups.forEach { group ->
                val spec = HOME_BATCH_SPECS.getValue(group)
                if (!emittedAliases.add(spec.alias)) return@forEach
                val args = buildList {
                    if (group == HomeCatalogKey.SEASONAL) {
                        add("season: $season")
                        add("seasonYear: $year")
                    }
                    add("type: ${spec.mediaType.name}")
                    add("sort: [${spec.sort}]")
                    spec.status?.let { add("status: $it") }
                    spec.format?.let { add("format: $it") }
                    spec.countryOfOrigin?.let { add("countryOfOrigin: $it") }
                }.joinToString(", ")
                appendLine(
                    """
                    ${spec.alias}: Page(page: 1, perPage: $limit) {
                      media($args$adultArg) {
                        $MEDIA_FIELDS
                      }
                    }
                    """.trimIndent(),
                )
            }
        }
        return "$header {\n$body\n}"
    }

    private const val MEDIA_FIELDS = """
        id
        idMal
        type
        title {
          romaji
          english
          native
        }
        coverImage {
          extraLarge
          large
          medium
          color
        }
        bannerImage
        format
        status
        episodes
        chapters
        volumes
        duration
        averageScore
        popularity
        favourites
        season
        seasonYear
        startDate {
          year
          month
          day
        }
        endDate {
          year
          month
          day
        }
        genres
        description(asHtml: false)
        source
        isAdult
        nextAiringEpisode {
          episode
          airingAt
        }
        studios(isMain: true) {
          nodes {
            id
            name
          }
        }
    """

    val VIEWER_QUERY = """
        query {
          Viewer {
            id
            name
            avatar {
              large
              medium
            }
            mediaListOptions {
              scoreFormat
            }
          }
        }
    """.trimIndent()

    val MEDIA_LIST_COLLECTION_QUERY = """
        query (${'$'}userId: Int, ${'$'}type: MediaType) {
          MediaListCollection(userId: ${'$'}userId, type: ${'$'}type) {
            lists {
              name
              isCustomList
              entries {
                id
                mediaId
                status
                score(format: POINT_100)
                progress
                progressVolumes
                repeat
                private
                notes
                startedAt { year month day }
                completedAt { year month day }
                updatedAt
                media {
                  $MEDIA_FIELDS
                }
              }
            }
          }
        }
    """.trimIndent()

    val SAVE_MEDIA_LIST_ENTRY_MUTATION = """
        mutation (
          ${'$'}mediaId: Int,
          ${'$'}status: MediaListStatus,
          ${'$'}scoreRaw: Int,
          ${'$'}progress: Int,
          ${'$'}progressVolumes: Int,
          ${'$'}repeat: Int,
          ${'$'}private: Boolean,
          ${'$'}notes: String,
          ${'$'}startedAt: FuzzyDateInput,
          ${'$'}completedAt: FuzzyDateInput
        ) {
          SaveMediaListEntry(
            mediaId: ${'$'}mediaId,
            status: ${'$'}status,
            scoreRaw: ${'$'}scoreRaw,
            progress: ${'$'}progress,
            progressVolumes: ${'$'}progressVolumes,
            repeat: ${'$'}repeat,
            private: ${'$'}private,
            notes: ${'$'}notes,
            startedAt: ${'$'}startedAt,
            completedAt: ${'$'}completedAt
          ) {
            id
            mediaId
            status
            score(format: POINT_100)
            progress
            progressVolumes
            repeat
            private
            notes
            startedAt { year month day }
            completedAt { year month day }
            updatedAt
            media {
              id
              idMal
            }
          }
        }
    """.trimIndent()

    val DELETE_MEDIA_LIST_ENTRY_MUTATION = """
        mutation (${'$'}id: Int) {
          DeleteMediaListEntry(id: ${'$'}id) {
            deleted
          }
        }
    """.trimIndent()

    val SEARCH_MEDIA_QUERY = """
        query (
          ${'$'}search: String,
          ${'$'}type: MediaType,
          ${'$'}isAdult: Boolean,
          ${'$'}page: Int,
          ${'$'}perPage: Int
        ) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            media(search: ${'$'}search, type: ${'$'}type, isAdult: ${'$'}isAdult) {
              $MEDIA_FIELDS
            }
          }
        }
    """.trimIndent()

    val SEASONAL_ANIME_QUERY = """
        query (
          ${'$'}season: MediaSeason,
          ${'$'}seasonYear: Int,
          ${'$'}isAdult: Boolean,
          ${'$'}page: Int,
          ${'$'}perPage: Int
        ) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            media(
              season: ${'$'}season,
              seasonYear: ${'$'}seasonYear,
              type: ANIME,
              isAdult: ${'$'}isAdult,
              sort: POPULARITY_DESC
            ) {
              $MEDIA_FIELDS
            }
          }
        }
    """.trimIndent()

    val RANKINGS_QUERY = """
        query (
          ${'$'}type: MediaType,
          ${'$'}isAdult: Boolean,
          ${'$'}page: Int,
          ${'$'}perPage: Int,
          ${'$'}sort: [MediaSort],
          ${'$'}status: MediaStatus,
          ${'$'}format: MediaFormat,
          ${'$'}countryOfOrigin: CountryCode
        ) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            media(
              type: ${'$'}type,
              isAdult: ${'$'}isAdult,
              sort: ${'$'}sort,
              status: ${'$'}status,
              format: ${'$'}format,
              countryOfOrigin: ${'$'}countryOfOrigin
            ) {
              $MEDIA_FIELDS
            }
          }
        }
    """.trimIndent()

    val DETAIL_EXTRAS_QUERY = """
        query (${'$'}id: Int, ${'$'}idMal: Int, ${'$'}type: MediaType) {
          Media(id: ${'$'}id, idMal: ${'$'}idMal, type: ${'$'}type) {
            id
            idMal
            reviews(sort: RATING_DESC, perPage: 20) {
              nodes {
                id
                summary
                body(asHtml: false)
                score
                rating
                ratingAmount
                createdAt
                siteUrl
                user {
                  name
                  avatar {
                    large
                    medium
                  }
                }
              }
            }
            characters(sort: [ROLE, RELEVANCE], perPage: 25) {
              edges {
                role
                node {
                  id
                  name {
                    full
                  }
                  image {
                    large
                    medium
                  }
                  favourites
                  siteUrl
                }
                voiceActors(language: JAPANESE) {
                  id
                  name {
                    full
                  }
                  image {
                    large
                    medium
                  }
                  languageV2
                  siteUrl
                }
              }
            }
            stats {
              scoreDistribution {
                score
                amount
              }
              statusDistribution {
                status
                amount
              }
            }
            trailer {
              id
              site
              thumbnail
            }
            tags {
              id
              name
              rank
              isAdult
              isMediaSpoiler
            }
          }
        }
    """.trimIndent()

    val MEDIA_TRAILER_QUERY = """
        query (${'$'}id: Int, ${'$'}idMal: Int, ${'$'}type: MediaType) {
          Media(id: ${'$'}id, idMal: ${'$'}idMal, type: ${'$'}type) {
            trailer {
              id
              site
              thumbnail
            }
          }
        }
    """.trimIndent()

    val GENRE_COLLECTION_QUERY = """
        query {
          GenreCollection
        }
    """.trimIndent()

    val TAG_COLLECTION_QUERY = """
        query {
          MediaTagCollection {
            id
            name
            category
            isAdult
          }
        }
    """.trimIndent()

    val GENRE_MEDIA_QUERY = """
        query (
          ${'$'}type: MediaType,
          ${'$'}genreIn: [String],
          ${'$'}sort: [MediaSort],
          ${'$'}isAdult: Boolean,
          ${'$'}page: Int,
          ${'$'}perPage: Int
        ) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            pageInfo {
              currentPage
              hasNextPage
            }
            media(
              type: ${'$'}type,
              genre_in: ${'$'}genreIn,
              sort: ${'$'}sort,
              isAdult: ${'$'}isAdult
            ) {
              $MEDIA_FIELDS
            }
          }
        }
    """.trimIndent()

    val TAG_MEDIA_QUERY = """
        query (
          ${'$'}type: MediaType,
          ${'$'}tagIn: [String],
          ${'$'}sort: [MediaSort],
          ${'$'}isAdult: Boolean,
          ${'$'}page: Int,
          ${'$'}perPage: Int
        ) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            pageInfo {
              currentPage
              hasNextPage
            }
            media(
              type: ${'$'}type,
              tag_in: ${'$'}tagIn,
              sort: ${'$'}sort,
              isAdult: ${'$'}isAdult
            ) {
              $MEDIA_FIELDS
            }
          }
        }
    """.trimIndent()

    val MEDIA_DETAIL_QUERY = """
        query (${'$'}id: Int, ${'$'}type: MediaType) {
          Media(id: ${'$'}id, type: ${'$'}type) {
            $MEDIA_FIELDS
            relations {
              edges {
                relationType
                node {
                  id
                  idMal
                  type
                  title {
                    romaji
                    english
                    native
                  }
                  coverImage {
                    extraLarge
                    large
                  }
                  averageScore
                }
              }
            }
            recommendations(page: 1, perPage: 15, sort: RATING_DESC) {
              nodes {
                mediaRecommendation {
                  $MEDIA_FIELDS
                }
              }
            }
          }
        }
    """.trimIndent()
}
