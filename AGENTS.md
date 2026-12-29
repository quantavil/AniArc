# AGENTS.md

Guidelines for coding agents working in AniArc (`com.quantavil.aniarc`).

## Scope & Boundaries

- Single-module Android app (`:app`) using Kotlin, Jetpack Compose, and Material 3 Expressive.
- Do not modify files outside this repository.
- Never read, print, log, or commit `local.properties`, raw `MAL_CLIENT_ID` values, keystores, or OAuth tokens.
- Keep `libs.versions.toml` as the single source of truth for dependency versions. Do not add unrequested dependencies.
- Do not commit or push unless explicitly requested.
- License: GNU General Public License v3.0 (`LICENSE`).

## Build & Verification Commands

On low-memory machines, run Gradle with the daemon disabled and a bounded heap, and avoid parallel Gradle invocations:

```bash
# Unit tests
./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Debug APK
./gradlew assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Lint
./gradlew lintDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Release APK (R8 optimization + resource shrinking)
./gradlew assembleRelease --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
```

Required local secret for live MAL auth (gitignored):

```properties
MAL_CLIENT_ID=<your-myanimelist-client-id>
```

Without `MAL_CLIENT_ID`, the app still builds and supports Demo Mode via `FakeTrackerRepository` and `FakeDetailExtras`.

## Architecture

Feature-packaged Unidirectional Data Flow (UDF): `Room Flow -> Repository -> ViewModel (StateFlow<UiState>) -> Compose Screen`.

```text
app/src/main/java/com/quantavil/aniarc/
├── core/
│   ├── database/          # Room 2.8.5 AppDatabase, DAOs, entities, MediaRepositoryImpl, PreferencesRepositoryImpl
│   ├── designsystem/
│   │   ├── components/    # Reusable M3 Expressive cards, carousel, badges, sliders, shimmer
│   │   └── theme/         # Dynamic color, OLED dark scheme, artwork schemes, shapes, typography
│   ├── di/                # Hilt bindings (CoreModules)
│   ├── domain/
│   │   ├── fake/          # SeedFixtures, FakeTrackerRepository, FakeDetailExtras
│   │   ├── model/         # Tracker-agnostic models, AnimeSeason, DetailExtras
│   │   └── repository/    # TrackerRepository, MediaRepository, PreferencesRepository
│   ├── network/
│   │   ├── anilist/       # AniList GraphQL enrichment (idMal_in batching) + TokenBucketRateLimiter
│   │   ├── dub/           # MyDubList JSON client (6h disk cache, O(1) lookup)
│   │   ├── github/        # GitHub Releases update checker
│   │   ├── jikan/         # Jikan v4 client (reviews, characters/VAs, stats, videos, themes, links)
│   │   └── mal/           # MAL API v2 OAuth2 PKCE (plain), DTOs, mappers, MalTrackerRepository
│   ├── security/          # Tink AEAD + DataStore encrypted token storage
│   └── sync/              # WorkManager retry sync & airing notification workers
├── feature/
│   ├── auth/              # Custom Tabs OAuth2 login, callback activity, demo entry
│   ├── detail/            # Tabbed detail view (Overview, Reviews, Characters, Stats & Media), entry editor
│   ├── explore/           # Debounced search, rankings, seasonal chart
│   ├── home/              # Hero carousel, continue tracking, airing rail, seasonal/popular rails
│   ├── library/           # Watching/Reading first, All last; grid (+ inline +1) & list modes; SinglePassFilter
│   ├── settings/          # Appearance, title language, dub/sub badges, backup/restore, updater
│   └── stats/             # Local KPIs, score histogram canvas, status & genre breakdowns
├── navigation/            # AppRoutes (Navigation 3), AppNavDisplay, AppDock
└── widget/                # Jetpack Glance home-screen widget + EntryPointAccessors action callback
```

## Non-Negotiable Engineering Rules

1. **Sync posture:** AniArc is online-first with live MyAnimeList sync and local Room caching. Direct mutations write to Room immediately, push to `TrackerRepository` right away, and enqueue WorkManager (`SyncWorker`) only as retry fallback on failure. Never describe the app as "offline-first" in user-facing copy.
2. **Tracker-agnostic core:** ViewModels, UI components, and Room entities must not import MAL DTOs. Keep provider-specific mapping inside `core/network/`.
3. **Delete visibility:** Room `SELECT` queries for Library, Home, Stats, and Widget must exclude `syncState = 'PENDING_DELETE'`. Hard-delete only after the remote API confirms deletion (`200`/`404`).
4. **MAL API rules:** Follow `paging.next` until null during full list sync; format `start_date`/`finish_date` strictly as `YYYY-MM-DD`; omit null/blank optional fields on `PATCH`.
5. **Material 3 Expressive first:** Prefer M3 Expressive components and theme tokens before writing custom equivalents. Do not hardcode hex colors outside `core/designsystem/theme/` and drawable XMLs. Use flat `LinearProgressIndicator` (not wavy/squiggly indicators) on media cards.
6. **Code hygiene:**
   - No `!!` force-unwraps.
   - No `GlobalScope`.
   - No `TODO()` stubs in merged code.
   - Annotate every `UiState` class with `@Immutable`.
   - Prefer `rememberBottomSheetState` over deprecated `rememberModalBottomSheetState`.
   - Use `rememberViewModelStoreNavEntryDecorator()` with Navigation 3 so stacked `Detail` destinations keep isolated ViewModels.
   - In Jetpack Glance `ActionCallback`, resolve dependencies via `EntryPointAccessors.fromApplication(...)`.
   - Keep `pointerInput` keys stable in gesture surfaces (e.g., `AppDock`) and read changing state via `rememberUpdatedState`.
7. **Library conventions:**
   - Status tab order: `CURRENT`, `PLANNING`, `COMPLETED`, `PAUSED`, `DROPPED`, `null` (`All` last).
   - Default Library status filter is `ListStatus.CURRENT`.
   - Both grid and list cards expose inline `+1` progress actions.
8. **Resources:** Keep strings in the feature-scoped files (`strings_auth.xml`, `strings_detail.xml`, `strings_explore.xml`, `strings_library.xml`, `strings_settings.xml`, `strings_stats.xml`, `strings.xml`) and prune unused entries.
9. **Communication:** Keep responses concise, direct, and free of emojis. Verify APIs and versions in `gradle/libs.versions.toml` instead of assuming.
