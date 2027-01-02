# AGENTS.md

Guidelines for coding agents working in AniArc (`com.quantavil.aniarc`).

## Scope & Boundaries

- Single-module Android app (`:app`) using Kotlin, Jetpack Compose, and Material 3 Expressive.
- Do not modify files outside this repository.
- Keep `gradle/libs.versions.toml` as the single source of truth for dependency versions. Do not add unrequested dependencies.
- Do not commit or push unless explicitly requested.
- License: GNU General Public License v3.0 (`LICENSE`).
- Visual & UI design rules live in [DESIGN.md](DESIGN.md).
- **Code navigation & review:** Use the `managed-gortex` MCP server (tracked for `/home/quantavil/Documents/AniArc`) for symbol exploration, call-graph tracing, impact checks, and patch reviews when the session is rooted inside this repository.

## Build & Verification Commands

On low-memory machines, run Gradle with the daemon disabled and a bounded heap, and avoid parallel Gradle invocations:

```bash
# Unit tests
./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Debug APK
./gradlew assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Compose Preview Screenshot Tests (syncs rendered baselines to root screenshots/)
./gradlew :app:updateDebugScreenshotTestDefaultTestSuite --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Lint (includes Slack Compose Lint Checks)
./gradlew lintDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Formatting & static analysis (auto-runs on .kt/.kts commits after enabling the hook)
# Enable local hook once: git config core.hooksPath .githooks
# Run separately from :app:updateDebugScreenshotTestDefaultTestSuite (Gradle flags implicit deps if combined)
./gradlew :app:spotlessCheck :app:detekt --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
./gradlew :app:spotlessApply --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# CI verification (.github/workflows/ci.yml runs on pushes to main and PRs)
./gradlew :app:spotlessCheck :app:detekt lintDebug testDebugUnitTest compileDebugAndroidTestKotlin --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Release APK (CI ONLY — run via GitHub Actions `.github/workflows/release.yml`, not on user laptop)
./gradlew assembleRelease --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
```

CI uses `-Xmx2560m` (in `.github/workflows/ci.yml`), while `.github/workflows/release.yml` overrides the heap to `-Xmx3072m` (matching `gradle.properties`); local commands above use `-Xmx2560m`.

Required/optional local secrets for live tracker auth (gitignored):

```properties
MAL_CLIENT_ID=<your-myanimelist-client-id>
ANILIST_CLIENT_ID=<your-anilist-client-id>
```

Without `MAL_CLIENT_ID`, the app still builds and supports News and Genres browsing via Tenrai/Jikan and MAL News RSS; MAL catalog endpoints (search, rankings, seasonal charts, list sync) require `MAL_CLIENT_ID`. `ANILIST_CLIENT_ID` is optional and enables AniList OAuth2 Implicit Grant (`response_type=token`) with redirect URI `aniarc://auth/anilist` — never add or ship `ANILIST_CLIENT_SECRET` in `local.properties` or the APK.

Optional local secrets for **signed release APK** builds (gitignored; env vars with the same names are also supported):

```properties
RELEASE_STORE_FILE=/path/to/your-release.jks
RELEASE_STORE_PASSWORD=<store-password>
RELEASE_KEY_ALIAS=<key-alias>
RELEASE_KEY_PASSWORD=<key-password>
```

When all four properties are present and the keystore file exists, `assembleRelease` signs the APK automatically. Register the Android OAuth redirect URI at MyAnimeList API Config as `aniarc://auth/callback`.

## Tech Stack

