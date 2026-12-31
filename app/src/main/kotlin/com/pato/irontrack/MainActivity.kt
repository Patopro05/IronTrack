package com.pato.irontrack

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

// Single-activity White, Gold & Black luxury UI. Zero stock dialogs, zero framework bloat.

class MainActivity : Activity() {

    private lateinit var state: AppState
    private lateinit var rootLayout: LinearLayout
    private lateinit var contentScroll: ScrollView
    private lateinit var contentContainer: LinearLayout
    private lateinit var restBar: LinearLayout
    private lateinit var restBarText: TextView
    private lateinit var navBar: LinearLayout

    private var currentTab = 0 // 0=Today, 1=Muscles, 2=Week, 3=Gear
    private var bodyMapMode = BodyMapMode.VOLUME
    private var activeMode: String? = null // null, "PLANNED", "FREESTYLE"
    private var activeTitle: String = ""
    private var activeEpochDay: Long = Engine.todayEpochDay()
    private val activeBlocks = mutableListOf<LiveExerciseBlock>()
    private var restTimer: CountDownTimer? = null
    private var restEndEpochMs: Long = 0L
    private var restExerciseName: String = ""

    data class LiveSetRow(
        var weightKg: Double,
        var reps: Int,
        val targetReps: Int,
        var done: Boolean = false
    )

    data class LiveExerciseBlock(
        var exercise: Exercise,
        val sets: MutableList<LiveSetRow>,
        var showGuide: Boolean = false
    )

    // Warm boutique White, Gold, and Black palette.
    private val cBg = Color.parseColor("#F6F4EE")
    private val cCard = Color.parseColor("#FFFFFF")
    private val cBox = Color.parseColor("#FAF8F2")
    private val cBorder = Color.parseColor("#E6DEC8")
    private val cBorderStrong = Color.parseColor("#D4AF37")
    private val cBlack = Color.parseColor("#141414")
    private val cText = Color.parseColor("#171614")
    private val cMuted = Color.parseColor("#6B665C")
    private val cGoldBright = Color.parseColor("#E5C158")
    private val cGoldDeep = Color.parseColor("#8A6513")
    private val cGoldTint = Color.parseColor("#FBF3DC")
    private val cGreen = Color.parseColor("#169C53")
    private val cGreenTint = Color.parseColor("#E9F8EF")
    private val cRed = Color.parseColor("#D63838")
    private val cRedTint = Color.parseColor("#FDECEC")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        state = Store.load(this)
        state.lastCheckInMs = System.currentTimeMillis()
        Store.save(this, state)
        CheckInReceiver.scheduleNextCheckIn(this)
        requestNotificationPermissionIfNeeded()

