package com.pato.irontrack

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

// Evidence-based training engine: RP MEV/MAV volume, hourly muscle recovery, dynamic double progression, private ranks.

object Engine {

    fun todayEpochDay(): Long = LocalDate.now().toEpochDay()

    fun epochDayToLabel(epochDay: Long): String {
        val d = LocalDate.ofEpochDay(epochDay)
        val today = LocalDate.now()
        val dayName = d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        return when (epochDay) {
            today.toEpochDay() -> "Today ($dayName ${d.dayOfMonth})"
            today.toEpochDay() + 1 -> "Tomorrow ($dayName ${d.dayOfMonth})"
            today.toEpochDay() - 1 -> "Yesterday ($dayName ${d.dayOfMonth})"
            else -> "$dayName ${d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${d.dayOfMonth}"
        }
    }

    // Science-accurate rest interval (Schoenfeld): 120-150s heavy compounds, 60-90s isolations.
    fun recommendedRestSec(ex: Exercise): Int = when {
        ex.isCompound && ex.primary in setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES) -> 150
        ex.isCompound -> 120
        else -> ex.restSec.coerceIn(60, 90)
    }

    // Computes RP MEV/MAV fractional volume, hourly recovery % (0..100), neglect score, and private per-muscle rank.
    fun computeMuscleStats(state: AppState): List<MuscleStat> {
        val now = System.currentTimeMillis()
        val today = todayEpochDay()
        val activeLogs = state.logs.filter { it.mode != "SKIPPED" }.sortedBy { it.epochMs }

        return Muscle.entries.map { muscle ->
            var sets7d = 0.0
            var lastDirectDay = -1L
            var fatigue = 0.0 // 0..100, decays linearly over muscle.recoveryHours
            var totalSessions = 0
            var totalWeightedSets = 0.0
            var bonusReps = 0

            for (log in activeLogs) {
                val ageDays = today - log.epochDay
                val hoursAgo = ((now - log.epochMs).coerceAtLeast(0L) / 3_600_000.0)
                var directHit = false
                var sessionWeightedSets = 0.0

                for (entry in log.entries) {
                    val setCount = entry.sets.size
                    if (setCount == 0) continue
                    val w = entry.muscles[muscle] ?: 0.0
                    if (w <= 0.0) continue
                    val weighted = setCount * w
                    sessionWeightedSets += weighted
                    totalWeightedSets += weighted
                    if (ageDays in 0..6) sets7d += weighted
                    if (w >= 0.45) {
                        directHit = true
                        bonusReps += entry.sets.sumOf { it.extraReps }
                    }
                }
                if (directHit) {
                    totalSessions++
                    if (log.epochDay > lastDirectDay) lastDirectDay = log.epochDay
                }

                // Volume-weighted fatigue debit recharging over muscle.recoveryHours (vs Fitbod flat 7d).
                if (sessionWeightedSets > 0.0 && hoursAgo < muscle.recoveryHours * 1.5) {
                    val rawDebit = (sessionWeightedSets * 14.0).coerceAtMost(100.0)
                    val remainingFrac = (1.0 - (hoursAgo / muscle.recoveryHours.toDouble())).coerceIn(0.0, 1.0)
                    fatigue += rawDebit * remainingFrac
                }
            }

            val recoveryPct = (100.0 - fatigue.coerceIn(0.0, 100.0)).roundToInt().coerceIn(0, 100)
            val daysSince = if (lastDirectDay < 0) 99 else (today - lastDirectDay).toInt().coerceAtLeast(0)
            val cleanSets = (sets7d * 10.0).roundToInt() / 10.0

            // Neglect combines deficit below MAV + direct recency.
            val volumeDeficit = ((muscle.mavSets - cleanSets).coerceAtLeast(0.0) / muscle.mavSets) * 65.0
            val recencyPenalty = (daysSince.coerceAtMost(10) / 10.0) * 35.0
            val neglect = (volumeDeficit + recencyPenalty).roundToInt().coerceIn(0, 100)

            // Private Liftoff-style per-muscle tier (zero community, purely personal evolution).
            val muscleScore = (totalSessions * 15) + (totalWeightedSets * 2.0).roundToInt() + bonusReps
            val tier = when {
                muscleScore >= 360 -> "TITAN"
                muscleScore >= 240 -> "DIAMOND"
                muscleScore >= 150 -> "PLATINUM"
                muscleScore >= 85 -> "GOLD"
                muscleScore >= 40 -> "SILVER"
                muscleScore >= 12 -> "BRONZE"
                else -> "WOOD"
            }

            MuscleStat(
                muscle = muscle,
                sets7d = cleanSets,
                mevSets = muscle.mevSets,
                targetSets = muscle.mavSets,
                daysSince = daysSince,
                recoveryPct = recoveryPct,
                neglectScore = neglect,
                rankTier = tier
            )
        }.sortedByDescending { it.neglectScore }
    }

    // Predictive "Next Recommended Session" based on Recovery >= 80% + highest deficit below RP MEV/MAV.
    fun recommendNextSession(state: AppState): NextRecommendation {
        val stats = computeMuscleStats(state)
        val avail = Catalog.availableExercises(state)
        val ready = stats.filter { it.recoveryPct >= 75 }.sortedByDescending { it.neglectScore }
        val chosenStats = (if (ready.size >= 3) ready else stats).take(4)
        val focus = chosenStats.map { it.muscle }

        val picked = mutableListOf<Exercise>()
        for (m in focus) {
            if (picked.size >= 5) break
            val ex = avail.firstOrNull { it.primary == m && it.id !in picked.map { p -> p.id } }
            if (ex != null) picked.add(ex)
        }
        for (m in focus) {
            if (picked.size >= 5) break
            val ex = avail.firstOrNull { it.primary == m && it.id !in picked.map { p -> p.id } }
            if (ex != null) picked.add(ex)
        }

        val top2 = chosenStats.take(2)
        val title = "Smart Focus: " + top2.joinToString(" + ") { it.muscle.label }
        val reason = top2.joinToString("  |  ") { st ->
            val rec = "${st.recoveryPct}% recovered"
            val vol = "${formatSets(st.sets7d)}/${st.mevSets} MEV"
            "${st.muscle.label} ($rec, $vol)"
        }
        return NextRecommendation(title, reason, focus, picked)
    }

    fun formatSets(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)

    fun mostNeglected(state: AppState, count: Int = 3): List<MuscleStat> =
        computeMuscleStats(state).filter { it.neglectScore >= 45 }.take(count)

    fun ensureWeekPlan(state: AppState) {
        val today = todayEpochDay()
        val futureValid = state.weekPlan.filter { it.epochDay in today..(today + 6) }
        if (futureValid.size < 7) {
            rebuildWeekPlan(state, keepCompletedToday = true)
        } else {
            val availIds = Catalog.availableExercises(state).map { it.id }.toSet()
            val updated = futureValid.map { day ->
                if (day.completed || day.exerciseIds.isEmpty()) day
                else {
                    val fixed = day.exerciseIds.mapNotNull { id ->
                        if (id in availIds) id
                        else {
                            val orig = Catalog.findById(state, id)
                            if (orig != null) Catalog.swapCandidates(state, orig, emptySet()).firstOrNull()?.id else null
                        }
                    }.distinct()
                    day.copy(exerciseIds = fixed)
                }
            }
            state.weekPlan.clear()
            state.weekPlan.addAll(updated.sortedBy { it.epochDay })
        }
    }

    fun rebuildWeekPlan(state: AppState, keepCompletedToday: Boolean = true) {
        val today = todayEpochDay()
        val existingToday = state.weekPlan.firstOrNull { it.epochDay == today && it.completed }
        val stats = computeMuscleStats(state)
        val avail = Catalog.availableExercises(state)

        data class SplitSlot(val label: String, val muscles: List<Muscle>)
        val templates = when (state.weeklyDaysGoal) {
            2 -> listOf(
                SplitSlot("Full Body A", listOf(Muscle.QUADS, Muscle.CHEST, Muscle.BACK, Muscle.SHOULDERS, Muscle.CORE)),
                SplitSlot("Full Body B", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.BACK, Muscle.BICEPS, Muscle.TRICEPS))
            )
            3 -> listOf(
                SplitSlot("Push + Core", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.CORE)),
                SplitSlot("Pull + Arms", listOf(Muscle.BACK, Muscle.BICEPS, Muscle.SHOULDERS, Muscle.CORE)),
                SplitSlot("Legs Recomp", listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES))
            )
            5 -> listOf(
                SplitSlot("Upper Push", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS)),
                SplitSlot("Lower Quad Focus", listOf(Muscle.QUADS, Muscle.GLUTES, Muscle.CALVES, Muscle.CORE)),
                SplitSlot("Upper Pull", listOf(Muscle.BACK, Muscle.BICEPS, Muscle.SHOULDERS)),
                SplitSlot("Lower Posterior", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.QUADS, Muscle.CORE)),
                SplitSlot("Recomp Weak Points", stats.take(4).map { it.muscle })
            )
            6 -> listOf(
                SplitSlot("Push A", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS)),
                SplitSlot("Pull A", listOf(Muscle.BACK, Muscle.BICEPS, Muscle.CORE)),
                SplitSlot("Legs A", listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.CALVES)),
                SplitSlot("Push B", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS)),
                SplitSlot("Pull B", listOf(Muscle.BACK, Muscle.BICEPS, Muscle.CORE)),
                SplitSlot("Legs + Glutes B", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.QUADS))
            )
            else -> listOf(
                SplitSlot("Upper Push + Arms", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.BICEPS)),
                SplitSlot("Lower Strength + Core", listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.CALVES, Muscle.CORE)),
                SplitSlot("Upper Pull + Chest", listOf(Muscle.BACK, Muscle.CHEST, Muscle.BICEPS, Muscle.SHOULDERS)),
                SplitSlot("Lower Glutes + Posterior", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.QUADS, Muscle.CORE))
            )
        }

        // Prioritize slots whose muscles are both recovered and below MEV/MAV.
        val statMap = stats.associateBy { it.muscle }
        val rankedTemplates = templates.sortedByDescending { slot ->
            slot.muscles.sumOf { m ->
                val st = statMap[m]
                if (st == null) 50 else ((st.neglectScore * 0.6) + (st.recoveryPct * 0.4)).roundToInt()
            } / slot.muscles.size.coerceAtLeast(1)
        }

        val trainingOffsets: Set<Int> = when (state.weeklyDaysGoal) {
            2 -> setOf(0, 3)
            3 -> setOf(0, 2, 4)
            5 -> setOf(0, 1, 2, 4, 5)
            6 -> setOf(0, 1, 2, 3, 4, 5)
            else -> setOf(0, 1, 3, 4)
        }

        val usedRecently = mutableSetOf<String>()
        val newPlan = mutableListOf<DayPlan>()
        var slotIdx = 0

        for (offset in 0..6) {
            val day = today + offset
            if (offset == 0 && keepCompletedToday && existingToday != null) {
                newPlan.add(existingToday)
                continue
            }
            if (offset in trainingOffsets && slotIdx < rankedTemplates.size) {
                val slot = rankedTemplates[slotIdx++]
                val picked = pickExercisesForSlot(slot.muscles, avail, usedRecently)
                newPlan.add(
                    DayPlan(
                        epochDay = day,
                        label = slot.label,
                        focus = slot.muscles,
                        exerciseIds = picked.map { it.id },
                        completed = false,
                        shifted = false
                    )
                )
            } else {
                newPlan.add(
                    DayPlan(
                        epochDay = day,
                        label = "Active Rest / Recovery",
                        focus = emptyList(),
                        exerciseIds = emptyList(),
                        completed = false,
                        shifted = false
                    )
                )
            }
        }

        state.weekPlan.clear()
        state.weekPlan.addAll(newPlan)
    }

    private fun pickExercisesForSlot(
        muscles: List<Muscle>,
        avail: List<Exercise>,
        usedRecently: MutableSet<String>
    ): List<Exercise> {
        val picked = mutableListOf<Exercise>()
        val targetCount = 5
        for (m in muscles) {
            if (picked.size >= targetCount) break
            val candidates = avail.filter { it.primary == m && it.id !in picked.map { p -> p.id } }
            val fresh = candidates.firstOrNull { it.id !in usedRecently } ?: candidates.firstOrNull()
            if (fresh != null) {
                picked.add(fresh)
                usedRecently.add(fresh.id)
            }
        }
        for (m in muscles) {
            if (picked.size >= targetCount) break
            val extra = avail.firstOrNull { it.primary == m && it.id !in picked.map { p -> p.id } }
            if (extra != null) picked.add(extra)
        }
        return picked
    }

    fun todayPlan(state: AppState): DayPlan {
        ensureWeekPlan(state)
        val today = todayEpochDay()
        return state.weekPlan.firstOrNull { it.epochDay == today }
            ?: DayPlan(today, "Active Rest / Recovery", emptyList(), emptyList())
    }

    fun applySkipAndReprogram(state: AppState, silent: Boolean = false): String {
        ensureWeekPlan(state)
        val today = todayEpochDay()
        val now = System.currentTimeMillis()
        state.lastCheckInMs = now
        if (silent) state.silentSkipCount++

        val todaySlot = state.weekPlan.firstOrNull { it.epochDay == today }
        if (todaySlot != null && !todaySlot.completed && todaySlot.exerciseIds.isNotEmpty()) {
            state.logs.add(
                WorkoutLog(
                    id = "skip_$now",
                    epochMs = now,
                    epochDay = today,
                    mode = "SKIPPED",
                    label = "Skipped: ${todaySlot.label}",
                    entries = emptyList()
                )
            )
            val pendingWorkouts = state.weekPlan
                .filter { it.epochDay >= today && !it.completed && it.exerciseIds.isNotEmpty() }
                .map { it.copy(shifted = true) }

            val rebuilt = mutableListOf<DayPlan>()
            rebuilt.add(
                DayPlan(
                    epochDay = today,
                    label = "Rest (Shifted)",
                    focus = emptyList(),
                    exerciseIds = emptyList(),
                    completed = true,
                    shifted = true
                )
            )
            var idx = 0
            for (offset in 1..6) {
                val day = today + offset
                if (idx < pendingWorkouts.size) {
                    val w = pendingWorkouts[idx++]
                    rebuilt.add(w.copy(epochDay = day, shifted = true))
                } else {
                    rebuilt.add(
                        DayPlan(
                            epochDay = day,
                            label = "Active Rest / Recovery",
                            focus = emptyList(),
                            exerciseIds = emptyList(),
                            completed = false,
                            shifted = false
                        )
                    )
                }
            }
            state.weekPlan.clear()
            state.weekPlan.addAll(rebuilt)
            return "Shifted ${todaySlot.label} to tomorrow."
        }
        return "Today already rest or done."
    }

    fun recordWorkout(
        state: AppState,
        mode: String,
        label: String,
        entries: List<ExerciseLog>,
        targetEpochDay: Long = todayEpochDay()
    ): String {
        val now = System.currentTimeMillis()
        val today = todayEpochDay()
        val logMs = if (targetEpochDay == today) {
            now
        } else {
            LocalDate.ofEpochDay(targetEpochDay)
                .atTime(12, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }
        state.logs.add(
            WorkoutLog(
                id = "w_${now}_${targetEpochDay}",
                epochMs = logMs,
                epochDay = targetEpochDay,
                mode = mode,
                label = label,
                entries = entries
            )
        )
        state.logs.sortBy { it.epochMs }
        state.lastCheckInMs = now
        if (logMs > state.lastWorkoutMs) state.lastWorkoutMs = logMs

        ensureWeekPlan(state)
        if (targetEpochDay == today) {
            val idx = state.weekPlan.indexOfFirst { it.epochDay == today }
            val trainedMuscles = entries.map { it.primary }.distinct()
            val doneDay = DayPlan(
                epochDay = today,
                label = label,
                focus = trainedMuscles,
                exerciseIds = entries.map { it.exerciseId },
                completed = true,
                shifted = false
            )
            if (idx >= 0) state.weekPlan[idx] = doneDay else state.weekPlan.add(0, doneDay)
            if (mode == "FREESTYLE") rebuildWeekPlan(state, keepCompletedToday = true)
        } else {
            rebuildWeekPlan(state, keepCompletedToday = true)
        }

        val extraReps = entries.sumOf { e -> e.sets.sumOf { it.extraReps } }
        val dayStr = if (targetEpochDay == today) "" else " for ${epochDayToLabel(targetEpochDay)}"
        return if (extraReps > 0) {
            "Saved$dayStr! +$extraReps bonus reps. Recovery & week updated."
        } else {
            "Saved$dayStr! Muscle recovery & week updated."
        }
    }

    fun deleteWorkoutLog(state: AppState, logId: String) {
        state.logs.removeAll { it.id == logId }
        rebuildWeekPlan(state, keepCompletedToday = false)
    }

    fun lastWeightFor(state: AppState, exerciseId: String): Double {
        for (log in state.logs.asReversed()) {
            val match = log.entries.firstOrNull { it.exerciseId == exerciseId }
            if (match != null) {
                val w = match.sets.maxOfOrNull { it.weightKg } ?: 0.0
                if (w > 0.0) return w
            }
        }
        return 0.0
    }

    // Dynamic Double Progression (Schoenfeld + FitnessTrack pattern):
    // Hit ceiling across all sets -> bump weight (+2.5kg compounds, +1kg isolations).
    fun doubleProgressionAdvice(state: AppState, ex: Exercise): ProgressionAdvice? {
        for (log in state.logs.asReversed()) {
            val match = log.entries.firstOrNull { it.exerciseId == ex.id }
            if (match != null && match.sets.isNotEmpty()) {
                val lastW = match.sets.maxOfOrNull { it.weightKg } ?: 0.0
                val minLogged = match.sets.minOf { it.reps }
                val maxLogged = match.sets.maxOf { it.reps }
                val step = if (ex.isCompound) 2.5 else 1.0
                return when {
                    match.sets.all { it.reps >= ex.maxReps } && lastW > 0.0 -> {
                        val nextW = lastW + step
                        ProgressionAdvice(
                            "LEVEL UP",
                            "Hit ${ex.maxReps}+ all sets -> bump to ${formatWeight(nextW)} kg x ${ex.minReps} reps",
                            nextW
                        )
                    }
                    minLogged >= ex.minReps -> {
                        ProgressionAdvice(
                            "PUSH REPS",
                            "Last: ${formatWeight(lastW)} kg x $minLogged-$maxLogged -> aim +1 rep per set",
                            lastW
                        )
                    }
                    else -> {
                        ProgressionAdvice(
                            "HOLD",
                            "Last: ${formatWeight(lastW)} kg x $minLogged-$maxLogged -> lock form inside ${ex.minReps}-${ex.maxReps}",
                            lastW
                        )
                    }
                }
            }
        }
        return null
    }

    fun progressionHint(state: AppState, ex: Exercise): String? =
        doubleProgressionAdvice(state, ex)?.let { "${it.badge}: ${it.message}" }

    fun computeStrengthRank(state: AppState): StrengthRank {
        val activeLogs = state.logs.filter { it.mode != "SKIPPED" && it.entries.isNotEmpty() }
            .sortedBy { it.epochMs }

        val byExercise = mutableMapOf<String, MutableList<Pair<String, Double>>>()
        var totalExtraReps = 0
        var prCount = 0

        for (log in activeLogs) {
            for (en in log.entries) {
                totalExtraReps += en.sets.sumOf { it.extraReps }
                val bestSession = en.sets.maxOfOrNull { it.e1rm() } ?: 0.0
                if (bestSession <= 0.0) continue
                val list = byExercise.getOrPut(en.exerciseId) { mutableListOf() }
                val prevBest = list.maxOfOrNull { it.second } ?: 0.0
                if (list.isNotEmpty() && bestSession > prevBest + 0.25) prCount++
                list.add(en.exerciseName to bestSession)
            }
        }

        val evolutions = byExercise.map { (id, history) ->
            val base = history.first().second
            val best = history.maxOf { it.second }
            val gain = if (base > 0.0) ((best - base) / base) * 100.0 else 0.0
            LiftEvolution(id, history.last().first, base, best, gain, history.size)
        }.sortedByDescending { it.gainPct }

        val multiSession = evolutions.filter { it.sessions >= 2 }
        val avgGain = if (multiSession.isEmpty()) 0.0 else multiSession.map { it.gainPct }.average()

        val score = (activeLogs.size * 12) +
            (prCount * 18) +
            (avgGain * 4.0).roundToInt().coerceAtLeast(0) +
            (totalExtraReps / 2)

        val tier = when {
            score >= 450 -> "TITAN"
            score >= 300 -> "DIAMOND"
            score >= 180 -> "PLATINUM"
            score >= 100 -> "GOLD"
            score >= 50 -> "SILVER"
            score >= 15 -> "BRONZE"
            else -> "WOOD"
        }

        return StrengthRank(tier, score, avgGain, activeLogs.size, totalExtraReps, prCount, evolutions.take(6))
    }

    const val LB_PER_KG = 2.2046226218

    fun kgToLb(kg: Double): Double =
        if (kg <= 0.0) 0.0 else ((kg * LB_PER_KG) * 10.0).roundToInt() / 10.0

    fun lbToKg(lb: Double): Double =
        if (lb <= 0.0) 0.0 else ((lb / LB_PER_KG) * 10.0).roundToInt() / 10.0

    fun formatWeight(w: Double): String =
        if (w % 1.0 == 0.0) w.toInt().toString() else String.format("%.1f", w)

    fun formatShortDate(epochMs: Long): String {
        val d = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
        return "${d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${d.dayOfMonth}"
    }
}
