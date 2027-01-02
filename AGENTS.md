# AGENTS.md

Guidelines for coding agents working in AniArc (`com.quantavil.aniarc`, `v1.3.0`).

## Scope & Boundaries

- Single-module Android app (`:app`): Kotlin `2.4.21`, Jetpack Compose BOM `2026.12.00`, Material 3 Expressive `1.5.0`, Navigation 3, Hilt `2.61`.
- Do not modify files outside this repository.
- Keep [gradle/libs.versions.toml](gradle/libs.versions.toml) as the single source of truth for dependency versions. Do not add unrequested dependencies.
- Do not commit, push, or tag unless explicitly requested.
- Visual and UI rules live in [DESIGN.md](DESIGN.md). License: GPL-3.0 (`LICENSE`).
- Use `managed-gortex` MCP tools for symbol exploration, call-graph tracing, impact checks, and patch reviews when rooted in this repository.

## Build & Verification Commands

Use `--no-daemon` and a bounded heap on low-memory machines. Do not run parallel Gradle invocations.

```bash
# Formatting, static analysis, unit tests, and androidTest compile
./gradlew :app:spotlessCheck :app:detekt testDebugUnitTest compileDebugAndroidTestKotlin --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Auto-format Kotlin / Gradle files
./gradlew :app:spotlessApply --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Debug APK
./gradlew assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Compose Preview Screenshot Tests (run separately from spotless/detekt)
./gradlew :app:updateDebugScreenshotTestDefaultTestSuite --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Lint (heavy; run in CI on low-RAM machines)
./gradlew lintDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Release APK (CI only via .github/workflows/release.yml)
./gradlew assembleRelease --no-daemon -Dorg.gradle.jvmargs="-Xmx3072m -Dfile.encoding=UTF-8"
```

Enable the pre-commit hook (Spotless + Detekt) once with `git config core.hooksPath .githooks`.

### Local Secrets (`local.properties`, gitignored)

```properties
MAL_CLIENT_ID=<myanimelist-client-id>       # redirect: aniarc://auth/callback
ANILIST_CLIENT_ID=<anilist-client-id>       # optional, Implicit Grant, redirect: aniarc://auth/anilist
RELEASE_STORE_FILE=<path-to-jks>            # optional, all 4 required for signed release APK
RELEASE_STORE_PASSWORD=<password>
RELEASE_KEY_ALIAS=<alias>
RELEASE_KEY_PASSWORD=<password>
```

Never add `ANILIST_CLIENT_SECRET` to `local.properties` or the APK. Without `MAL_CLIENT_ID`, News and Genres still work via MAL News RSS and Tenrai/Jikan.

## API Usage & Fallback Matrix

| Feature / Data | Active Tracker: MAL | Active Tracker: AniList | Fallback & Notes |
| --- | --- | --- | --- |
| User library, mutations, deletes | MyAnimeList API v2 | AniList GraphQL (`SaveMediaListEntry` / `DeleteMediaListEntry`) | Room writes first, immediate API push, WorkManager (`SyncWorker`) retries failures. |
| Catalog search, rankings, seasonal charts | MAL API v2 | AniList GraphQL | `RANKING_ONA` is invalid on MAL v2; always routed through Tenrai -> Jikan. |
| Suggestions / recommendations | MAL `GET /v2/anime/suggestions` | AniList GraphQL recommendations | Hides gracefully when empty (Guest mode / unauthenticated). |
| Banners, HD covers, accent colors, airing countdowns | AniList GraphQL (`idMal_in` batch) | AniList GraphQL (native) | `MediaArtwork` falls back `bannerUrl -> hdCoverUrl -> posterUrl -> ProceduralArtwork`. |
| Detail: Reviews | Tenrai -> Jikan (`spoiler=true&preliminary=true`) | AniList GraphQL | AniList mode **never** falls back to MAL/Jikan reviews (avoids mixing communities). |
| Detail: Score Stats | Tenrai -> Jikan | AniList GraphQL | AniList mode **never** falls back to MAL/Jikan score stats. |
| Detail: Characters & VAs | Tenrai -> Jikan | AniList GraphQL | AniList falls back to Tenrai -> Jikan on failure if `malId` exists. |
| Detail: Trailers & Videos | AniList trailer -> Tenrai -> Jikan | AniList GraphQL | AniList falls back to Tenrai -> Jikan on failure if `malId` exists. |
| Detail: Theme Songs (OP/ED) | Tenrai -> Jikan | Tenrai -> Jikan (when `malId` exists) | Returns empty cleanly if no `malId`. |
| Genres directory & browse | Tenrai -> Jikan | AniList GraphQL | Auto-prefetches missing genre artwork with bounded concurrency. |
| Entity profiles (character, person, studio) | Tenrai -> Jikan | Tenrai -> Jikan (verified `malId` only) | Never pass AniList IDs to Jikan entity endpoints. |
| News feed & article reader | MAL News RSS + HTML (`MalNewsArticleParser`) | MAL News RSS + HTML | Jsoup parsing + `cache4k` TTL cache. |
| Dub availability badges | MyDubList JSON (`Joelis57/MyDubList`) | MyDubList JSON | 6h disk cache, O(1) lookup, configurable language/confidence. |
| App update check | GitHub Releases API (`quantavil/AniArc`) | GitHub Releases API | Verified SHA-256 digest when present. |