| Layer | Library / Version |
| --- | --- |
| Language & Build | Kotlin `2.4.21`, AGP `9.5.3`, KSP `2.3.16`, `minSdk 26`, `targetSdk 37` |
| UI & Motion | Jetpack Compose BOM `2026.12.00`, Material 3 Expressive `1.5.0`, `material3-adaptive 1.3.0`, `reorderable 3.1.0`, Telephoto `0.19.0` |
| Navigation | Jetpack Navigation 3 `1.2.2`, `lifecycle-viewmodel-navigation3` |
| DI | Hilt `2.61`, `androidx.hilt 1.4.0` |
| Networking & Parsing | Ktor Client `3.6.3` (OkHttp engine), `kotlinx.serialization 1.13.0`, Jsoup `1.24.1`, cache4k `0.14.0` |
| Images | Coil 3 `3.7.0` (`coil-compose`, `coil-network-ktor3`, 25% memory / 150 MB disk cache) |
| Persistence & Crypto | Room `2.8.5`, DataStore `1.3.0`, Google Tink `1.24.0` |
| Background & Widget | WorkManager `2.12.0`, Jetpack Glance `1.2.0` |
| Diagnostics & QA | Timber `5.0.1`, LeakCanary `2.14` (debug), Turbine `1.2.1` (test), Slack Compose Lint `1.6.1`, Compose Preview Screenshot Testing |

See [gradle/libs.versions.toml](gradle/libs.versions.toml) for the exact version catalog.

## External Data Sources

- **MyAnimeList API v2** — user lists, suggestions, search, rankings, seasonal charts, member counts, and mutations.
- **MyAnimeList News RSS** — native article feed and in-app HTML reader (`MalNewsArticleParser`).
- **AniList GraphQL** — batched `idMal_in` enrichment (16:9 banners, high-res covers, accent colors, next airing countdowns) AND optional tracker (Implicit Grant OAuth, `scoreRaw` 0..100, `REPEATING` status, private entries, `remoteEntryId` deletes, header-aware rate limiting via `TokenBucketRateLimiter` with TTL caching).
- **Tenrai / Jikan API v4** — Tenrai primary with automatic Jikan v4 failover for reviews (`spoiler=true&preliminary=true`), characters and voice actors, score statistics, promotional videos, OP/ED theme songs, Top ONAs, genres/browse, and entity profiles (rate-limited with 15-minute TTL cache and `Retry-After` 429 retry clamped to 5s).
- **MyDubList** — dub availability index (`Joelis57/MyDubList`) with 6-hour disk caching and configurable language/confidence thresholds.

## Architecture

Feature-packaged Unidirectional Data Flow (UDF): `Room Flow -> Repository -> ViewModel (StateFlow<UiState>) -> Compose Screen`.

