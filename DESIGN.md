# DESIGN.md

Material 3 Expressive design system and visual rules for AniArc (`com.quantavil.aniarc`).

## Core Philosophy

- **Artwork first, clutter last:** Posters and banners carry the screen. Metadata sits cleanly in reserved slots with high contrast scrims — never stacked into chaotic sticker walls.
- **Native Android feel:** Prefer Material 3 Expressive components (`MaterialExpressiveTheme`, `MotionScheme.expressive()`, `ListItemDefaults.segmentedShapes`, `ButtonDefaults.shapes()`, `FilledTonalButton`) before custom primitives.
- **Read-only Home vs actionable Library:** Home is for discovery (zero `+1` mutation buttons or progress bars). Library is for tracking (inline `+1`, flat status progress bars, personal + community ratings).

## Color & Surfaces

- **No hardcoded hex colors** outside `app/src/main/java/com/quantavil/aniarc/core/designsystem/theme/` and drawable XMLs.
- **Dark-first with Dynamic Color:** Supports System, Dark, and Light themes, Android 12+ Material You dynamic color, and **True OLED Black** (`OledBackground = #000000`, tonal dark containers preserved). OLED Black is disabled with an explanatory hint when Light mode is active.
- **Per-title Detail Accent:** Uses AniList `coverImage.color` blended safely into the active Material color scheme via `withDetailAccent(...)` (toggleable in Settings).
- **Status Semantic Colors (WCAG AA):**
  - Dark surfaces use vibrant tones (`StatusCurrentColor`, `StatusPlanningColor`, `StatusCompletedColor`, `StatusPausedColor`, `StatusDroppedColor`).
  - Light surfaces use deepened AA-compliant variants (`Status*LightColor`, >= 4.5:1 contrast on light cards).
  - Resolve exclusively through `statusColor(status)`.

## Typography & Numerals

- Variable sans font family `AniArcSans` (width `100`) and `AniArcSansWide` (width `116` for display/headlines).
- Always apply `.tabular()` (`fontFeatureSettings = "tnum"`) to ratings, member counts, episode/chapter progress, years, countdowns, and rank numbers so digits never jitter during updates.

## Shapes & Motion

- Base `AniArcShapes`: `extraSmall 8.dp`, `small 12.dp`, `medium 20.dp`, `large 28.dp`, `extraLarge 36.dp`.
- `AniArcShapeTokens`: `HeroCard 36.dp`, `PosterCard 22.dp`, `BottomSheet top 28.dp`, `Chip 12.dp`, `Pill 50%`.
- Interactive poster cards soften corners on press (`18.dp -> 26.dp`, or `16.dp -> 24.dp` on discovery rails) with `ExpressiveMotion.spatialSpec()` and subtle `pressScale`.
- Segmented lists (Settings, Home Feed Reorder, Explore Results, Rankings, Library List) use `ListItemDefaults.segmentedShapes(index, count)` separated by `ListItemDefaults.SegmentedGap`.
- Reorderable rows place a 6-dot `DragIndicator` handle on the far left end, elevate cleanly inside `graphicsLayer` (`shadowElevation`, `1.02f` scale) without animated color flicker, and keep optimistic pending-order/disabled guards so toggles and drops never bounce back against stale DataStore emissions.

## Card Anatomy & Rating Placement

Every anime/manga card uses the shared badge components (`ScoreBadge`, `UserScoreBadge`, `StatusBadge`, `AiringCountdownPill`) — never inline duplicated pills or raw `String.format` calls.

| Card Surface | Top-Left | Top-Right | Bottom Overlay | Below Card |
| --- | --- | --- | --- | --- |
| **Discovery Poster** (`MediaPosterCard`, Home / Seasonal / Recommendations) | `ScoreBadge` (MAL `meanScore`, when `> 0`) | Quiet `libraryStatusDot` (if in library) | None | Title (max 2 lines) + compact `format · year` |
| **Library Grid Poster** (`LibraryPosterGridCard`) | `ScoreBadge` (MAL `meanScore`, when `> 0`) | `UserScoreBadge` (user score `1–10`, when rated) | `DUB` / `DUB~` pill + `PendingSyncDot` above flat `3.dp` progress bar | Title (2 lines) + AniDash-style bottom stepper (`-  9/12  +`, check icon when completed) |
| **Library List Row** (`LibrarySegmentedListRow`) | `PendingSyncDot` on thumb | — | — | Title, prominent `ScoreBadge` + `UserScoreBadge` pills + `Format · Year`, status/progress/dub chips, flat `LinearProgressIndicator`, vertical `-`/`+` pill (chapters/episodes & manga volumes) |
| **Airing Landscape** (`LandscapeBannerCard`) | `ScoreBadge` (MAL `meanScore`) | `AiringCountdownPill` (`Ep 15 • 3h 24m`) | Title + `format · members` | — |
| **Relation Card** (`OverviewTab`) | `ScoreBadge` (MAL `meanScore`, when `> 0`) | — | Relation pill + type + title | — |
| **Rankings Row** (`RankedMediaRow`) | `#rank` tonal pill | `In List` status badge or `Add` tonal pill | — | Title, `format • year • units`, `★ score` + compact `members` (`1.2M`) |

