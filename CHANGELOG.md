# Changelog

All notable changes to **Serpentis** are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.3.1] - 2026-12-28

Bugfix and smoothness release addressing **No Power-Ups** enforcement, tick-loop timing jitter, **Zen Hyperspace** / **Portal** wrap transitions, and **Records** tab-switching performance.

### Added
- **Live Speed Readout**: The fixed-height Arena HUD ambient strip now displays real-time cells/sec speed (e.g. `1.35× • 17.9/s • 20×20`) so players can directly see speed scaling (and `CHRONO_SHARD` slow-mo) during gameplay.
- **Paused & Saved Rule-Change Notice**: Added `GameState.matchesSettings()` so the Pause overlay displays *"New Customize settings ready — tap Start New Run to apply them."* (relabeling Restart to **Start New Run**) and the Home saved-run banner displays locked run rules and flags when they differ from current Customize settings.
- **Regression Tests**: Added tests verifying all 4 difficulty speed curves are strictly non-increasing (`len 3..80`), flat speed when scaling is off, `CHRONO_SHARD` expiry restoration, zero special orbs in `CLASSIC_NONE` (including injected orbs and save restore), poison/apple cap sanitization on restore, and `GameState.matchesSettings()`.

### Changed
- **Instant Records Tab Switching**: Switched `runsByScore`, `filteredRunCount`, and `achievements` flows to `SharingStarted.Eagerly`, cached `SimpleDateFormat` on the main thread by locale, precomputed `ACHIEVEMENT_ROWS`, `MODE_TITLES`, and `DIFFICULTY_TITLES`, combined achievement map/unlocked count into one `remember` pass, replaced `FlowRow` in `RunRecordItemCard` with a single-pass `Row` + ellipsis, switched `AchievementCard` to native `Surface(border = ...)`, and annotated Room entities and `AchievementDef` with `@Immutable`.
- **Engine Tick Allocations**: Lazy-allocated `recentBursts` `ArrayList`, added zero-alloc pre-check loops before `CLASSIC_NONE` and `remainingFoods` filtering while preserving immutable state snapshots.

### Fixed
- **Strict "No Power-Ups" (`CLASSIC_NONE`) Mode**: Added `FoodType.isSpecialOrb` (`!= CYBER_APPLE && !isHazard`) and updated `CLASSIC_NONE` so zero special orbs (neither **Golden Cores** nor utility power-ups) ever spawn, defensively stripping stray special orbs in `stepTick`, `resizeBoardPreservingState`, and `restoreSavedGame`, and enforcing `poisonMode.skullCount` and `foodCountMode.appleCount` caps.
- **Fast-Tick Loop Jitter (Hyper / Overclocked)**: Truncated `delay(waitMs)` and anchored `tickStartNanos` to the scheduled deadline inside `startGameLoop()` (re-anchoring only when stalled > 1 full tick behind) so interpolation matches true cell-to-cell cadence without snapping or slowing down.
- **Zen Hyperspace Wall-Wrap & Portal Warp Visual Lag**: Replaced instant single-frame wrap/portal snaps in `SnakeBoardCanvas` with zero-allocation smooth edge-wrap glide (outgoing + incoming clipped copies with bridging joints, head eyes, and glow) and two-phase portal shrink/emerge animation (`0.0 → 0.5` entry, `0.5 → 1.0` exit).

## [0.3.0] - 2026-12-28

Major scoring overhaul, Home Customize popup, AMOLED pure black themes, low-end performance optimizations, and full production-readiness audit.

### Added
- **Multi-Factor Difficulty Scoring System (`ScoreMultiplierCalculator`)**:
  - Every gameplay-difficulty setting now contributes fairly to the run's score multiplier (`0.30×`–`6.00×`, default baseline `1.00×` *Standard*): Arena mode, Labyrinth sector layout, speed tier, dynamic speed scaling, actual board cell area, poison skull count (`0`–`3`), power-up availability (*None*, *Standard*, *Frequent*), and simultaneous Cyber Apples (`1`–`3`).
  - Purely visual and comfort settings (grid lines, smooth interpolation, controls, audio, haptics, themes, skins) never affect the score multiplier.
  - Added `DifficultyRating` tiers (*Relaxed*, *Standard*, *Challenging*, *Hard*, *Brutal*, *Extreme*) and applied locked multipliers consistently across food, portals, and victory bonuses.