```text
app/src/main/java/com/quantavil/aniarc/
├── core/
│   ├── common/            # runCatchingNonCancel, DateFormatters (strict ISO dates, relative time, compact counts), ExternalLinks, TimeSources
│   ├── data/              # TrackerRegistry, SessionRecoveryManager, DefaultSupplementalRepositories
│   ├── database/          # Room 2.8.5 AppDatabase (multi-tracker v6: MIGRATION_1_2..MIGRATION_5_6, (mediaKey, mediaType, provider) keys, media_details snapshots, home_feed_cache), DAOs, entities, HomeFeedCacheStore, MediaRepositoryImpl, MediaSyncEngine, MediaMergePolicy, MediaChunkedStore, PreferencesRepositoryImpl
│   ├── designsystem/
│   │   ├── components/    # M3 Expressive cards, MediaOmnibox, RankNumeral, FullscreenImageViewer (Telephoto), badges, format labels, sliders, shimmer
│   │   └── theme/         # Dynamic color, OLED dark scheme, artwork schemes, shapes, typography
│   ├── di/                # Hilt bindings (CoreModules, TrackerModule, debug/release HttpLoggingInstaller)
│   ├── domain/
│   │   ├── model/         # Tracker-agnostic models, TrackerModels (TrackerProvider, MediaKey, ExternalIds, ScoreFormat, TrackerCapabilities), AnimeSeason, DetailExtras, HomeSection
│   │   ├── repository/    # TrackerServices (TrackerAuthService, TrackerListService, TrackerCatalogService, TrackerService), MediaRepository, PreferencesRepository, DetailExtrasRepository, NewsRepository, DubRepository
│   │   └── StatsCalculator.kt
│   ├── network/
│   │   ├── anilist/       # AniListAuthManager, AniListGraphQlClient, AniListEnrichmentClient, AniListMappers, AniListTrackerService, AniListLinkParser, DTOs, header-aware TokenBucketRateLimiter
│   │   ├── dub/           # MyDubList JSON client (6h disk cache, O(1) lookup)
│   │   ├── github/        # GitHub Releases update checker
│   │   ├── jikan/         # Tenrai primary / Jikan v4 fallback (reviews, chars/VAs, stats, videos, themes, links, top ONAs, entity profiles via JikanEntityMappers)
│   │   └── mal/           # MAL API v2 OAuth2 PKCE (plain), DTOs, mappers, news RSS/HTML reader (MalNewsArticleParser), MalTrackerRepository, MalTrackerService
│   ├── security/          # Tink AEAD (self-healing, IO dispatcher) + DataStore encrypted token storage
│   └── sync/              # WorkManager retry sync (KEEP, retry cap, SYNC_FAILED) & airing notification workers
├── feature/
│   ├── auth/              # Custom Tabs OAuth2 login, callback activity, demo entry
│   ├── detail/            # DetailContract, DetailSupplementalLoader, DetailViewModel, DetailScreen, DetailTabBar, CompactDetailLayout, WideDetailLayout, entry editor
│   │   ├── components/    # DetailHero, DetailSheets, DetailUtils
│   │   └── tabs/          # OverviewTab, CharactersTab, ReviewsTab, StatsMediaTab
│   ├── explore/           # MediaOmnibox search, ExploreShared, RankingCategories, RankingsViewModel/Screen, SeasonalChartViewModel/Screen, GenreArtworkResolver, GenresScreen/ViewModel, ExploreRowComponents, QuickAddSnackbarEffect
│   ├── home/              # HomeContract, HomeHeroBuilder, HomeCatalogLoader, HomeViewModel, HomeScreen, HomeHeroGlow, HomeOverlayTopBar, HomeRails, HomeEmptyStates, ChooseForMe, TimeDial
│   ├── library/           # LibraryScreen, LibraryTopSection, LibraryPosterGridCard, LibrarySegmentedListRow, LibraryQuickEditSheet, SinglePassFilter
│   ├── news/              # Native MAL News article reader (NewsArticleScreen/ViewModel, Jsoup + cache4k) & in-app MAL entity screens (MalEntityScreen/MalEntityViewModel)
│   ├── settings/          # Appearance, content & feed, HomeFeedSettingsScreen (drag reorder for 24 sections), LibraryCardsSettingsScreen, BackupManager, backup/restore, updater
│   └── stats/             # StatsScreen, StatsKpiGrid, StatsStatusAndScoreCards, StatsTasteInsights, StatsBreakdownCards, Radar/Donut/Timeline/ranked charts
├── navigation/            # AppRoutes (Navigation 3, persistent MainTabs), AppNavDisplay, AppDock
└── widget/                # Jetpack Glance home-screen widget + EntryPointAccessors action callback
```

## Non-Negotiable Engineering Rules

1. **Sync posture:** AniArc is online-first with live MyAnimeList and AniList sync and local Room caching. Direct mutations write to Room immediately, push to the active `TrackerService` (via `TrackerRegistry`) right away, and enqueue WorkManager (`SyncWorker`) only as retry fallback on failure. Never describe the app as "offline-first" in user-facing copy.
2. **Tracker-agnostic core:** ViewModels, UI components, and Room entities must not import MAL or AniList DTOs. Keep provider-specific mapping inside `core/network/` and resolve services/auth state through `TrackerRegistry`.
3. **Delete visibility & provider scoping:** Room `SELECT` queries for Library, Home, Stats, and Widget must be scoped to the active `provider` (`(mediaKey, mediaType, provider)` keys in Room v5) and exclude `syncState = 'PENDING_DELETE'`. Hard-delete only after the remote API confirms deletion (`200`/`404`). AniList deletes require `remoteEntryId`.
4. **Provider API & Auth rules:**
   - **MAL:** Follow `paging.next` until null during full list sync; format `start_date`/`finish_date` strictly as `YYYY-MM-DD` (`DateFormatters.STRICT_ISO_DATE`); omit null/blank optional fields on `PATCH`. `ona` is **not** a valid MAL API v2 `ranking_type` — route `RANKING_ONA` through `JikanApiClient.fetchTopOna(...)` (Tenrai primary, Jikan v4 fallback). `SUGGESTED_ANIME` uses `GET /v2/anime/suggestions` and hides gracefully when empty (e.g., Guest Mode or unauthenticated).
   - **AniList:** Use Implicit Grant OAuth (`response_type=token`, redirect `aniarc://auth/anilist`) with `ANILIST_CLIENT_ID` only — never ship `ANILIST_CLIENT_SECRET`. Tokens use nullable `refreshToken` (`requireRefreshToken = false`). Keep scores in `scoreRaw` (`0..100`) and render via `ScoreFormat`; preserve `REPEATING` status and `remoteEntryId` for deletes.
   - **CI:** `.github/workflows/ci.yml` runs `:app:spotlessCheck :app:detekt lintDebug testDebugUnitTest compileDebugAndroidTestKotlin` on pushes to `main` and PRs.
