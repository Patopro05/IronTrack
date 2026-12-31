package com.pato.irontrack

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// Atomic JSON store with backwards compatibility for older v1/v2 logs.

object Store {
    private const val FILE_NAME = "irontrack.json"
    private const val DRAFT_FILE = "active_draft.json"
    private const val CURRENT_SCHEMA = 4

    @Synchronized
    fun load(context: Context): AppState {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) {
            val fresh = defaultState()
            Engine.ensureWeekPlan(fresh)
            save(context, fresh)
            return fresh
        }
        return try {
            val root = JSONObject(file.readText())
            val oldSchema = root.optInt("schemaVersion", 1)
            val state = decodeState(root)
            if (oldSchema < 4) {
                // Schema v4 migration: replace legacy "Recomp Weak Points" week plan with unified ULPPL history-aware schedule.
                Engine.rebuildWeekPlan(state, keepCompletedToday = true)
                save(context, state)
            } else {
                Engine.ensureWeekPlan(state)
            }
            state
        } catch (_: Exception) {
            // Preserve unreadable raw file before fallback so history is never silently lost.
            runCatching {
                val backup = File(context.filesDir, "irontrack_backup_${System.currentTimeMillis()}.json")
                file.copyTo(backup, overwrite = true)
            }
            val fresh = defaultState()
            Engine.ensureWeekPlan(fresh)
            save(context, fresh)
            fresh
        }
    }

    @Synchronized
    fun save(context: Context, state: AppState) {
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        val target = File(context.filesDir, FILE_NAME)
        tmp.writeText(encodeState(state).toString())
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
    }

    @Synchronized
    fun saveDraft(context: Context, draft: ActiveSessionDraft) {
        val tmp = File(context.filesDir, "$DRAFT_FILE.tmp")
        val target = File(context.filesDir, DRAFT_FILE)
        val root = JSONObject().apply {
            put("mode", draft.mode)
            put("title", draft.title)
            put("targetEpochDay", draft.targetEpochDay)
            put("restEndEpochMs", draft.restEndEpochMs)
            put("restExerciseName", draft.restExerciseName)
            put("updatedAtMs", draft.updatedAtMs)
            put("blocks", JSONArray().apply {
                draft.blocks.forEach { blk ->
                    put(JSONObject().apply {
                        put("exerciseId", blk.exerciseId)
                        put("sets", JSONArray().apply {
                            blk.sets.forEach { s ->
                                put(JSONObject().apply {
                                    put("weightKg", s.weightKg)
                                    put("reps", s.reps)
                                    put("targetReps", s.targetReps)
                                    put("done", s.done)
                                })
                            }
                        })
                    })
                }
            })
        }
        tmp.writeText(root.toString())
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
    }

    @Synchronized
    fun loadDraft(context: Context): ActiveSessionDraft? {
        val file = File(context.filesDir, DRAFT_FILE)
        if (!file.exists()) return null
        return try {
            val root = JSONObject(file.readText())
            val mode = root.optString("mode", "")
            if (mode.isBlank()) return null
            val bArr = root.optJSONArray("blocks")
            val blocks = mutableListOf<DraftExercise>()
            if (bArr != null) {
                for (i in 0 until bArr.length()) {
                    val bo = bArr.getJSONObject(i)
                    val sArr = bo.optJSONArray("sets")
                    val sets = mutableListOf<DraftSet>()
                    if (sArr != null) {
                        for (j in 0 until sArr.length()) {
                            val so = sArr.getJSONObject(j)
                            sets.add(
                                DraftSet(
                                    weightKg = so.optDouble("weightKg", 0.0),
                                    reps = so.optInt("reps", 0),
                                    targetReps = so.optInt("targetReps", 10),
                                    done = so.optBoolean("done", false)
                                )
                            )
                        }
                    }
                    blocks.add(DraftExercise(bo.getString("exerciseId"), sets))
                }
            }
            ActiveSessionDraft(
                mode = mode,
                title = root.optString("title", ""),
                targetEpochDay = root.optLong("targetEpochDay", Engine.todayEpochDay()),
                blocks = blocks,
                restEndEpochMs = root.optLong("restEndEpochMs", 0L),
                restExerciseName = root.optString("restExerciseName", ""),
                updatedAtMs = root.optLong("updatedAtMs", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun clearDraft(context: Context) {
        File(context.filesDir, DRAFT_FILE).delete()
        File(context.filesDir, "$DRAFT_FILE.tmp").delete()
    }

    private fun defaultState(): AppState = AppState(
        equipment = Catalog.defaultEquipment(),
        customExercises = mutableListOf(),
        weekPlan = mutableListOf(),
        logs = mutableListOf(),
        weeklyDaysGoal = 4,
        lastCheckInMs = System.currentTimeMillis(),
        lastWorkoutMs = 0L,
        silentSkipCount = 0
    )

    private fun encodeState(s: AppState): JSONObject = JSONObject().apply {
        put("schemaVersion", CURRENT_SCHEMA)
        put("weeklyDaysGoal", s.weeklyDaysGoal)
        put("lastCheckInMs", s.lastCheckInMs)
        put("lastWorkoutMs", s.lastWorkoutMs)
        put("silentSkipCount", s.silentSkipCount)
        put("excludedExerciseIds", JSONArray(s.excludedExerciseIds.toList()))

        put("equipment", JSONArray().apply {
            s.equipment.forEach { eq ->
                put(JSONObject().apply {
                    put("id", eq.id)
                    put("name", eq.name)
                    put("style", eq.style)
                    put("enabled", eq.enabled)
                    put("baseWeightKg", eq.baseWeightKg)
                    put("weightNote", eq.weightNote)
                })
            }
        })

        put("customExercises", JSONArray().apply {
            s.customExercises.forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id)
                    put("name", ex.name)
                    put("primary", ex.primary.name)
                    put("targetDetail", ex.targetDetail)
                    put("muscles", encodeMuscleMap(ex.muscles))
                    put("gearIds", JSONArray(ex.gearIds))
                    put("sets", ex.sets)
                    put("minReps", ex.minReps)
                    put("maxReps", ex.maxReps)
                    put("restSec", ex.restSec)
                    put("cue", ex.cue)
                    put("swapTip", ex.swapTip)
                })
            }
        })

        put("weekPlan", JSONArray().apply {
            s.weekPlan.forEach { dp ->
                put(JSONObject().apply {
                    put("epochDay", dp.epochDay)
                    put("label", dp.label)
                    put("focus", JSONArray(dp.focus.map { it.name }))
                    put("exerciseIds", JSONArray(dp.exerciseIds))
                    put("completed", dp.completed)
                    put("shifted", dp.shifted)
                })
            }
        })

        put("logs", JSONArray().apply {
            s.logs.forEach { log ->
                put(JSONObject().apply {
                    put("id", log.id)
                    put("epochMs", log.epochMs)
                    put("epochDay", log.epochDay)
                    put("mode", log.mode)
                    put("label", log.label)
                    put("entries", JSONArray().apply {
                        log.entries.forEach { en ->
                            put(JSONObject().apply {
                                put("exerciseId", en.exerciseId)
                                put("exerciseName", en.exerciseName)
                                put("primary", en.primary.name)
                                put("muscles", encodeMuscleMap(en.muscles))
                                put("sets", JSONArray().apply {
                                    en.sets.forEach { st ->
                                        put(JSONObject().apply {
                                            put("weightKg", st.weightKg)
                                            put("reps", st.reps)
                                            put("targetReps", st.targetReps)
                                        })
                                    }
                                })
                            })
                        }
                    })
                })
            }
        })
    }

    private fun encodeMuscleMap(map: Map<Muscle, Double>): JSONObject = JSONObject().apply {
        map.forEach { (m, w) -> put(m.name, w) }
    }

    private fun decodeMuscleMap(obj: JSONObject?, primary: Muscle, legacySecondary: JSONArray?): Map<Muscle, Double> {
        if (obj != null && obj.length() > 0) {
            val out = mutableMapOf<Muscle, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val m = Muscle.entries.firstOrNull { it.name == k } ?: continue
                out[m] = obj.optDouble(k, 1.0)
            }
            if (out.isNotEmpty()) return out
        }
        // Fallback for v1/v2 saved entries.
        val out = mutableMapOf(primary to 1.0)
        if (legacySecondary != null) {
            for (i in 0 until legacySecondary.length()) {
                val m = Muscle.entries.firstOrNull { it.name == legacySecondary.getString(i) }
                if (m != null && m != primary) out[m] = 0.35
            }
        }
        return out
    }

    private fun decodeState(root: JSONObject): AppState {
        val eqArr = root.optJSONArray("equipment")
        val equipment = mutableListOf<Equipment>()
        if (eqArr != null && eqArr.length() > 0) {
            for (i in 0 until eqArr.length()) {
                val o = eqArr.getJSONObject(i)
                equipment.add(
                    Equipment(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        style = o.optString("style", ""),
                        enabled = o.optBoolean("enabled", true),
                        baseWeightKg = o.optDouble("baseWeightKg", 0.0),
                        weightNote = o.optString("weightNote", "")
                    )
                )
            }
        } else {
            equipment.addAll(Catalog.defaultEquipment())
        }

        // Schema v2 migration: auto-add newly introduced gym machines to existing saves once.
        val schemaVer = root.optInt("schemaVersion", 1)
        val defaultsById = Catalog.defaultEquipment().associateBy { it.id }
        if (schemaVer < 2) {
            val existingIds = equipment.map { it.id }.toSet()
            Catalog.defaultEquipment()
                .filter { it.id in setOf("hip_abductor_adductor", "seated_calf") && it.id !in existingIds }
                .forEach { equipment.add(it) }
        }
        // Schema v3 migration: add Glute Kickback Machine, refresh multi-stack/combo gear metadata + base weights.
        if (schemaVer < 3) {
            val existingIds = equipment.map { it.id }.toSet()
            defaultsById["glute_kickback"]?.let { if (it.id !in existingIds) equipment.add(it) }
            val refreshIds = setOf("bench_decline", "cables", "leg_ext", "leg_press", "seated_calf", "barbell_free", "smith")
            for (i in equipment.indices) {
                val eq = equipment[i]
                val def = defaultsById[eq.id]
                if (eq.id in refreshIds && def != null) {
                    equipment[i] = eq.copy(
                        name = def.name,
                        style = def.style,
                        baseWeightKg = if (eq.baseWeightKg == 0.0) def.baseWeightKg else eq.baseWeightKg,
                        weightNote = if (eq.weightNote.isBlank()) def.weightNote else eq.weightNote
                    )
                }
            }
        }

        val custom = mutableListOf<Exercise>()
        val exArr = root.optJSONArray("customExercises")
        if (exArr != null) {
            for (i in 0 until exArr.length()) {
                val o = exArr.getJSONObject(i)
                val prim = parseMuscle(o.optString("primary", "CHEST"))
                custom.add(
                    Exercise(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        primary = prim,
                        targetDetail = o.optString("targetDetail", prim.label),
                        muscles = decodeMuscleMap(o.optJSONObject("muscles"), prim, o.optJSONArray("secondary")),
                        gearIds = parseStrings(o.optJSONArray("gearIds")),
                        sets = o.optInt("sets", 3),
                        minReps = o.optInt("minReps", 10),
                        maxReps = o.optInt("maxReps", 12),
                        restSec = o.optInt("restSec", 60),
                        cue = o.optString("cue", "Controlled form, full range."),
                        swapTip = o.optString("swapTip", "Swap with similar muscle movement."),
                        isCustom = true
                    )
                )
            }
        }

        val plan = mutableListOf<DayPlan>()
        val wpArr = root.optJSONArray("weekPlan")
        if (wpArr != null) {
            for (i in 0 until wpArr.length()) {
                val o = wpArr.getJSONObject(i)
                plan.add(
                    DayPlan(
                        epochDay = o.getLong("epochDay"),
                        label = o.getString("label"),
                        focus = parseMuscles(o.optJSONArray("focus")),
                        exerciseIds = parseStrings(o.optJSONArray("exerciseIds")),
                        completed = o.optBoolean("completed", false),
                        shifted = o.optBoolean("shifted", false)
                    )
                )
            }
        }

        val logs = mutableListOf<WorkoutLog>()
        val lArr = root.optJSONArray("logs")
        if (lArr != null) {
            for (i in 0 until lArr.length()) {
                val o = lArr.getJSONObject(i)
                val entries = mutableListOf<ExerciseLog>()
                val eArr = o.optJSONArray("entries")
                if (eArr != null) {
                    for (j in 0 until eArr.length()) {
                        val eo = eArr.getJSONObject(j)
                        val sets = mutableListOf<SetLog>()
                        val sArr = eo.optJSONArray("sets")
                        if (sArr != null) {
                            for (k in 0 until sArr.length()) {
                                val so = sArr.getJSONObject(k)
                                sets.add(
                                    SetLog(
                                        weightKg = so.optDouble("weightKg", 0.0),
                                        reps = so.optInt("reps", 0),
                                        targetReps = so.optInt("targetReps", 10)
                                    )
                                )
                            }
                        }
                        val exId = eo.getString("exerciseId")
                        val prim = parseMuscle(eo.optString("primary", "CHEST"))
                        // Prefer fresh catalog weights for built-in exercises so older logs get upgraded accuracy.
                        val catEx = Catalog.builtInExercises.firstOrNull { it.id == exId }
                        val mMap = catEx?.muscles
                            ?: decodeMuscleMap(eo.optJSONObject("muscles"), prim, eo.optJSONArray("secondary"))
                        entries.add(
                            ExerciseLog(
                                exerciseId = exId,
                                exerciseName = eo.getString("exerciseName"),
                                primary = prim,
                                muscles = mMap,
                                sets = sets
                            )
                        )
                    }
                }
                logs.add(
                    WorkoutLog(
                        id = o.getString("id"),
                        epochMs = o.getLong("epochMs"),
                        epochDay = o.getLong("epochDay"),
                        mode = o.optString("mode", "PLANNED"),
                        label = o.optString("label", "Workout"),
                        entries = entries
                    )
                )
            }
        }

        val excluded = if (root.has("excludedExerciseIds")) {
            parseStrings(root.optJSONArray("excludedExerciseIds")).toMutableSet()
        } else {
            mutableSetOf("bench_hip_thrust", "smith_hip_thrust")
        }

        return AppState(
            equipment = equipment,
            customExercises = custom,
            weekPlan = plan,
            logs = logs,
            weeklyDaysGoal = root.optInt("weeklyDaysGoal", 4).coerceIn(2, 6),
            lastCheckInMs = root.optLong("lastCheckInMs", System.currentTimeMillis()),
            lastWorkoutMs = root.optLong("lastWorkoutMs", 0L),
            silentSkipCount = root.optInt("silentSkipCount", 0),
            excludedExerciseIds = excluded
        )
    }

    private fun parseMuscle(name: String): Muscle =
        Muscle.entries.firstOrNull { it.name == name } ?: Muscle.CHEST

    private fun parseMuscles(arr: JSONArray?): List<Muscle> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { parseMuscle(arr.getString(it)) }
    }

    private fun parseStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { arr.getString(it) }
    }
}
