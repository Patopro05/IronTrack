package com.pato.irontrack

// Core domain models: RP MEV/MAV volume landmarks, sports-science recovery windows, fractional activation.

enum class Muscle(
    val label: String,
    val mevSets: Int,        // RP Minimum Effective Volume (sets/wk)
    val mavSets: Int,        // RP Maximum Adaptive Volume sweet-spot (sets/wk)
    val recoveryHours: Int   // Sports-science baseline full recovery window
) {
    CHEST("Chest", 8, 14, 54),
    BACK("Back & Lats", 10, 16, 54),
    TRAPS("Traps", 4, 8, 48),
    SHOULDERS("Shoulders", 6, 14, 48),
    BICEPS("Biceps", 6, 12, 36),
    TRICEPS("Triceps", 6, 12, 36),
    FOREARMS("Forearms", 4, 8, 36),
    CORE("Core & Abs", 6, 12, 36),
    QUADS("Quads", 8, 14, 72),
    GLUTES("Glutes", 6, 12, 72),
    HAMSTRINGS("Hamstrings", 6, 12, 72),
    CALVES("Calves", 6, 12, 36);

    val weeklyTargetSets: Int get() = mavSets
}

data class Equipment(
    val id: String,
    val name: String,
    val style: String,
    val enabled: Boolean = true,
    val baseWeightKg: Double = 0.0,
    val weightNote: String = ""
)

data class Exercise(
    val id: String,
    val name: String,
    val primary: Muscle,
    val targetDetail: String,
    val muscles: Map<Muscle, Double>,
    val gearIds: List<String>,
    val sets: Int,
    val minReps: Int,
    val maxReps: Int,
    val restSec: Int,
    val cue: String,
    val swapTip: String,
    val isCustom: Boolean = false
) {
    val isCompound: Boolean get() = muscles.size >= 2 && muscles.values.count { it >= 0.30 } >= 2

    fun activationSummary(): String =
        muscles.entries
            .sortedByDescending { it.value }
            .joinToString("  |  ") { "${it.key.label} ${(it.value * 100).toInt()}%" }
}

data class SetLog(
    val weightKg: Double,
    val reps: Int,
    val targetReps: Int
) {
    val extraReps: Int get() = (reps - targetReps).coerceAtLeast(0)
    fun e1rm(): Double = if (weightKg > 0.0) weightKg * (1.0 + reps / 30.0) else reps * 1.5
}

data class ExerciseLog(
    val exerciseId: String,
    val exerciseName: String,
    val primary: Muscle,
    val muscles: Map<Muscle, Double>,
    val sets: List<SetLog>
)

data class WorkoutLog(
    val id: String,
    val epochMs: Long,
    val epochDay: Long,
    val mode: String, // "PLANNED", "FREESTYLE", "SKIPPED"
    val label: String,
    val entries: List<ExerciseLog>
)

data class DayPlan(
    val epochDay: Long,
    val label: String,
    val focus: List<Muscle>,
    val exerciseIds: List<String>,
    val completed: Boolean = false,
    val shifted: Boolean = false
)

data class MuscleStat(
    val muscle: Muscle,
    val sets7d: Double,
    val mevSets: Int,
    val targetSets: Int,
    val daysSince: Int,      // 99 if never directly trained (>= 0.45 weight)
    val recoveryPct: Int,    // 0 (fatigued) .. 100 (fully recovered)
    val neglectScore: Int,   // 0..100, higher = more neglected / overdue
    val rankTier: String     // Private Liftoff-style tier: WOOD..TITAN
)

data class ProgressionAdvice(
    val badge: String,       // "LEVEL UP", "PUSH", "HOLD"
    val message: String,
    val suggestedWeightKg: Double
)

data class NextRecommendation(
    val title: String,
    val reason: String,
    val focusMuscles: List<Muscle>,
    val exercises: List<Exercise>
)

data class LiftEvolution(
    val exerciseId: String,
    val name: String,
    val baselineE1rm: Double,
    val bestE1rm: Double,
    val gainPct: Double,
    val sessions: Int
)

data class StrengthRank(
    val tier: String,
    val score: Int,
    val avgGainPct: Double,
    val totalWorkouts: Int,
    val totalExtraReps: Int,
    val prCount: Int,
    val topLifts: List<LiftEvolution>
)

data class AppState(
    val equipment: MutableList<Equipment>,
    val customExercises: MutableList<Exercise>,
    val weekPlan: MutableList<DayPlan>,
    val logs: MutableList<WorkoutLog>,
    var weeklyDaysGoal: Int = 4,
    var lastCheckInMs: Long = 0L,
    var lastWorkoutMs: Long = 0L,
    var silentSkipCount: Int = 0,
    val excludedExerciseIds: MutableSet<String> = mutableSetOf("bench_hip_thrust", "smith_hip_thrust")
)

// Auto-saved in-progress workout snapshot so OS background kills (e.g. Spotify switch) never wipe active sets.
data class DraftSet(
    val weightKg: Double,
    val reps: Int,
    val targetReps: Int,
    val done: Boolean
)

data class DraftExercise(
    val exerciseId: String,
    val sets: List<DraftSet>
)

data class ActiveSessionDraft(
    val mode: String,
    val title: String,
    val targetEpochDay: Long,
    val blocks: List<DraftExercise>,
    val restEndEpochMs: Long = 0L,
    val restExerciseName: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)
