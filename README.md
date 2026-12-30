# Serpentis — Precision Tactical Arcade Snake for Android

![Author](https://img.shields.io/badge/Author-DoctorLestrange-00E5FF?style=for-the-badge)
![Release](https://img.shields.io/badge/Release-v0.4.1-00F59B?style=for-the-badge)
![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-00C853?style=for-the-badge&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.0%2B-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-00E5FF?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Storage](https://img.shields.io/badge/Persistence-Room%20SQLite-FFB800?style=for-the-badge&logo=sqlite&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-A3E635?style=for-the-badge)

**Serpentis** is a fast, lightweight, customizable, offline-first tactical arcade Snake game built natively for Android with **Kotlin**, **Jetpack Compose (Material 3)**, and **Room SQLite**. Engineered for zero-latency responsiveness, it combines a drift-compensated tick engine, uncapped native-Hz VSYNC interpolation (60–165Hz+), a 2-step turn queue with L-swipe cornering protection, low-latency `SoundPool` synthesized sound effects, and adaptive layouts for phones, foldables, tablets, and ChromeOS.

---

## Screenshots

<p align="center">
  <table>
    <tr>
      <td align="center">
        <img src="screenshots/screenshot_1.png" alt="Serpentis Tactical Arcade Title Hub" width="280" />
        <br />
        <sub><b>Tactical Arcade Title Hub</b> — Live Demo Serpent, Mode Posters, Speed Tiers & Rules</sub>
      </td>
      <td align="center">
        <img src="screenshots/screenshot_2.png" alt="Serpentis Full-Screen Gameplay Arena" width="280" />
        <br />
        <sub><b>Full-Screen Arena Gameplay</b> — Floating HUD, Sculpted Serpent, Timed Power-Ups & Swipe Controls</sub>
      </td>
    </tr>
  </table>
</p>

---

## Key Features

### 1. Five Distinct Game Modes
| Mode | Multiplier | Mechanics |
| :--- | :---: | :--- |
| **Classic Arena** | `1.00x` | Electrified containment walls. One perimeter wall impact ends the run. |
| **Zen Hyperspace** | `0.85x` | Seamless wrap-around perimeter borders for relaxed, endless high-length runs. |
| **Tactical Labyrinth** | `1.35x` × layout | Tactical internal fortifications with 4 selectable sector maps (*Quadrant Bunkers `1.00x`*, *Crosshair Pillars `1.08x`*, *Twin Bastion Gates `1.14x`*, *Split Vault Corridors `1.20x`*). |
| **Portal Flux** | `1.20x` | Linked dimensional warp gates across the board that teleport the serpent and award bonus Flux points. |
| **Time Blitz 120s** | `1.25x` | High-tempo 2-minute score attack with portals. Cyber Apples add `+2s`, Golden Cores add `+5s`, and perimeter impacts trim tail segments instead of ending the run. |

---

### 2. Speed Engine Tiers & Fair Multi-Factor Scoring
Every gameplay-difficulty choice multiplies together (via **Arcade → Customize** on the main screen) with a live difficulty rating (*Relaxed* → *Extreme*) and `0.30x`–`6.00x` multiplier. Rules **lock** when a run begins and persist across save/resume.

| Tier | Base Tick | Min Tick | Multiplier |
| :--- | :---: | :---: | :---: |
| **Chill** | `185 ms` | `115 ms` | `0.75x` |
| **Arcade** | `135 ms` | `75 ms` | `1.00x` |
| **Hyper** | `96 ms` | `56 ms` | `1.35x` |
| **Overclocked** | `70 ms` | `46 ms` | `1.75x` |

**Additional Difficulty Modifiers (in `Customize` popup):**
- **Dynamic Speed Scaling:** On `1.00x` / Off (flat speed) `0.85x`
- **Play Area:** Continuous curve anchored at `20×20` (`400` cells = `1.00x`), e.g. `15×15` = `1.18x`, `24×24` = `0.90x`, Full-Area scored by true `cols × rows` (`0.75x`–`1.32x`)
- **Poison Skull Hazards:** Off `1.00x` / 1 Skull `1.15x` / 2 Skulls `1.30x` / 3 Skulls `1.48x`
- **Power-Ups:** No Power-Ups `1.20x` / Standard `1.00x` / Frequent `0.85x`
- **Simultaneous Apples:** 1 Apple `1.00x` / 2 Apples `0.92x` / 3 Apples `0.84x`

*Visual & comfort settings (grid lines, smooth interpolation, controls, audio, haptics, themes, skins) never affect your multiplier.*

---

### 3. Power-Ups, Collectibles & Togglable Poison Hazards
- **Cyber Apple (`●`)**: Core energy orb (`+10 pts`, `+1 length`, extends combo chain).
- **Golden Core (`★`)**: High-value bonus orb (`+50 pts`, `+2 length`, `+5s` in Time Blitz) that spawns every 5 Cyber Apples.
- **Flux Magnet (`🧲`)**: Temporary magnetic field (`55 ticks`) that pulls all non-hazard food and power-up items within a **4-tile Chebyshev radius** one tile closer toward the serpent's head on each tick. **Never attracts Poison Skulls.**
- **Chrono Slow-Mo (`⧗`)**: Slows movement speed by `~31%` (`45%` longer tick interval) for `55 ticks` for tight tactical maneuvering.
- **Phase Ghost (`◈`)**: Spectral phasing (`50 ticks`) allowing the serpent to pass safely through its own tail, Labyrinth obstacles, and Poison Skulls.
- **2x Overdrive (`⚡`)**: Doubles all food and portal score multipliers for `65 ticks`.
- **Tail Trimmer (`✂`)**: Safely trims `3` tail segments (`+35 pts`) when the serpent is 10+ segments long.
- **Poison Skull (`☠`)**: Togglable lethal hazard (`45 ticks` lifespan):
  - At most **one** Poison Skull appears on the grid at any time.
  - **Head-Safe Spawning**: Never spawns within a 5-tile Manhattan / 4-tile Chebyshev radius of the serpent's head or in the 5 tiles directly ahead of its current heading.
  - **Timed Relocation**: Automatically disappears when its countdown expires and respawns after a brief cooldown at a **different tile**.
  - **Instant Game Over on Contact**: Direct contact immediately ends the run (`DeathReason.POISON_CONSUMED`) unless `PHASE_GHOST` is active.

---

### 4. Precision Mobile & Desktop Controls
- **2-Step Buffered Turn Queue**: Rapid cornering inputs (e.g., `UP` then `LEFT` within a single tick) are queued sequentially across consecutive ticks, preventing accidental 180° self-collisions.
- **L-Swipe Protection & Full-Screen Outer-Margin Swipes**:
  - Swipes are accepted anywhere inside **or outside** the play grid (excluding the top HUD header, bottom navigation bar, and control buttons).
  - Continuous multi-directional swipes are capped at **2 perpendicular turns per gesture** with cross-axis drift filtering so an L-swipe never queues an unintended 3rd self-biting turn.
- **4 Ergonomic On-Screen Control Schemes**:
  - **Tactical D-Pad + Swipe**: Classic 4-way directional cross + Full-Screen Swipe.
  - **Pro Dual-Thumb Split**: Left thumb steers Left/Right, Right thumb steers Up/Down.
  - **2-Button Relative Turn**: Left (`↺ Counter-Clockwise`) and Right (`↻ Clockwise`) relative thumb paddles.
  - **Pure Gesture Arena** *(Default)*: Hides bottom controls to maximize play area while accepting gestures across the entire play region.
- **Hardware Keyboard Support**: Full support for `WASD` / `Arrow Keys`, `Space` / `P`, and `Escape` to pause/resume/back on tablets, ChromeOS, and Android emulators.

---

### 5. Full-Area Adaptive Play Grid, App Themes & Customization Workshop
- **App Interface Themes**:
  - **Dark Graphite** *(Default)*: Matte neutral charcoal-gray surfaces designed for crisp, distraction-free focus.
  - **Midnight Cyber**: Classic deep obsidian-navy theme with neon blue-green highlights.
  - **AMOLED Black**: True pure `#000000` background and surfaces (pixels turn off on OLED displays), selectable independently from the play arena theme and preserved even with Material You accents.
  - **Soft Light**: Warm off-white paper surfaces (`#F2EFE9` / `#F7F5F0`, zero harsh pure-white glare) engineered for daytime comfort.
  - **Match Device & Material You**: Automatically follow the device's system light/dark mode and optionally sync with Android 12+ Material You dynamic wallpaper colors.
- **6 Customizable Accent Palettes**: *Emerald Cyan* (default), *Cobalt Teal*, *Amber Gold*, *Crimson Coral*, *Violet Orchid*, and *Monochrome Slate* — each independently calibrated for contrast on both Dark and Soft Light themes.
- **7 Play Arena Themes**: *Graphite Matte* (dark charcoal board auto-paired with a warm off-white snake), *Soft Paper* (warm off-white board auto-paired with a black/slate-gray snake), *AMOLED Black* (true `#000000` pitch-black board), *Obsidian Grid*, *Retro 1998 LCD (Nokia 3310 pixel matrix)*, *Synthwave Dusk*, and *Carbon Tactical*.
- **8 Serpent Skins**: *Soft Ivory*, *Charcoal Ink*, *Cyber Emerald*, *Solar Flare*, *Plasma Violet*, *Glacier Frost*, *Matrix 3310*, and *Imperial Gold*.
- **Full-Area Play Grid Mode**: Dynamically computes rectangular grid dimensions (`cols × rows`) from the measured play area so square cells fill the entire space between the fixed-height HUD header and bottom controls without ever shifting when status buffs appear.
- **3 Base Grid Densities**: *Compact (15×15)*, *Standard (20×20)*, and *Expansive (24×24)*.

---

### 6. Procedural Audio, Haptics & Offline Persistence
- **Zero-Asset 16-Bit PCM Audio Synthesizer (`SoundPool`)**: Synthesizes cached procedural waveform `.wav` clips once on `Dispatchers.IO` (`ArcadeFeedbackManager`) and mixes crisp retro chimes, pitch-shifted combo arpeggios, portal warps, and game-over sweeps with ultra-low latency via `SoundPool`.
- **Tactile Haptics**: Distinct vibration patterns for directional turns, apple collection, power-ups, and collisions.
- **Instant Auto-Save & Resume**: Pausing or backgrounding the app automatically serializes the full board state (snake segments, active buffs, portals, obstacles, food, and Poison Skull timers) to Room SQLite so runs can be resumed anytime from the Home screen.
- **Hall of Fame & 10 Career Achievements**: Persistent leaderboards filterable by arena mode, lifetime telemetry, and unlockable achievement badges.

---

## Architecture & Project Structure

Serpentis follows a clean, modular **MVVM (Model-View-ViewModel)** architecture with a pure Kotlin deterministic game engine:

```text
Serpentis/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/doctorlestrange/serpentis/
│   │   │   │   ├── data/
│   │   │   │   │   ├── AppDatabase.kt           # Room SQLite database
│   │   │   │   │   ├── GameDao.kt               # Room SQLite DAO queries
│   │   │   │   │   ├── GameEntities.kt          # RunRecord, SavedGame & Achievement entities
│   │   │   │   │   └── GameRepository.kt        # Run history, auto-save & settings persistence
│   │   │   │   ├── engine/
│   │   │   │   │   ├── ArcadeFeedbackManager.kt # SoundPool cached PCM audio & async haptics
│   │   │   │   │   └── SnakeGameEngine.kt       # Deterministic tick engine, Magnet & Poison logic
│   │   │   │   ├── model/
│   │   │   │   │   └── GameModels.kt            # Immutable models, modes, buffs, skins & catalog
│   │   │   │   ├── ui/
│   │   │   │   │   ├── components/
│   │   │   │   │   │   ├── ArcadeChrome.kt      # Chamfered panels, 3D buttons, meters & rank helpers
│   │   │   │   │   │   ├── BoardFxState.kt      # Zero-alloc particles, popups, shake & flash state
│   │   │   │   │   │   ├── GameControls.kt      # Tactile 3D-lip D-Pad, Split, 2-Btn & swipe controls
│   │   │   │   │   │   ├── HomeDemoCanvas.kt    # Ambient autonomous Title Hub demo serpent
│   │   │   │   │   │   ├── ModePosterCard.kt    # Mini-arena mode preview poster cards
│   │   │   │   │   │   └── SnakeBoardCanvas.kt  # Sculpted native-Hz zero-alloc Compose Canvas
│   │   │   │   │   ├── screens/
│   │   │   │   │   │   ├── HomeScreen.kt        # Living Title Hub, mode carousel & Customize dialog
│   │   │   │   │   │   ├── ArenaScreen.kt       # Floating HUD, gesture region & arcade overlays
│   │   │   │   │   │   ├── WorkshopScreen.kt    # Live skin, arena theme & grid studio
│   │   │   │   │   │   ├── RecordsScreen.kt     # Podium leaderboards, telemetry & achievements
│   │   │   │   │   │   └── SettingsScreen.kt    # Controls, reduced motion, audio, haptics & reset
│   │   │   │   │   ├── theme/
│   │   │   │   │   │   ├── Color.kt             # Graphite, Midnight Cyber & Soft Off-White palettes
│   │   │   │   │   │   ├── Theme.kt             # Dynamic M3 Dark/Light + Material You color schemes
│   │   │   │   │   │   └── Type.kt              # Chakra Petch, Space Grotesk & JetBrains Mono fonts
│   │   │   │   │   └── GameViewModel.kt         # Coroutine game loop, state/FX flows & coordination
│   │   │   │   └── MainActivity.kt              # Immersive full-screen host & keyboard handler
│   │   │   ├── res/                             # Adaptive launcher icons, fonts, strings & XML rules
│   │   │   └── AndroidManifest.xml
│   │   └── test/java/com/doctorlestrange/serpentis/
│   │       ├── ExampleUnitTest.kt               # Engine, Magnet, Poison & Theme unit tests
│   │       └── ExampleRobolectricTest.kt        # Compose UI navigation, theme & toggle tests
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── dist/
│   └── readme_dist.md                           # Pre-built APK download & local output directory
├── screenshots/
│   ├── screenshot_1.png                         # Tactical Arcade Title Hub preview
│   └── screenshot_2.png                         # Full-Screen Arena Gameplay preview
├── .github/workflows/
│   ├── android-ci.yml                           # GitHub Actions CI & test verification
│   └── release.yml                              # Automated versioned APK release (e.g. v0.4.1)
├── CHANGELOG.md
├── CONTRIBUTING.md
├── LICENSE
└── SECURITY.md
```

---

## Building, Testing & Installing

### Prerequisites
- **JDK 21+** (required by Android SDK 36 & Robolectric 4.16.1) or Android Studio Ladybug / Meerkat+
- **Android SDK** with API Level 36 (`minSdk = 24`, `targetSdk = 36`)
- **Gradle 9.3.1**

### Download Pre-Built APK & Automated Releases (GitHub)
- **GitHub Releases (`v0.4.1`)**: Open the repository **Releases** page and download the signed `serpentis-v0.4.1.apk` (or `serpentis-v0.4.1.aab` for Google Play).
- **Publishing a Versioned Release**: Configure repository secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), then go to **Actions → Release Serpentis APK → Run workflow** (or push a version tag like `git tag v0.4.1 && git push origin v0.4.1`). The workflow validates secrets, runs all unit tests, Robolectric UI tests, and Android Lint, builds the R8-minified **signed release** APK & AAB, generates SHA-256 checksums, and publishes the release.
- **CI Build Artifacts**: Every push and pull request runs **Actions → Serpentis Android CI** and uploads the latest debug APK artifact and lint report.

### 1. Run Unit & Robolectric UI Tests
```bash
gradle :app:testDebugUnitTest
```

### 2. Build the Installable Debug APK Locally
If `debug.keystore` does not exist in the project root (for fresh GitHub clones), generate a local debug keystore once:
```bash
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```
Then build the APK:
```bash
gradle :app:assembleDebug
```
The compiled APK is generated at:
- `app/build/outputs/apk/debug/app-debug.apk`

### 3. Install on a Connected Android Device
```bash
adb install -r serpentis.apk
```

---

## Privacy & Security

- **100% Offline & Self-Contained**: Serpentis requires **no internet permission**, makes zero network calls, and includes no analytics trackers or advertisements.
- **Least-Privilege Permissions**: Requests only `android.permission.VIBRATE` (install-time normal permission) for optional tactile feedback.
- **Data Protection**: Configured with `android:allowBackup="false"` and strict ProGuard/R8 rules for Room entities and serialized game models.

---

## Author & License

Created by **DoctorLestrange** (`com.doctorlestrange.serpentis`).

Released under the [MIT License](LICENSE).
