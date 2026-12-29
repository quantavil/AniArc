# AniArc — Swarm-Ready Architecture, Screen & Implementation Plan

> **Locked Constants (Zero Placeholders)**
> - **App Name:** `AniArc`
> - **Application ID / Base Package:** `com.quantavil.aniarc`
> - **OAuth2 Redirect URI:** `aniarc://auth/callback`
> - **GitHub Repository:** `quantavil/AniArc`
> - **MAL Client ID:** `BuildConfig.MAL_CLIENT_ID` (read from `local.properties` or `MAL_CLIENT_ID` env var; never committed or hardcoded)
> - **Target Platform:** Native Android (Kotlin + Jetpack Compose + Material 3 Expressive)
> - **Scope:** High-craft Anime & Manga tracker — MyAnimeList first, architected for future AniList support
> - **Stack Baseline:** Verified December 29, 2026

---

## 1. Product Vision & Scope Guardrails

Build a fast, tactile, offline-first native Android tracker that combines **OpenStream's** cinematic Material 3 Expressive polish with **AniDash's** instant local list management — covering both **Anime** and **Manga** from day one without bloating into a full MAL community client.

### Core Principles
- **Offline-first speed:** Every library scroll, filter, sort, and `+1` episode/chapter tap hits Room first with zero spinner lag; network sync happens asynchronously.
- **Cinematic visual craft:** Material 3 Expressive spring physics, Display P3 wide-gamut color, dynamic wallpaper theming (plus true OLED black), and wide 16:9 hero banners enriched via AniList GraphQL (`idMal`).
- **Lean, auditable codebase:** Single-module (`:app`) feature-packaged boundaries without premature multi-module ceremony.
- **Tracker-agnostic core:** MyAnimeList API v2 is the sole launch provider, but ViewModels, UI components, and Room entities never import MAL DTOs so AniList can be added later as a drop-in implementation.

### Explicit Non-Goals (Out of v1)
- No video streaming, extension repos, torrent integration, or media players.
- No MAL forums, clubs, interest stacks, user-to-user messaging, or HTML scraping of community threads.
- No backend server or OAuth proxy (native Android handles MAL OAuth2 PKCE directly on-device).

---

## 2. Build Strategy & Reference Map

**Decision:** Clean-sheet Kotlin + Jetpack Compose project (`com.quantavil.aniarc`). Cherry-pick proven patterns from the four reference repositories rather than forking.

| Reference Repo | Tech Stack | What to Borrow / Reference | What to Skip |
| :--- | :--- | :--- | :--- |
| `Ivorisnoob/OpenStream` | Kotlin, Compose, M3 Expressive, Hilt, Room, Coil 3 | M3 Expressive theming, dynamic + artwork-derived color, full-bleed hero carousel, Top 10 & weekly rails, adaptive phone/tablet layouts, Glance widget, stats layout, GitHub Releases auto-updater | Media3 ExoPlayer, streaming extension catalogs, WebView fallback, subtitles, TMDB schema |
| `SyHaqi/kiko` | Kotlin, Compose | MAL OAuth2 redirect handling, `fields=` query conventions, manga chapter/volume edge cases, MAL status/date payload quirks | Forums, clubs, interest stacks, reviews, MAL-mobile-faithful layout |
| `quantavil/Anidash` | SvelteKit 5, Tailwind v4 | Offline-first local caching UX, single-pass `O(N)` fused filtering, dual-handle score/year range sliders, high-contrast OLED dark ergonomics | Svelte/web stack, IndexedDB, Cloudflare OAuth proxy (`MAL_CLIENT_SECRET` not needed on native PKCE) |
| `JICA98/DailyAL` | Flutter/Dart, Rust API | Airing calendar UX, preferred title language (Romaji / English / Native) sorting, future MAL ↔ AniList cross-sync ideas | Flutter/Dart UI, `dal-rust-api`, Python metadata scraper, forum client |

---

## 3. Modern Android Tech Stack (Verified Dec 29, 2026)