Tenrai (`https://api.tenrai.org/v1`) is primary for all `JikanApiClient` calls and fails over to Jikan (`https://api.jikan.moe/v4`) on timeout, network error, 5xx, 404, or 429 after retry. Both hosts use separate `TokenBucketRateLimiter` instances (monotonic `System.nanoTime()` clock) and a 15-minute `cache4k` TTL cache.

## Architecture & Data Flow

Feature-packaged UDF: `Room Flow -> Repository -> ViewModel (StateFlow<UiState>) -> Compose Screen`.

```mermaid
flowchart LR
    UI["Compose UI (feature/*)"] --> VM["ViewModels (StateFlow<UiState>)"]
    VM --> Repo["Repositories (Media / DetailExtras / News / Dub)"]
    Repo --> Room["Room v6 (aniarc.db + home_feed_cache)"]
    Repo --> Reg["TrackerRegistry"]
    Reg --> MAL["MAL API v2"]
    Reg --> AL["AniList GraphQL"]
    Repo --> Supp["ProviderRoutedDetailExtrasRepository"]
    Supp --> AL
    Supp --> Tenrai["Tenrai v1 (primary)"]
    Tenrai -. "timeout / 404 / 429 / 5xx" .-> Jikan["Jikan v4 (fallback)"]
    Repo --> RSS["MAL News RSS"]
    Repo --> Dub["MyDubList (6h cache)"]
    VM --> WM["WorkManager (SyncWorker retry)"]
```

```text
app/src/main/java/com/quantavil/aniarc/
├── core/
│   ├── common/         # runCatchingNonCancel, DateFormatters, ExternalLinks, TimeSources
│   ├── data/           # TrackerRegistry, SessionRecoveryManager, ProviderRoutedDetailExtrasRepository
│   ├── database/       # AppDatabase (Room 2.8.5, v6, MIGRATION_1_2..5_6), HomeFeedCacheStore, MediaRepositoryImpl, MediaSyncEngine, MediaMergePolicy, PreferencesRepositoryImpl
│   ├── designsystem/   # components/ (MediaArtwork, cards, MediaOmnibox, FullscreenImageViewer, badges), theme/ (dynamic, OLED, artwork schemes, shapes, type)
│   ├── di/             # CoreModules, TrackerModule, debug/release HttpLoggingInstaller
│   ├── domain/         # model/ (TrackerModels, DetailExtras, HomeSection, AnimeSeason), repository/ (TrackerServices, MediaRepository, PreferencesRepository), StatsCalculator
│   ├── network/        # anilist/, dub/, github/, jikan/ (Tenrai+Jikan), mal/, TokenBucketRateLimiter, RetryAfterParser
│   ├── security/       # TinkEncryptedTokenStore (AEAD + Android Keystore + DataStore)
│   └── sync/           # SyncWorker (drains active + inactive signed-in providers), AiringNotificationWorker
├── feature/            # auth/, detail/ (components/, tabs/), explore/, home/, library/, news/, settings/, stats/
├── navigation/         # AppRoutes (Navigation 3, persistent MainTabs), AppNavDisplay, AppDock
└── widget/             # ContinueTrackingWidget + IncrementProgressAction (Jetpack Glance)
```