        buildShell()
        handleIncomingIntent(intent)
        if (activeMode == null) restoreActiveDraftIfPresent()
        render()
    }

    override fun onPause() {
        persistActiveDraft()
        super.onPause()
    }

    override fun onStop() {
        persistActiveDraft()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        state = Store.load(this)
        handleIncomingIntent(intent)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (activeMode == null) {
            state = Store.load(this)
            render()
        }
    }

    override fun onDestroy() {
        restTimer?.cancel()
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(CheckInReceiver.EXTRA_OPEN_FREESTYLE, false) == true) {
            intent.removeExtra(CheckInReceiver.EXTRA_OPEN_FREESTYLE)
            NotificationManagerCompat.from(this).cancel(CheckInReceiver.NOTIF_ID)
            startFreestyleSession(Engine.todayEpochDay())
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 901)
            }
        }
    }

    private fun buildShell() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cBg)
        }

        // Sticky black+gold rest timer bar.
        restBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(cBlack)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            visibility = View.GONE
        }
        restBarText = makeText("", 15f, cGoldBright, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val stopRestBtn = makeChipButton("Skip Rest", Color.parseColor("#2A2824"), Color.WHITE, null) {
            cancelRestTimer()
        }
        restBar.addView(restBarText)
        restBar.addView(stopRestBtn)
        rootLayout.addView(restBar)

        contentScroll = ScrollView(this).apply {
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isFocusableInTouchMode = true
            setPadding(dp(16), dp(14), dp(16), dp(28))
        }
        contentScroll.addView(contentContainer)
        rootLayout.addView(contentScroll)

        rootLayout.addView(View(this).apply {
            setBackgroundColor(cBorder)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        })

        navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(cCard)
            setPadding(dp(10), dp(8), dp(10), dp(10))
        }
        rootLayout.addView(navBar)

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        setContentView(rootLayout)
    }

    private fun renderNav() {
        navBar.removeAllViews()
        val tabs = listOf("Today", "Muscles", "Week", "Gear")
        tabs.forEachIndexed { idx, label ->
            val active = (currentTab == idx && activeMode == null)
            val btn = TextView(this).apply {
                text = label
                textSize = 13f
                gravity = Gravity.CENTER
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (active) cBlack else cMuted)
                setPadding(dp(6), dp(10), dp(6), dp(10))
                background = if (active) roundedBg(cGoldTint, 12, cBorderStrong) else null
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(3)
                    marginEnd = dp(3)
                }
                setOnClickListener {
                    if (activeMode != null) {
                        Toast.makeText(this@MainActivity, "Finish or cancel active workout first.", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    currentTab = idx
                    render()
                }
            }
            navBar.addView(btn)
        }
    }

    private fun render(scrollToTop: Boolean = true) {
        renderNav()
        contentContainer.removeAllViews()
        if (activeMode != null) {
            persistActiveDraft()
            renderActiveSession()
        } else {
            when (currentTab) {
                0 -> renderTodayTab()
                1 -> renderMusclesTab()
                2 -> renderWeekTab()
                3 -> renderGearTab()
            }
        }
        if (scrollToTop) {
            contentContainer.requestFocus()
            contentScroll.post { contentScroll.scrollTo(0, 0) }
        }
    }

    private fun greeting(): String = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning, Pato"
        in 12..17 -> "Good afternoon, Pato"
        else -> "Good evening, Pato"
    }

    // ==================== TAB 0: TODAY ====================

    private fun renderTodayTab() {
        val rank = Engine.computeStrengthRank(state)
        val today = Engine.todayPlan(state)
        val neglected = Engine.mostNeglected(state, 3)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(makeText(greeting(), 22f, cText, bold = true))
        titleCol.addView(makeText("IronTrack  |  Lean Recomp  |  ${state.weeklyDaysGoal} days/wk", 12f, cMuted))
        header.addView(titleCol)
        header.addView(makeBadge("${rank.tier} (${rank.score})", cBlack, cGoldBright, cBorderStrong))
        contentContainer.addView(header)
        addSpace(14)

        if (neglected.isNotEmpty()) {
            val alertCard = makeCard()
            val aTop = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            aTop.addView(makeText("NEEDS ATTENTION", 11f, cRed, bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            aTop.addView(makeText("Open Body Map >", 11f, cGoldDeep, bold = true))
            alertCard.addView(aTop)
            addSpace(8, alertCard)

            val chipWrap = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            neglected.forEachIndexed { idx, st ->
                val d = if (st.daysSince >= 99) "never" else "${st.daysSince}d ago"
                val box = makeListBox().apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) marginStart = dp(6)
                    }
                }
                box.addView(makeText(st.muscle.label, 12f, cText, bold = true))
                box.addView(
                    makeText(
                        "${Engine.formatSets(st.sets7d)}/${st.targetSets} sets",
                        11f,
                        MuscleBodyView.colorForNeglect(st.neglectScore),
                        bold = true
                    )
                )
                box.addView(makeText(d, 10f, cMuted))
                chipWrap.addView(box)
            }
            alertCard.addView(chipWrap)
            alertCard.setOnClickListener {
                currentTab = 1
                render()
            }
            contentContainer.addView(alertCard)
            addSpace(14)
        }

        // Today's routine card.
        val todayCard = makeCard()
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(makeText(Engine.epochDayToLabel(today.epochDay), 12f, cGoldDeep, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val statusText = when {
            today.completed -> "COMPLETED"
            today.shifted -> "SHIFTED"
            today.exerciseIds.isEmpty() -> "REST DAY"
            else -> "READY"
        }
        topRow.addView(
            makeBadge(
                statusText,
                if (today.completed) cGreenTint else cGoldTint,
                if (today.completed) cGreen else cGoldDeep
            )
        )
        todayCard.addView(topRow)

        addSpace(6, todayCard)
        todayCard.addView(makeText(today.label, 21f, cText, bold = true))
        if (today.focus.isNotEmpty()) {
            todayCard.addView(makeText("Focus: " + today.focus.joinToString(", ") { it.label }, 13f, cMuted))
        }
        addSpace(12, todayCard)

        val exercises = today.exerciseIds.mapNotNull { Catalog.findById(state, it) }
        if (exercises.isEmpty()) {
            val streak = Engine.consecutiveStreakBefore(state)
            val count7d = Engine.recent7dSessionCount(state)
            val nextRec = Engine.recommendNextSession(state)
            val restBox = makeListBox()
            val restReason = if (streak >= Engine.maxConsecutiveDays(state.weeklyDaysGoal)) {
                "You trained $streak days straight ($count7d/${state.weeklyDaysGoal} this week). Resting today protects CNS drive, joint recovery, and muscle growth."
            } else {
                "Weekly target on track ($count7d/${state.weeklyDaysGoal} sessions in 7d). Walk, hydrate, and hit protein today."
            }
            restBox.addView(makeText(restReason, 13f, cText))
            if (nextRec.exercises.isNotEmpty()) {
                addSpace(6, restBox)
                restBox.addView(makeText("UP NEXT: ${nextRec.title}", 12f, cGoldDeep, bold = true))
                restBox.addView(makeText(nextRec.reason, 11.5f, cMuted))
            }
            todayCard.addView(restBox)
            if (nextRec.exercises.isNotEmpty()) {
                addSpace(12, todayCard)
                todayCard.addView(makePrimaryButton("Train Early: ${nextRec.title}") {
                    startPlannedSession(nextRec.title, nextRec.exercises)
                })
            }
        } else {
            exercises.forEachIndexed { i, ex ->
                val row = makeListBox()
                val titleRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val numPill = makeBadge("${i + 1}", cBlack, cGoldBright).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { marginEnd = dp(8) }
                }
                titleRow.addView(numPill)
                titleRow.addView(makeText(ex.name, 14f, cText, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(titleRow)
                addSpace(4, row)

                row.addView(makeText(ex.targetDetail, 12f, cGoldDeep, bold = true))
                val gearStr = Catalog.gearNames(state, ex.gearIds)
                val restS = Engine.recommendedRestSec(ex)
                row.addView(
                    makeText(
                        "$gearStr  |  ${ex.sets} x ${ex.minReps}-${ex.maxReps}  |  Rest ${restS}s  |  Tap for Demo",
                        12f, cMuted
                    )
                )
                Engine.doubleProgressionAdvice(state, ex)?.let { adv ->
                    addSpace(3, row)
                    val pColor = if (adv.badge == "LEVEL UP") cGreen else cGoldDeep
                    row.addView(makeText("${adv.badge}: ${adv.message}", 11f, pColor, bold = true))
                }
                row.setOnClickListener { showExerciseDemoSheet(ex) }
                todayCard.addView(row)
                addSpace(8, todayCard)
            }
            addSpace(4, todayCard)
            val startLabel = if (today.completed) "Train Routine Again" else "Start Today's Routine"
            todayCard.addView(makePrimaryButton(startLabel) {
                startPlannedSession(today.label, exercises)
            })
        }

        addSpace(10, todayCard)
        val secRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val friendBtn = makeGoldOutlineButton("Log Past / Friend") {
            startFreestyleSession(Engine.todayEpochDay())
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        val skipBtn = makeSubtleOutlineButton("Skip Today") {
            val msg = Engine.applySkipAndReprogram(state, silent = false)
            Store.save(this@MainActivity, state)
            CheckInReceiver.scheduleNextCheckIn(this@MainActivity)
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            render()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        }
        secRow.addView(friendBtn)
        secRow.addView(skipBtn)
        todayCard.addView(secRow)
        contentContainer.addView(todayCard)

        addSpace(14)
        val noteCard = makeCard(cGoldTint, cBorderStrong)
        noteCard.addView(makeText("COACH NOTE", 11f, cGoldDeep, bold = true))
        addSpace(3, noteCard)
        noteCard.addView(
            makeText(
                "Unified split engine: Today, Week, and Body Map share one history-aware ULPPL schedule that caps consecutive heavy days and respects your ${state.weeklyDaysGoal}d/wk target.",
                12f, cText
            )
        )
        contentContainer.addView(noteCard)
    }

    // ==================== ACTIVE WORKOUT / BACKDATED / FRIEND LOGGER ====================

    private fun startPlannedSession(label: String, exercises: List<Exercise>) {
        activeMode = "PLANNED"
        activeTitle = label
        activeEpochDay = Engine.todayEpochDay()
        activeBlocks.clear()
        exercises.forEach { ex -> activeBlocks.add(buildLiveBlock(ex)) }
        state.lastCheckInMs = System.currentTimeMillis()
        Store.save(this, state)
        persistActiveDraft()
        CheckInReceiver.scheduleNextCheckIn(this)
        render()
    }

    private fun persistActiveDraft() {
        val mode = activeMode
        if (mode == null) {
            Store.clearDraft(this)
            return
        }
        val now = System.currentTimeMillis()
        val draft = ActiveSessionDraft(
            mode = mode,
            title = activeTitle,
            targetEpochDay = activeEpochDay,
            blocks = activeBlocks.map { blk ->
                DraftExercise(
                    exerciseId = blk.exercise.id,
                    sets = blk.sets.map { s -> DraftSet(s.weightKg, s.reps, s.targetReps, s.done) }
                )
            },
            restEndEpochMs = if (restEndEpochMs > now) restEndEpochMs else 0L,
            restExerciseName = if (restEndEpochMs > now) restExerciseName else ""
        )
        Store.saveDraft(this, draft)
    }

    private fun restoreActiveDraftIfPresent() {
        val draft = Store.loadDraft(this) ?: return
        val restored = draft.blocks.mapNotNull { blk ->
            val ex = Catalog.findById(state, blk.exerciseId) ?: return@mapNotNull null
            LiveExerciseBlock(
                exercise = ex,
                sets = blk.sets.map { s ->
                    LiveSetRow(s.weightKg, s.reps, s.targetReps, s.done)
                }.toMutableList(),
                showGuide = false
            )
        }
        if (restored.isEmpty() && draft.mode != "FREESTYLE") {
            Store.clearDraft(this)
            return
        }
        activeMode = draft.mode
        activeTitle = draft.title
        activeEpochDay = draft.targetEpochDay
        activeBlocks.clear()
        activeBlocks.addAll(restored)
        val remainingSec = ((draft.restEndEpochMs - System.currentTimeMillis()) / 1000L).toInt()
        if (remainingSec > 1) {
            startRestTimer(remainingSec, draft.restExerciseName.ifBlank { "Set" })
        }
        Toast.makeText(this, "Resumed your active workout", Toast.LENGTH_SHORT).show()
    }

    private fun startFreestyleSession(epochDay: Long = Engine.todayEpochDay()) {
        activeMode = "FREESTYLE"
        activeTitle = ""
        activeEpochDay = epochDay
        activeBlocks.clear()
        state.lastCheckInMs = System.currentTimeMillis()
        Store.save(this, state)
        CheckInReceiver.scheduleNextCheckIn(this)
        render()
    }

    private fun buildLiveBlock(ex: Exercise): LiveExerciseBlock {
        val lastW = Engine.lastWeightFor(state, ex.id)
        val rows = MutableList(ex.sets) {
            LiveSetRow(weightKg = lastW, reps = ex.maxReps, targetReps = ex.maxReps, done = false)
        }
        return LiveExerciseBlock(exercise = ex, sets = rows, showGuide = false)
    }

    private fun renderActiveSession() {
        val isFree = activeMode == "FREESTYLE"
        val today = Engine.todayEpochDay()

        contentContainer.addView(
            makeText(if (isFree) "Log Friend / Past Workout" else activeTitle, 22f, cText, bold = true)
        )
        contentContainer.addView(
            makeText(
                if (isFree) "Select the date, pick exercises you did, and your anatomical map updates automatically."
                else "Tap Log after each set to trigger the rest timer. Beat target reps for bonus rep credit.",
                12f, cMuted
            )
        )
        addSpace(12)

        if (isFree) {
            val metaCard = makeCard()
            metaCard.addView(makeText("WHEN DID YOU TRAIN?", 11f, cGoldDeep, bold = true))
            addSpace(8, metaCard)

            val dateRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val presets = listOf(
                "Today" to today,
                "Yesterday" to (today - 1),
                "2d ago" to (today - 2),
                "3d ago" to (today - 3)
            )
            presets.forEachIndexed { idx, (lbl, day) ->
                val sel = activeEpochDay == day
                val pill = makeChipButton(
                    lbl,
                    if (sel) cBlack else cBox,
                    if (sel) cGoldBright else cText,
                    if (sel) cBorderStrong else cBorder
                ) {
                    activeEpochDay = day
                    render(scrollToTop = false)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (idx > 0) marginStart = dp(4)
                    }
                }
                dateRow.addView(pill)
            }
            metaCard.addView(dateRow)
            addSpace(8, metaCard)

            val customDateRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            customDateRow.addView(makeText("Selected: ${Engine.epochDayToLabel(activeEpochDay)}", 12f, cText, bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            customDateRow.addView(makeChipButton("Pick Older Date", cGoldTint, cGoldDeep, cBorderStrong) {
                openPastDatePicker()
            })
            metaCard.addView(customDateRow)

            addSpace(10, metaCard)
            metaCard.addView(makeText("SESSION NOTE (OPTIONAL)", 11f, cMuted, bold = true))
            addSpace(4, metaCard)
            val noteInput = makeStyledInput(activeTitle, "e.g. Full Legs, Push Day, or Shoulders & Arms") {
                activeTitle = it
                persistActiveDraft()
            }
            metaCard.addView(noteInput)
            contentContainer.addView(metaCard)
            addSpace(12)
        }

        val addRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val pickBtn = makeGoldOutlineButton("+ Pick Exercises") {
            showMultiExercisePickerSheet()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        val customBtn = makeSubtleOutlineButton("+ Custom Exercise") {
            showAddCustomExerciseSheet()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        }
        addRow.addView(pickBtn)
        addRow.addView(customBtn)
        contentContainer.addView(addRow)
        addSpace(12)

        if (activeBlocks.isEmpty()) {
            val emptyCard = makeCard()
            emptyCard.addView(
                makeText(
                    "Tap '+ Pick Exercises' to filter by muscle and multi-select everything you trained, or '+ Custom Exercise' for a new movement.",
                    13f, cMuted
                )
            )
            contentContainer.addView(emptyCard)
            addSpace(12)
        }

        activeBlocks.forEachIndexed { blockIdx, block ->
            val ex = block.exercise
            val card = makeCard()

            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(makeText(ex.name, 16f, cText, bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            top.addView(makeBadge(ex.primary.label, cGoldTint, cGoldDeep))
            card.addView(top)

            card.addView(makeText(ex.targetDetail, 12f, cGoldDeep, bold = true))
            val gearLabel = Catalog.gearNames(state, ex.gearIds)
            val restS = Engine.recommendedRestSec(ex)
            card.addView(
                makeText(
                    "$gearLabel  |  Target: ${ex.sets} x ${ex.minReps}-${ex.maxReps}  |  Rest ${restS}s",
                    12f, cMuted
                )
            )
            Engine.doubleProgressionAdvice(state, ex)?.let { adv ->
                val pColor = if (adv.badge == "LEVEL UP") cGreen else cGoldDeep
                card.addView(makeText("${adv.badge}: ${adv.message}", 11f, pColor, bold = true))
            }
            val (machineBaseKg, machineWeightNote) = Catalog.machineBaseInfo(state, ex.gearIds)
            if (machineWeightNote.isNotBlank()) {
                addSpace(3, card)
                card.addView(makeText("NOTE: $machineWeightNote", 11f, cMuted))
            }

            addSpace(8, card)
            val ctrlRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            ctrlRow.addView(makeChipButton(if (block.showGuide) "Hide Demo" else "Demo / Form", cBox, cText, cBorder) {
                block.showGuide = !block.showGuide
                render(scrollToTop = false)
            })
            addHSpace(6, ctrlRow)
            ctrlRow.addView(makeChipButton("Swap", cGoldTint, cGoldDeep, cBorderStrong) {
                showSwapSheet(blockIdx)
            })
            addHSpace(6, ctrlRow)
            ctrlRow.addView(makeChipButton("Rest ${restS}s", cBlack, cGoldBright, null) {
                startRestTimer(restS, ex.name)
            })
            addHSpace(6, ctrlRow)
            ctrlRow.addView(makeChipButton("X", cRedTint, cRed, null) {
                activeBlocks.removeAt(blockIdx)
                render(scrollToTop = false)
            })
            card.addView(ctrlRow)

            if (block.showGuide) {
                addSpace(8, card)
                val guideBox = makeListBox(cGoldTint, cBorderStrong)
                val demo = ExerciseDemoView(this, ex.id)
                if (demo.hasDemo) {
                    guideBox.addView(demo)
                    addSpace(8, guideBox)
                }
                val miniMap = MuscleBodyView(
                    context = this,
                    statsMap = emptyMap(),
                    mode = BodyMapMode.SINGLE_EXERCISE,
                    exerciseWeights = ex.muscles,
                    heightDp = 165f
                )
                guideBox.addView(miniMap)
                addSpace(6, guideBox)
                guideBox.addView(makeText("MUSCLE CREDIT: ${ex.activationSummary()}", 11f, cGoldDeep, bold = true))
                addSpace(4, guideBox)
                guideBox.addView(makeText("FORM: ${ex.cue}", 12f, cText))
                addSpace(4, guideBox)
                guideBox.addView(makeText("SWAP TIP: ${ex.swapTip}", 12f, cMuted))
                card.addView(guideBox)
            }

            addSpace(10, card)
            val hdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            hdr.addView(makeText("#", 11f, cMuted).apply { layoutParams = LinearLayout.LayoutParams(dp(22), LinearLayout.LayoutParams.WRAP_CONTENT) })
            hdr.addView(makeText("kg", 11f, cMuted).apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            hdr.addView(makeText("lb (auto)", 11f, cGoldDeep, bold = true).apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
            hdr.addView(makeText("Reps (${ex.maxReps})", 11f, cMuted).apply { layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f) })
            hdr.addView(makeText("Done", 11f, cMuted).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(46), LinearLayout.LayoutParams.WRAP_CONTENT)
            })
            card.addView(hdr)
            addSpace(4, card)

            block.sets.forEachIndexed { setIdx, row ->
                val line = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = roundedBg(if (row.done) cGreenTint else cBox, 10, if (row.done) cGreen else cBorder)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                }

                line.addView(makeText("${setIdx + 1}", 13f, if (row.done) cGreen else cText, bold = true).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(20), LinearLayout.LayoutParams.WRAP_CONTENT)
                })

                var syncingWeight = false
                lateinit var kgInput: EditText
                lateinit var lbInput: EditText

                kgInput = EditText(this).apply {
                    setText(if (row.weightKg == 0.0) "" else Engine.formatWeight(row.weightKg))
                    hint = "kg"
                    setHintTextColor(cMuted)
                    setTextColor(cText)
                    textSize = 13f
                    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    background = roundedBg(cCard, 8, cBorder)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(4)
                    }
                    addTextChangedListener(simpleWatcher { s ->
                        if (syncingWeight) return@simpleWatcher
                        syncingWeight = true
                        val kg = s.toDoubleOrNull() ?: 0.0
                        row.weightKg = kg
                        val lb = Engine.kgToLb(kg)
                        lbInput.setText(if (lb == 0.0) "" else Engine.formatWeight(lb))
                        syncingWeight = false
                        persistActiveDraft()
                    })
                }

                val initLb = Engine.kgToLb(row.weightKg)
                lbInput = EditText(this).apply {
                    setText(if (initLb == 0.0) "" else Engine.formatWeight(initLb))
                    hint = "lb"
                    setHintTextColor(cMuted)
                    setTextColor(cGoldDeep)
                    textSize = 13f
                    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    background = roundedBg(cCard, 8, cBorderStrong)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(5)
                    }
                    addTextChangedListener(simpleWatcher { s ->
                        if (syncingWeight) return@simpleWatcher
                        syncingWeight = true
                        val lb = s.toDoubleOrNull() ?: 0.0
                        val kg = Engine.lbToKg(lb)
                        row.weightKg = kg
                        kgInput.setText(if (kg == 0.0) "" else Engine.formatWeight(kg))
                        syncingWeight = false
                        persistActiveDraft()
                    })
                }
                line.addView(kgInput)
                line.addView(lbInput)

                val extraBadge = makeText("", 10f, cGreen, bold = true)
                fun updateExtraBadge() {
                    val extra = (row.reps - row.targetReps).coerceAtLeast(0)
                    extraBadge.text = if (extra > 0) "+$extra!" else ""
                    extraBadge.visibility = if (extra > 0) View.VISIBLE else View.GONE
                }
                updateExtraBadge()

                val repsBox = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f).apply {
                        marginEnd = dp(4)
                    }
                }
                val repsInput = EditText(this).apply {
                    setText(row.reps.toString())
                    setTextColor(cText)
                    textSize = 13f
                    inputType = InputType.TYPE_CLASS_NUMBER
                    background = roundedBg(cCard, 8, cBorder)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    layoutParams = LinearLayout.LayoutParams(dp(42), LinearLayout.LayoutParams.WRAP_CONTENT)
                    addTextChangedListener(simpleWatcher { s ->
                        row.reps = s.toIntOrNull() ?: 0
                        updateExtraBadge()
                        persistActiveDraft()
                    })
                }
                val plusRep = makeChipButton("+1", cGoldTint, cGoldDeep, cBorderStrong) {
                    row.reps += 1
                    repsInput.setText(row.reps.toString())
                    updateExtraBadge()
                    persistActiveDraft()
                }
                repsBox.addView(repsInput)
                addHSpace(3, repsBox)
                repsBox.addView(plusRep)
                addHSpace(3, repsBox)
                repsBox.addView(extraBadge)
                line.addView(repsBox)

                val doneBtn = makeChipButton(
                    if (row.done) "OK" else "Log",
                    if (row.done) cGreen else cBlack,
                    if (row.done) Color.WHITE else cGoldBright,
                    null
                ) {
                    row.done = !row.done
                    if (row.done && activeEpochDay == today) startRestTimer(restS, ex.name)
                    persistActiveDraft()
                    render(scrollToTop = false)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(dp(46), LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                line.addView(doneBtn)
                card.addView(line)
                addSpace(6, card)
            }

            val setActionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val addSetBtn = makeChipButton("+ Add Set", cBox, cMuted, cBorder) {
                val last = block.sets.lastOrNull()
                block.sets.add(
                    LiveSetRow(
                        weightKg = last?.weightKg ?: 0.0,
                        reps = last?.reps ?: ex.maxReps,
                        targetReps = ex.maxReps,
                        done = false
                    )
                )
                persistActiveDraft()
                render(scrollToTop = false)
            }
            setActionRow.addView(addSetBtn)
            if (block.sets.size > 1) {
                addHSpace(8, setActionRow)
                val removeSetBtn = makeChipButton("- Remove Set", cRedTint, cRed, null) {
                    if (block.sets.size > 1) {
                        block.sets.removeAt(block.sets.lastIndex)
                        persistActiveDraft()
                        render(scrollToTop = false)
                    }
                }
                setActionRow.addView(removeSetBtn)
            }
            if (machineBaseKg > 0.0) {
                addHSpace(8, setActionRow)
                val addBaseBtn = makeChipButton("+${Engine.formatWeight(machineBaseKg)}kg Base", cGoldTint, cGoldDeep, cBorderStrong) {
                    block.sets.forEach { s -> s.weightKg = ((s.weightKg + machineBaseKg) * 10.0).roundToInt() / 10.0 }
                    persistActiveDraft()
                    render(scrollToTop = false)
                    Toast.makeText(this, "Added ${Engine.formatWeight(machineBaseKg)} kg empty machine base", Toast.LENGTH_SHORT).show()
                }
                setActionRow.addView(addBaseBtn)
            }
            card.addView(setActionRow)

            contentContainer.addView(card)
            addSpace(12)
        }

        val saveLabel = if (activeEpochDay == today) {
            "Finish & Save Workout"
        } else {
            "Save for ${Engine.epochDayToLabel(activeEpochDay)}"
        }
        contentContainer.addView(makePrimaryButton(saveLabel) { finishActiveSession() })
        addSpace(8)
        contentContainer.addView(makeSubtleOutlineButton("Cancel Session", cRed) {
            cancelRestTimer()
            activeMode = null
            activeBlocks.clear()
            Store.clearDraft(this)
            render()
        })
    }

    private fun openPastDatePicker() {
        val current = LocalDate.ofEpochDay(activeEpochDay)
        val dlg = DatePickerDialog(
            this,
            { _, y, m, d ->
                val picked = LocalDate.of(y, m + 1, d).toEpochDay()
                activeEpochDay = picked.coerceAtMost(Engine.todayEpochDay())
                render(scrollToTop = false)
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth
        )
        dlg.datePicker.maxDate = System.currentTimeMillis()
        dlg.show()
    }

    private fun finishActiveSession() {
        val entries = activeBlocks.mapNotNull { block ->
            val doneSets = block.sets.filter { it.done && it.reps > 0 }
            val chosen = if (doneSets.isNotEmpty()) doneSets else block.sets.filter { it.reps > 0 }
            if (chosen.isEmpty()) null
            else ExerciseLog(
                exerciseId = block.exercise.id,
                exerciseName = block.exercise.name,
                primary = block.exercise.primary,
                muscles = block.exercise.muscles,
                sets = chosen.map { SetLog(it.weightKg, it.reps, it.targetReps) }
            )
        }
        if (entries.isEmpty()) {
            Toast.makeText(this, "Add and log at least one exercise first.", Toast.LENGTH_SHORT).show()
            return
        }
        val finalLabel = activeTitle.trim().ifEmpty {
            val muscles = entries.map { it.primary.label }.distinct().take(3).joinToString(" + ")
            if (activeMode == "FREESTYLE") "Custom: $muscles" else muscles
        }
        val msg = Engine.recordWorkout(
            state = state,
            mode = activeMode ?: "PLANNED",
            label = finalLabel,
            entries = entries,
            targetEpochDay = activeEpochDay
        )
        Store.save(this, state)
        CheckInReceiver.scheduleNextCheckIn(this)
        cancelRestTimer()
        activeMode = null
        activeBlocks.clear()
        Store.clearDraft(this)
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        currentTab = 1
        render()
    }

    // ==================== PREMIUM CUSTOM BOTTOM SHEETS (ZERO CHEAP DIALOGS) ====================

    private fun showBottomSheet(
        title: String,
        subtitle: String? = null,
        buildBody: (Dialog, LinearLayout) -> Unit
    ) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setDimAmount(0.48f)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(cCard)
                cornerRadii = floatArrayOf(
                    dp(24).toFloat(), dp(24).toFloat(),
                    dp(24).toFloat(), dp(24).toFloat(),
                    0f, 0f, 0f, 0f
                )
                setStroke(dp(1), cBorder)
            }
            setPadding(dp(18), dp(10), dp(18), dp(18))
        }

        // Centered gold drag pill.
        val handle = View(this).apply {
            background = roundedBg(cBorderStrong, 4)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            }
        }
        sheet.addView(handle)

        val headRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleBox.addView(makeText(title, 18f, cText, bold = true))
        if (!subtitle.isNullOrBlank()) {
            titleBox.addView(makeText(subtitle, 12f, cMuted))
        }
        headRow.addView(titleBox)
        headRow.addView(makeChipButton("Close", cBox, cMuted, cBorder) { dialog.dismiss() })
        sheet.addView(headRow)
        addSpace(12, sheet)

        buildBody(dialog, sheet)

        dialog.setContentView(sheet)
        dialog.window?.setLayout(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    private fun showMultiExercisePickerSheet() {
        val avail = Catalog.availableExercises(state)
        val selectedIds = linkedSetOf<String>()
        var filterMuscle: Muscle? = null
        var query = ""

        showBottomSheet("Pick Exercises", "Filter by muscle or search your gym library") { dlg, sheet ->
            val searchIn = makeStyledInput("", "Search lift or machine...") {}
            sheet.addView(searchIn)
            addSpace(10, sheet)

            // Horizontal muscle filter chips.
            val chipScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            chipScroll.addView(chipRow)
            sheet.addView(chipScroll)
            addSpace(10, sheet)

            // Scrollable exercise list inside fixed max height.
            val maxListH = (resources.displayMetrics.heightPixels * 0.44f).roundToInt()
            val listScroll = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxListH)
            }
            val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            listScroll.addView(listCol)
            sheet.addView(listScroll)
            addSpace(12, sheet)

            lateinit var footerBtn: Button
            fun refreshFooter() {
                footerBtn.text = if (selectedIds.isEmpty()) "Select Exercises Above" else "Add ${selectedIds.size} Selected"
            }

            fun refreshList() {
                chipRow.removeAllViews()
                val allChips: List<Pair<String, Muscle?>> = listOf("All" to null) + Muscle.entries.map { it.label to it }
                allChips.forEachIndexed { idx, (lbl, m) ->
                    val sel = filterMuscle == m
                    val c = makeChipButton(
                        lbl,
                        if (sel) cBlack else cBox,
                        if (sel) cGoldBright else cText,
                        if (sel) cBorderStrong else cBorder
                    ) {
                        filterMuscle = m
                        refreshList()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { if (idx > 0) marginStart = dp(6) }
                    }
                    chipRow.addView(c)
                }

                listCol.removeAllViews()
                val q = query.trim().lowercase()
                val filtered = avail.filter { ex ->
                    val matchM = filterMuscle == null || ex.primary == filterMuscle
                    val matchQ = q.isEmpty() ||
                        ex.name.lowercase().contains(q) ||
                        ex.targetDetail.lowercase().contains(q) ||
                        Catalog.gearNames(state, ex.gearIds).lowercase().contains(q)
                    matchM && matchQ
                }
                if (filtered.isEmpty()) {
                    listCol.addView(makeText("No matching exercises for your enabled gear.", 13f, cMuted))
                } else {
                    filtered.forEachIndexed { idx, ex ->
                        val picked = ex.id in selectedIds
                        val item = makeListBox(
                            if (picked) cGoldTint else cBox,
                            if (picked) cBorderStrong else cBorder
                        )
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        val info = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        }
                        info.addView(makeText(ex.name, 14f, cText, bold = true))
                        info.addView(makeText("${ex.targetDetail}  |  ${Catalog.gearNames(state, ex.gearIds)}", 11f, cGoldDeep))
                        info.addView(makeText(ex.activationSummary(), 10.5f, cMuted))
                        row.addView(info)
                        addHSpace(8, row)
                        row.addView(
                            makeBadge(
                                if (picked) "Added" else "+ Add",
                                if (picked) cBlack else cCard,
                                if (picked) cGoldBright else cText,
                                if (picked) cBorderStrong else cBorder
                            )
                        )
                        item.addView(row)
                        item.setOnClickListener {
                            if (picked) selectedIds.remove(ex.id) else selectedIds.add(ex.id)
                            refreshList()
                            refreshFooter()
                        }
                        listCol.addView(item)
                        if (idx < filtered.lastIndex) addSpace(8, listCol)
                    }
                }
            }

            footerBtn = makePrimaryButton("Select Exercises Above") {
                if (selectedIds.isEmpty()) return@makePrimaryButton
                selectedIds.forEach { id ->
                    Catalog.findById(state, id)?.let { activeBlocks.add(buildLiveBlock(it)) }
                }
                dlg.dismiss()
                render(scrollToTop = false)
            }
            sheet.addView(footerBtn)

            searchIn.addTextChangedListener(simpleWatcher {
                query = it
                refreshList()
            })
            refreshList()
            refreshFooter()
        }
    }

    private fun showSwapSheet(blockIdx: Int) {
        val current = activeBlocks[blockIdx].exercise
        val activeIds = activeBlocks.map { it.exercise.id }.toSet()
        val cands = Catalog.swapCandidates(state, current, activeIds)

        showBottomSheet("Swap ${current.name}", "Same target muscle, using your gym gear") { dlg, sheet ->
            val tipBox = makeListBox(cGoldTint, cBorderStrong)
            tipBox.addView(makeText("COACH SWAP TIP", 10.5f, cGoldDeep, bold = true))
            tipBox.addView(makeText(current.swapTip, 12f, cText))
            sheet.addView(tipBox)
            addSpace(10, sheet)

            if (cands.isEmpty()) {
                sheet.addView(makeText("No other enabled-gear swap found for ${current.primary.label}.", 13f, cMuted))
                return@showBottomSheet
            }

            val maxH = (resources.displayMetrics.heightPixels * 0.40f).roundToInt()
            val sc = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxH)
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            cands.forEachIndexed { idx, ex ->
                val box = makeListBox()
                box.addView(makeText(ex.name, 14f, cText, bold = true))
                box.addView(makeText("${ex.targetDetail}  |  ${Catalog.gearNames(state, ex.gearIds)}", 12f, cGoldDeep))
                box.addView(makeText(ex.activationSummary(), 11f, cMuted))
                box.setOnClickListener {
                    activeBlocks[blockIdx] = buildLiveBlock(ex)
                    dlg.dismiss()
                    render(scrollToTop = false)
                }
                col.addView(box)
                if (idx < cands.lastIndex) addSpace(8, col)
            }
            sc.addView(col)
            sheet.addView(sc)
        }
    }

    private fun showAddCustomExerciseSheet() {
        var nameStr = ""
        var repsStr = "12"
        var chosenMuscle = Muscle.CHEST
        var chosenGearId = "bodyweight"

        showBottomSheet("New Custom Exercise", "Saved permanently to your personal gym library") { dlg, sheet ->
            sheet.addView(makeText("EXERCISE NAME", 11f, cMuted, bold = true))
            addSpace(4, sheet)
            sheet.addView(makeStyledInput("", "e.g. Cable Crossover, Belt Squat") { nameStr = it })
            addSpace(10, sheet)

            sheet.addView(makeText("PRIMARY MUSCLE", 11f, cMuted, bold = true))
            addSpace(6, sheet)
            val mScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val mRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            mScroll.addView(mRow)
            sheet.addView(mScroll)

            fun renderMusclePills() {
                mRow.removeAllViews()
                Muscle.entries.forEachIndexed { idx, m ->
                    val sel = m == chosenMuscle
                    mRow.addView(
                        makeChipButton(
                            m.label,
                            if (sel) cBlack else cBox,
                            if (sel) cGoldBright else cText,
                            if (sel) cBorderStrong else cBorder
                        ) {
                            chosenMuscle = m
                            renderMusclePills()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { if (idx > 0) marginStart = dp(6) }
                        }
                    )
                }
            }
            renderMusclePills()
            addSpace(10, sheet)

            sheet.addView(makeText("MACHINE / EQUIPMENT", 11f, cMuted, bold = true))
            addSpace(6, sheet)
            val gScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            val gRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            gScroll.addView(gRow)
            sheet.addView(gScroll)

            fun renderGearPills() {
                gRow.removeAllViews()
                val options = state.equipment
                options.forEachIndexed { idx, eq ->
                    val sel = eq.id == chosenGearId
                    gRow.addView(
                        makeChipButton(
                            eq.name,
                            if (sel) cBlack else cBox,
                            if (sel) cGoldBright else cText,
                            if (sel) cBorderStrong else cBorder
                        ) {
                            chosenGearId = eq.id
                            renderGearPills()
                        }.apply {
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT
                            ).apply { if (idx > 0) marginStart = dp(6) }
                        }
                    )
                }
            }
            renderGearPills()
            addSpace(10, sheet)

            sheet.addView(makeText("TARGET REPS", 11f, cMuted, bold = true))
            addSpace(4, sheet)
            sheet.addView(makeStyledInput("12", "12", numeric = true) { repsStr = it })
            addSpace(14, sheet)

            sheet.addView(makePrimaryButton("Save & Add Exercise") {
                val cleanName = nameStr.trim()
                if (cleanName.isEmpty()) {
                    Toast.makeText(this, "Enter an exercise name.", Toast.LENGTH_SHORT).show()
                    return@makePrimaryButton
                }
                val maxR = repsStr.toIntOrNull()?.coerceIn(4, 60) ?: 12
                val ex = Exercise(
                    id = "custom_${System.currentTimeMillis()}",
                    name = cleanName,
                    primary = chosenMuscle,
                    targetDetail = "${chosenMuscle.label} (Custom)",
                    muscles = mapOf(chosenMuscle to 1.0),
                    gearIds = listOf(chosenGearId),
                    sets = 3,
                    minReps = (maxR - 2).coerceAtLeast(4),
                    maxReps = maxR,
                    restSec = 60,
                    cue = "Custom movement. Focus on controlled eccentric and full range.",
                    swapTip = "Swap with another ${chosenMuscle.label} exercise.",
                    isCustom = true
                )
                state.customExercises.add(ex)
                Store.save(this, state)
                if (activeMode != null) activeBlocks.add(buildLiveBlock(ex))
                dlg.dismiss()
                render(scrollToTop = false)
            })
        }
    }

    private fun showEditEquipmentSheet(index: Int?) {
        val existing = index?.let { state.equipment[it] }
        var nameStr = existing?.name ?: ""
        var styleStr = existing?.style ?: ""
        var baseKgStr = if ((existing?.baseWeightKg ?: 0.0) > 0.0) Engine.formatWeight(existing!!.baseWeightKg) else ""
        var weightNoteStr = existing?.weightNote ?: ""

        showBottomSheet(
            if (existing == null) "Add Gym Machine" else "Edit Machine",
            "Planner immediately updates available workouts"
        ) { dlg, sheet ->
            sheet.addView(makeText("MACHINE NAME", 11f, cMuted, bold = true))
            addSpace(4, sheet)
            sheet.addView(makeStyledInput(nameStr, "e.g. Hack Squat, Dip Station") { nameStr = it })
            addSpace(10, sheet)

            sheet.addView(makeText("STYLE / NOTES", 11f, cMuted, bold = true))
            addSpace(4, sheet)
            sheet.addView(makeStyledInput(styleStr, "e.g. Plate-loaded 45 deg") { styleStr = it })
            addSpace(10, sheet)

            sheet.addView(makeText("EMPTY BASE WEIGHT KG (OPTIONAL REFERENCE)", 11f, cMuted, bold = true))
            addSpace(4, sheet)
            sheet.addView(makeStyledInput(baseKgStr, "e.g. 11.3 for Costurera, 20 for Olympic Bar") { baseKgStr = it }.apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            })
            addSpace(10, sheet)

            sheet.addView(makeText("WEIGHT CONSISTENCY NOTE (OPTIONAL)", 11f, cMuted, bold = true))
            addSpace(4, sheet)
            sheet.addView(makeStyledInput(weightNoteStr, "e.g. Log plates loaded consistently") { weightNoteStr = it })
            addSpace(14, sheet)

            sheet.addView(makePrimaryButton("Save Machine") {
                val n = nameStr.trim()
                if (n.isEmpty()) return@makePrimaryButton
                val st = styleStr.trim()
                val bKg = baseKgStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                val wNote = weightNoteStr.trim()
                if (existing == null) {
                    state.equipment.add(
                        Equipment("gear_${System.currentTimeMillis()}", n, st.ifEmpty { "Custom gym machine" }, true, bKg, wNote)
                    )
                } else {
                    state.equipment[index] = existing.copy(name = n, style = st, baseWeightKg = bKg, weightNote = wNote)
                }
                Engine.ensureWeekPlan(state)
                Store.save(this, state)
                dlg.dismiss()
                render(scrollToTop = false)
            })

            if (existing != null && existing.id != "bodyweight") {
                addSpace(8, sheet)
                sheet.addView(makeSubtleOutlineButton("Remove Machine", cRed) {
                    state.equipment.removeAt(index)
                    Engine.ensureWeekPlan(state)
                    Store.save(this, state)
                    dlg.dismiss()
                    render(scrollToTop = false)
                })
            }
        }
    }

    private fun showConfirmSheet(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit) {
        showBottomSheet(title, message) { dlg, sheet ->
            sheet.addView(makePrimaryButton(confirmLabel) {
                dlg.dismiss()
                onConfirm()
            })
        }
    }

    // Bottom sheet showing animated offline 2-frame demo + mini muscle anatomy + form cues.
    private fun showExerciseDemoSheet(ex: Exercise) {
        val restS = Engine.recommendedRestSec(ex)
        showBottomSheet(ex.name, "${ex.targetDetail}  |  ${Catalog.gearNames(state, ex.gearIds)}") { dlg, sheet ->
            val maxH = (resources.displayMetrics.heightPixels * 0.62f).roundToInt()
            val sc = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, maxH)
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val demo = ExerciseDemoView(this, ex.id)
            if (demo.hasDemo) {
                col.addView(demo)
                addSpace(10, col)
            }
            val mapBox = makeListBox(cBox, cBorder)
            mapBox.addView(makeText("TARGETED MUSCLES", 10.5f, cGoldDeep, bold = true))
            mapBox.addView(
                MuscleBodyView(
                    context = this,
                    statsMap = emptyMap(),
                    mode = BodyMapMode.SINGLE_EXERCISE,
                    exerciseWeights = ex.muscles,
                    heightDp = 185f
                )
            )
            mapBox.addView(makeText(ex.activationSummary(), 11f, cMuted))
            col.addView(mapBox)
            addSpace(10, col)

            val infoBox = makeListBox(cGoldTint, cBorderStrong)
            infoBox.addView(makeText("PRESCRIPTION: ${ex.sets} sets x ${ex.minReps}-${ex.maxReps} reps  |  Rest ${restS}s", 11.5f, cGoldDeep, bold = true))
            addSpace(4, infoBox)
            infoBox.addView(makeText("FORM: ${ex.cue}", 12.5f, cText))
            addSpace(4, infoBox)
            infoBox.addView(makeText("SWAP TIP: ${ex.swapTip}", 12f, cMuted))
            col.addView(infoBox)
            addSpace(10, col)

            val isExcluded = ex.id in state.excludedExerciseIds
            col.addView(
                makeSubtleOutlineButton(
                    if (isExcluded) "Re-enable in Auto-Plans" else "Hide from Auto-Plans",
                    if (isExcluded) cGreen else cRed
                ) {
                    if (isExcluded) state.excludedExerciseIds.remove(ex.id)
                    else state.excludedExerciseIds.add(ex.id)
                    Engine.ensureWeekPlan(state)
                    Store.save(this, state)
                    dlg.dismiss()
                    render(scrollToTop = false)
                    Toast.makeText(
                        this,
                        if (isExcluded) "Re-enabled ${ex.name} in plans" else "Hidden ${ex.name} from auto-plans",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )

            sc.addView(col)
            sheet.addView(sc)
        }
    }

    // ==================== REST TIMER ====================

    private fun startRestTimer(seconds: Int, exerciseName: String) {
        restTimer?.cancel()
        restEndEpochMs = System.currentTimeMillis() + (seconds * 1000L)
        restExerciseName = exerciseName
        persistActiveDraft()
        restBar.visibility = View.VISIBLE
        restTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(ms: Long) {
                val sec = (ms / 1000L).toInt()
                restBarText.text = "Rest: ${sec}s  ($exerciseName)"
            }
            override fun onFinish() {
                restEndEpochMs = 0L
                restExerciseName = ""
                restBar.visibility = View.GONE
                vibrateShort()
                Toast.makeText(this@MainActivity, "Rest done! Ready for next set.", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun cancelRestTimer() {
        restTimer?.cancel()
        restEndEpochMs = 0L
        restExerciseName = ""
        restBar.visibility = View.GONE
        if (activeMode != null) persistActiveDraft()
    }

    @Suppress("DEPRECATION")
    private fun vibrateShort() {
        val vib = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(220, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vib.vibrate(220)
        }
    }

    // ==================== TAB 1: BODY MAP, MUSCLES & STRENGTH RANK ====================

    private fun renderMusclesTab() {
        val rank = Engine.computeStrengthRank(state)
        val stats = Engine.computeMuscleStats(state)
        val statsMap = stats.associateBy { it.muscle }

        contentContainer.addView(makeText("Body Map & Strength", 22f, cText, bold = true))
        addSpace(12)

        // Sculpted Real-Anatomy Body Map Card with Volume vs Recovery % toggle + inspector strip.
        val bodyCard = makeCard()
        val bHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bHeader.addView(makeText("ANATOMICAL HEATMAP", 11f, cGoldDeep, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val volMode = bodyMapMode == BodyMapMode.VOLUME
        bHeader.addView(
            makeChipButton(
                "7d Volume",
                if (volMode) cBlack else cBox,
                if (volMode) cGoldBright else cMuted,
                if (volMode) cBorderStrong else cBorder
            ) {
                bodyMapMode = BodyMapMode.VOLUME
                render(scrollToTop = false)
            }
        )
        addHSpace(5, bHeader)
        bHeader.addView(
            makeChipButton(
                "Recovery %",
                if (!volMode) cBlack else cBox,
                if (!volMode) cGoldBright else cMuted,
                if (!volMode) cBorderStrong else cBorder
            ) {
                bodyMapMode = BodyMapMode.RECOVERY
                render(scrollToTop = false)
            }
        )
        bodyCard.addView(bHeader)
        addSpace(6, bodyCard)

        val inspectorBox = makeListBox(cBlack, cBorderStrong).apply {
            visibility = View.GONE
        }
        val inspectorTitle = makeText("", 13f, cGoldBright, bold = true)
        val inspectorDetail = makeText("", 11.5f, Color.WHITE)
        inspectorBox.addView(inspectorTitle)
        inspectorBox.addView(inspectorDetail)

        val bodyView = MuscleBodyView(this, statsMap, mode = bodyMapMode) { muscle, st ->
            inspectorBox.visibility = View.VISIBLE
            val recPct = st?.recoveryPct ?: 100
            val tier = st?.rankTier ?: "WOOD"
            if (st == null || st.daysSince >= 99) {
                inspectorTitle.text = "${muscle.label.uppercase()}  |  $tier  |  $recPct% READY"
                inspectorDetail.text = "7d volume: ${Engine.formatSets(st?.sets7d ?: 0.0)} sets (RP MEV ${muscle.mevSets} / MAV ${muscle.mavSets})  |  Not directly trained yet"
            } else {
                val d = if (st.daysSince == 0) "today" else "${st.daysSince}d ago"
                inspectorTitle.text = "${muscle.label.uppercase()}  |  $tier  |  $recPct% RECOVERED"
                inspectorDetail.text = "7d volume: ${Engine.formatSets(st.sets7d)} sets (MEV ${st.mevSets} / MAV ${st.targetSets})  |  Direct hit $d (${muscle.recoveryHours}h cycle)"
            }
        }
        bodyCard.addView(bodyView)
        addSpace(8, bodyCard)
        bodyCard.addView(inspectorBox)
        addSpace(10, bodyCard)

        val legendColors = if (volMode) {
            intArrayOf(cGreen, Color.parseColor("#D4A024"), cRed)
        } else {
            intArrayOf(cRed, Color.parseColor("#D4A024"), cGreen)
        }
        val legendBar = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, legendColors)
                .apply { cornerRadius = dp(4).toFloat() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(7))
        }
        bodyCard.addView(legendBar)
        addSpace(4, bodyCard)
        val legendLabels = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        legendLabels.addView(makeText(if (volMode) "Trained (MAV)" else "Fatigued 0%", 11f, if (volMode) cGreen else cRed, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        legendLabels.addView(makeText(if (volMode) "Near MEV" else "Recovering", 11f, cGoldDeep, bold = true).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        legendLabels.addView(makeText(if (volMode) "Untrained" else "Ready 100%", 11f, if (volMode) cRed else cGreen, bold = true).apply {
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bodyCard.addView(legendLabels)
        contentContainer.addView(bodyCard)
        addSpace(14)

        // Liftoff-style Predictive Next Session Card.
        val nextRec = Engine.recommendNextSession(state)
        val recCard = makeCard(cGoldTint, cBorderStrong)
        recCard.addView(makeText("RECOMMENDED NEXT SESSION", 11f, cGoldDeep, bold = true))
        addSpace(3, recCard)
        recCard.addView(makeText(nextRec.title, 16f, cText, bold = true))
        recCard.addView(makeText("Why: ${nextRec.reason}", 12f, cMuted))
        if (nextRec.exercises.isNotEmpty()) {
            addSpace(8, recCard)
            recCard.addView(makePrimaryButton("Start Recommended Session") {
                startPlannedSession(nextRec.title, nextRec.exercises)
            })
        }
        contentContainer.addView(recCard)
        addSpace(14)

        // Luxury Black & Gold Strength Rank Card.
        val rankCard = makeCard(cBlack, cBorderStrong)
        val rankTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        rankTop.addView(makeText("STRENGTH EVOLUTION", 11f, cGoldBright, bold = true).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        rankTop.addView(makeText("Score ${rank.score}", 12f, Color.parseColor("#BDB6A5"), bold = true))
        rankCard.addView(rankTop)

        rankCard.addView(makeText(rank.tier, 28f, Color.WHITE, bold = true))
        val gainSign = if (rank.avgGainPct >= 0) "+" else ""
        rankCard.addView(
            makeText(
                "Avg Evolution: $gainSign${String.format("%.1f", rank.avgGainPct)}% across multi-session lifts",
                12f, cGoldBright
            )
        )
        addSpace(10, rankCard)

        val kpiRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        kpiRow.addView(makeDarkKpiTile("Workouts", "${rank.totalWorkouts}"))
        addHSpace(6, kpiRow)
        kpiRow.addView(makeDarkKpiTile("PRs Hit", "${rank.prCount}"))
        addHSpace(6, kpiRow)
        kpiRow.addView(makeDarkKpiTile("Bonus Reps", "+${rank.totalExtraReps}"))
        rankCard.addView(kpiRow)

        if (rank.topLifts.isNotEmpty()) {
            addSpace(10, rankCard)
            rankCard.addView(makeText("TOP EVOLVING LIFTS (EST. 1RM)", 11f, Color.parseColor("#BDB6A5"), bold = true))
            addSpace(4, rankCard)
            rank.topLifts.forEach { l ->
                val pct = if (l.sessions >= 2) {
                    val sign = if (l.gainPct >= 0) "+" else ""
                    "$sign${String.format("%.1f", l.gainPct)}%"
                } else "baseline"
                rankCard.addView(
                    makeText(
                        "${l.name}: ${Engine.formatWeight(l.baselineE1rm)} -> ${Engine.formatWeight(l.bestE1rm)} ($pct)",
                        12f, Color.WHITE
                    )
                )
            }
        }
        contentContainer.addView(rankCard)
        addSpace(14)

        // All 12 muscles in uniform list boxes.
        val listCard = makeCard()
        listCard.addView(makeText("FRACTIONAL MUSCLE VOLUME (LEAST TRAINED FIRST)", 11f, cGoldDeep, bold = true))
        addSpace(10, listCard)

        stats.forEachIndexed { idx, st ->
            val box = makeListBox()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val color = MuscleBodyView.colorForNeglect(st.neglectScore)
            row.addView(makeText(st.muscle.label, 14f, cText, bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(makeBadge(st.rankTier, cBlack, cGoldBright, cBorderStrong))
            addHSpace(5, row)
            val recColor = MuscleBodyView.colorForRecovery(st.recoveryPct)
            row.addView(makeBadge("${st.recoveryPct}%", cCard, recColor, cBorder))
            box.addView(row)

            val daysStr = if (st.daysSince >= 99) "Not trained" else if (st.daysSince == 0) "Today" else "${st.daysSince}d ago"
            box.addView(
                makeText(
                    "7d: ${Engine.formatSets(st.sets7d)} sets (MEV ${st.mevSets} / MAV ${st.targetSets})  |  $daysStr",
                    12f, cMuted
                )
            )
            addSpace(6, box)

            val ratio = (st.sets7d.toFloat() / st.targetSets.toFloat()).coerceIn(0f, 1f)
            val barBg = FrameLayout(this).apply {
                background = roundedBg(Color.parseColor("#ECE8DE"), 4)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8))
            }
            val barFill = View(this).apply {
                background = roundedBg(color, 4)
                layoutParams = FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            barBg.addView(barFill)
            barBg.post {
                val w = (barBg.width * ratio).roundToInt().coerceAtLeast(if (st.sets7d > 0.0) dp(8) else 0)
                barFill.layoutParams = FrameLayout.LayoutParams(w, FrameLayout.LayoutParams.MATCH_PARENT)
            }
            box.addView(barBg)

            listCard.addView(box)
            if (idx < stats.lastIndex) addSpace(8, listCard)
        }
        contentContainer.addView(listCard)
    }

    // ==================== TAB 2: WEEK & HISTORY ====================

    private fun renderWeekTab() {
        Engine.ensureWeekPlan(state)
        contentContainer.addView(makeText("Weekly Schedule", 22f, cText, bold = true))
        addSpace(10)

        val cfgCard = makeCard()
        cfgCard.addView(makeText("TRAINING DAYS PER WEEK", 11f, cGoldDeep, bold = true))
        addSpace(8, cfgCard)
        val freqRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(2, 3, 4, 5, 6).forEachIndexed { idx, d ->
            val sel = state.weeklyDaysGoal == d
            val b = makeChipButton(
                "${d}d",
                if (sel) cBlack else cBox,
                if (sel) cGoldBright else cText,
                if (sel) cBorderStrong else cBorder
            ) {
                state.weeklyDaysGoal = d
                Engine.rebuildWeekPlan(state, keepCompletedToday = true)
                Store.save(this, state)
                render()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(5)
                }
            }
            freqRow.addView(b)
        }
        cfgCard.addView(freqRow)
        addSpace(10, cfgCard)

        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val logPastBtn = makePrimaryButton("+ Log Past Workout") {
            startFreestyleSession(Engine.todayEpochDay() - 1)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        val rebuildBtn = makeGoldOutlineButton("Rebuild Plan") {
            Engine.rebuildWeekPlan(state, keepCompletedToday = true)
            Store.save(this, state)
            Toast.makeText(this, "Week rebuilt for your muscle balance.", Toast.LENGTH_SHORT).show()
            render()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        }
        btnRow.addView(logPastBtn)
        btnRow.addView(rebuildBtn)
        cfgCard.addView(btnRow)
        contentContainer.addView(cfgCard)
        addSpace(14)

        val weekCard = makeCard()
        weekCard.addView(makeText("UPCOMING 7 DAYS", 11f, cGoldDeep, bold = true))
        addSpace(10, weekCard)
        val todayDay = Engine.todayEpochDay()
        val sortedPlan = state.weekPlan.sortedBy { it.epochDay }
        sortedPlan.forEachIndexed { idx, dpPlan ->
            val isToday = dpPlan.epochDay == todayDay
            val box = makeListBox(if (isToday) cGoldTint else cBox, if (isToday) cBorderStrong else cBorder)
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            top.addView(makeText(Engine.epochDayToLabel(dpPlan.epochDay), 12f, if (isToday) cGoldDeep else cMuted, bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val tag = when {
                dpPlan.completed -> "DONE"
                dpPlan.shifted -> "SHIFTED"
                dpPlan.exerciseIds.isEmpty() -> "REST"
                else -> "${dpPlan.exerciseIds.size} LIFTS"
            }
            top.addView(
                makeBadge(
                    tag,
                    if (dpPlan.completed) cGreenTint else cCard,
                    if (dpPlan.completed) cGreen else if (dpPlan.shifted) cGoldDeep else cMuted,
                    cBorder
                )
            )
            box.addView(top)

            addSpace(3, box)
            box.addView(makeText(dpPlan.label, 15f, cText, bold = true))
            val names = dpPlan.exerciseIds.mapNotNull { Catalog.findById(state, it)?.name }
            if (names.isNotEmpty()) {
                box.addView(makeText(names.joinToString("  |  "), 12f, cMuted))
                if (!isToday && !dpPlan.completed) {
                    addSpace(6, box)
                    box.addView(makeChipButton("Do This Today", cBlack, cGoldBright, null) {
                        val exs = dpPlan.exerciseIds.mapNotNull { Catalog.findById(state, it) }
                        startPlannedSession(dpPlan.label, exs)
                    })
                }
            }
            weekCard.addView(box)
            if (idx < sortedPlan.lastIndex) addSpace(8, weekCard)
        }
        contentContainer.addView(weekCard)
        addSpace(14)

        val histCard = makeCard()
        histCard.addView(makeText("WORKOUT HISTORY", 11f, cGoldDeep, bold = true))
        addSpace(10, histCard)
        val recent = state.logs.sortedByDescending { it.epochMs }.take(15)
        if (recent.isEmpty()) {
            histCard.addView(makeText("No workouts logged yet. Use '+ Log Past Workout' above to add previous days.", 13f, cMuted))
        } else {
            recent.forEachIndexed { idx, log ->
                val box = makeListBox()
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val totalSets = log.entries.sumOf { it.sets.size }
                val bonus = log.entries.sumOf { e -> e.sets.sumOf { it.extraReps } }
                val bonusStr = if (bonus > 0) "  |  +$bonus bonus" else ""
                col.addView(makeText("${Engine.formatShortDate(log.epochMs)} - ${log.label}", 14f, cText, bold = true))
                col.addView(makeText("${log.mode}  |  $totalSets sets$bonusStr", 12f, cMuted))
                row.addView(col)
                row.addView(makeChipButton("Del", cRedTint, cRed, null) {
                    showConfirmSheet(
                        "Delete Workout Log?",
                        "Remove '${log.label}' from ${Engine.formatShortDate(log.epochMs)}?",
                        "Delete Log"
                    ) {
                        Engine.deleteWorkoutLog(state, log.id)
                        Store.save(this, state)
                        render()
                    }
                })
                box.addView(row)
                histCard.addView(box)
                if (idx < recent.lastIndex) addSpace(8, histCard)
            }
        }
        contentContainer.addView(histCard)
    }

    // ==================== TAB 3: GYM GEAR & 24H ALERT ====================

    private fun renderGearTab() {
        contentContainer.addView(makeText("My Gym Equipment", 22f, cText, bold = true))
        contentContainer.addView(
            makeText("Toggle, edit, or add machines anytime. Workouts adapt instantly.", 12f, cMuted)
        )
        addSpace(12)

        val actRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val addBtn = makePrimaryButton("+ Add Machine") {
            showEditEquipmentSheet(null)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        val testNotifBtn = makeGoldOutlineButton("Test 24h Alert") {
            requestNotificationPermissionIfNeeded()
            CheckInReceiver.showCheckInNotification(this@MainActivity)
            Toast.makeText(this@MainActivity, "Sent 'Did you go today?' notification!", Toast.LENGTH_SHORT).show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        }
        actRow.addView(addBtn)
        actRow.addView(testNotifBtn)
        contentContainer.addView(actRow)
        addSpace(12)

        val enabledCount = state.equipment.count { it.enabled }
        val availCount = Catalog.availableExercises(state).size
        val gearCard = makeCard()
        gearCard.addView(
            makeText(
                "ACTIVE GEAR: $enabledCount/${state.equipment.size}  |  EXERCISES: $availCount  |  SILENT SKIPS: ${state.silentSkipCount}",
                11f, cGoldDeep, bold = true
            )
        )
        addSpace(10, gearCard)

        state.equipment.forEachIndexed { idx, eq ->
            val box = makeListBox(if (eq.enabled) cBox else Color.parseColor("#F1EFEA"), cBorder)
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            info.addView(makeText(eq.name, 14f, if (eq.enabled) cText else cMuted, bold = true))
            info.addView(makeText(eq.style.ifBlank { "Gym equipment" }, 12f, cMuted))
            if (eq.baseWeightKg > 0.0) {
                info.addView(makeText("Empty base: ${Engine.formatWeight(eq.baseWeightKg)} kg (${Engine.formatWeight(Engine.kgToLb(eq.baseWeightKg))} lb)", 11f, cGoldDeep, bold = true))
            }
            row.addView(info)

            row.addView(makeChipButton("Edit", cCard, cText, cBorder) {
                showEditEquipmentSheet(idx)
            })
            addHSpace(6, row)
            row.addView(
                makeChipButton(
                    if (eq.enabled) "ON" else "OFF",
                    if (eq.enabled) cBlack else cCard,
                    if (eq.enabled) cGoldBright else cMuted,
                    if (eq.enabled) cBorderStrong else cBorder
                ) {
                    state.equipment[idx] = eq.copy(enabled = !eq.enabled)
                    Engine.ensureWeekPlan(state)
                    Store.save(this, state)
                    render(scrollToTop = false)
                }
            )
            box.addView(row)
            gearCard.addView(box)
            if (idx < state.equipment.lastIndex) addSpace(8, gearCard)
        }
        contentContainer.addView(gearCard)
    }

    // ==================== UNIFIED WHITE / GOLD / BLACK UI BUILDERS ====================

    private fun makeCard(bg: Int = cCard, stroke: Int = cBorder): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(bg, 16, stroke)
            elevation = dp(2).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

    private fun makeListBox(bg: Int = cBox, stroke: Int = cBorder): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(bg, 12, stroke)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

    private fun makeStyledInput(
        initial: String,
        hintText: String,
        numeric: Boolean = false,
        onChange: (String) -> Unit
    ): EditText = EditText(this).apply {
        setText(initial)
        hint = hintText
        setHintTextColor(cMuted)
        setTextColor(cText)
        textSize = 14f
        if (numeric) inputType = InputType.TYPE_CLASS_NUMBER
        background = roundedBg(cBox, 12, cBorder)
        setPadding(dp(12), dp(11), dp(12), dp(11))
        addTextChangedListener(simpleWatcher(onChange))
    }

    private fun makeText(txt: String, sp: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = txt
            textSize = sp
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun makeBadge(txt: String, bg: Int, fg: Int, stroke: Int? = null): TextView =
        TextView(this).apply {
            text = txt
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
            background = roundedBg(bg, 10, stroke)
            setPadding(dp(9), dp(4), dp(9), dp(4))
        }

    private fun makePrimaryButton(txt: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = txt
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cGoldBright)
            background = roundedBg(cBlack, 12, cBorderStrong)
            stateListAnimator = null
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { onClick() }
        }

    private fun makeGoldOutlineButton(txt: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = txt
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cGoldDeep)
            background = roundedBg(cGoldTint, 12, cBorderStrong)
            stateListAnimator = null
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { onClick() }
        }

    private fun makeSubtleOutlineButton(txt: String, textColor: Int = cText, onClick: () -> Unit): Button =
        Button(this).apply {
            text = txt
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor)
            background = roundedBg(cCard, 12, cBorder)
            stateListAnimator = null
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener { onClick() }
        }

    private fun makeChipButton(txt: String, bg: Int, fg: Int, stroke: Int?, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = txt
            textSize = 12f
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fg)
            background = roundedBg(bg, 10, stroke)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            setOnClickListener { onClick() }
        }

    private fun makeDarkKpiTile(label: String, value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#201F1C"), 10, Color.parseColor("#3B3424"))
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(makeText(value, 18f, cGoldBright, bold = true))
            addView(makeText(label, 11f, Color.parseColor("#D6D0C4")))
        }

    private fun roundedBg(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun addSpace(dpVal: Int, parent: LinearLayout = contentContainer) {
        parent.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(dpVal))
        })
    }

    private fun addHSpace(dpVal: Int, parent: LinearLayout) {
        parent.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(dpVal), 1)
        })
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

    private fun simpleWatcher(onChanged: (String) -> Unit): TextWatcher =
        object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { onChanged(s?.toString() ?: "") }
        }
}