| Layer | Choice | Version | Notes |
| :--- | :--- | :--- | :--- |
| Language | Kotlin | `2.5.0` | Released Dec 2, 2026. Unused return value checker enabled in check mode by default. |
| Annotation Processing | KSP2 | `2.3.16` | Standalone `2.3.x` versioning decoupled from Kotlin; supports Kotlin `2.5.0` and `2.4.21`. |
| Build Plugin | AGP | `9.5.3` | Built-in Kotlin support, `optimization { enable = true }` R8 DSL, `src/<variant>/keepRules/*.keep`, fixes the `9.3.0–9.3.2` `isMinifyEnabled` variant-flag bug. |
| Build Tool | Gradle | `9.6.0` | Improved Configuration Cache hit rates. |
| SDK Targets | Android SDK | `compileSdk = 37`, `targetSdk = 37`, `minSdk = 26` | Compose BOM `2026.08.00+` requires `compileSdk = 37`; `minSdk = 26` gives native `java.time`, Adaptive Icons, modern crypto. |
| Compose UI | Compose BOM | `2026.12.00` | Display P3 Wide Color Gamut & HDR rendering, `LayerOutsets`. |
| Design System | Material 3 Expressive | `1.5.0` | Stable spring motion physics, expressive typography, shapes, segmented controls. |
| Navigation | Navigation 3 | `1.2.2` | Compose-first back stack, predictive back, adaptive multi-pane `Scene` layouts. |
| Nav3 ViewModel Scoping | `lifecycle-viewmodel-navigation3` | `2.12.0-rc01` | Required for `rememberViewModelStoreNavEntryDecorator()` so stacked `Detail` entries get isolated ViewModels. |
| DI | Dagger / Hilt | `2.61` | Full AGP 9 + KSP2 support. |
| Hilt + WorkManager | `androidx.hilt:hilt-work` + `hilt-compiler` | `1.4.0` | Required for `@HiltWorker`; separate artifact from `com.google.dagger:hilt-compiler`. |
| Networking | Ktor Client (OkHttp engine) | `3.6.3` | Single client for MAL REST v2 and AniList GraphQL; shares OkHttp pool with Coil 3. |
| Serialization | `kotlinx-serialization-json` | `1.13.0` | Zero-reflection JSON parsing for Ktor and Room JSON columns. |
| Coroutines | `kotlinx-coroutines-android` | `1.11.0` | Latest stable. |
| Image Loading | Coil 3 | `3.7.0` | `coil-compose` + `coil-network-ktor3`. |
| Local DB | Room | `2.8.5` | KSP2 codegen, reactive `Flow` queries. |
| Preferences & Secrets | DataStore + Google Tink | `1.3.0` / `1.24.0` | Replaces deprecated `EncryptedSharedPreferences`. |
| Background | WorkManager | `2.12.0` | Offline mutation retry queue and airing notifications. |
| Widgets | Jetpack Glance | `1.2.0` | Compose-based home-screen widgets. |
| Custom Tabs | AndroidX Browser | `1.10.0` | MAL OAuth2 PKCE login flow. |

### Complete `gradle/libs.versions.toml` Blueprint

```toml
[versions]
agp = "9.5.3"
kotlin = "2.5.0"
ksp = "2.3.16"
composeBom = "2026.12.00"
material3 = "1.5.0"
navigation3 = "1.2.2"
lifecycleNav3 = "2.12.0-rc01"
hilt = "2.61"
androidxHilt = "1.4.0"
room = "2.8.5"
ktor = "3.6.3"
coil = "3.7.0"
datastore = "1.3.0"
serialization = "1.13.0"
coroutines = "1.11.0"
work = "2.12.0"
glance = "1.2.0"
browser = "1.10.0"
tink = "1.24.0"
junit = "4.13.2"
androidxJunit = "1.3.0"
espressoCore = "3.7.0"

[libraries]
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }
androidx-compose-ui-test-junit4 = { group = "androidx.compose.ui", name = "ui-test-junit4" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3", version.ref = "material3" }
androidx-compose-material3-adaptive = { group = "androidx.compose.material3.adaptive", name = "adaptive" }

androidx-navigation3-runtime = { group = "androidx.navigation3", name = "navigation3-runtime", version.ref = "navigation3" }
androidx-navigation3-ui = { group = "androidx.navigation3", name = "navigation3-ui", version.ref = "navigation3" }
androidx-lifecycle-viewmodel-navigation3 = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-navigation3", version.ref = "lifecycleNav3" }

hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-compiler", version.ref = "hilt" }
androidx-hilt-work = { group = "androidx.hilt", name = "hilt-work", version.ref = "androidxHilt" }
androidx-hilt-compiler = { group = "androidx.hilt", name = "hilt-compiler", version.ref = "androidxHilt" }

androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }

ktor-client-core = { group = "io.ktor", name = "ktor-client-core", version.ref = "ktor" }
ktor-client-okhttp = { group = "io.ktor", name = "ktor-client-okhttp", version.ref = "ktor" }
ktor-client-content-negotiation = { group = "io.ktor", name = "ktor-client-content-negotiation", version.ref = "ktor" }
ktor-serialization-json = { group = "io.ktor", name = "ktor-serialization-kotlinx-json", version.ref = "ktor" }
ktor-client-auth = { group = "io.ktor", name = "ktor-client-auth", version.ref = "ktor" }
ktor-client-mock = { group = "io.ktor", name = "ktor-client-mock", version.ref = "ktor" }

kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "serialization" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }

coil-compose = { group = "io.coil-kt.coil3", name = "coil-compose", version.ref = "coil" }
coil-network-ktor3 = { group = "io.coil-kt.coil3", name = "coil-network-ktor3", version.ref = "coil" }

androidx-datastore = { group = "androidx.datastore", name = "datastore", version.ref = "datastore" }
androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
google-tink-android = { group = "com.google.crypto.tink", name = "tink-android", version.ref = "tink" }
androidx-work-runtime-ktx = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
androidx-glance-appwidget = { group = "androidx.glance", name = "glance-appwidget", version.ref = "glance" }
androidx-glance-material3 = { group = "androidx.glance", name = "glance-material3", version.ref = "glance" }
androidx-browser = { group = "androidx.browser", name = "browser", version.ref = "browser" }

junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxJunit" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
hilt-android = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
```

