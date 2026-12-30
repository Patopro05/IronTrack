# IronTrack - AGENTS.md (Caveman + Ponytail)

## Rules
- Follow Ponytail: smallest working change, zero bloat, stdlib/Android SDK first, no new deps unless mandatory.
- Follow Caveman: terse comments, no filler, no emojis in code/comments/commits.
- 100% offline. Never add INTERNET permission.
- Target device: Samsung Galaxy A06 (SM-A065M, Android 16 / API 36, arm64-v8a).

## Files
- `Models.kt`: Data structs (Muscle, Equipment, Exercise, SetLog, ExerciseLog, WorkoutLog, DayPlan, AppState).
- `Catalog.kt`: Default gym gear (20 items incl. Glute Kickback, 5-Stack Cable Jungle, Dual Leg Ext/Seated Curl, Costurera + baseWeightKg/weightNote) + 69 recomp exercises with fractional muscle weights (RP/EMG style) + sub-target tags + `excludedExerciseIds` filter.
- `Store.kt`: Atomic JSON load/save (`filesDir/irontrack.json`) + real-time active workout draft (`active_draft.json`) + corrupt-file backup protection. Schema v3 auto-migrates newly added default gear, base-weight metadata, and default excluded exercises.
- Backup rule: Always pull `irontrack.json` into gitignored `local_data/snapshots/` before/during updates; keep personal roadmap/suggestions in gitignored `local_data/roadmap_and_suggestions.md`; never commit `local_data/` or wipe user logs.
- `Engine.kt`: RP MEV/MAV volume landmarks, hourly muscle-specific recovery % (36h/48h/54h/72h), Schoenfeld compound/isolation rest intervals (120-150s / 60-90s), dynamic double progression, private per-muscle tiers (`WOOD`..`TITAN`), predictive next-session recommender.
- `MuscleBodyView.kt` + `assets/body_paths.json`: MIT sculpted Front+Back SVG vector anatomy (`VOLUME`, `RECOVERY`, `SINGLE_EXERCISE` mini preview).
- `ExerciseDemoView.kt` + `assets/demos/`: Offline compressed 2-frame Start/Peak animated motion demos for all 69 exercises (sourced from `free-exercise-db`).
- `CheckInReceiver.kt`: 24h AlarmManager check -> "Did you go today?" notification. `No` shifts week silently (no Activity launch). `Yes` opens freestyle logger.
- `MainActivity.kt`: 4-tab White/Gold/Black luxury UI + custom bottom sheets + Demo & Science sheet + Volume/Recovery toggle + Backdated/Freestyle Logger.
- `EngineTest.kt`: JUnit 4 unit tests covering catalog integrity, rest intervals, fractional recency, hourly recovery, double progression, silent skip, and strength rank.

## Build, Test & Install
- Requires JDK 17 + Android SDK (API 35) configured via `ANDROID_HOME` or `local.properties`.
- Test: `./gradlew testDebugUnitTest`
- Build: `./gradlew assembleDebug`
- Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
