# AniArc

Native Android Anime and Manga tracker built with Kotlin, Jetpack Compose, and Material 3 Expressive. MyAnimeList API v2 is the primary tracker with live sync and local Room caching, enriched with AniList artwork/airing schedules, Jikan v4 metadata, and MyDubList dub availability.

## Features

- **Live MyAnimeList Sync:** OAuth2 PKCE login via Android Custom Tabs with Tink AEAD-encrypted token storage, immediate `PATCH`/`DELETE` updates backed by Room caching, and WorkManager retry fallback when a request fails.
- **Home:** Full-bleed seasonal hero carousel with AniList banners, Continue Watching/Reading rail with inline `+1` controls, Airing This Week countdowns, and seasonal/popular rails.
- **Library:** Anime and Manga segmented switcher, status tabs ordered `Watching`/`Reading` first and `All` last, live local search, single-pass O(N) filtering (score/year range sliders, formats, genres, sort order), Grid and Compact List modes with flat progress bars, dub/sub badges, and inline `+1` actions in both views.
- **Explore:** Debounced MAL search cross-checked against your library (`In List` status badges), rankings, and a seasonal anime chart.
- **Rich Detail View:** Collapsing parallax banner, per-title dynamic accent tint (from AniList `coverImage.color`), dub/sub status pill (`SUB + DUB`, `PARTIAL DUB`, `SUB`), quick title language switcher with live previews, sticky floating action bar, full Entry Editor sheet, and four tabs:
  - **Overview:** Synopsis, genres, creators, metadata, relations, and recommendations.
  - **Reviews:** Community reviews via Jikan v4 with spoiler masks, tags, expandable text, helpful counts, and `View on MAL` links.
  - **Characters:** Characters and paired Japanese/English voice actors.
  - **Stats & Media:** Interactive 1–10 score distribution chart, status counts, trailers/music videos, OP/ED theme songs, and external/streaming links.
- **Stats:** Local KPIs, status breakdown bar, interactive Jetpack Compose Canvas score histogram, and top genres.
- **Settings:** System/Light/Dark themes, Material You dynamic color, True OLED black mode, per-title detail accent toggle, preferred title language with live preview (`English`, `Romaji`, `Native`), Dub/Sub badge configuration (visibility, language, confidence threshold), airing episode notifications, JSON backup/restore via Storage Access Framework, and GitHub Releases update checks.
- **Home-Screen Widget:** Jetpack Glance widget (`2x2` / `4x2`) with working `+1` progress actions.
- **Demo Mode:** Built-in seeded fixture catalog (`FakeTrackerRepository` + `FakeDetailExtras`) for exploring and testing without a MAL Client ID.

## Tech Stack

| Layer | Library / Version |
| --- | --- |
| Language & Build | Kotlin `2.4.21`, AGP `9.5.3`, KSP `2.3.16`, `minSdk 26`, `targetSdk 37` |
| UI & Motion | Jetpack Compose BOM `2026.12.00`, Material 3 Expressive `1.5.0`, `material3-adaptive 1.3.0` |
| Navigation | Jetpack Navigation 3 `1.2.2`, `lifecycle-viewmodel-navigation3` |
| DI | Hilt `2.61`, `androidx.hilt 1.4.0` |
| Networking | Ktor Client `3.6.3` (OkHttp engine), `kotlinx.serialization 1.13.0` |
| Images | Coil 3 `3.7.0` (`coil-compose`, `coil-network-ktor3`) |
| Persistence & Crypto | Room `2.8.5`, DataStore `1.3.0`, Google Tink `1.24.0` |
| Background & Widget | WorkManager `2.12.0`, Jetpack Glance `1.2.0` |

See [gradle/libs.versions.toml](gradle/libs.versions.toml) for the exact version catalog.

## External Data Sources

- **MyAnimeList API v2** — user lists, search, rankings, seasonal charts, and mutations.
- **AniList GraphQL** — batched `idMal_in` enrichment for 16:9 banners, high-res covers, accent colors, and next airing episode countdowns (rate-limited with TTL caching).
- **Jikan API v4** — reviews, characters and voice actors, score statistics, promotional videos, OP/ED theme songs, and external links (rate-limited with 15-minute in-memory TTL cache and HTTP 429 retry).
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
3. Build and test:
   ```bash
   ./gradlew testDebugUnitTest --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ./gradlew assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ./gradlew lintDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
   ```

The debug APK installs under `com.quantavil.aniarc.debug`. Release builds enable R8 optimization and resource shrinking using `app/src/release/keepRules/aniarc.keep`.

## Contributing / AI Agents

See [AGENTS.md](AGENTS.md) for architecture boundaries, build commands, and coding rules.

## License

AniArc is free software licensed under the [GNU General Public License v3.0](LICENSE) (GPL-3.0-or-later).
