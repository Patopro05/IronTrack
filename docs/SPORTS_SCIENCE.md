# Sports Science & Algorithmic Model

IronTrack's scheduling, volume, recovery, and progression logic in `Engine.kt` is grounded in peer-reviewed resistance training literature rather than arbitrary heuristics.

---

## 1. Fractional Muscle Activation & Direct-Hit Guard

Multi-joint exercises stimulate primary movers, synergists, and stabilizers to different degrees. Assigning equal credit to every involved muscle inflates volume and creates false "recently trained" signals.

- Each exercise defines an explicit fractional weight map `muscles: Map<Muscle, Double>`:
  - **Primary mover**: `1.0`
  - **Strong synergist**: `0.40 - 0.65`
  - **Minor stabilizer**: `0.10 - 0.30`
- **Volume accumulation**: Every working set contributes `sets * weight` to the rolling 7-day volume of each listed muscle.
- **Direct-hit recency guard (`weight >= 0.45`)**: Only muscles receiving `>= 45%` fractional stimulus reset their `daysSince` clock. Minor stabilizer recruitment (such as core bracing during squats) adds realistic fractional volume without falsely marking an untrained muscle as freshly worked.

---

## 2. RP Volume Landmarks (MEV / MAV)

Weekly targets follow Dr. Mike Israetel's Renaissance Periodization (RP) hypertrophy framework:
- **MEV (Minimum Effective Volume)**: Lower bound of weekly hard sets required to drive measurable adaptation (`4-10` sets depending on muscle group).
- **MAV (Maximum Adaptive Volume)**: Sweet-spot weekly target (`8-16` sets) used to compute weekly volume deficit.

Neglect score (`0..100`) blends weekly volume deficit below MAV (`65%` weight) with direct recency decay capped at 10 days (`35%` weight):

```text
volumeDeficit  = max(0, MAV - sets7d) / MAV * 65
recencyPenalty = min(daysSince, 10) / 10 * 35
neglectScore   = clamp(round(volumeDeficit + recencyPenalty), 0, 100)
```

---

## 3. Hourly Muscle-Specific Recovery Model

Rather than using a flat 7-day recharge across all body parts, IronTrack models recovery using muscle-specific physiological windows:

| Window | Muscle Groups | Rationale |
| :--- | :--- | :--- |
| **36 hours** | Core, Calves, Forearms, Biceps, Triceps | Smaller muscle mass / higher slow-twitch postural endurance |
| **48 hours** | Shoulders, Traps | Moderate mass with frequent stabilizing overlap |
| **54 hours** | Chest, Back & Lats | Large upper-body musculature with high force output |
| **72 hours** | Quads, Hamstrings, Glutes | Largest muscle groups with high eccentric damage and systemic fatigue |

For each logged session within `1.5 * recoveryHours`:

```text
rawDebit      = min(100, sessionWeightedSets * 14.0)
remainingFrac = clamp(1.0 - (hoursAgo / recoveryHours), 0.0, 1.0)
fatigue      += rawDebit * remainingFrac
recoveryPct   = clamp(round(100.0 - min(fatigue, 100.0)), 0, 100)
```

---

## 4. Schoenfeld Rest Intervals

Rest durations follow Brad Schoenfeld's hypertrophy rest-interval trials:
- **Lower-body compounds** (Quads, Hamstrings, Glutes): `150 s`
- **Upper-body compounds**: `120 s`
- **Isolations**: `60 - 90 s`

Longer rest on heavy multi-joint lifts preserves mechanical tension and total effective volume across working sets.

---

## 5. Dynamic Double Progression

For any exercise with prior logged history (`doubleProgressionAdvice`):
- **`LEVEL UP`**: All sets hit or exceeded `maxReps` at `weightKg > 0` -> increase load by **`+2.5 kg`** (compounds) or **`+1.0 kg`** (isolations) and reset target reps to `minReps`.
- **`PUSH REPS`**: Minimum logged reps `>= minReps` -> hold weight and aim for `+1` rep per set.
- **`HOLD`**: Logged reps fell below `minReps` -> stabilize weight and lock form inside `[minReps, maxReps]`.

---

## 6. Private Strength Evolution & Epley 1RM

Estimated one-rep maximum per working set uses the Epley formula:

```text
e1RM = weightKg * (1 + reps / 30)   // weighted lifts
e1RM = reps * 1.5                   // bodyweight movements
```

Personal records, average percentage gain across multi-session lifts, total logged workouts, and extra reps above target combine into private strength tiers (`WOOD`, `BRONZE`, `SILVER`, `GOLD`, `PLATINUM`, `DIAMOND`, `TITAN`) — both globally and per muscle group.

---

## 7. Exercise Selection & Machine Base-Weight Consistency

- **Stretched-Position Hamstring Selection**: Seated Leg Curl (`seated_leg_curl`) is prioritized ahead of Lying Leg Curl based on Maeo et al. (2021), which demonstrated ~40% greater hamstring hypertrophy at ~90 deg hip flexion due to increased biarticular stretch.
- **Machine Base Weight (Tare) Policy**: Plate-loaded machines have non-zero empty starting resistance (e.g., Seated Calf Raise lever = `11.3 kg`, 45 deg Leg Press sled = variable + `sin(45 deg) ~ 0.71` gravity vector). Because progressive overload and e1RM deltas depend on **session-to-session consistency** rather than cross-machine absolutes, IronTrack stores optional `baseWeightKg` and `weightNote` metadata as visible guidance plus an optional `+base` helper button instead of silently mutating user-logged weights.

---

## 8. Unified ULPPL Split & CNS Consecutive-Day Protection

- **5-Day Hybrid Split (ULPPL)**: Following Jeff Nippard and Renaissance Periodization guidelines, 5-day programming uses **Push / Pull / Legs A (Quads) / Upper / Legs B (Hamstrings & Glutes)** rather than ad-hoc weak-point mashups. Every major muscle group achieves 2x/week stimulus while avoiding awkward joint/synergist collisions (such as training isolated triceps alongside heavy horizontal rowing and chest on random days).
- **Rolling 7-Day Cap & CNS Streak Limit**: Local muscles recover in 36-72 hours, but the Central Nervous System (CNS) experiences systemic fatigue across consecutive heavy lifting days. IronTrack inspects logged workout history to enforce two invariants simultaneously:
  1. Never exceed `weeklyDaysGoal` sessions in any rolling 7-day window.
  2. Cap consecutive training days (`maxConsecutiveDays`: `1` for 2d/wk, `2` for 3-4d/wk, `3` for 5-6d/wk) by inserting `Active Rest (CNS Recovery)` automatically.