- **Progress bars on media cards must always be flat** (`LinearProgressIndicator` with `StrokeCap.Butt`, `gapSize = 0.dp`, `drawStopIndicator = {}`), never wavy/squiggly.
- Omit `ScoreBadge` cleanly when `meanScore == null || meanScore <= 0f` (e.g., unreleased upcoming anime).
- Library status filter tabs use subtle semantic `statusColor(status)` tints when selected so `Watching`, `Plan to Watch`, `Completed`, `On Hold`, and `Dropped` are scannable at a glance.

## Detail Screen & Entry Editor

- **Hero:** Tall (`56%`) parallax banner with no hero progress bar. Place `TitleLanguagePill` (`EN`/`Romaji`/`JP`) inside the hero pills row; the top-right corner holds only the overflow menu (`⋮`).
- **Action Bar (in library):** Single-row hairline-divided split primary pill `[− | + Ep X · Y/Z]` paired with a circular `52.dp` pencil Edit button (`Share` lives in the `⋮` overflow menu).
- **Overview Body:** Open 4-up hairline stat strip (`Rank`, `Popular`, `Members`, `Per Ep`/`Volumes`) followed by compact hairline spec rows and a 16:9 featured trailer banner card.
- **Entry Editor Sheet:**
  - **Header:** Melted 16:9 banner (`136.dp`, falling back to poster/procedural art) fading directly into `surfaceContainerLow`, with overlay drag handle, close button, title, and semantic progress subtitle.
  - **Status:** Single-row horizontally scrollable soft-tinted pills resolved via `statusColor(status)` — **no dots** and no leading check icons.
  - **Progress:** Flat hairline-divided Fill-Meter pill `[ − | X / Y | + ]` with proportional soft cover-accent fill (no harsh vertical edge stroke); tapping the center count opens inline numeric entry (used for episodes, chapters, and manga volumes).
  - **Score:** Sleek `6.dp` dotless rounded track `Slider` with circular `20.dp` `primary` thumb bordered in `surfaceContainer` and a live descriptor word (`Unrated`..`Masterpiece`).
  - **Dates & Notes (all expanded):** Side-by-side inline `Start`/`Finish` date cards (`YYYY-MM-DD`, `Today` toggle, clear button, and Material 3 `DatePickerDialog` trigger), compact `−  0  +` rewatch/reread stepper, and Personal Notes field.
  - **Sticky Footer:** `48.dp` error-tinted circular Trash button beside the wide primary `Save` pill.

## Layout & Navigation

- Edge-to-edge layout (`contentWindowInsets = WindowInsets(0, 0, 0, 0)` with explicit `statusBarsPadding()` and `navigationBars` clearance).
- Floating bottom `AppDock` for primary tabs (`MainTabs` keeps `Home`, `Library`, `Explore`, and `Stats` ViewModels and scroll state alive across fast fade switches, with non-truncating dock label transitions); detail/news/settings/rankings/seasonal screens push cleanly over the dock with crisp spring transitions and back navigation.
- Cold start holds the first pre-draw frame until `AppPreferences` is hydrated so theme, OLED, dynamic color, and start route match on frame 0. Data-backed screens show matching skeletons (never empty-state logos) while loading.
- Explore idle state keeps the browse wall uncluttered; recent searches appear only inside a Google/Chrome-style vertical dropdown while the search bar is focused.
- Detail screen uses a **continuous vertical scroll** with opaque sticky anchor tabs and scroll-spy — users can either scroll straight down or jump via tabs.
- Stats avoids repetitive horizontal bars by assigning distinct, theme-token charts to each dimension: interactive polygon **Radar** (Genres), **Donut** ring (Formats), chronological **Timeline columns** with mean-score trend (Release Eras), interactive **Histogram** (Score Distribution), and ranked horizontal bars (Studios/Authors).

## Accessibility

- Minimum touch targets >= `40.dp`–`48.dp` on interactive controls (icons, `+1` buttons, drag handles).
- Drag-to-reorder lists MUST expose TalkBack `customActions` (`Move up` / `Move down`) alongside touch drag handles.
- Provide `contentDescription` on icon-only buttons, status dots, and pending-sync indicators; keep decorative backgrounds excluded from semantics.
- Maintain >= 4.5:1 contrast on light and dark card text and status chips.

## Anti-Patterns to Avoid (Lessons from DailyAL)

- Do **not** stack time banners + member counts + dub icons + dual progress bars + corner edit buttons onto a single poster card.
- Do **not** add `+1` tracking buttons to Home discovery cards.
- Do **not** use arrow-button walls for reordering when native long-press drag-and-drop works.
- Do **not** dump every preference switch onto the top-level Settings screen; route multi-row editors (like Home Feed) to dedicated sub-screens.
- Do **not** use modal popup walls or ask users to "restart to see changes" — all preferences react live via `StateFlow`.
- Do **not** display permanently visible recent-search chip clutter on the idle Explore screen.
- Do **not** place the title language pill (`EN`/`Romaji`/`JP`) in the Detail hero top-right corner or add corner `+` buttons / bottom status labels to discovery poster cards.
- Do **not** add colored dots or leading check icons to Entry Editor status pills, or step dots to the Entry Editor rating slider track.
