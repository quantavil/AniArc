# Contributing

## Setup

1. Install JDK 17 and the Android SDK (`minSdk 26`, `targetSdk 37`).
2. Copy the local secrets you need into `local.properties`: `MAL_CLIENT_ID` is required for catalog browsing, and optional `ANILIST_CLIENT_ID` enables AniList login.
3. Enable the repository hooks once: `git config core.hooksPath .githooks` (runs Spotless and Detekt on staged Kotlin files).

## Verification

Run the same checks as CI from the repository root (sequentially on low-memory machines):

```bash
./gradlew :app:spotlessCheck :app:detekt lintDebug testDebugUnitTest compileDebugAndroidTestKotlin --no-daemon -Dorg.gradle.jvmargs="-Xmx2560m -Dfile.encoding=UTF-8"
```

See [AGENTS.md](AGENTS.md) for architecture rules and [DESIGN.md](DESIGN.md) for visual tokens.

## Updating docs screenshots

The README screenshots under `docs/screenshots/` are captured manually from a debug build, optionally starting from `./gradlew :app:updateDebugScreenshotTestDefaultTestSuite` (which copies rendered Compose baselines into the gitignored root `screenshots/` folder). Keep them at `540x1200` WebP (quality ~82) so the repository stays light.