---

## 4. Architecture & Package Structure

Single-module (`:app`), strict Unidirectional Data Flow (`Room Flow -> Repository -> ViewModel (StateFlow<UiState>) -> Compose Screen`).

```text
app/src/main/
├── java/com/quantavil/aniarc/
│   ├── AniArcApp.kt                  # @HiltAndroidApp + Configuration.Provider (HiltWorkerFactory)
│   ├── MainActivity.kt               # Edge-to-edge host + Display P3 color mode
│   ├── core/
│   │   ├── designsystem/
│   │   │   ├── theme/                # ExpressiveTheme, DynamicColor, OledDarkScheme, Typography, Shapes, Motion
│   │   │   └── components/           # MediaPosterCard, HeroBannerCarousel, ProgressStepper, RangeFilterSlider, ShimmerSkeleton
│   │   ├── database/
│   │   │   ├── AppDatabase.kt
│   │   │   ├── dao/                  # MediaDao, UserEntryDao, EnrichmentDao, RelationDao
│   │   │   └── entity/               # MediaEntity, UserEntryEntity, EnrichmentEntity, RelationEntity
│   │   ├── network/
│   │   │   ├── mal/                  # MalAuthManager (PKCE), MalApiClient, MalDtos, MalMappers
│   │   │   ├── anilist/              # AniListEnrichmentClient (GraphQL idMal_in), TokenBucketRateLimiter
│   │   │   └── github/               # ReleaseUpdaterClient (quantavil/AniArc releases)
│   │   ├── security/                 # TinkEncryptedTokenStore (DataStore + Tink AEAD)
│   │   ├── sync/                     # SyncWorker (@HiltWorker), SyncCoordinator, AiringNotificationWorker
│   │   ├── di/                       # DatabaseModule, NetworkModule, ProdTrackerModule (debug/mock swaps here)
│   │   └── domain/
│   │       ├── model/                # MediaItem, UserEntry, MediaType, ListStatus, FilterState, StatsSnapshot
│   │       ├── repository/           # TrackerRepository, MediaRepository, PreferencesRepository
│   │       └── fake/                 # FakeTrackerRepository + deterministic 50-item SeedFixtures
│   ├── feature/
│   │   ├── auth/                     # AuthScreen, AuthViewModel, OAuthCallbackActivity
│   │   ├── home/                     # HomeScreen, HomeViewModel, HeroCarousel, ContinueTrackingRail, AiringRail
│   │   ├── library/                  # LibraryScreen, LibraryViewModel, FilterBottomSheet, SinglePassFilter
│   │   ├── explore/                  # ExploreScreen, ExploreViewModel, SeasonalBrowser, RankingsSheet
│   │   ├── detail/                   # DetailScreen, DetailViewModel, EntryEditorSheet, RelationsRail
│   │   ├── stats/                    # StatsScreen, StatsViewModel, ScoreHistogramCanvas
│   │   └── settings/                 # SettingsScreen, SettingsViewModel, BackupManager
│   ├── widget/                       # ContinueTrackingWidget (Glance), IncrementProgressAction (EntryPointAccessors)
│   └── navigation/                   # AppRoutes, AppNavDisplay (Navigation 3 back stack & Scene strategy)
├── res/values/
│   ├── strings.xml                   # Core / app name / bottom nav labels (Wave 0 owned)
│   ├── strings_auth.xml              # Wave 1A owned
│   ├── strings_home.xml              # Wave 2 owned
│   ├── strings_library.xml           # Wave 2 owned
│   ├── strings_explore.xml           # Wave 2 owned
│   ├── strings_detail.xml            # Wave 2 owned
│   ├── strings_stats.xml             # Wave 2 owned
│   └── strings_settings.xml          # Wave 2 owned
└── release/keepRules/
    └── aniarc.keep                   # kotlinx-serialization, Ktor, Room, Tink keep rules
```