- **Arcade → Customize Difficulty Popup**:
  - Added a compact Difficulty & Multiplier summary bar on the Home screen that opens `CustomizeDifficultyDialog` with a pinned live rating/multiplier header, progress meter, per-factor breakdown chips, and **Reset 1.00×**.
  - Moved dynamic speed scaling, poison skulls, power-up availability, apple count, board size, and full-area play grid out of **Settings** and **Workshop** into **Arcade → Customize** to keep every screen focused and uncluttered.
  - Displayed the locked run multiplier and multi-skull badge across the Ready overlay, HUD ambient strip, Pause/Summary overlays, Home saved-run banner, and Records leaderboard cards.
- **Independent AMOLED Pure Black Themes**:
  - Added `AppThemeMode.AMOLED_BLACK` (pure `#000000` background & surface with subtle card/border contrast, preserved even when Material You dynamic colors are enabled) and `ArenaTheme.AMOLED_PURE_BLACK` separately so either can be toggled independently.
- **Expanded Verification Suite**:
  - Added `DatabaseAndRepositoryTest` covering raw SQLite `v1 → v2 → v3` Room migration, legacy poison inference, corrupted save sanitization, and session-generation save/clear race protection.
  - Added unit tests covering multi-factor multiplier bounds and monotonicity, non-difficulty exclusion, multi-poison/multi-apple/no-powerup enforcement, labyrinth obstacle/portal invariants across `10×10`–`48×48` and rectangular grids, extreme aspect-ratio clamping, and resize poison cleanup.

### Changed
- **Room Database v3 (`MIGRATION_2_3`) & Locked Run Rules**:
  - Persisted `scoreMultiplier` and `difficultyRating` on `RunRecordEntity`, plus `dynamicSpeedScaling`, `poisonModeName`, `powerUpsModeName`, and `foodCountModeName` on `SavedGameEntity`.
  - Locked gameplay rules and multiplier onto `GameState` when a run begins so mid-run setting changes on Home never mutate an active or saved run.
  - Added smooth migration from legacy boolean `poisonEnabled` in `SharedPreferences` to `PoisonMode`.
- **Low-End Device Rendering & Engine Optimizations**:
  - Cached the entire static arena layer (gradient background, grid/LCD cells, portal tethers/nodes, obstacles, and border) into a reused offscreen `ImageBitmap` with direct-draw fallback, gating `PHASE_GHOST` invalidation on `obstacles.isNotEmpty()`.
  - Pre-built the 12-dash Flux Magnet ring `Path`, collapsed collinear straight snake spans into single `drawRoundRect` calls (~50% fewer GPU shaders), and replaced `BoxWithConstraints` (`SubcomposeLayout`) with single-pass `Modifier.aspectFit`.
  - Eliminated per-tick allocations in `SnakeGameEngine` (`dropLast(1)` index loops, pre-sized `ArrayList`, fast-path empty buffs/bursts/magnet checks, and reusable `BooleanArray` occupancy mask with reservoir sampling).
  - Isolated per-tick `gameState`/`tickClock` updates in `ArenaRoute` and Records flows in `RecordsRoute`, annotated models with `@Immutable`, and kept `pendingTurnQueue` internal in `GameViewModel` so buffered turns trigger zero Compose recompositions.
  - Moved `SoundPool.play()` off the UI thread onto the background scope alongside haptics.

### Fixed
- **Save / Clear / Completion Race Conditions**: Guarded `recordCompletedRun`, `saveActiveGame`, `clearSavedGame`, and `clearRunHistory` with a `Mutex` and monotonic session generations so late completions or stale pause saves cannot overwrite or wipe newer paused runs, and achievement updates run atomically.
- **Locked Run Resize & Arena Distortion Bugs**: Fixed `onPlayAreaSizeChanged` resizing locked non-`READY` square runs on initial measure, derived orientation-flip targets from active run dimensions, cleared `pendingTurnQueue` on pause, and derived Arena padding/`fullAreaGrid` rendering from `boardWidth != boardHeight` so square saved runs never stretch.
- **Legacy Save & Decoder Hardening**: Inferred `PoisonMode.SINGLE` on v2→v3 upgraded saves containing a poison skull, rejected self-loop portals (`entryA == entryB`), clamped negative `spawnedAtTick` and invalid buff durations, and cleared out-of-bounds `lastPoisonPosition` on resize.
- **Audio, Haptics & Input Reliability**: Synchronized `SoundPool` load/play/release with a lock, wrote synthesized WAV cache files atomically via temp file + rename, checked `Vibrator.hasAmplitudeControl()` on API 26+, rounded static bitmap cache dimensions, and fixed potentially stuck pressed control states using `rememberUpdatedState` + `pointerInput(Unit)` + `finally`.
- **Narrow-Screen, Landscape & Navigation Polish**: Reflowed `RunRecordItemCard` with `weight(1f)` + `FlowRow`, stacked `SavedRunCard` action buttons below summary text, moved `CustomizeDifficultyDialog` factor chips into the scroll body for short landscape viewports, matched `NavigationRailItem` colors with `NavigationBarItem`, added single-line ellipsis guards to nav labels, and set `NavigationBar` `tonalElevation = 0.dp` for true AMOLED black.
- **Lint & Maintenance Cleanup**: Removed redundant `android:label` on `MainActivity`, removed unused string resources (`resume_saved_run`, `toggle_full_area_grid`, `toggle_poison_hazard`), removed unused DAO/Repository methods (`getAllRunsSortedByScore`, `getAllRunsRecent`, `computeCareerStats`), and switched `updateSettings` to `MutableStateFlow.update`.

