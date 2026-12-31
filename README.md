# AniArc

Native Android Anime and Manga tracker built with Kotlin, Jetpack Compose, and Material 3 Expressive. MyAnimeList API v2 is the primary tracker with live sync and local Room caching, enriched with AniList artwork and airing schedules, Tenrai/Jikan v4 supplemental metadata, and MyDubList dub availability.

## Features

- **Live MyAnimeList Sync:** OAuth2 PKCE login via Android Custom Tabs with Tink AEAD-encrypted token storage, immediate `PATCH`/`DELETE` updates backed by Room caching, and WorkManager retry fallback when a request fails.
- **Customizable Home Feed:** Full-bleed seasonal hero carousel with direct YouTube trailer handoff, native MAL News rail, This Season, **Can't decide? & Short on time?** decision helpers (OpenStream-inspired interactive card deck picker and local runtime matcher), Airing This Week (global countdown rail), Suggested for You (`GET /v2/anime/suggestions`), Upcoming Anime, plus 17 Anime & Manga ranking rails (Top TV/Movies/OVAs/ONAs/Specials, Popular, Most Favorited, Top Manga/One-shots/Doujinshi/Light Novels/Novels/Manhwa/Manhua). Toggle and reorder all 24 sections via far-left drag handles or long-press in **Settings > Home Feed** (extra sections lazy-fetch when enabled).
- **Library:** Omnibox search bar with inline `Anime | Manga` pill toggle (auto-hides while typing, Back exits search), solid semantic status-colored tabs ordered `Watching`/`Reading` first and `All` last, single-pass O(N) filtering in a flat hairline-separated Filter & Sort sheet (2-column sort grid, score/year range sliders, compact format/genre chips), `3-Col` / `2-Col` Grid mode with Fill-Meter bottom pill (`− | 9/12 | +`), color-coded My Rating badges (`9–10` green, `7–8` blue, `5–6` amber, `1–4` red) at top-right by default, customizable badge visibility and corners in **Settings > Library Cards** with live preview, and List mode with prominent MAL + personal score pills, vertical `-`/`+` pill (chapters/episodes & manga volumes), dub/sub badges, flat progress bars, and optimistic instant switching.
- **Explore, Rankings, Genres & Seasonal Chart:** Library-style `MediaOmnibox` search bar (inline `Anime | Manga` toggle that auto-hides while focused/typing), dual `Seasonal` + `Rankings` launch cards, asymmetric `1.25 : 1` Bento genre wall, dotless expressive **All Genres** directory cards with tinted artwork schemes and mapped category icons, focused recent searches dropdown, segmented-list search results cross-checked against your library, 3-column seasonal anime chart, and unified banner-fade cards across Rankings (`#1` spotlight + compact Shrikhand cut-out `#2+` numerals) and Genre browse lists with `+ Add` / status pills across 10 Anime categories (incl. Jikan-backed Top ONAs) and 10 Manga categories (incl. Top Light Novels) with compact member counts.
- **Native News Reader:** Built-in MAL News article reader parsed cleanly from RSS/HTML with structured article formatting, a single external MAL link action, and in-app navigation for linked anime, manga, people, studios, magazines, and characters via Tenrai/Jikan.
- **Rich Continuous-Scroll Detail View:** Tall `56%` parallax hero with per-title dynamic accent tint (from AniList `coverImage.color`), clickable studio in the hero facts line (opens in-app producer profile; replaces member count), dub/sub status pill, hero-row title language switcher (`EN`/`Romaji`/`JP`), unified single-row action bar (`[− | + Ep X · Y/Z]` + Edit when in library, `[+ Start Watching]` + Plan when not), full-width sticky 4-tab anchor bar with scroll-spy, 4-up open hairline stat strip with compact spec rows and **Trailer & Preview** (single 16:9 trailer banner or multi-video carousel with category pills and copy-link button), redesigned Entry Editor sheet (melted banner header, dotless solid semantic status pills, Fill-Meter progress pill with tap-to-edit count, sleek rating slider with descriptor word, inline `Start`/`Finish` date cards, compact rewatch stepper, expanded notes, and trash button beside `Save`), and auto-loading Reviews, Characters & Voice Actors, and Stats & Media (score distribution, OP/ED themes, external/streaming links).
- **Stats:** DailyAL-inspired 2x2 KPI bento grid, Status Breakdown (`Count | Days` toggle for Anime), interactive Canvas Score Distribution histogram, "You vs MAL" Taste Insights, interactive **Genres Radar Chart**, **Formats Donut Chart**, chronological **Release Eras Timeline Chart** with mean-score trend, and ranked Studios/Authors bars — backed by instant loading skeletons and persistent tab state.
- **Settings:** Cleanly grouped Appearance (System/Light/Dark, Material You, OLED black disabled in Light mode, per-title accent), Content & Feed (Home Feed drag-reorder screen, Library Cards live-preview screen for `3/2` grid columns and badge visibility/corner positions, title language, collapsible dub/sub badge options), Tracking & Alerts, Data & Backup (JSON SAF export/restore), and About / GitHub Releases update checks.
- **Home-Screen Widget:** Jetpack Glance widget (`2x2` / `4x2`) with working `+1` progress actions.
- **Demo Mode:** Built-in seeded fixture catalog (`FakeTrackerRepository` + `FakeDetailExtras`) for exploring and testing without a MAL Client ID.

