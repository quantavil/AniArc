# Contributing to AniArc

Thank you for considering contributing to AniArc (`com.quantavil.aniarc`). Pull requests, bug reports, translations, and documentation improvements are all welcome. This guide outlines how to set up the project, write changes that match the codebase, and submit a pull request.

Before writing code, read [AGENTS.md](AGENTS.md) for architecture and API rules and [DESIGN.md](DESIGN.md) for visual tokens and Material 3 Expressive patterns.

## Code of Conduct

Be respectful, constructive, and professional in all issues, reviews, and discussions. We aim to keep AniArc welcoming for every contributor.

## Getting Started

1. Fork the repository on GitHub.
2. Clone your fork locally.
3. Create a focused branch from `main` for your feature or fix.
4. Make your changes and verify them locally.
5. Commit your work with a clear message.
6. Open a pull request against `main`.

## Development Setup

### Prerequisites

- **JDK 17**
- **Android Studio** (latest stable) or the Android SDK (`minSdk 26`, `targetSdk 37`)
- A free [MyAnimeList API Client ID](https://myanimelist.net/apiconfig) with redirect URI `aniarc://auth/callback`
- Optional: an [AniList API Client ID](https://anilist.co/settings/developer) with redirect URI `aniarc://auth/anilist`

### Secrets & Hooks

1. Add your client IDs to `local.properties` (gitignored):

   ```properties
   MAL_CLIENT_ID=<your-myanimelist-client-id>
   ANILIST_CLIENT_ID=<your-anilist-client-id>
   ```

   - Never commit `local.properties`, tokens, client IDs, or signing keys.
   - Never add `ANILIST_CLIENT_SECRET`. AniList uses Implicit Grant OAuth only.
   - Without `MAL_CLIENT_ID`, the app still builds and supports News and Genres browsing via MAL News RSS and Tenrai/Jikan.

2. Enable the pre-commit hook once (runs Spotless and Detekt on staged Kotlin/Gradle files):

   ```bash
   git config core.hooksPath .githooks
   ```

### Building & Verification

Run Gradle sequentially (avoid parallel Gradle invocations on low-memory machines):

```bash
# Auto-format Kotlin and Gradle files
./gradlew :app:spotlessApply --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Formatting, static analysis, unit tests, and androidTest compile
./gradlew :app:spotlessCheck :app:detekt testDebugUnitTest compileDebugAndroidTestKotlin --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Debug APK (installs side-by-side as com.quantavil.aniarc.debug)
./gradlew assembleDebug --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"

# Full CI check (heavy; lintDebug uses significant RAM)
./gradlew :app:spotlessCheck :app:detekt lintDebug testDebugUnitTest compileDebugAndroidTestKotlin --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
```

Run Compose Preview Screenshot Tests separately from Spotless/Detekt:

```bash
./gradlew :app:updateDebugScreenshotTestDefaultTestSuite --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
```

Rendered baseline PNGs are copied into the gitignored root `screenshots/` directory.

## Development Guidelines

### Architecture

- Single-module UDF: `Room Flow -> Repository -> ViewModel (StateFlow<UiState>) -> Compose Screen`.
- Keep Room entities, ViewModels, and UI tracker-agnostic. Never import MAL or AniList DTOs outside `core/network/`.
- Route tracker operations through `TrackerRegistry`.
- Scope every Library, Home, Stats, and Widget Room query to the active `provider` and exclude `syncState = 'PENDING_DELETE'`.
- Keep ViewModels focused on state management and run heavy derivations on `Dispatchers.Default`.

### Code Style

- Follow Kotlin coding conventions and let Spotless handle formatting.
- Avoid `!!`, `GlobalScope`, `TODO()`, and deprecated APIs.
- Annotate every `*UiState` class with `@Immutable`.
- Use `runCatchingNonCancel` and `Timber.w` for non-fatal failures. Never swallow errors silently or log auth headers/tokens.
- Put user-facing strings in the matching feature file (`app/src/main/res/values/strings_*.xml`) and prune unused entries.
- Write brief comments that explain *why*, not *what*.

### UI Development

- Use Material 3 Expressive components and theme tokens from [DESIGN.md](DESIGN.md).
- Do not hardcode hex colors outside `core/designsystem/theme/` and drawable XMLs.
- Check for existing shared components in `core/designsystem/components/` before creating custom ones.
- Test UI changes on light, dark, and OLED themes where relevant, and check font scaling / small screens.

### Dependency Management

- Keep [gradle/libs.versions.toml](gradle/libs.versions.toml) as the single source of truth for versions.
- Do not add unrequested dependencies. Explain why a library is needed in the PR if proposing one.
- Prefer stable releases over alpha/beta versions when practical.

## Commit Messages

Write clear, imperative commit messages (72 characters or fewer) that describe the user-visible change rather than listing files touched. Add a short body when the reasoning is not obvious.

```text
Collapse long theme song lists on anime detail

- Cap initial preview to 4 songs behind a Show all X songs button
- Strip duplicate leading track numbers from Jikan/MAL song titles
```

If someone using the app would notice your change, you may end the commit message with a `Changelog:` section (one standalone `- ` bullet per user-facing change, starting with `Added`, `Fixed`, or `Improved`). Omit it for docs, CI, or internal refactors.

```text
Fix missing poster fallback on airing cards

Changelog:
- Fixed airing cards staying blank when a banner image fails to load.
```

## AI-Assisted Contributions

Using AI coding tools is allowed, but **explicit disclosure is required** in your pull request description.

If any part of your contribution was generated or drafted by an AI tool:

1. **State clearly that AI was used.**
2. **Explicitly name the exact model(s) used** (for example: `Claude 4 Sonnet`, `Gemini 2.5 Pro`, `GPT-5`, `Codex`). Do not write vague labels like "AI" or "LLM".
3. **Summarize what it generated** (for example: drafted unit tests, refactored a Composable, wrote an initial parser).
4. **Review and verify everything yourself.** You are responsible for inspecting every line, running local checks, confirming there are no hallucinated APIs, secrets, or deprecated calls, and ensuring compatibility with `GPL-3.0-only`.

Example PR note:

```text
AI Disclosure: Used <Exact Model Name> to draft <files/feature> and unit tests.
I reviewed the full diff, ran spotless/detekt/tests, and tested on device.
```

If you did not use AI, write `AI Disclosure: None`. Pull requests with unreviewed AI output, fabricated tests, or missing model disclosure may be closed until updated.

## Pull Request Process

We actively accept pull requests. To help get yours reviewed and merged quickly:

1. **Target `main`** and keep each PR focused on a single bug fix or feature (avoid mixing unrelated refactors with behavior changes).
2. **Open an issue first** for large features or architectural changes so we can align on the approach.
3. **Run local checks** (`spotlessCheck`, `detekt`, `testDebugUnitTest`, and `assembleDebug` for app changes).
4. **Describe what changed**, link any related issues, note which tracker(s) you tested (`MyAnimeList`, `AniList`, `Guest mode`), and attach screenshots or a short recording for UI changes.
5. **Disclose AI usage and exact model name(s)** (or write `None`).
6. **Update documentation** (`AGENTS.md`, `README.md`, or `docs/screenshots/`) when architecture or visible UI changes.

All submissions are reviewed before merge. Reviewers check correctness, adherence to [AGENTS.md](AGENTS.md) and [DESIGN.md](DESIGN.md), tracker parity, test coverage, performance, and docs updates.

Note: pull requests from outside forks may wait for a maintainer to approve and run CI workflows.

### Updating README Screenshots

When a change noticeably alters a main screen shown in [README.md](README.md):

1. Capture clean screenshots from a current debug build on a device or emulator.
2. Resize and convert them to `540x1200` WebP (quality ~82) so the repository stays light.
3. Replace the matching files in `docs/screenshots/` (`home.webp`, `library.webp`, `explore.webp`, `detail.webp`, `stats.webp`).

## Testing Guidelines

- Name test files after the component or domain under test (for example, `StatsCalculatorTest.kt`, `ExploreViewModelTest.kt`), never after task numbers or audit labels.
- Prefer meaningful behavioral tests for ViewModels, mappers, sync logic, and Room queries over brittle implementation checks.
- Verify no regressions in both MyAnimeList and AniList paths when modifying shared tracker or detail logic.

## What to Contribute

### Good First Issues

- UI polish and spacing refinements
- Error message clarity and empty-state copy
- Documentation improvements
- Unit test coverage for mappers, parsers, and ViewModels

### Helpful Areas

- Accessibility audits (TalkBack labels, font scaling, contrast)
- Tablet, landscape, and foldable layout polish
- Localization and string resource cleanup
- Sync, caching, and API edge-case fixes

## Bug Reports & Feature Requests

When filing a **bug report**, include:

- AniArc version (for example, `v1.3.0`)
- Android version and device model
- Active tracker (`MyAnimeList`, `AniList`, or `Guest mode`)
- Steps to reproduce, expected behavior, and actual behavior
- Screenshots, screen recordings, or relevant logs (never include tokens or secrets)

For **feature requests**, open an issue describing the problem you want to solve, the proposed UX, and how it fits both MyAnimeList and AniList where relevant.

For **security vulnerabilities**, follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## Questions & Recognition

If you have questions, check existing issues or open a new issue/discussion. Contributors are credited in release notes and pull request history.

## License

By contributing to AniArc, you agree that your contributions will be licensed under the [GNU General Public License v3.0](LICENSE) (`GPL-3.0-only`).
