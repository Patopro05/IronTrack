# Architecture Overview

IronTrack is structured as a single-module native Android application with zero UI frameworks (no Jetpack Compose, no Room, no Hilt, no Retrofit). Every feature is implemented directly on the Kotlin standard library and the Android SDK to maintain instant cold starts and a sub-5 MB binary footprint.

## Dependency Footprint

| Dependency | Scope | Purpose |
| :--- | :--- | :--- |
| `androidx.core:core-ktx:1.15.0` | `implementation` | `NotificationCompat`, `WindowInsetsCompat`, `PathParser` |
| `junit:junit:4.13.2` | `testImplementation` | Pure JVM unit tests for `Engine` and `Catalog` (excluded from APK) |

---

## Module Breakdown

- **`Models.kt`**: Flat immutable data classes (`Muscle`, `Equipment`, `Exercise`, `SetLog`, `ExerciseLog`, `WorkoutLog`, `DayPlan`, `MuscleStat`, `ProgressionAdvice`, `NextRecommendation`, `StrengthRank`, `AppState`).
- **`Catalog.kt`**: Curated default equipment catalog (20 items with optional `baseWeightKg` and `weightNote` metadata) and 69 hypertrophy/body-recomposition exercises with fractional muscle weights, sub-target anatomy descriptors, and `excludedExerciseIds` auto-plan filtering.
- **`Engine.kt`**: Pure, stateless functions operating on `AppState` (zero Android framework imports, enabling fast JVM unit testing).
- **`Store.kt`**: Synchronized atomic JSON persistence (`irontrack.json.tmp` -> atomic rename to `irontrack.json`), real-time active workout draft persistence (`active_draft.json`), corruption-safe raw backups, and Schema v3 non-destructive migrations shared safely between `MainActivity` and `CheckInReceiver`.
- **`MuscleBodyView.kt`**: Custom Android `View` that parses `assets/body_paths.json` once into a cached singleton using `PathParser`, renders scaled Anterior + Posterior SVG geometry with dynamic status interpolation, and performs exact `Region` hit-testing on touch events.
- **`ExerciseDemoView.kt`**: Lifecycle-aware `FrameLayout` that decodes 2-frame Start/Peak assets from `assets/demos/` and loops them on a 900ms `Handler` ticker, releasing timers cleanly on `onDetachedFromWindow()`.
- **`CheckInReceiver.kt`**: Handles 24h `AlarmManager` broadcasts, boot re-arming, and silent background rescheduling.
- **`MainActivity.kt`**: Single-activity 4-tab interface (`Today`, `Muscles`, `Week`, `Gear`) with programmatic rounded bottom sheets, live rest timer with haptic feedback, and backdated/freestyle session logging.

---

## 24-Hour Check-In & Silent Rescheduling Flow

```mermaid
sequenceDiagram
    participant OS as Android AlarmManager
    participant RCV as CheckInReceiver
    participant STR as Store (irontrack.json)
    participant ENG as Engine
    participant UI as MainActivity

    OS->>RCV: ACTION_CHECK_24H (RTC_WAKEUP)
    RCV->>STR: load(context)
    alt Elapsed >= 24h since last check-in
        RCV->>OS: Post High-Priority Notification ("Did you go today?")
    end
    RCV->>OS: Schedule next 24h alarm

    alt User taps "No, shift week"
        OS->>RCV: ACTION_SILENT_NO (Background Broadcast)
        RCV->>STR: load(context)
        RCV->>ENG: applySkipAndReprogram(state, silent = true)
        RCV->>STR: save(context, state)
        RCV->>OS: Cancel Notification + Short Toast (Zero Activity Launch)
    else User taps "Yes, log workout"
        OS->>UI: Launch MainActivity (EXTRA_OPEN_FREESTYLE = true)
        UI->>UI: Open Backdated / Freestyle Workout Logger
    end
```

---

## Atomic Persistence & Schema Migration

Because `MainActivity` and `CheckInReceiver` can both mutate training state:
1. All `Store.load` and `Store.save` calls are `@Synchronized`.
2. Writes serialize to `irontrack.json.tmp` before atomically renaming over `irontrack.json`, preventing partial-write corruption if the process is killed mid-save.
3. Schema version checks (`schemaVersion < 2`) append newly introduced catalog equipment to existing user saves once without overriding manual user toggles.