### Mandatory Android Platform Wiring
- **Hilt + WorkManager:** `AniArcApp` implements `Configuration.Provider` returning `HiltWorkerFactory`. Disable default `WorkManagerInitializer` in `AndroidManifest.xml` via `tools:node="remove"` on `androidx.startup.InitializationProvider` metadata.
- **Glance `ActionCallback`:** Widgets do not support `@Inject`; resolve `MediaRepository` and `SyncCoordinator` via `EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)`. Keep `+1` callbacks fast and free of bitmap decoding.
- **OAuth Redirect Activity:** `OAuthCallbackActivity` uses `android:launchMode="singleTask"`, `android:exported="true"`, and intent filter `scheme="aniarc"`, `host="auth"`, `path="/callback"`.

---

## 5. Navigation 3 (`1.2.2`) Graph & Adaptive Layout

```kotlin
sealed interface AppRoute {
    @Serializable data object Auth : AppRoute
    @Serializable data object Home : AppRoute
    @Serializable data object Library : AppRoute
    @Serializable data object Explore : AppRoute
    @Serializable data object Stats : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data class Detail(val malId: Int, val mediaType: MediaType) : AppRoute
    @Serializable data class SeasonalChart(val year: Int, val season: String) : AppRoute
}
```

- **ViewModel Scoping (Mandatory):** Attach `rememberViewModelStoreNavEntryDecorator()` (and `rememberSavedStateNavEntryDecorator()`) to `NavDisplay` so stacking `Detail(malId, ANIME)` -> `Detail(otherId, MANGA)` produces isolated ViewModels per back-stack entry instead of sharing one instance.
- **Top-level Destinations (4 tabs):** `Home`, `Library`, `Explore`, `Stats` — `Settings` is reached from the avatar/gear icon in the top bar.
- **Compact (Phone portrait):** M3 Expressive `NavigationBar` (hidden on `Detail` and `Auth`).
- **Medium / Expanded (Tablet, Foldable, Landscape):** `NavigationRail` via `material3-adaptive`. On expanded widths, pair `Library` and `Detail` with a Navigation 3 `ListDetailSceneStrategy`.
- **Predictive Back:** Spring-decelerated scale-down toward originating screen preserving scroll position.

---

## 6. Material 3 Expressive Design System

### Color Modes
- **Material You Dynamic (Default, Android 12+):** `dynamicDarkColorScheme` / `dynamicLightColorScheme`.
- **True OLED Black (Toggle):** Overrides `background = #000000`, `surface = #000000`, `surfaceContainerLow = #0A0A0D`, `surfaceContainer = #121216`, `surfaceContainerHigh = #1A1A20`, preserving the active dynamic accent hue.
- **Per-Title Detail Accent (Toggle):** Uses AniList's `coverImage.color` (`coverAccentHex`) to subtly tint `DetailScreen` controls with zero bitmap palette extraction.
- **Display P3:** Preserve wide color gamut in Compose BOM `2026.12.00`.

### Tokens
- **Typography:** Expressive scale (`headlineLarge` / `displayMedium` for headers) with `tnum` tabular numerals for episode counts (`12 / 24`) and scores (`8.74`).
- **Shapes:** Hero cards `28.dp`, media posters `16.dp`, bottom sheets top `28.dp`, floating detail bar `CircleShape`, chips `12.dp`.
- **Grid & Ratios:** `16.dp` screen horizontal margin, `12.dp` gutter, `24.dp` section spacing. Posters strictly `2:3`, hero banners `16:9` (or `16:10` on tall phones).
- **Motion & Haptics:** Wrap `MaterialTheme` with `MotionScheme.expressive()`. Fire `HapticFeedbackType.TextHandleMove` on `+1` taps and `HapticFeedbackType.LongPress` on auto-completion.

---

## 7. Screen-by-Screen UI/UX Specifications

