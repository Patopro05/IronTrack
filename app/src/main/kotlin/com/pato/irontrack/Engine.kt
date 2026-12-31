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

    // Single source of truth: Recommended Next Session ALWAYS matches the unified split planner.
    fun recommendNextSession(state: AppState): NextRecommendation {
        ensureWeekPlan(state)
        val today = todayEpochDay()
        val statsByMuscle = computeMuscleStats(state).associateBy { it.muscle }
        val todaySlot = state.weekPlan.firstOrNull { it.epochDay == today }
        val nextTrain = state.weekPlan.firstOrNull { !it.completed && it.exerciseIds.isNotEmpty() }
            ?: state.weekPlan.firstOrNull { it.exerciseIds.isNotEmpty() }

        if (nextTrain == null) {
            return NextRecommendation("Rest & Recovery", "Enable gym machines in Gear tab.", emptyList(), emptyList())
        }

        val exercises = nextTrain.exerciseIds.mapNotNull { Catalog.findById(state, it) }
        val topMetrics = nextTrain.focus.distinct().take(3).joinToString("  |  ") { m ->
            val st = statsByMuscle[m]
            if (st == null) m.label else "${m.label} (${st.recoveryPct}% rec, ${formatSets(st.sets7d)}/${st.mevSets} MEV)"
        }
        val prefix = when {
            nextTrain.epochDay == today -> "Today's plan: "
            todaySlot != null && todaySlot.exerciseIds.isEmpty() && !todaySlot.completed -> {
                val streak = consecutiveStreakBefore(state, today)
                if (streak >= maxConsecutiveDays(state.weeklyDaysGoal)) {
                    "Rest today ($streak-day streak). Next (${epochDayToLabel(nextTrain.epochDay)}): "
                } else {
                    "Rest today (${recent7dSessionCount(state, today)}/${state.weeklyDaysGoal} weekly goal). Next (${epochDayToLabel(nextTrain.epochDay)}): "
                }
            }
            else -> "Next (${epochDayToLabel(nextTrain.epochDay)}): "
        }
        return NextRecommendation(
            title = nextTrain.label,
            reason = "$prefix$topMetrics",
            focusMuscles = nextTrain.focus,
            exercises = exercises
        )
    }

    fun recent7dSessionCount(state: AppState, refDay: Long = todayEpochDay()): Int {
        val trainedDays = state.logs
            .filter { it.mode != "SKIPPED" && it.entries.isNotEmpty() }
            .map { it.epochDay }
            .toSet()
        return trainedDays.count { it in (refDay - 6)..refDay }
    }

    fun consecutiveStreakBefore(state: AppState, day: Long = todayEpochDay()): Int {
        val trainedDays = state.logs
            .filter { it.mode != "SKIPPED" && it.entries.isNotEmpty() }
            .map { it.epochDay }
            .toSet()
        return streakEndingBefore(trainedDays, day)
    }

    private fun streakEndingBefore(trainedDays: Set<Long>, day: Long): Int {
        var streak = 0
        var d = day - 1
        while (d in trainedDays) {
            streak++
            d--
        }
        return streak
    }

    // Science-based CNS ceiling: max consecutive heavy training days before a mandatory recovery day.
    fun maxConsecutiveDays(weeklyDaysGoal: Int): Int = when (weeklyDaysGoal) {
        2 -> 1
        3, 4 -> 2
        5, 6 -> 3
        else -> 2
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

    private data class SplitSlot(
        val label: String,
        val group: String, // "PUSH", "PULL", "LEGS", "UPPER", "FULL"
        val pickOrder: List<Muscle>
    ) {
        val focus: List<Muscle> get() = pickOrder.distinct()
    }

    // Evidence-based coherent splits (Nippard / RP): 5d/wk uses ULPPL hybrid (zero random mashups).
    private fun splitTemplates(weeklyDaysGoal: Int): List<SplitSlot> = when (weeklyDaysGoal) {
        2 -> listOf(
            SplitSlot("Full Body A (Quad & Push)", "FULL", listOf(Muscle.QUADS, Muscle.CHEST, Muscle.BACK, Muscle.SHOULDERS, Muscle.CORE)),
            SplitSlot("Full Body B (Hinge & Pull)", "FULL", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.BACK, Muscle.BICEPS, Muscle.TRICEPS))
        )
        3 -> listOf(
            SplitSlot("Push (Chest, Shoulders, Triceps)", "PUSH", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.CHEST, Muscle.CORE)),
            SplitSlot("Pull (Back, Traps, Biceps)", "PULL", listOf(Muscle.BACK, Muscle.BACK, Muscle.TRAPS, Muscle.BICEPS, Muscle.FOREARMS)),
            SplitSlot("Legs (Quads, Hamstrings, Glutes)", "LEGS", listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES, Muscle.CORE))
        )
        5 -> listOf(
            SplitSlot("Push (Chest, Shoulders, Triceps)", "PUSH", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.CHEST, Muscle.SHOULDERS)),
            SplitSlot("Pull (Back, Traps, Biceps)", "PULL", listOf(Muscle.BACK, Muscle.BACK, Muscle.TRAPS, Muscle.BICEPS, Muscle.FOREARMS)),
            SplitSlot("Legs A (Quads & Calves)", "LEGS", listOf(Muscle.QUADS, Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.CALVES, Muscle.CORE)),
            SplitSlot("Upper (Chest, Back & Arms)", "UPPER", listOf(Muscle.CHEST, Muscle.BACK, Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRICEPS)),
            SplitSlot("Legs B (Hamstrings & Glutes)", "LEGS", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.QUADS, Muscle.CALVES, Muscle.CORE))
        )
        6 -> listOf(
            SplitSlot("Push A (Chest & Side Delts)", "PUSH", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.CHEST, Muscle.SHOULDERS)),
            SplitSlot("Pull A (Lats & Biceps)", "PULL", listOf(Muscle.BACK, Muscle.BACK, Muscle.BICEPS, Muscle.TRAPS, Muscle.CORE)),
            SplitSlot("Legs A (Quads & Calves)", "LEGS", listOf(Muscle.QUADS, Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.CALVES, Muscle.CORE)),
            SplitSlot("Push B (Incline & Triceps)", "PUSH", listOf(Muscle.CHEST, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.TRICEPS, Muscle.CHEST)),
            SplitSlot("Pull B (Mid-Back & Arms)", "PULL", listOf(Muscle.BACK, Muscle.TRAPS, Muscle.BICEPS, Muscle.FOREARMS, Muscle.CORE)),
            SplitSlot("Legs B (Hamstrings & Glutes)", "LEGS", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.QUADS, Muscle.CALVES, Muscle.CORE))
        )
        else -> listOf(
            SplitSlot("Upper A (Push Emphasis)", "UPPER", listOf(Muscle.CHEST, Muscle.BACK, Muscle.SHOULDERS, Muscle.TRICEPS, Muscle.BICEPS)),
            SplitSlot("Lower A (Quads & Calves)", "LEGS", listOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.CALVES, Muscle.CORE)),
            SplitSlot("Upper B (Pull Emphasis)", "UPPER", listOf(Muscle.BACK, Muscle.CHEST, Muscle.SHOULDERS, Muscle.BICEPS, Muscle.TRAPS)),
            SplitSlot("Lower B (Hamstrings & Glutes)", "LEGS", listOf(Muscle.HAMSTRINGS, Muscle.GLUTES, Muscle.QUADS, Muscle.CALVES, Muscle.CORE))
        )
    }

    private fun inferGroupFromLog(log: WorkoutLog?): String {
        if (log == null || log.entries.isEmpty()) return ""
        val prims = log.entries.map { it.primary }.toSet()
        val hasLegs = prims.any { it in setOf(Muscle.QUADS, Muscle.HAMSTRINGS, Muscle.GLUTES) }
        val hasPush = Muscle.CHEST in prims || Muscle.TRICEPS in prims
        val hasPull = Muscle.BACK in prims || Muscle.BICEPS in prims
        return when {
            hasLegs && !hasPush && !hasPull -> "LEGS"
            hasPush && !hasPull -> "PUSH"
            hasPull && !hasPush -> "PULL"
            hasPush && hasPull -> "UPPER"
            else -> ""
        }
    }

    fun rebuildWeekPlan(state: AppState, keepCompletedToday: Boolean = true) {
        val today = todayEpochDay()
        val existingToday = state.weekPlan.firstOrNull { it.epochDay == today && it.completed }
        val stats = computeMuscleStats(state)
        val statMap = stats.associateBy { it.muscle }
        val avail = Catalog.availableExercises(state)
        val templates = splitTemplates(state.weeklyDaysGoal)
        val maxConsec = maxConsecutiveDays(state.weeklyDaysGoal)

        // Include real logged training days so rolling 7-day volume & consecutive streaks are always respected.
        val loggedDays = state.logs
            .filter { it.mode != "SKIPPED" && it.entries.isNotEmpty() }
            .map { it.epochDay }
            .toSet()
        val scheduledDays = loggedDays.toMutableSet()

        val lastLoggedBeforeToday = state.logs
            .filter { it.mode != "SKIPPED" && it.entries.isNotEmpty() && it.epochDay <= today }
            .maxByOrNull { it.epochMs }
        var prevDayGroup = if (lastLoggedBeforeToday != null && (today - lastLoggedBeforeToday.epochDay) <= 1L) {
            inferGroupFromLog(lastLoggedBeforeToday)
        } else ""

        val remainingTemplates = templates.toMutableList()
        val usedRecently = mutableSetOf<String>()
        val newPlan = mutableListOf<DayPlan>()

        for (offset in 0..6) {
            val day = today + offset
            if (offset == 0 && keepCompletedToday && (existingToday != null || today in loggedDays)) {
                val kept = existingToday ?: state.logs
                    .lastOrNull { it.epochDay == today && it.mode != "SKIPPED" }
                    ?.let { log ->
                        DayPlan(
                            epochDay = today,
                            label = log.label,
                            focus = log.entries.map { it.primary }.distinct(),
                            exerciseIds = log.entries.map { it.exerciseId },
                            completed = true,
                            shifted = false
                        )
                    }
                if (kept != null) {
                    newPlan.add(kept)
                    scheduledDays.add(today)
                    prevDayGroup = inferGroupFromLog(lastLoggedBeforeToday)
                    continue
                }
            }

            // Check physiological caps: rolling 7d budget AND consecutive heavy-day CNS limit.
            val rolling7 = scheduledDays.count { it in (day - 6)..day }
            val streakBefore = streakEndingBefore(scheduledDays, day)
            val canTrain = rolling7 < state.weeklyDaysGoal && streakBefore < maxConsec

            if (canTrain && avail.isNotEmpty()) {
                val pool = if (remainingTemplates.isNotEmpty()) remainingTemplates else templates.toMutableList()
                // Rank candidate coherent split days by readiness (recovery) + volume deficit, avoiding back-to-back overlap.
                val bestSlot = pool.maxBy { slot ->
                    val distinctMuscles = slot.focus
                    val avgRec = distinctMuscles.map { statMap[it]?.recoveryPct ?: 100 }.average()
                    val avgNeg = distinctMuscles.map { statMap[it]?.neglectScore ?: 50 }.average()
                    val fatiguedPenalty = if (offset <= 1 && distinctMuscles.take(2).any { (statMap[it]?.recoveryPct ?: 100) < 65 }) -40.0 else 0.0
                    val repeatGroupPenalty = if (slot.group == prevDayGroup && slot.group != "FULL") -35.0 else 0.0
                    (avgRec * 0.55) + (avgNeg * 0.45) + fatiguedPenalty + repeatGroupPenalty
                }
                remainingTemplates.remove(bestSlot)
                val picked = pickExercisesForSlot(bestSlot.pickOrder, avail, usedRecently)
                newPlan.add(
                    DayPlan(
                        epochDay = day,
                        label = bestSlot.label,
                        focus = bestSlot.focus,
                        exerciseIds = picked.map { it.id },
                        completed = false,
                        shifted = false
                    )
                )
                scheduledDays.add(day)
                prevDayGroup = bestSlot.group
            } else {
                val restLabel = if (streakBefore >= maxConsec) {
                    "Active Rest (CNS Recovery)"
                } else {
                    "Rest (${state.weeklyDaysGoal}/${state.weeklyDaysGoal} Weekly Goal)"
                }
                newPlan.add(
                    DayPlan(
                        epochDay = day,
                        label = restLabel,
                        focus = emptyList(),
                        exerciseIds = emptyList(),
                        completed = false,
                        shifted = false
                    )
                )
                prevDayGroup = ""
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
        for (m in muscles.distinct()) {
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
            // Always rebalance remaining upcoming week so rolling 7d budget & consecutive-day rest stay accurate.
            rebuildWeekPlan(state, keepCompletedToday = true)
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
