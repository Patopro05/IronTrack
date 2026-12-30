# IronTrack

[![Android CI](https://github.com/Patopro05/IronTrack/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Patopro05/IronTrack/actions/workflows/android-ci.yml)
[![Release](https://img.shields.io/github/v/release/Patopro05/IronTrack?color=C69B38&label=release)](https://github.com/Patopro05/IronTrack/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-121212?logo=kotlin&logoColor=D4A942)](https://kotlinlang.org/)
[![Android API](https://img.shields.io/badge/Android-API%2026--36-121212?logo=android&logoColor=D4A942)](https://developer.android.com/)
[![Offline](https://img.shields.io/badge/Network-100%25%20Offline-1E7F4F)](#privacy-by-design)
[![APK Size](https://img.shields.io/badge/APK-~4.2%20MB-C69B38)](#architecture)
[![License: MIT](https://img.shields.io/badge/License-MIT-121212)](LICENSE)

An ultra-lightweight, **100% offline**, science-backed native Android hypertrophy and body-recomposition tracker engineered in pure Kotlin with a single runtime dependency (`androidx.core:core-ktx`).

Built with zero frameworks, zero cloud accounts, zero telemetry, and a custom White, Gold, and Black interface tailored for fast, distraction-free gym execution on budget and flagship Android hardware alike.

---

## Interface Preview

Captured directly on a Samsung Galaxy A06 (`SM-A065M`, Android 16 / API 36):

| Today & Dynamic Progression | Sculpted Anatomy & Recovery | Offline Demo & Science Sheet |
| :---: | :---: | :---: |
| <img src="docs/screenshots/today.png" width="240" alt="Today Tab" /> | <img src="docs/screenshots/body_map.png" width="240" alt="Anatomical Body Map" /> | <img src="docs/screenshots/exercise_demo.png" width="240" alt="Exercise Demo and Mini Anatomy Sheet" /> |

---

## Core Engineering Highlights

- **Evidence-Based Hypertrophy Engine**: Implements Renaissance Periodization (`MEV` / `MAV`) weekly volume landmarks, fractional EMG/RP muscle weighting, sports-science hourly recovery curves (`36h` / `48h` / `54h` / `72h`), Schoenfeld compound vs. isolation rest intervals (`120-150s` vs. `60-90s`), Maeo stretched-position hamstring prioritization, and dynamic double progression (`LEVEL UP`, `PUSH REPS`, `HOLD`).
- **Sculpted Vector Anatomy Map**: Renders an interactive Anterior + Posterior anatomical muscle map directly on an Android `Canvas` via AndroidX `PathParser` and exact `Region` hit-testing across three modes: **7-Day Volume**, **Hourly Recovery %**, and **Single-Exercise Preview**.
- **69 Offline Animated Exercise Demos**: Bundles compressed 2-frame Start/Peak motion loops across all 69 built-in exercises — playable mid-workout with zero internet access.
- **Process-Death-Resilient Active Sessions**: Auto-saves `active_draft.json` in real time on every input, set toggle, and `onPause()`/`onStop()`, automatically restoring in-progress sets, weights, reps, and active rest timers if Android reclaims RAM while switching apps.
- **Dual Synchronized `kg` / `lb` Inputs & Machine Base-Weight Guidance**: Side-by-side `kg` and `lb (auto)` fields live-convert bidirectionally as you type while persisting canonical `kg`, paired with editable machine base-weight hints (`baseWeightKg` / `weightNote`) and a one-tap `- Remove Set` control.
- **Dynamic Gym Equipment Catalog & Exercise Exclusion**: Pre-configured with 20 real-world gym machines (flat/incline/x3 decline benches, dumbbells, kettlebells, 5-stack cable jungle, pec deck, 45 deg leg press, dual leg extension/seated curl, lying leg curl, abductor/adductor, glute kickback machine, seated calf raise Costurera, preacher curl, smith machine, free squat barbell, pull-up bar, etc.). Toggling gear or hiding disliked exercises (`Hide from Auto-Plans`) immediately re-routes routines while preserving historical logs.
- **24h Silent Watchdog & Adaptive Rescheduling**: Native `AlarmManager` + `BroadcastReceiver` checks daily training adherence. Tapping **No, shift week** in the notification silently shifts remaining sessions forward in the background without launching an Activity; tapping **Yes, log workout** opens directly into the backdated/freestyle workout logger.
- **Private Strength Evolution**: Tracks per-lift Epley estimated 1RM progression, bonus reps above target, personal records, and private per-muscle tiers (`WOOD` through `TITAN`) with zero social feeds or leaderboards.

---

## Architecture

```mermaid
flowchart TB
    subgraph UI["Presentation Layer (Pure Android Views)"]
        MA["MainActivity.kt<br/>4-Tab White/Gold/Black UI & Custom Bottom Sheets"]
        MBV["MuscleBodyView.kt<br/>Canvas PathParser + Region Hit-Testing"]
        EDV["ExerciseDemoView.kt<br/>2-Frame Offline Motion Loop"]
    end

    subgraph Domain["Sports-Science & Planning Engine"]
        ENG["Engine.kt<br/>RP MEV/MAV | Hourly Recovery | Double Progression | 1RM Rank"]
        CAT["Catalog.kt<br/>20 Gear Items | 69 Fractional-Weight Exercises"]
        MOD["Models.kt<br/>Flat Immutable Domain Structs"]
    end

    subgraph System["Offline Persistence & Background Watchdog"]
        STR["Store.kt<br/>Atomic JSON + Active Draft + Schema v3 Migration"]
        RCV["CheckInReceiver.kt<br/>24h AlarmManager | Silent Week Shift"]
        AST["assets/<br/>body_paths.json (65 KB) + demos/ (1.77 MB)"]
    end

    MA --> ENG
    MA --> MBV
    MA --> EDV
    MA --> STR
    MA --> RCV
    ENG --> CAT
    ENG --> MOD
    MBV --> AST
    EDV --> AST
    RCV --> STR
    RCV --> ENG
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for sequence diagrams, persistence guarantees, and component internals.

---

## Sports Science Model

| Muscle Group | RP MEV (sets/wk) | RP MAV (sets/wk) | Recovery Window | Primary Tracking Behavior |
| :--- | :---: | :---: | :---: | :--- |
| **Chest** | 8 | 14 | 54 h | Fractional synergist credit from dips/presses |
| **Back & Lats** | 10 | 16 | 54 h | Separates vertical pull, horizontal row, and erectors |
| **Quads** | 8 | 14 | 72 h | High eccentric damage; 150s compound rest interval |
| **Hamstrings** | 6 | 12 | 72 h | Covers hip-hinge + knee-flexion patterns |
| **Glutes** | 6 | 12 | 72 h | Includes hip abduction (glute medius) + hinge/thrust |
| **Shoulders** | 6 | 14 | 48 h | Sub-targets anterior, lateral, and posterior deltoids |
| **Traps** | 4 | 8 | 48 h | Fractional row credit + direct shrug tracking |
| **Biceps / Triceps** | 6 | 12 | 36 h | Fast recovery; `+1.0 kg` isolation progression step |
| **Forearms** | 4 | 8 | 36 h | Tracks grip carry-over without falsely resetting recency |
| **Core & Abs** | 6 | 12 | 36 h | Direct hit requires `>= 0.45` muscle weight |
| **Calves** | 6 | 12 | 36 h | Differentiates straight-knee gastroc vs. bent-knee soleus |

Full algorithmic formulas and citations are documented in [docs/SPORTS_SCIENCE.md](docs/SPORTS_SCIENCE.md).

---

## Privacy by Design

IronTrack is strictly offline and enforces this invariant in Continuous Integration:

- **Zero `INTERNET` permission** in [AndroidManifest.xml](app/src/main/AndroidManifest.xml).
- **Automated CI Manifest Guard**: Every push and pull request runs a workflow verification step in [android-ci.yml](.github/workflows/android-ci.yml) that inspects the merged manifest and fails the build if `android.permission.INTERNET` is ever added.
- **Atomic Local Storage**: All user history lives exclusively inside private app storage (`filesDir/irontrack.json`) written via temp-file swap.

---

## Project Structure

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/        # Structured YAML bug & feature forms
│   ├── workflows/
│   │   ├── android-ci.yml     # JUnit tests, APK build, offline privacy & size guards
│   │   └── release.yml        # Tag-driven automated APK release + SHA-256 checksums
│   ├── CODEOWNERS
│   ├── PULL_REQUEST_TEMPLATE.md
│   └── dependabot.yml         # Weekly Gradle + GitHub Actions updates
├── app/src/
│   ├── main/
│   │   ├── assets/
│   │   │   ├── body_paths.json
│   │   │   └── demos/         # 126 compressed offline Start/Peak frames (63 exercises)
│   │   ├── kotlin/com/pato/irontrack/
│   │   │   ├── Catalog.kt
│   │   │   ├── CheckInReceiver.kt
│   │   │   ├── Engine.kt
│   │   │   ├── ExerciseDemoView.kt
│   │   │   ├── MainActivity.kt
│   │   │   ├── Models.kt
│   │   │   ├── MuscleBodyView.kt
│   │   │   └── Store.kt
│   │   └── AndroidManifest.xml
│   └── test/kotlin/com/pato/irontrack/
│       └── EngineTest.kt      # JUnit 4 verification for science & scheduling engine
├── docs/
│   ├── ARCHITECTURE.md
│   └── SPORTS_SCIENCE.md
├── AGENTS.md                  # AI coding agent constraints (Ponytail + Caveman)
├── CHANGELOG.md
├── CONTRIBUTING.md
├── LICENSE
├── SECURITY.md
└── THIRD_PARTY_NOTICES.md
```

---

## Build & Install

### Prerequisites
- **JDK 17**
- **Android SDK** (Platform 35, Build-Tools 35.0.0)

### Commands

```bash
# 1. Run the JUnit test suite
./gradlew testDebugUnitTest

# 2. Build the debug APK
./gradlew assembleDebug

# 3. Install via ADB (USB or Wireless Debugging)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

---

## Engineering Philosophy

This repository follows two strict engineering principles documented in [AGENTS.md](AGENTS.md):

1. **Ponytail**: Implement the smallest working change with zero architectural bloat. Prefer the Kotlin standard library and native Android SDK over third-party frameworks.
2. **Caveman**: Keep comments, commits, and documentation terse, concrete, and signal-dense.

---

## License & Attribution

Released under the [MIT License](LICENSE). Third-party open-source asset attributions are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