## Tech Stack

| Layer | Library / Version |
| --- | --- |
| Language & Build | Kotlin `2.4.21`, AGP `9.5.3`, KSP `2.3.16`, `minSdk 26`, `targetSdk 37` |
| UI & Motion | Jetpack Compose BOM `2026.12.00`, Material 3 Expressive `1.5.0`, `material3-adaptive 1.3.0`, `reorderable 3.1.0` |
| Navigation | Jetpack Navigation 3 `1.2.2`, `lifecycle-viewmodel-navigation3` |
| DI | Hilt `2.61`, `androidx.hilt 1.4.0` |
| Networking & Parsing | Ktor Client `3.6.3` (OkHttp engine), `kotlinx.serialization 1.13.0`, Jsoup `1.24.1`, cache4k `0.14.0` |
| Images | Coil 3 `3.7.0` (`coil-compose`, `coil-network-ktor3`) |
| Persistence & Crypto | Room `2.8.5`, DataStore `1.3.0`, Google Tink `1.24.0` |
| Background & Widget | WorkManager `2.12.0`, Jetpack Glance `1.2.0` |
| Diagnostics & QA | Timber `5.0.1`, LeakCanary `2.14` (debug), Turbine `1.2.1` (test), Slack Compose Lint `1.6.1`, Compose Preview Screenshot Testing |

See [gradle/libs.versions.toml](gradle/libs.versions.toml) for the exact version catalog.

## External Data Sources

- **MyAnimeList API v2** — user lists, suggestions, search, rankings, seasonal charts, member counts, and mutations.
- **MyAnimeList News RSS** — native article feed and in-app HTML reader.
- **AniList GraphQL** — batched `idMal_in` enrichment for 16:9 banners, high-res covers, accent colors, and next airing episode countdowns (rate-limited with TTL caching).
- **Tenrai / Jikan API v4** — Tenrai primary with automatic Jikan v4 failover for reviews, characters and voice actors, score statistics, promotional videos, OP/ED theme songs, external links, and Top ONAs (rate-limited with 15-minute TTL cache and `Retry-After` 429 retry clamped to 5s).
- **MyDubList** — dub availability index (`Joelis57/MyDubList`) with 6-hour disk caching and configurable language/confidence thresholds.

## Setup & Build

1. Register an Android app at [MyAnimeList API Config](https://myanimelist.net/apiconfig) with redirect URI:
   ```text
   aniarc://auth/callback
   ```
2. Add your Client ID to `local.properties` (gitignored) or export `MAL_CLIENT_ID` in your environment:
   ```properties
   MAL_CLIENT_ID=your_client_id_here
   ```
3. Build, test, screenshot-sync, and lint:
   ```bash
   ./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ./gradlew assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ./gradlew :app:updateDebugScreenshotTestDefaultTestSuite --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ./gradlew lintDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ```

The debug APK installs under `com.quantavil.aniarc.debug`. Release builds enable R8 optimization and resource shrinking using `app/src/release/keepRules/aniarc.keep`.

## Documentation

- [DESIGN.md](DESIGN.md) — Material 3 Expressive visual system, card anatomy, rating placement, motion, and anti-patterns.
- [AGENTS.md](AGENTS.md) — architecture boundaries, build commands, and engineering rules.

## License

AniArc is free software licensed under the [GNU General Public License v3.0](LICENSE) (GPL-3.0-or-later).