1. **Auth (`feature/auth`):** Atmospheric dark gradient backdrop, AniArc emblem, pill-shaped `Connect MyAnimeList` button -> Custom Tabs PKCE flow -> inline Initial Sync progress view (`Syncing Anime List...` / `Syncing Manga List...`) -> `Home`. Cancel resets cleanly without error dialogs; network failure shows inline retry.
2. **Home (`feature/home`):** Transparent top overlay bar (wordmark + avatar/Settings + sync dot). Full-bleed seasonal hero carousel (5–7 slides, AniList `bannerImage` with poster fallback, `Details` + quick `Add / +1`). **Continue Watching / Reading** horizontal rail (`All / Anime / Manga` pill, `260.dp` cards with inline `+1` button, spring bar animation, Undo snackbar on auto-complete). **Airing This Week** countdown strip (`nextAiringAtEpochSec`). **Top Seasonal & Popular Manga** 2:3 rails. Cold-cache shimmer skeletons; non-blocking offline pill; `PullToRefreshBox`.
3. **Library (`feature/library`):** Sticky header with Anime/Manga `SingleChoiceSegmentedButtonRow`, Grid/List toggle, Filter button with badge, zero-debounce local search field, scrollable status `FilterChip`s with live counts. Grid mode (3 cols phone / 4–6 tablet) with scrim, progress pill, score badge, `3.dp` bottom bar, tiny pending-sync dot. Compact list mode (`88.dp` height) with `+1` button (plus optional chapter/volume switcher for manga). Long-press quick menu. AniDash-style Filter & Sort Modal Bottom Sheet: Sort (`Last Updated`, `My Score`, `MAL Score`, `Title`, `Progress %`, `Release Year`, asc/desc), dual-handle `RangeSlider` for Score (`0..10`) and Year (`1970..2026`), multi-select Format and Genre chips, sticky `Reset All` + `Apply (N matches)`.
4. **Explore (`feature/explore`):** Pill search bar with Anime/Manga toggle and 300ms debounced MAL search. Idle view: recent searches (8 max, DataStore), seasonal chart card, rankings chips (`Top Airing`, `Top Upcoming`, `Top All-Time Anime`, `Top Manga`, `Most Popular`), 2-column format/genre browse cards. Result cards cross-check Room for live `In List` status badge or 1-tap `+ Add`.
5. **Detail (`feature/detail`):** `280.dp` collapsing parallax hero (`0.5x`), floating circular Back + Share/Open-in-MAL, overlapping `110x165.dp` 2:3 poster, tappable title (cycles Romaji/English/Native), studio/author, airing countdown pill. 4-column stat strip (`MAL Score`, `Rank`, `Format`, `Units`). Spring-animated synopsis expand. Genre chips & metadata rows. **Relations Rail** (Prequel/Sequel/Adaptation/Side Story — pushes `Detail(targetMalId, targetType)`). Recommendations rail. Sticky floating pill bottom action bar (`Add to Library` / `Plan` OR `[Status] | [-] 8/12 [+] | [★ 9] | [Edit]`). Full Entry Editor modal bottom sheet (status, episode/chapter stepper + direct input, volume stepper for manga, 0–10 score picker, start/finish date pickers, rewatch/reread counter, notes, delete with confirmation, Save).
6. **Stats (`feature/stats`):** 100% local Room computation (`Anime | Manga | Overview`). 2x2 Bento KPI grid, segmented horizontal status bar, custom Compose `Canvas` score histogram (1–10, animated springs, tap highlight), top 8 genres horizontal progress bars with count + average score (**excluding `score == 0`**).
7. **Settings (`feature/settings`):** Connected MAL profile card (`Sync Now`, `Sign Out` with confirmation), disabled `AniList (Coming Soon)` row. Appearance toggles (System/Dark/Light, Dynamic Material You, True OLED Black, Per-Title Detail Accent), preferred title language, auto-set Start Date, auto-complete + Finish Date, airing notifications toggle. Cache size & clear, refresh enrichment banners, SAF JSON backup/restore, GitHub Releases updater (`quantavil/AniArc`).
8. **Glance Widget (`widget/`):** `2x2` (top 1–2 active) and `4x2` (top 3 `CURRENT` Anime/Manga) with poster thumbnail, 1-line title, progress bar, and `+1` `ActionCallback` updating Room + widget state + enqueuing `SyncWorker`.

---

## 8. Unified Data Model & Room `2.8.5` Schema

### Status Mapping
| Internal `ListStatus` | MAL Anime | MAL Manga | Future AniList |
| :--- | :--- | :--- | :--- |
| `CURRENT` | `watching` | `reading` | `CURRENT` |
| `PLANNING` | `plan_to_watch` | `plan_to_read` | `PLANNING` |
| `COMPLETED` | `completed` | `completed` | `COMPLETED` |
| `PAUSED` | `on_hold` | `on_hold` | `PAUSED` |
| `DROPPED` | `dropped` | `dropped` | `DROPPED` |

### Room Tables
1. **`media_items`** — PK `(malId, mediaType)`, indices `(mediaType, meanScore)`, `(mediaType, releaseYear)`.
   `malId: Int`, `anilistId: Int?`, `mediaType: MediaType`, `titleRomaji: String`, `titleEnglish: String?`, `titleNative: String?`, `posterUrl: String?`, `format: String`, `airingStatus: String`, `totalUnits: Int?` (`0` from MAL mapped to `null`), `totalVolumes: Int?`, `averageDurationMin: Int?`, `meanScore: Float?`, `rank: Int?`, `popularity: Int?`, `releaseYear: Int?`, `season: String?`, `studiosOrAuthorsJson: String`, `genresJson: String`, `synopsis: String?`, `updatedAtEpochMs: Long`.
