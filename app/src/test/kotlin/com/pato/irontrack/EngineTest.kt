package com.pato.irontrack

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

// Unit tests for Catalog integrity and Engine hypertrophy/recovery/progression algorithms.

class EngineTest {

    private fun freshState(weeklyDaysGoal: Int = 4): AppState = AppState(
        equipment = Catalog.defaultEquipment(),
        customExercises = mutableListOf(),
        weekPlan = mutableListOf(),
        logs = mutableListOf(),
        weeklyDaysGoal = weeklyDaysGoal,
        lastCheckInMs = System.currentTimeMillis(),
        lastWorkoutMs = 0L,
        silentSkipCount = 0
    )

    @Test
    fun catalogIntegrity_allExercisesReferenceValidGearAndWeights() {
        val gearIds = Catalog.defaultEquipment().map { it.id }.toSet()
        assertEquals(20, gearIds.size)
        assertEquals(69, Catalog.builtInExercises.size)

        val seenIds = mutableSetOf<String>()
        for (ex in Catalog.builtInExercises) {
            assertTrue("Duplicate exercise id: ${ex.id}", seenIds.add(ex.id))
            assertTrue("Invalid gear for ${ex.id}", ex.gearIds.all { it in gearIds })
            val primaryWeight = ex.muscles[ex.primary] ?: 0.0
            assertTrue("Primary muscle must have >= 0.85 weight in ${ex.id}", primaryWeight >= 0.85)
            assertEquals("Primary muscle must be max weight in ${ex.id}", ex.muscles.values.max(), primaryWeight, 0.001)
            assertTrue("All weights must be in (0, 1] for ${ex.id}", ex.muscles.values.all { it > 0.0 && it <= 1.0 })
            assertTrue("Invalid rep range for ${ex.id}", ex.minReps in 1..ex.maxReps)
        }
    }

    @Test
    fun schoenfeldRestIntervals_differentiateLowerCompoundUpperCompoundAndIsolation() {
        val squat = Catalog.builtInExercises.first { it.id == "bb_free_squat" }
        val bench = Catalog.builtInExercises.first { it.id == "db_flat_press" }
        val curl = Catalog.builtInExercises.first { it.id == "preacher_curl" }

        assertEquals(150, Engine.recommendedRestSec(squat))
        assertEquals(120, Engine.recommendedRestSec(bench))
        assertTrue(Engine.recommendedRestSec(curl) in 60..90)
    }

    @Test
    fun computeMuscleStats_fractionalStabilizersDoNotResetDirectRecency() {
        val state = freshState()
        val squat = Catalog.builtInExercises.first { it.id == "bb_free_squat" }
        val entry = ExerciseLog(
            exerciseId = squat.id,
            exerciseName = squat.name,
            primary = squat.primary,
            muscles = squat.muscles,
            sets = List(4) { SetLog(weightKg = 80.0, reps = 10, targetReps = 10) }
        )

        Engine.recordWorkout(state, "PLANNED", "Legs", listOf(entry))
        val stats = Engine.computeMuscleStats(state).associateBy { it.muscle }

        // Quads (1.0) and Glutes (>= 0.45) count as direct hits today.
        assertEquals(0, stats.getValue(Muscle.QUADS).daysSince)
        assertEquals(4.0, stats.getValue(Muscle.QUADS).sets7d, 0.01)
        assertTrue(stats.getValue(Muscle.QUADS).recoveryPct < 60)

        // Core is only a minor stabilizer (< 0.45) on squat: adds fractional volume, never resets direct clock.
        val coreWeight = squat.muscles[Muscle.CORE] ?: 0.0
        if (coreWeight in 0.01..0.44) {
            assertEquals(99, stats.getValue(Muscle.CORE).daysSince)
            assertEquals(4.0 * coreWeight, stats.getValue(Muscle.CORE).sets7d, 0.1)
        }
    }

    @Test
    fun hourlyRecovery_rechargesFasterForArmsThanQuads() {
        val state = freshState()
        val now = System.currentTimeMillis()
        val fortyHoursAgo = now - (40L * 3_600_000L)
        val epochDay = LocalDate.now().minusDays(2).toEpochDay()

        val curl = Catalog.builtInExercises.first { it.id == "preacher_curl" }
        val squat = Catalog.builtInExercises.first { it.id == "bb_free_squat" }

        state.logs.add(
            WorkoutLog(
                id = "w_recovery_test",
                epochMs = fortyHoursAgo,
                epochDay = epochDay,
                mode = "FREESTYLE",
                label = "Recovery Test",
                entries = listOf(
                    ExerciseLog(curl.id, curl.name, curl.primary, curl.muscles, List(4) { SetLog(25.0, 12, 12) }),
                    ExerciseLog(squat.id, squat.name, squat.primary, squat.muscles, List(4) { SetLog(80.0, 10, 10) })
                )
            )
        )

        val stats = Engine.computeMuscleStats(state).associateBy { it.muscle }
        // Biceps recovery window is 36h -> 100% recovered at 40h. Quads window is 72h -> still partially fatigued.
        assertEquals(100, stats.getValue(Muscle.BICEPS).recoveryPct)
        assertTrue(stats.getValue(Muscle.QUADS).recoveryPct in 50..90)
    }

