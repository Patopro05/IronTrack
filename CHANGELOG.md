# Changelog

All notable changes to IronTrack are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [4.3.0] - 2026-12-30

### Changed
- **Unified Split Engine (Single Source of Truth)**: `Today`, `Week`, and `Body Map -> Recommended Next Session` now share one coherent split schedule with identical workout titles and exercise lists — eliminating split-brain discrepancies and removing the repetitive `Recomp Weak Points` mashup.
- **Evidence-Based 5-Day ULPPL Hybrid Split**: Adopted Jeff Nippard / Renaissance Periodization 5-day structure (`Push`, `Pull`, `Legs A`, `Upper`, `Legs B`) for 2x/week muscle frequency with clean biomechanical synergy and anti-repeat group rotation.
- **History-Aware Rolling 7-Day Budget & CNS Streak Protection**: `Engine.rebuildWeekPlan()` now reads actual logged training days to enforce both the user's rolling 7-day target (`<= weeklyDaysGoal`) and consecutive heavy-day CNS caps (`<= 3` consecutive days on 5-6d/wk splits), automatically inserting `Active Rest (CNS Recovery)` days instead of scheduling 6-7 straight days.
- **Schema v4 Auto-Migration**: Automatically upgrades stale saved week plans to the unified ULPPL history-aware schedule without touching logged workouts or equipment.

## [4.2.0] - 2026-12-29

### Added
- **Glute Kickback Machine** (`glute_kickback` + `machine_glute_kickback`) as the primary glute-max isolation in auto-plans.
- **Exercise Exclusion (`excludedExerciseIds`)** with 1-tap `Hide from Auto-Plans` / `Re-enable in Auto-Plans` inside the Demo & Science sheet (Hip Thrusts excluded by default while keeping historical logs 100% resolvable).
- **Seated Leg Curl** (`seated_leg_curl`, mapped to the dual Leg Extension / Seated Curl combo machine) prioritized per Maeo et al. (2021) stretched-position hamstring hypertrophy findings.
- **5-Stack Cable Jungle** expansion: `Close-Grip Lat Pulldown (V-Bar)`, `Straight-Arm Cable Pulldown`, and `Cross-Cable Rear Delt Fly`.
- **Barbell Decline Bench Press** (`bb_decline_press`) mapped to the 3-bench decline setup.
- **Machine Base-Weight Reference Metadata** (`baseWeightKg` + `weightNote` on `Equipment`, editable in Gear tab) with non-intrusive consistency notes (e.g., 45 deg Leg Press sled, 11.3 kg empty Costurera lever) and optional `+base` helper chip without silently altering user-entered weights.
- 12 new compressed offline Start/Peak demo frames (now **69/69 exercises** with offline animated form demos) and Schema v3 non-destructive auto-migration.

## [4.1.0] - 2026-12-29

### Added
- Real-time active workout draft auto-save (`active_draft.json`) on every input, set toggle, and `onPause`/`onStop`, automatically restoring exercises, weights, reps, checked sets, and remaining rest timer if Android kills the app in the background (e.g., when switching to Spotify).
- Dual synchronized `kg` and `lb` weight inputs inside every set row with instant bidirectional auto-conversion (`1 kg = 2.2046 lb`), storing canonical `kg` values cleanly.
- `- Remove Set` button beside `+ Add Set` on every exercise card when more than one set is present.
- Corruption-safe `Store.load()` raw backup (`irontrack_backup_<timestamp>.json`) before fallback so workout history is never silently lost.

## [4.0.0] - 2026-12-29

### Added
- Evidence-based Renaissance Periodization (`MEV` / `MAV`) weekly volume landmarks across all 12 muscle groups.
- Hourly muscle-specific recovery algorithm (`36h`, `48h`, `54h`, `72h`) with interactive **7d Volume / Recovery %** toggle on the anatomical map.
- Predictive **Recommended Next Session** engine surfacing recovered (`>= 75%`) and volume-deficient muscles with 1-tap launch.
- Offline 2-frame Start/Peak animated exercise demos for all 63 exercises (`ExerciseDemoView.kt`, compressed to 1.77 MB).
- Per-exercise mini Anterior/Posterior anatomy preview inside the **Demo & Science** bottom sheet.
- Dynamic Double Progression badges (`LEVEL UP`, `PUSH REPS`, `HOLD`) with smart increments (`+2.5 kg` compounds / `+1.0 kg` isolations).
- Schoenfeld rest intervals (`150s` lower compounds, `120s` upper compounds, `60-90s` isolations).
- Private per-muscle strength tiers (`WOOD` through `TITAN`).
- Abductor / Adductor Machine and Seated Calf Raise (Costurera) with schema v2 automatic save migration.
- JUnit 4 test suite (`EngineTest.kt`), Gradle Wrapper, GitHub Actions CI/CD, and release automation.

## [3.0.0] - 2026-12-28

### Added
- Sculpted Anterior + Posterior SVG vector anatomy map (`body_paths.json` + AndroidX `PathParser` + exact `Region` hit-testing).
- Fractional EMG/RP muscle activation weights and `>= 0.45` direct-hit recency guard.
- Expanded exercise library from 46 to 60 movements across 12 muscle groups (added Traps and Forearms) with sub-target tags.
- Custom White, Gold, and Black rounded bottom sheets replacing all stock Android dialogs and spinners.

## [2.0.0] - 2026-12-28

### Added
- White, Gold, and Black editorial interface theme with elevated ivory/champagne cards and updated launcher icon.
- Initial interactive front/back muscle map scaling Green -> Gold -> Red.
- Backdated and freestyle workout logger (`Today`, `Yesterday`, `2d ago`, `3d ago`, calendar date picker, and history deletion).

## [1.0.0] - 2026-12-28

### Added
- Initial 100% offline native Kotlin APK (~2.3 MB) with zero `INTERNET` permission.
- Editable gym gear catalog, adaptive 2-6 day/week recomp split planner, workout runner with rest timer and vibration, extra-rep logging, and Epley 1RM Strength Rank.
- 24h `AlarmManager` check-in notification with silent background week-shifting (`No`) and direct freestyle launch (`Yes`).