## Non-Negotiable Rules

1. **Sync posture:** Online-first with live MAL/AniList sync and local Room caching. Write to Room first, push immediately, and enqueue `SyncWorker` only as retry fallback. Never call the app "offline-first" in user copy.
2. **Tracker-agnostic core:** ViewModels, UI, and Room entities must never import MAL or AniList DTOs. Route all tracker calls through `TrackerRegistry`.
3. **Provider scoping & deletes:** Every Room `SELECT` for Library, Home, Stats, and Widget must scope to `provider` (`(mediaKey, mediaType, provider)` keys in Room v6) and exclude `syncState = 'PENDING_DELETE'`. Hard-delete only after remote confirmation (`200`/`404` or AniList already-deleted). AniList deletes require `remoteEntryId`.
4. **Provider API rules:**
   - **MAL:** Follow `paging.next` until null; strict `YYYY-MM-DD` dates (`DateFormatters.STRICT_ISO_DATE`); omit blank optional fields on `PATCH`.
   - **AniList:** Implicit Grant OAuth only (`ANILIST_CLIENT_ID`), nullable `refreshToken`, `scoreRaw` (`0..100`) rendered via `ScoreFormat`, preserve `REPEATING` and `remoteEntryId`, `popularity = null` (AniList popularity is a count, not a rank). Never retry mutations on 5xx.
5. **Security & failure handling:** `observeHasTokens` emits `Boolean?` (`null` on transient read errors so sessions/local DBs are never wiped). Never log tokens, auth headers, `local.properties`, or client IDs. Use `runCatchingNonCancel` and `Timber.w`.
6. **UI & Compose hygiene:**
   - Follow [DESIGN.md](DESIGN.md) and M3 Expressive components; no hardcoded hex colors outside `core/designsystem/theme/` and drawable XMLs.
   - No `!!`, `GlobalScope`, `TODO()`, or deprecated APIs (use `BasicTextField(state = ...)` and `rememberBottomSheetState`).
   - Annotate every `*UiState` with `@Immutable`. Keep `pointerInput` keys stable. Avoid cross-feature imports.
   - Use `cache4k` for bounded TTL caches and `Jsoup` for HTML parsing.
   - Read initial preferences synchronously from `PreferencesRepository.currentPreferences`; use explicit loading skeletons and run heavy derivations on `Dispatchers.Default`.
   - Keep `testTag`s `detail_fab_plus_one`, `detail_fab_edit`, `editor_delete_btn`, and `editor_save_btn`.
7. **Key UI conventions:**
   - Library status order: `CURRENT`, `PLANNING`, `COMPLETED`, `PAUSED`, `DROPPED`, `All` (`null`). Default: `CURRENT`.
   - `MediaArtwork` accepts `fallbackImageUrls` so broken banners degrade cleanly to `hdCoverUrl` -> `posterUrl` -> `ProceduralArtwork`.
   - Detail collapses long **Reviews**, **Characters**, and **Theme Songs** lists behind `Show all X ...` pill `OutlinedButton`s, and strips duplicate leading `"N: "` numbers from theme song strings.
   - `DetailTabBar` stretches all 4 tabs across full width (scrollable below `360dp` or above `1.05x` font scale).
   - Home Feed exposes 24 reorderable/toggleable sections; `HomeHero` requires a non-blank AniList HD `bannerUrl` (TV/Movie only).
8. **Strings & tests:** Place strings in feature-scoped `strings_*.xml` files and prune unused entries. Name test files after the component/domain under test (never sprint/audit labels).
9. **Communication:** Keep replies concise, direct, and free of emojis. Verify versions in `gradle/libs.versions.toml` before stating them.