## [0.2.0] - 2026-12-27

Major performance, high-refresh-rate rendering, low-latency audio, and UX release.

### Added
- **Discard & Exit from Pause Menu**: Players can now discard an active run directly from the Pause overlay (with a confirmation dialog) without having to save and return to the Arcade Home screen first.
- **Uncapped Native-Hz VSYNC Interpolation**: Replaced fixed 60 FPS polling with `withFrameNanos` inside the `Canvas` draw phase so gameplay glides at your display's full native refresh rate (**60/90/120/144/165Hz+**) with zero per-frame Compose recompositions.
- **High-Refresh Display Mode Selection**: Requests the highest supported refresh rate matching the device's current physical resolution in `MainActivity`.
- **Paginated Hall of Fame & Mode Best Scores**: Added SQLite `LIMIT` pagination (`50` runs per page with **Load More**), `shown/total` counters, mode best-score summary cards, and mode-specific empty state messages in `RecordsScreen`.
- **Safety & Clarity UI Polish**:
  - Pause overlay now shows a compact stats bar (`SCORE`, `LEN`, `COMBO`, `BEST`), renamed restart action (`Restart Run`), and vertical scrolling for short/landscape screens.
  - Game Over / Summary overlay now shows `MODE • DIFFICULTY`, run `TIME`, and vertical scrolling.
  - Ready overlay shows active control scheme hint and `☠ POISON ON` badge.
  - Home screen shows active config summary under `LAUNCH ARENA`, difficulty on the saved-run card, and a discard confirmation dialog.
  - Settings screen adds a swipe-distance hint, a confirmation dialog before resetting settings, updated native-Hz interpolation copy, and an app version footer.
  - Workshop screen labels auto-paired skins on minimalist arena themes.

### Changed
- **Room Database v2 & SQLite Indexing**: Added indexes on `(score, timestamp)`, `(gameMode, score, timestamp)`, and `(timestamp)` with safe `MIGRATION_1_2` preserving all existing records and poison-skull save fields.
- **SQL Aggregate Career Stats**: Replaced full-table Kotlin stats passes with SQLite aggregate queries (`COUNT`, `MAX`, `SUM`, `GROUP BY gameMode`) executed on `Dispatchers.Default`.
- **Low-Latency `SoundPool` Audio Engine**: Synthesizes cached `.wav` SFX clips once on `Dispatchers.IO` and mixes via `SoundPool` (`maxStreams = 6`), using pitch-shifting for combo chimes (`1x`–`8x`) and moving haptics off the input/UI thread.
- **Drift-Compensated Game Loop**: Uses monotonic `System.nanoTime()` deadline tracking for consistent tick pacing.

### Fixed
- Eliminated root-level Compose tree recomposition (~60×/sec) caused by collecting `subTickFraction` in `SerpentisApp`.
- Eliminated per-frame `Brush`, `Path`, `PathEffect`, `Stroke`, and `Offset` allocations inside `SnakeBoardCanvas` via `BoardDrawCache` and primitive `FloatArray` coordinate buffers.
- Eliminated per-turn `AudioTrack` creation/teardown stutter during rapid gameplay.
- Eliminated per-card `SimpleDateFormat` allocations in `RecordsScreen` and added `LazyColumn` item `contentType` keys for smoother scrolling.
- Fixed Pause and Summary overlays potentially clipping buttons on short or landscape viewports.
- Formatted run durations as `1m 24s` instead of raw seconds.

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