2. **`user_entries`** — PK `(malId, mediaType)`, indices `(mediaType, status, updatedAtEpochMs)`, `(syncState)`.
   `malId: Int`, `mediaType: MediaType`, `status: ListStatus`, `progress: Int`, `volumesProgress: Int`, `score: Int` (`0..10`; `0` = unscored), `scoreRaw: Float?` (future AniList 100-pt), `repeatCount: Int`, `startDate: String?`, `finishDate: String?`, `notes: String?`, `isFavorite: Boolean`, `updatedAtEpochMs: Long`, `syncState: SyncState` (`SYNCED`, `PENDING_UPDATE`, `PENDING_DELETE`).
3. **`airing_enrichment`** — PK `(malId, mediaType)`.
   `malId: Int`, `mediaType: MediaType`, `anilistId: Int?`, `bannerUrl: String?`, `hdCoverUrl: String?`, `coverAccentHex: Int?`, `nextEpisodeNumber: Int?`, `nextAiringAtEpochSec: Long?`, `fetchedAtEpochMs: Long`.
4. **`media_relations`** — PK `(sourceMalId, sourceType, targetMalId, targetType)`.
   `relationType: String`, `targetTitle: String`, `targetPosterUrl: String?`.

> **Mandatory Room Query Rule:** Every `SELECT` query backing Home, Library, Stats, Explore cross-checks, and Widget **must** filter `WHERE syncState != 'PENDING_DELETE'`. `SyncWorker` hard-deletes a `PENDING_DELETE` row only after MAL returns `200` or `404`.

### Provider-Agnostic `TrackerRepository`
```kotlin
interface TrackerRepository {
    val providerId: String // "mal" today, "anilist" later
    suspend fun syncFullUserList(type: MediaType): Result<Unit>
    suspend fun pushEntryUpdate(entry: UserEntry): Result<UserEntry>
    suspend fun deleteEntry(malId: Int, type: MediaType): Result<Unit>
    suspend fun searchMedia(query: String, type: MediaType, limit: Int = 25, offset: Int = 0): Result<List<MediaItem>>
    suspend fun fetchSeasonalAnime(year: Int, season: String, limit: Int = 50): Result<List<MediaItem>>
    suspend fun fetchRankings(type: MediaType, rankingType: String, limit: Int = 30): Result<List<MediaItem>>
    suspend fun fetchMediaDetail(malId: Int, type: MediaType): Result<MediaDetail>
}
```

---

## 9. API Integration & Enrichment Pipeline

### A. MyAnimeList API v2 (Source of Truth)
- **Registration:** `myanimelist.net/apiconfig` — App Type = Android, Redirect URI = `aniarc://auth/callback`.
- **OAuth2 PKCE (`plain`):**
  1. Generate a 64-character URL-safe `code_verifier` and random `state`; persist **both** in Tink-encrypted DataStore before launching Custom Tabs (survives process death).
  2. Launch `https://myanimelist.net/v1/oauth2/authorize?response_type=code&client_id={ID}&code_challenge={VERIFIER}&code_challenge_method=plain&redirect_uri=aniarc://auth/callback&state={STATE}`.
  3. On callback, validate returned `state` matches stored `state` before exchanging `code` + `code_verifier` at `POST https://myanimelist.net/v1/oauth2/token`. Clear temp PKCE values after exchange.
  4. Configure Ktor `Auth { bearer { refreshTokens { ... } } }` to silently refresh via `grant_type=refresh_token` on `401`.
- **Mandatory MAL Edge-Case Rules:**
  - **Pagination:** `syncFullUserList` must follow `paging.next` until `null` (users with >1,000 entries).
  - **Unknown totals:** Map `num_episodes == 0 -> null` and `num_chapters == 0 -> null` so auto-complete never fires on ongoing titles.
  - **Dates:** Format `start_date` and `finish_date` strictly as `YYYY-MM-DD`.
  - **PATCH payloads:** Omit null/blank optional fields on `PATCH /v2/{anime|manga}/{id}/my_list_status` (MAL rejects empty strings).
  - **DELETE handling:** Treat both HTTP `200` and `404` as successful deletion before hard-deleting locally.
  - **Mean score:** Exclude `score == 0` (unrated) from all average score calculations.
- **Fields Requested:**
  - Anime list: `limit=1000&nsfw=true&fields=list_status{status,score,num_episodes_watched,is_rewatching,num_times_rewatched,start_date,finish_date,comments,updated_at},num_episodes,average_episode_duration,mean,rank,popularity,genres,media_type,status,start_season,alternative_titles,studios`
  - Manga list: `limit=1000&nsfw=true&fields=list_status{status,score,num_chapters_read,num_volumes_read,is_rereading,num_times_reread,start_date,finish_date,comments,updated_at},num_chapters,num_volumes,mean,rank,popularity,genres,media_type,status,start_date,alternative_titles,authors{first_name,last_name}`

