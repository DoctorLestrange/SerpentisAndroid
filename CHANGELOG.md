# Changelog

All notable changes to **Serpentis** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.2] - 2026-12-26

Bugfix, hardening, and production-readiness release.

### Changed
- **Package Name & Developer Identity**:
  - Migrated `applicationId`, `namespace`, ProGuard rules, and all Kotlin source/test packages from `com.example` / `com.aistudio.neonviper.kxzpqr` to **`com.doctorlestrange.serpentis`**.
  - Updated author/developer attribution to **DoctorLestrange** across documentation, license, and metadata.
- **Theme & Cold-Start Polish**:
  - Renamed base Android style to `Theme.Serpentis` with a `#121316` Dark Graphite `windowBackground` to prevent a white flash on cold start.
  - Updated Home saved-run banner and Records leaderboard cards to show human-readable mode and difficulty titles instead of raw enum names.
- **Production Release Pipeline**:
  - Enabled **R8 minification** and **resource shrinking** for release builds (`app-release.apk` / `app-release.aab`).
  - Configured environment-driven release signing and updated GitHub Actions (`release.yml`) to validate signing secrets, build signed release APK & AAB artifacts, generate `SHA256SUMS.txt`, and clean up the temporary keystore automatically.
  - Added Android Lint (`:app:lintDebug`) and report artifact upload to CI (`android-ci.yml`).
- **Documentation Alignment**:
  - Synced `README.md`, `SECURITY.md`, `CONTRIBUTING.md`, `metadata.json`, and in-app Tactical Manual with actual multipliers, tick speeds, buff durations, control schemes, board sizes, and typography.

### Fixed
- **Invisible Final Score on Soft Light Theme**: Fixed `RunSummaryOverlayCard` in `ArenaScreen.kt` hardcoding `Color.White` on light surfaces; now uses `MaterialTheme.colorScheme.onSurface`.
- **First-Food Combo Jump**: Fixed `SnakeGameEngine.stepTick` incrementing combo from `1x` to `2x` on the very first food eaten; combos now start at `1x` and ramp up to `8x` on consecutive pickups.
- **False Self-Collision on Shrinking Resize**: Fixed `resizeBoardPreservingState` collapsing snake segments onto overlapping coordinates when shrinking a board smaller than the snake span.
- **Duplicate Audio/Haptics on Fatal Portal Exit**: Fixed `SnakeGameEngine.stepTick` emitting `GameEvent.PortalWarped` and particle bursts before verifying that a portal exit does not cause a fatal collision.
- **Poison Skull Persistence Across Pause/Resume**: Persisted `lastPoisonPosition` and `nextPoisonSpawnTick` in Room `SavedGameEntity` so relocation and cooldown timers stay consistent after resuming.
- **Active Buff Strip Crowding**: Made the fixed-height HUD buff strip switch to a compact, horizontally scrollable layout when 3+ buffs and/or the Time Blitz timer are active simultaneously.
- **Zero-Size Canvas Guard**: Added early-return bounds checks in `SnakeBoardCanvas.kt` to prevent degenerate dash/draw calls on initial zero-sized layout frames.
- **Audio Scope & Context Lifecycle**: Added `ArcadeFeedbackManager.release()` called from `GameViewModel.onCleared()`, and switched the default `ViewModel` factory to use `applicationContext`.
- **Chrono Slow-Mo Manual Copy**: Corrected the description to reflect the actual `1.45×` tick interval (`~31%` speed reduction).

### Removed
- Removed unused `google-services` and `secrets` Gradle plugins and unused template dependencies from `gradle/libs.versions.toml`.
- Removed unused leftover `.env.example`, `public/assets/aistudio/`, and template color resources (`colors.xml`).

### Security
- Hardened `.gitignore` to exclude `release.keystore`, `*.p12`, `*.base64`, and `signing*.txt`.
- Updated `SECURITY.md` supported version range to `0.1.x`.

## [0.1.1] - 2026-11-25

### Added
- **Multi-Theme App Interface Studio**:
  - **Dark Graphite (New Default)**: Deep matte charcoal gray theme (`#121316` / `#1A1C20` / `#22252B`) with layered surface hierarchy.
  - **Midnight Cyber**: Classic deep obsidian blue-navy arcade theme preserved as a selectable option.
  - **Soft Light (Warm Off-White)**: Eye-friendly warm alabaster off-white theme (`#F2EFE9` / `#F7F5F0` / `#E9E5DC`) designed without harsh pure-white glare, complete with automatic light status/navigation bar icons.
  - **Match Device (System Light/Dark)**: Follows your Android system theme mode automatically.
- **Follow Device Theme Colors (Material You)**:
  - Toggleable Android 12+ Material You dynamic color integration (`dynamicDarkColorScheme` / `dynamicLightColorScheme`) synced to your wallpaper, with automatic graceful fallback on older Android versions.
- **Customizable Accent Color Palettes**:
  - Choose from 6 calibrated dual-tone accent palettes (*Emerald & Cyan*, *Cobalt & Teal*, *Amber & Flame*, *Crimson & Rose*, *Violet & Orchid*, and *Monochrome Ink*), each fine-tuned separately for dark and soft-light contrast.
- **Minimalist Light & Dark Play Arena Themes + Matching Serpent Skins**:
  - **Soft Paper Play Theme**: Warm off-white playing area (`#F2EFE9`) auto-paired with the new **Charcoal Ink** black/slate-grey serpent, plus light-board calibrated food, skull, magnet, and countdown-ring contrast.
  - **Graphite Matte Play Theme**: Dark charcoal grey playing area (`#24272C`) auto-paired with the new **Soft Ivory** warm off-white serpent.
- **Automated Versioned GitHub Releases**:
  - Dedicated `Release Serpentis APK` workflow (`.github/workflows/release.yml`) automatically reads `versionName` (`0.1.1`) from `app/build.gradle.kts`, runs tests, packages `serpentis-v0.1.1.apk`, extracts changelog notes, and publishes the **`v0.1.1`** GitHub Release.

### Fixed
- Prevented `"Overclocked"` speed tier chip text from breaking mid-word on narrow portrait screens.
- Added high-contrast light-theme calibration for Home hero banner text, Arena active buff chips, and Workshop color swatch borders.

## [0.1.0] - 2026-11-18

### Added
- **Initial Serpentis Arcade Release**:
  - **5 Game Modes**: *Classic Arena*, *Zen Flow*, *Labyrinth* (with 4 selectable sector layouts), *Portal Flux*, and *Time Blitz (120s)*.
  - **4 Speed Engine Tiers**: *Chill*, *Arcade*, *Hyper*, and *Overclocked* with optional dynamic speed scaling.
  - **Flux Magnet Power-Up (`FoodType.MAGNET_CORE`)**: Distinct horseshoe magnet orb (`🧲`) that activates a 4-tile Chebyshev attraction field for `55` ticks, pulling non-hazard items 1 tile closer toward the serpent's head each tick while strictly ignoring Poison Skulls.
  - **Togglable Poison Skull Hazard (`FoodType.POISON_SKULL`)**: Single-instance head-safe skull hazard (`☠`) with timed relocation, instant game over on contact (unless `PHASE_GHOST` is active), and default-on in *Hyper* & *Overclocked* tiers.
  - **Full-Area Adaptive Play Grid**, **2-Step Buffered Turn Queue**, **L-Swipe Protection**, **Outer-Margin Swipe Controls**, **16-Bit PCM Procedural Audio**, **Haptics**, and **Room SQLite Persistence**.
