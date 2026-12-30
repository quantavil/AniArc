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
- Reorderable rows elevate cleanly when dragged (`surfaceContainerHighest`, `8.dp` shadow elevation, `1.02f` scale, `20.dp` rounded shape) with haptic feedback on pickup.

## Card Anatomy & Rating Placement

Every anime/manga card uses the shared badge components (`ScoreBadge`, `UserScoreBadge`, `StatusBadge`, `AiringCountdownPill`) — never inline duplicated pills or raw `String.format` calls.

| Card Surface | Top-Left | Top-Right | Bottom Overlay | Below Card |
| --- | --- | --- | --- | --- |
| **Discovery Poster** (`MediaPosterCard`, Home / Seasonal / Recommendations) | `ScoreBadge` (MAL `meanScore`, when `> 0`) | Quiet `libraryStatusDot` (Home only, if in library) or quick-add button (Seasonal) | None | Title (max 2 lines) + compact `format · year` |
| **Library Grid Poster** (`LibraryPosterGridCard`) | `ScoreBadge` (MAL `meanScore`, when `> 0`) | `UserScoreBadge` (user score `1–10`, when rated) | `DUB` / `DUB~` pill + `PendingSyncDot` above flat `3.dp` progress bar | Title (2 lines) + `Ep/Ch` progress + circular `+1` button |
| **Library List Row** (`LibrarySegmentedListRow`) | `PendingSyncDot` on thumb | — | — | Title, `Format • Year • MAL 8.62 • ★ 9`, status/progress/dub chips, flat `LinearProgressIndicator`, inline `+1` |
| **Airing Landscape** (`LandscapeBannerCard`) | `ScoreBadge` (MAL `meanScore`) | `AiringCountdownPill` (`Ep 15 • 3h 24m`) | Title + `format · members` | — |
| **Relation Card** (`OverviewTab`) | `ScoreBadge` (MAL `meanScore`, when `> 0`) | — | Relation pill + type + title | — |
| **Rankings Row** (`RankedMediaRow`) | `#rank` tonal pill | `In List` status badge or `Add` tonal pill | — | Title, `format • year • units`, `★ score` + compact `members` (`1.2M`) |

- **Progress bars on media cards must always be flat** (`LinearProgressIndicator` with `StrokeCap.Butt`, `gapSize = 0.dp`, `drawStopIndicator = {}`), never wavy/squiggly.
- Omit `ScoreBadge` cleanly when `meanScore == null || meanScore <= 0f` (e.g., unreleased upcoming anime).

## Layout & Navigation

- Edge-to-edge layout (`contentWindowInsets = WindowInsets(0, 0, 0, 0)` with explicit `statusBarsPadding()` and `navigationBars` clearance).
- Floating bottom `AppDock` for primary tabs; detail/news/settings/rankings/seasonal screens push cleanly over the dock with back navigation.
- Explore idle state keeps the browse wall uncluttered; recent searches appear only inside a Google/Chrome-style vertical dropdown while the search bar is focused.
- Detail screen uses a **continuous vertical scroll** with opaque sticky anchor tabs and scroll-spy — users can either scroll straight down or jump via tabs.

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