5. **Material 3 Expressive first:** Follow [DESIGN.md](DESIGN.md). Prefer M3 Expressive components and theme tokens before writing custom equivalents. Do not hardcode hex colors outside `core/designsystem/theme/` and drawable XMLs. Use flat `LinearProgressIndicator` (not wavy/squiggly indicators) on media cards.
6. **Code hygiene & debuggability:**
   - No `!!` force-unwraps, no `GlobalScope`, no `TODO()` stubs in merged code.
   - Annotate every `*UiState` class with `@Immutable`.
   - **No deprecated APIs allowed:** Never introduce or leave deprecated Kotlin, AndroidX, or Compose APIs when a current stable replacement exists in `gradle/libs.versions.toml` (e.g., use `BasicTextField(state: TextFieldState, ...)` with `rememberSyncedTextFieldState` instead of `BasicTextField(value, onValueChange, ...)`, and `rememberBottomSheetState` instead of `rememberModalBottomSheetState`). Treat deprecation warnings in newly written or modified code as blockers.
   - Use `runCatchingNonCancel` from `core/common/Coroutines.kt` instead of catching raw `Throwable`. Log non-fatal exceptions with `Timber.w(e, ...)` (planted in debug builds only); never log tokens, auth headers, `local.properties`, or `MAL_CLIENT_ID`.
   - Use `core/common/ExternalLinks.kt` for URL opening, YouTube handoff, sharing, and clipboard copy.
   - Use `rememberViewModelStoreNavEntryDecorator()` with Navigation 3 so stacked `Detail` destinations keep isolated ViewModels.
   - In Jetpack Glance `ActionCallback`, resolve dependencies via `EntryPointAccessors.fromApplication(...)`.
   - Keep `pointerInput` keys stable in gesture surfaces (e.g., `AppDock`, `ScoreHistogramCanvas`, `StatsCharts`) and read changing state via `rememberUpdatedState`.
   - Avoid cross-feature imports; place shared formatters and UI helpers in `core/common/` or `core/designsystem/components/`.
   - **No cold-start or tab-switch flashes:** Read initial preferences synchronously from `PreferencesRepository.currentPreferences` (eager `StateFlow<AppPreferences?>`) when constructing ViewModel `initialValue`s. Keep `AppRoute.MainTabs` as the root entry so switching tabs preserves `Home`/`Library`/`Explore`/`Stats` ViewModels and scroll state. Use an explicit `isLoading` skeleton on data-backed screens (never render empty-state logos before Room emits). Run heavy `combine`/sort/stats derivations on `Dispatchers.Default`.
   - **Caches & HTML parsing:** Use `cache4k` (with `clockMsToTimeSource` for deterministic tests) for bounded TTL caches and `Jsoup` for HTML/entity parsing instead of hand-rolled regexes or unbounded `HashMap` caches.
   - **Test naming:** Name test files after the component or domain under test (e.g., `StatsCalculatorTest.kt`, `ExploreViewModelTest.kt`), never after sprints, weeks, priorities, or audit labels.