    @Test
    fun doubleProgression_suggestsSmartStepOnCeilingHit() {
        val state = freshState()
        val bench = Catalog.builtInExercises.first { it.id == "db_flat_press" }
        val curl = Catalog.builtInExercises.first { it.id == "preacher_curl" }

        Engine.recordWorkout(
            state,
            "PLANNED",
            "Upper",
            listOf(
                ExerciseLog(bench.id, bench.name, bench.primary, bench.muscles, List(4) { SetLog(30.0, bench.maxReps, bench.maxReps) }),
                ExerciseLog(curl.id, curl.name, curl.primary, curl.muscles, List(3) { SetLog(20.0, curl.maxReps, curl.maxReps) })
            )
        )

        val benchAdvice = Engine.doubleProgressionAdvice(state, bench)
        val curlAdvice = Engine.doubleProgressionAdvice(state, curl)

        assertNotNull(benchAdvice)
        assertNotNull(curlAdvice)
        assertEquals("LEVEL UP", benchAdvice!!.badge)
        assertEquals(32.5, benchAdvice.suggestedWeightKg, 0.001)
        assertEquals("LEVEL UP", curlAdvice!!.badge)
        assertEquals(21.0, curlAdvice.suggestedWeightKg, 0.001)
    }

    @Test
    fun backdatedWorkout_updatesHistoryWithoutMarkingTodayCompleted() {
        val state = freshState()
        Engine.ensureWeekPlan(state)

        val yesterday = Engine.todayEpochDay() - 1
        val legExt = Catalog.builtInExercises.first { it.id == "leg_extension" }
        val entry = ExerciseLog(legExt.id, legExt.name, legExt.primary, legExt.muscles, List(4) { SetLog(45.0, 14, 12) })

        val msg = Engine.recordWorkout(state, "FREESTYLE", "Full Legs", listOf(entry), targetEpochDay = yesterday)
        assertTrue(msg.contains("+8 bonus reps"))
        assertEquals(1, state.logs.size)
        assertEquals(yesterday, state.logs.first().epochDay)

        val todayPlan = Engine.todayPlan(state)
        assertTrue("Today must remain uncompleted after backdated log", !todayPlan.completed)
    }

    @Test
    fun silentSkip_shiftsTodayToTomorrowAndIncrementsCounter() {
        val state = freshState(weeklyDaysGoal = 4)
        Engine.ensureWeekPlan(state)
        val originalToday = Engine.todayPlan(state)
        assertTrue(originalToday.exerciseIds.isNotEmpty())

        val result = Engine.applySkipAndReprogram(state, silent = true)
        assertTrue(result.startsWith("Shifted "))
        assertEquals(1, state.silentSkipCount)

        val updatedToday = Engine.todayPlan(state)
        assertTrue(updatedToday.completed)
        assertTrue(updatedToday.shifted)
        assertTrue(updatedToday.exerciseIds.isEmpty())

        val tomorrow = state.weekPlan.first { it.epochDay == Engine.todayEpochDay() + 1 }
        assertEquals(originalToday.label, tomorrow.label)
        assertTrue(tomorrow.shifted)
    }

    @Test
    fun strengthRank_tracksPrsExtraRepsAndGainPct() {
        val state = freshState()
        val bench = Catalog.builtInExercises.first { it.id == "db_flat_press" }
        val day1 = Engine.todayEpochDay() - 5
        val day2 = Engine.todayEpochDay() - 1

        Engine.recordWorkout(
            state,
            "PLANNED",
            "Session 1",
            listOf(ExerciseLog(bench.id, bench.name, bench.primary, bench.muscles, List(3) { SetLog(20.0, 10, 10) })),
            targetEpochDay = day1
        )
        Engine.recordWorkout(
            state,
            "PLANNED",
            "Session 2",
            listOf(ExerciseLog(bench.id, bench.name, bench.primary, bench.muscles, List(3) { SetLog(25.0, 12, 10) })),
            targetEpochDay = day2
        )

        val rank = Engine.computeStrengthRank(state)
        assertEquals(2, rank.totalWorkouts)
        assertEquals(1, rank.prCount)
        assertEquals(6, rank.totalExtraReps)
        assertTrue(rank.avgGainPct > 25.0)
        assertTrue(rank.score > 50)
    }

