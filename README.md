<div align="center">

<img src="docs/assets/icon.png" width="128" alt="AniArc app icon">

# AniArc

**Anime and manga tracking on MyAnimeList and AniList, built for Android.**

Browse what's airing and upcoming, explore rankings and genres with no account required,
and sync your list live with dynamic artwork, countdowns, and personal stats.

[![Latest release](https://img.shields.io/github/v/release/quantavil/AniArc?color=6366F1&label=release)](https://github.com/quantavil/AniArc/releases/latest)
[![License: GPLv3](https://img.shields.io/badge/license-GPLv3-1B1733)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)

[**Download the latest APK**](https://github.com/quantavil/AniArc/releases/latest)

</div>

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.webp" width="180" alt="Home"><br><sub>Home</sub></td>
    <td align="center"><img src="docs/screenshots/library.webp" width="180" alt="Library"><br><sub>Library</sub></td>
    <td align="center"><img src="docs/screenshots/explore.webp" width="180" alt="Explore"><br><sub>Explore</sub></td>
    <td align="center"><img src="docs/screenshots/detail.webp" width="180" alt="Title detail"><br><sub>Title detail</sub></td>
    <td align="center"><img src="docs/screenshots/stats.webp" width="180" alt="Stats"><br><sub>Stats</sub></td>
  </tr>
</table>

## Features

**Discover**
- A Home screen with a full-bleed hero carousel blending **Top Airing** and **Top Upcoming** anime, airing countdowns, news, recommendations, and 17+ Anime & Manga ranking rails
- Toggle and drag-reorder all 24 Home sections in **Settings > Home Feed**
- "Can't decide?" and "Short on time?" pickers that shuffle a card deck or match what fits the minutes you have
- Browse **Home**, **Explore**, **Rankings**, **Seasonal Charts**, **Genres**, **Detail pages**, and **News** right away in **Guest mode** (with the build's `MAL_CLIENT_ID` configured); tap **Skip for now** on launch

**Track**
- Dual tracker support for **MyAnimeList** (OAuth2 PKCE) and **AniList** (Implicit Grant OAuth) with encrypted on-device tokens via Android Keystore-backed Tink
- Independent connect/disconnect and an active tracker switcher in **Settings > Connected Trackers**
- Support for all 5 AniList score display formats (`100-Point`, `10-Point Decimal`, `10-Point`, `5-Star`, `3-Point Smiley`) plus `anilist.co` and `myanimelist.net` deep links
- Online-first optimistic updates that save immediately and retry in the background with WorkManager when your connection drops
- Switch between **3-Col Grid**, **2-Col Grid**, and **List** views with instant `- / +` episode, chapter, and volume steppers
- Color-coded personal ratings, MAL score badges, and configurable dub availability badges
- A **Continue tracking** home-screen widget with one-tap `+1` progress updates

**Explore**
- Instant Anime & Manga search, seasonal charts, and 20 ranking categories (including Top ONAs via Tenrai / Jikan)
- Expressive color-coded Genre walls covering **Genres**, **Themes**, **Demographics**, and **Explicit** categories, with automatic artwork prefetching and **Popular / Top Rated / Newest** sorting
- Rich title pages with per-title accent colors, clickable studio profiles, zoomable gallery viewer, **Trailers & Songs** (collapsible OP/ED themes with YouTube handoff), **Reviews** (collapsible, including preliminary/ongoing reviews and inline AniList images), **Characters & Voice Cast**, and **Score Stats**
- Distraction-free native MAL News reader with in-app entity pages for anime, manga, characters, people, and studios

**Stats & Feel**
- KPI summary cards, Watching/Reading breakdowns (`Count` or `Days`), interactive score histogram, "You vs MAL" taste insights, Genres radar, Formats donut, release era timeline, and top studios/authors
- JSON backup and restore for your preferences and cached library (imports stay local until you edit an entry and do not push over your live tracker list)
- Material 3 Expressive design with System / Light / Dark / OLED black themes and dynamic wallpaper colors on Android 12+
- Adaptive + legacy PNG launcher icons ready for modern launchers and app stores like **Orion Store**

## How data works

AniArc connects directly to public and authenticated APIs with no ads, AniArc accounts, or analytics trackers:

- **MyAnimeList API v2** for live list sync, mutations, suggestions, search, rankings, and seasonal charts (public catalog calls use `X-MAL-CLIENT-ID` in Guest mode)
- **AniList GraphQL** for optional live list tracking, plus batched 16:9 banners, high-res covers, accent colors, and next airing episode countdowns
- **Tenrai / Jikan API v4** for reviews, characters and voice cast, score stats, trailers, theme songs, Top ONAs, genres, and entity profiles (with automatic failover from Tenrai to Jikan)
- **MyAnimeList News RSS** for native news reading
- **MyDubList** for English/multi-language dub availability badges

## Build from source

You need Android Studio (or JDK 17 and the Android SDK) and a free [MyAnimeList API Client ID](https://myanimelist.net/apiconfig) with redirect URI `aniarc://auth/callback`. Optionally, create an [AniList API client](https://anilist.co/settings/developer) with redirect URI `aniarc://auth/anilist` to enable AniList tracking (Implicit Grant: no client secret is needed or should be placed in the app).

```bash
git clone https://github.com/quantavil/AniArc.git
cd AniArc
git config core.hooksPath .githooks
echo "MAL_CLIENT_ID=your_client_id_here" >> local.properties
# Optional: enable AniList tracking
echo "ANILIST_CLIENT_ID=your_anilist_client_id_here" >> local.properties
./gradlew assembleDebug
```

Without a Client ID, the app still builds and supports News and Genres browsing via MAL News RSS and Tenrai/Jikan; MAL catalog search, rankings, seasonal charts, and list sync require `MAL_CLIENT_ID`, and AniList sign-in requires `ANILIST_CLIENT_ID`.

## Privacy & limitations

- **Local-only data:** Your library, search history, and preferences are stored on-device in Room and DataStore. OAuth tokens are encrypted with Tink using an Android Keystore-backed master key. Nothing is sent to an AniArc server; there is no AniArc account, analytics, or advertising SDK. See [PRIVACY.md](PRIVACY.md) for the full data-flow summary.
- **Guest mode requires a configured Client ID:** Public MyAnimeList catalog calls use `X-MAL-CLIENT-ID`, so a source build without `MAL_CLIENT_ID` only supports News, Genres, and supplemental Jikan/Tenrai content.
- **No live sync in Guest mode:** Sign in to MyAnimeList or AniList to sync list changes. Imported backups remain local (`SYNCED`) and are never pushed automatically.

## Tech stack

| Area | What's used |
| --- | --- |
| UI & Motion | Jetpack Compose, Material 3 Expressive (`1.5.0`), Navigation 3, Telephoto, `reorderable` |
| Language & Build | Kotlin `2.4.21`, AGP `9.5.3`, KSP `2.3.16`, Gradle version catalog |
| Architecture | Single-module UDF (`Room Flow -> Repository -> StateFlow -> Compose`), Hilt, online-first live sync |
| Networking & Cache | Ktor Client `3.6.3` (OkHttp), `kotlinx.serialization`, Jsoup, `cache4k`, Coil 3 |
| Storage & Security | Room `2.8.5` (v6 multi-tracker schema with `MIGRATION_5_6`, persisted detail cache, and `home_feed_cache`), DataStore, Google Tink AEAD (Android Keystore) |
| Background & Widget | WorkManager `2.12.0`, Jetpack Glance `1.2.0` |

Architecture notes, signing setup, and engineering rules live in [AGENTS.md](AGENTS.md) and [DESIGN.md](DESIGN.md).

## License

AniArc is free software licensed under the [GNU General Public License v3.0](LICENSE) (`GPL-3.0-only`).

## Acknowledgments

- [MyAnimeList](https://myanimelist.net/) for tracking APIs and news
- [AniList](https://anilist.co/) for banners, accent colors, and airing schedules
- [Tenrai](https://api.tenrai.org/) and [Jikan](https://jikan.moe/) for supplemental metadata
- [MyDubList](https://github.com/Joelis57/MyDubList) for dub availability data
- [Material 3 Expressive](https://m3.material.io/) for the design system