### B. AniList GraphQL Enrichment (Best-Effort)
- Batch up to **50 MAL IDs** per unauthenticated `POST https://graphql.anilist.co` request using `idMal_in`.
- Token-bucket rate limiter capped at **25 req/min** with `Retry-After` / HTTP `429` exponential backoff.
- **TTL:** 7 days for `bannerImage`, `coverImage.extraLarge`, `coverImage.color`; 6 hours for `nextAiringEpisode` on `RELEASING` anime only.
- Enrichment failures must never block rendering or list sync.

---

## 10. Offline-First Sync Engine & Performance Rules

- **Optimistic `+1` Mutation (`@Transaction`):** Increment `progress`; if `status == PLANNING && progress == 1` move to `CURRENT` (set `startDate` if enabled); if `totalUnits != null && progress >= totalUnits` clamp, set `COMPLETED` (set `finishDate` if enabled), emit Undo snackbar event; set `syncState = PENDING_UPDATE`, `updatedAtEpochMs = now`; enqueue unique expedited `WorkManager` job (`ExistingWorkPolicy.APPEND_OR_REPLACE`, `NetworkType.CONNECTED`).
- **Drain-Before-Pull:** On refresh/sync, drain `PENDING_UPDATE` / `PENDING_DELETE` rows **first**, then run `syncFullUserList`. Upserts still explicitly skip any row where `syncState != SYNCED`.
- **Sign-Out Cleanup:** Wipe `user_entries`, clear Tink tokens, cancel all pending `WorkManager` jobs (`media_items` and `airing_enrichment` caches may remain or be cleared optionally).
- **Single-Pass `O(N)` Library Filter:** Store `media.genres` as `Set<String>` (never `List<String>`) so `containsAll` stays linear:
  ```kotlin
  fun filterLibraryEntries(
      entries: List<LibraryItem>,
      filter: FilterState,
      titleLang: TitleLanguage
  ): List<LibraryItem> {
      val q = filter.query.trim().lowercase()
      return buildList(entries.size) {
          for (item in entries) {
              if (filter.status != null && item.entry.status != filter.status) continue
              if (filter.scoreRange != null && item.entry.score !in filter.scoreRange) continue
              val year = item.media.releaseYear
              if (filter.yearRange != null && (year == null || year !in filter.yearRange)) continue
              if (filter.formats.isNotEmpty() && item.media.format !in filter.formats) continue
              if (filter.genres.isNotEmpty() && !item.media.genres.containsAll(filter.genres)) continue
              if (q.isNotEmpty() && !item.matchesQuery(q, titleLang)) continue
              add(item)
          }
      }.sortedWith(filter.sortOrder.comparator(titleLang))
  }
  ```
- **Coil 3 Tuning:** Singleton `ImageLoader` via Hilt, memory cache 25% of heap, disk cache 150 MB in `cacheDir/image_cache`. Disable crossfade on compact list thumbnails; `crossfade(200)` on grid/hero cards.

---

## 11. Parallel Swarm Execution Plan (Strict File Ownership)

Never allow two parallel agents to edit the same file. Follow these 4 blocking waves:

| Wave | Mode | Agent / Role | Owned Paths (Exclusive Write) | Blocking Gate |
| :--- | :--- | :--- | :--- | :--- |
| **Wave 0** | Solo | Foundation Agent | `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `AndroidManifest.xml`, `AniArcApp.kt`, `MainActivity.kt`, `core/designsystem/theme/`, `core/database/`, `core/domain/`, `core/di/`, `navigation/AppRoutes.kt`, `res/values/strings*.xml` (empty stubs for features), `app/src/release/keepRules/aniarc.keep` | `./gradlew assembleDebug testDebugUnitTest` passes |
| **Wave 1** | Parallel | Agent A (Auth & MAL) | `core/network/mal/`, `core/security/`, `feature/auth/`, `res/values/strings_auth.xml` | Unit tests for PKCE, state check, `MalMappers` (`0 -> null`, dates, PATCH omit) |
| **Wave 1** | Parallel | Agent B (Enrichment & Sync) | `core/network/anilist/`, `core/network/github/`, `core/sync/`, `core/domain/fake/` (if extending fixtures) | Unit tests for 50-ID batching, 429 backoff, `PENDING_DELETE` & drain-before-pull |
| **Wave 1** | Parallel | Agent C (Design System) | `core/designsystem/components/` | Compose previews & component unit checks compile cleanly |
| **Wave 2** | Parallel | Agent H (Home) | `feature/home/`, `res/values/strings_home.xml` | Read-only on `core/` and `navigation/` |
| **Wave 2** | Parallel | Agent L (Library) | `feature/library/`, `res/values/strings_library.xml` | Read-only on `core/` and `navigation/` |
| **Wave 2** | Parallel | Agent E (Explore) | `feature/explore/`, `res/values/strings_explore.xml` | Read-only on `core/` and `navigation/` |
| **Wave 2** | Parallel | Agent D (Detail) | `feature/detail/`, `res/values/strings_detail.xml` | Read-only on `core/` and `navigation/` |
| **Wave 2** | Parallel | Agent S (Stats + Settings + Widget) | `feature/stats/`, `feature/settings/`, `widget/`, `res/values/strings_stats.xml`, `res/values/strings_settings.xml` | Read-only on `core/` and `navigation/` |
| **Wave 3** | Solo | Integrator Agent | `navigation/AppNavDisplay.kt`, DI binding glue, Glance receiver in `AndroidManifest.xml`, cross-feature polish | All `qagent` gates below pass |

---

## 12. Deterministic `qagent` Verification Contract

Headless CI and `qagent` must never rely on live MAL OAuth2 Custom Tabs or rate-limited APIs.

### Seeded Debug / Mock DI Mode
Provide a `debug` / `mock` Hilt module binding `FakeTrackerRepository` + Ktor `MockEngine` with a deterministic **50-item fixture** covering:
- All 5 `ListStatus` values across both Anime and Manga.
- Ongoing manga and anime with `totalUnits == null` (MAL `0`).
- Entries with missing AniList `bannerImage` and missing `coverAccentHex`.
- Unrated entries (`score == 0`) to verify mean score exclusion.
- Pre-seeded `PENDING_UPDATE` and `PENDING_DELETE` rows (verifying hidden deletes & sync dot).
- Simulated HTTP `429` with `Retry-After` on AniList batch endpoint.

### Mandatory `Modifier.testTag(...)` Registry
| Screen | Element | `testTag` |
| :--- | :--- | :--- |
| Auth | Connect button | `auth_connect_btn` |
| Home | Hero carousel | `home_hero_carousel` |
| Home | Continue card `+1` | `continue_plus_one_{malId}` |
| Library | Anime segment | `library_segment_anime` |
| Library | Manga segment | `library_segment_manga` |
| Library | Search field | `library_search_input` |
| Library | Filter sheet trigger | `library_filter_btn` |
| Library | Filter apply button | `library_filter_apply_btn` |
| Library | Media card | `library_card_{mediaType}_{malId}` |
| Explore | Search field | `explore_search_input` |
| Explore | Quick add button | `explore_add_{malId}` |
| Detail | Floating bar `+1` | `detail_fab_plus_one` |
| Detail | Floating bar edit | `detail_fab_edit` |
| Detail | Editor save button | `editor_save_btn` |
| Detail | Editor delete button | `editor_delete_btn` |
| Stats | Score chart | `stats_score_histogram` |
| Settings | Sign out button | `settings_sign_out_btn` |

### Machine-Checkable Pass/Fail Gates
1. **Unit Tests:** `./gradlew testDebugUnitTest` — must cover `SinglePassFilter`, `SyncState` transitions (incl. `0 -> null`, auto-complete undo, `PENDING_DELETE` filtering), `MalMappers` (dates, PATCH null omission, pagination cursor), `Stats` mean excluding `0`, and AniList `429` backoff.
2. **Lint:** `./gradlew lintDebug` — zero new errors.
3. **Instrumented UI & Offline Recovery:** `./gradlew connectedDebugAndroidTest` — exercises Navigation 3 `Detail -> Detail` isolated ViewModels, filter sheet, `+1` taps via `testTag`s, and offline queue recovery after simulated app restart.
4. **R8 Release Verification:** `./gradlew assembleRelease` — confirms `optimization { enable = true }` and `src/release/keepRules/aniarc.keep` keep `kotlinx-serialization` DTOs, Ktor, Tink, and Room intact.

---

## 13. Non-Negotiable Agent Rules (Anti-Slop Guardrails)
- No `!!` force-unwraps anywhere in production code.
- No `GlobalScope` or unmanaged coroutines.
- No `TODO()` stubs or empty click handlers left in merged code.
- No hardcoded hex colors outside `core/designsystem/theme/`.
- No unrequested dependencies added to `gradle/libs.versions.toml` outside Wave 0.
- Every Compose `UiState` class must be `@Immutable` with immutable collections (`List` / `Set` backed cleanly or stable wrappers).
- ViewModels and UI never import MAL DTOs or AniList DTOs.
- Use `Modifier.testTag(...)` from Section 12 on every listed control.
