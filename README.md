<div align="center">

<img src="docs/logo.svg" alt="AniArc logo" width="96" height="96" />

# AniArc

**A fast, expressive Android companion for tracking your Anime & Manga on MyAnimeList.**

Built with Jetpack Compose and Material 3 Expressive. Live MyAnimeList sync, rich artwork, airing countdowns, custom stats, and zero clutter.

<p>
  <img alt="Release" src="https://img.shields.io/badge/release-v1.0.0-6750A4?style=flat-square" />
  <img alt="Android" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" />
  <img alt="License" src="https://img.shields.io/badge/License-GPLv3-blue?style=flat-square" />
</p>

</div>

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/home.png" alt="Home screen" width="19%" />
  <img src="docs/screenshots/library.png" alt="Library grid" width="19%" />
  <img src="docs/screenshots/explore.png" alt="Explore bento wall" width="19%" />
  <img src="docs/screenshots/detail.png" alt="Anime detail screen" width="19%" />
  <img src="docs/screenshots/stats.png" alt="Stats screen" width="19%" />
</p>

---

## Why AniArc?

- **Live MyAnimeList Sync:** Sign in securely through MyAnimeList OAuth2. Updates save immediately and retry automatically in the background if your connection drops.
- **Your Home Feed, Your Way:** Full-bleed seasonal hero carousel, airing countdowns, news, recommendations, and 17+ Anime & Manga ranking rails. Toggle and drag-reorder all 24 sections in **Settings > Home Feed**.
- **Can't Decide? & Short on Time?:** Built-in pickers that shuffle a card deck from your list or match what fits the minutes you have free.
- **Fast, Customizable Library:** Switch between `3-Col` Grid, `2-Col` Grid, and List views with instant `- / +` episode, chapter, and volume steppers, color-coded personal ratings, dub badges, and single-pass filtering.
- **Explore, Rankings & Genres:** Search Anime & Manga, browse seasonal charts, jump into 20 ranking categories, and explore expressive color-coded Genre walls with melting artwork hero banners and **Popular / Top Rated / Newest** sorting.
- **Rich Detail Pages:** Dynamic per-title accent colors, clickable studio profiles, fullscreen zoomable gallery viewer, **Trailers & Songs** (with OP/ED themes and YouTube handoff), **Reviews** (including ongoing/preliminary reviews), **Characters & Voice Cast**, and **Score Stats**.
- **Native News Reader:** Clean, distraction-free MAL News reader with in-app pages for linked anime, manga, characters, people, and studios.
- **Personal Stats:** KPI summary cards, Watching/Reading breakdowns (`Count` or `Days`), interactive score histogram, "You vs MAL" taste insights, Genres radar, Formats donut, release era timeline, and top studios/authors.
- **Home-Screen Widget:** Track your current shows and tap `+1` right from your launcher.
- **Themes & Demo Mode:** System / Light / Dark / OLED black themes, Material You dynamic colors, JSON backup & restore, and a built-in Demo Mode to try the app before signing in.

---

## Download & Install

1. Open the [**Releases**](https://github.com/quantavil/AniArc/releases) page on GitHub.
2. Download the latest signed `app-release.apk` (`v1.0.0`).
3. Tap the APK to install on **Android 8.0 (Oreo) or newer**.
4. Sign in with your MyAnimeList account, or tap **Try Demo Mode** to explore immediately.

---

## Privacy & Data

- Your MyAnimeList credentials stay encrypted on your device using Android Keystore-backed Tink encryption.
- AniArc connects directly to MyAnimeList, AniList, Tenrai/Jikan, and MyDubList for live sync, artwork, and metadata. No accounts, ads, or analytics trackers are built into the app.
- Export or restore your local preferences and library backup anytime via **Settings**.

---

## For Developers

Technical documentation, architecture boundaries, build commands, and release signing setup live in:

- [AGENTS.md](AGENTS.md): architecture, tech stack, external APIs, build & signing commands, and engineering rules
- [DESIGN.md](DESIGN.md): Material 3 Expressive visual system, layout anatomy, and motion guidelines

---

## License

AniArc is free software licensed under the [GNU General Public License v3.0](LICENSE) (`GPL-3.0-or-later`).