    @Test
    fun recommendNextSession_returnsActionableExercisesFromAvailableGear() {
        val state = freshState()
        val rec = Engine.recommendNextSession(state)
        assertTrue(rec.focusMuscles.isNotEmpty())
        assertTrue(rec.exercises.isNotEmpty())
        val availIds = Catalog.availableExercises(state).map { it.id }.toSet()
        assertTrue(rec.exercises.all { it.id in availIds })
    }

    @Test
    fun weightConversion_autoSyncsKgAndLbAccurately() {
        assertEquals(0.0, Engine.kgToLb(0.0), 0.001)
        assertEquals(0.0, Engine.lbToKg(0.0), 0.001)
        assertEquals(110.2, Engine.kgToLb(50.0), 0.05)
        assertEquals(20.4, Engine.lbToKg(45.0), 0.05)
        assertEquals(45.4, Engine.lbToKg(100.0), 0.05)
    }

    @Test
    fun excludedExercises_skipHipThrustsInPlansWhileKeepingHistoryLookup() {
        val state = freshState()
        val availIds = Catalog.availableExercises(state).map { it.id }.toSet()
        assertTrue("bench_hip_thrust" !in availIds)
        assertTrue("smith_hip_thrust" !in availIds)
        assertTrue("machine_glute_kickback" in availIds)
        assertTrue("seated_leg_curl" in availIds)
        // Historical logs referencing hidden exercises remain resolvable via findById.
        assertNotNull(Catalog.findById(state, "bench_hip_thrust"))

        // Costurera base weight metadata is present without altering logged numbers.
        val (baseKg, note) = Catalog.machineBaseInfo(state, listOf("seated_calf"))
        assertEquals(11.3, baseKg, 0.01)
        assertTrue(note.contains("11.3 kg"))
    }

    @Test
    fun unifiedPlanner_enforcesCnsRestAfterFourDayStreakAndMatchesRecommendedSession() {
        val state = freshState(weeklyDaysGoal = 5)
        val today = Engine.todayEpochDay()
        val bench = Catalog.builtInExercises.first { it.id == "db_flat_press" }
        val curl = Catalog.builtInExercises.first { it.id == "seated_leg_curl" }

        // Simulate Pato's real 4-day streak (Sat, Sun, Mon, Tue = today-4 .. today-1).
        for (offset in 4 downTo 1) {
            val ex = if (offset % 2 == 0) bench else curl
            Engine.recordWorkout(
                state,
                "FREESTYLE",
                "Day -$offset",
                listOf(ExerciseLog(ex.id, ex.name, ex.primary, ex.muscles, List(3) { SetLog(40.0, 10, 10) })),
                targetEpochDay = today - offset
            )
        }

        // Today (Day 5 after 4 consecutive days) MUST be scheduled as a CNS Recovery rest day.
        val todayPlan = Engine.todayPlan(state)
        assertTrue("Expected rest day after 4-day streak, got: ${todayPlan.label}", todayPlan.exerciseIds.isEmpty())
        assertTrue(todayPlan.label.contains("Rest"))

        // No "Recomp Weak Points" spam anywhere in the 7-day plan.
        assertTrue(state.weekPlan.none { it.label.contains("Weak Points") })

        // Rolling 7-day training count must never exceed weeklyDaysGoal (5) across any planned day.
        val allTrainedDays = state.logs.map { it.epochDay }.toMutableSet()
        for (dp in state.weekPlan) {
            if (dp.exerciseIds.isNotEmpty()) allTrainedDays.add(dp.epochDay)
        }
        for (dp in state.weekPlan) {
            val rolling7 = allTrainedDays.count { it in (dp.epochDay - 6)..dp.epochDay }
            assertTrue("Rolling 7d sessions ($rolling7) exceeded goal 5 on day ${dp.epochDay}", rolling7 <= 5)
        }

        // Recommended Next Session MUST match the exact next uncompleted training day in weekPlan.
        val rec = Engine.recommendNextSession(state)
        val nextPlanned = state.weekPlan.first { !it.completed && it.exerciseIds.isNotEmpty() }
        assertEquals(nextPlanned.label, rec.title)
        assertEquals(nextPlanned.exerciseIds, rec.exercises.map { it.id })
    }
}