7. **Library, Detail & Home conventions:**
   - Library status tab order: `CURRENT`, `PLANNING`, `COMPLETED`, `PAUSED`, `DROPPED`, `null` (`All` last). Default filter is `ListStatus.CURRENT`. Active status tabs and editor/quick-edit status pills use solid `statusColor(status)` fills with `onStatusColor(status)` ink (no dots).
   - Library grid cards use the Fill-Meter bottom pill (`− | 9/12 | +`), switchable between `3-Col` and `2-Col` via **Settings > Library Cards** (which also customizes `MAL Score`, color-coded `My Rating`, and `Dub Badge` visibility & corners using shared `PosterBadgeOverlay`). Library list rows use a vertical stacked `-`/`+` pill (supporting chapters & volumes) with prominent `ScoreBadge` + color-coded `UserScoreBadge` pills below the title. Library search uses an Omnibox pill with inline `Anime | Manga` toggle that hides while focused/typing.
   - Discovery poster cards (Home, Seasonal, Recommendations) stay consistent with `ScoreBadge` top-left, quiet `libraryStatusDot` top-right (if in library), and no top-right `+` button or bottom status label.
   - Detail & Entry Editor keep `testTag`s `detail_fab_plus_one`, `detail_fab_edit`, `editor_delete_btn`, and `editor_save_btn`; follow the hero/action-bar/editor anatomy in [DESIGN.md](DESIGN.md).
   - Home Feed exposes 24 reorderable/toggleable sections (including `CHOOSE_FOR_ME` — "Can't decide?" & "Short on time?" — enabled by default, and 15 ranking subsections disabled by default and lazy-fetched when enabled). Ordering uses `sh.calvin.reorderable` with a far-left `DragIndicator` handle, optimistic pending-order/disabled guards, and TalkBack `customActions` for accessibility.
   - Home Hero interleaves top current-season and upcoming anime (TV and Movie only — no `ONA`/`OVA`/`Special`), strictly requiring a non-blank AniList HD `bannerUrl`. Airing This Week places currently airing `CURRENT` (Watching) library entries first, ordered by soonest `nextAiringAtEpochSec`, followed by the rest of MAL's airing catalog.
   - Detail refreshes AniList enrichment for the opened media itself when missing, stale past `AIRING_TTL_MS`, or carrying an expired `nextAiringAtEpochSec` on a `currently_airing`/`not_yet_aired` anime. `SeasonalChartViewModel` tracks `initializedRoute` (like `RankingsViewModel`) so navigating back from Detail preserves the user's selected season/year.
   - Explore Rankings and Genre browse lists share `BannerFadeMediaRow` / `BannerFadeSkeletonRow` (`ExploreRowComponents.kt`); `#2+` rank numerals render at `28dp` (`6dp` stroke) inside adaptive slots (`84dp`/`94dp`/`108dp`). All Genres directory uses `Anime | Manga` + category toggles (no search bar), dotless `artworkColorScheme` tinted bento tiles (`140dp`/`118dp`, `headlineMedium`/`titleLarge`), and automatically prefetches missing genre artwork across all categories with bounded concurrency. Inside-genre browse uses an OpenStream-inspired melting `GenreHeroBanner` with oversized tinted title and subtitle (no featured-title pill button).
   - Detail `DetailTabBar` stretches all 4 tabs across the full width (with proportional weights), falling back to horizontal scroll below `360dp` or above `1.05x` font scale. Trailers, Videos, and Theme Songs live in Overview's **Trailers & Songs** section (songs at the end); the **Stats** tab contains Score Distribution and List Status Breakdown (no External Links section).
   - Reviews requests (`JikanApiClient.fetchReviews`) pass `spoiler=true&preliminary=true` so ongoing/airing titles (whose reviews are marked preliminary on MAL) return reviews.
8. **Resources:** Keep strings in the feature-scoped files (`strings_auth.xml`, `strings_detail.xml`, `strings_explore.xml`, `strings_home.xml`, `strings_library.xml`, `strings_news.xml`, `strings_settings.xml`, `strings_stats.xml`, `strings.xml`) and prune unused entries.
9. **Communication:** Keep responses concise, direct, and free of emojis. Verify APIs and versions in `gradle/libs.versions.toml` instead of assuming.
