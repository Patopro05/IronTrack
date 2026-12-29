package com.pato.irontrack

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Region
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.PathParser
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

// Real sculpted anatomical Front + Back vector muscle map from body_paths.json (MIT).
// Supports 3 modes: VOLUME (RP MEV/MAV), RECOVERY (0..100% hourly), and SINGLE_EXERCISE mini preview.

enum class BodyMapMode { VOLUME, RECOVERY, SINGLE_EXERCISE }

class MuscleBodyView(
    context: Context,
    private val statsMap: Map<Muscle, MuscleStat>,
    private val mode: BodyMapMode = BodyMapMode.VOLUME,
    private val exerciseWeights: Map<Muscle, Double> = emptyMap(),
    private val heightDp: Float = 350f,
    private val onMuscleTap: ((Muscle, MuscleStat?) -> Unit)? = null
) : View(context) {

    private data class RawPart(val slug: String, val paths: List<Path>)
    private data class ParsedBody(
        val frontOutline: Path,
        val backOutline: Path,
        val frontParts: List<RawPart>,
        val backParts: List<RawPart>
    )
    private data class HitItem(val region: Region, val muscle: Muscle)

    private val body: ParsedBody = loadCached(context)
    private val hitItems = mutableListOf<HitItem>()
    private var selectedMuscle: Muscle? = null

    private val baseFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EFECE4")
        style = Paint.Style.FILL
    }
    private val neutralPartFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E3DDD0")
        style = Paint.Style.FILL
    }
    private val inactiveMuscleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8E3D8")
        style = Paint.Style.FILL
    }
    private val hairFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2B2926")
        style = Paint.Style.FILL
    }
    private val outlineStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3B3832")
        style = Paint.Style.STROKE
        strokeWidth = dp(if (mode == BodyMapMode.SINGLE_EXERCISE) 0.8f else 1.1f)
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val muscleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val muscleContour = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#181613")
        alpha = 65
        style = Paint.Style.STROKE
        strokeWidth = dp(if (mode == BodyMapMode.SINGLE_EXERCISE) 0.5f else 0.75f)
        strokeJoin = Paint.Join.ROUND
    }
    private val selectedStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#141414")
        style = Paint.Style.STROKE
        strokeWidth = dp(1.8f)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8A6513")
        textSize = dp(if (mode == BodyMapMode.SINGLE_EXERCISE) 9f else 10.5f)
        letterSpacing = 0.14f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8E0CB")
        strokeWidth = dp(1f)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = dp(heightDp).roundToInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        hitItems.clear()

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val topPad = dp(if (mode == BodyMapMode.SINGLE_EXERCISE) 18f else 24f)
        val availH = h - topPad - dp(6f)
        val halfW = w * 0.5f

        val scale = minOf((halfW - dp(8f)) / 724f, availH / 1448f)
        val figW = 724f * scale
        val figH = 1448f * scale
        val yOff = topPad + (availH - figH) * 0.5f
        val frontX = (halfW - figW) * 0.5f
        val backX = halfW + (halfW - figW) * 0.5f

        canvas.drawText("ANTERIOR", halfW * 0.5f, dp(13f), labelPaint)
        canvas.drawText("POSTERIOR", halfW * 1.5f, dp(13f), labelPaint)
        canvas.drawLine(halfW, topPad + dp(4f), halfW, h - dp(8f), dividerPaint)

        val frontMat = Matrix().apply {
            setScale(scale, scale)
            postTranslate(frontX, yOff)
        }
        drawSide(canvas, body.frontOutline, body.frontParts, frontMat)

        val backMat = Matrix().apply {
            setTranslate(-724f, 0f)
            postScale(scale, scale)
            postTranslate(backX, yOff)
        }
        drawSide(canvas, body.backOutline, body.backParts, backMat)
    }

    private fun drawSide(canvas: Canvas, outline: Path, parts: List<RawPart>, mat: Matrix) {
        val clip = Region(0, 0, width, height)
        val xOutline = Path()
        outline.transform(mat, xOutline)
        canvas.drawPath(xOutline, baseFill)

        val work = Path()
        for (part in parts) {
            val mapped = slugToMuscle(part.slug)
            val fillPaint = when {
                part.slug == "hair" -> hairFill
                mapped == null -> neutralPartFill
                mode == BodyMapMode.SINGLE_EXERCISE -> {
                    val wt = exerciseWeights[mapped] ?: 0.0
                    if (wt <= 0.0) inactiveMuscleFill
                    else {
                        muscleFill.color = if (wt >= 0.75) Color.parseColor("#169C53")
                        else if (wt >= 0.35) Color.parseColor("#D4A024")
                        else Color.parseColor("#E5C76B")
                        muscleFill
                    }
                }
                else -> {
                    muscleFill.color = colorForMuscle(mapped)
                    muscleFill
                }
            }
            for (raw in part.paths) {
                work.reset()
                raw.transform(mat, work)
                canvas.drawPath(work, fillPaint)
                if (mapped != null) {
                    val activeInMini = mode != BodyMapMode.SINGLE_EXERCISE || (exerciseWeights[mapped] ?: 0.0) > 0.0
                    if (activeInMini) {
                        canvas.drawPath(work, if (mapped == selectedMuscle) selectedStroke else muscleContour)
                    }
                    if (onMuscleTap != null) {
                        val reg = Region()
                        reg.setPath(work, clip)
                        if (!reg.isEmpty) hitItems.add(HitItem(reg, mapped))
                    }
                }
            }
        }
        canvas.drawPath(xOutline, outlineStroke)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val tapCb = onMuscleTap ?: return false
        if (event.action == MotionEvent.ACTION_UP) {
            val tx = event.x.roundToInt()
            val ty = event.y.roundToInt()
            val hit = hitItems.lastOrNull { it.region.contains(tx, ty) }
            if (hit != null) {
                selectedMuscle = hit.muscle
                invalidate()
                tapCb(hit.muscle, statsMap[hit.muscle])
                return true
            }
        }
        return true
    }

    private fun colorForMuscle(m: Muscle): Int {
        val st = statsMap[m]
        return when (mode) {
            BodyMapMode.RECOVERY -> colorForRecovery(st?.recoveryPct ?: 100)
            else -> colorForNeglect(st?.neglectScore ?: 100)
        }
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density

    companion object {
        @Volatile
        private var cached: ParsedBody? = null

        private fun slugToMuscle(slug: String): Muscle? = when (slug) {
            "chest" -> Muscle.CHEST
            "upper-back", "lower-back" -> Muscle.BACK
            "trapezius" -> Muscle.TRAPS
            "deltoids" -> Muscle.SHOULDERS
            "biceps" -> Muscle.BICEPS
            "triceps" -> Muscle.TRICEPS
            "forearm" -> Muscle.FOREARMS
            "abs", "obliques" -> Muscle.CORE
            "quadriceps", "adductors" -> Muscle.QUADS
            "gluteal" -> Muscle.GLUTES
            "hamstring" -> Muscle.HAMSTRINGS
            "calves", "tibialis" -> Muscle.CALVES
            else -> null
        }

        private fun loadCached(context: Context): ParsedBody {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val txt = context.assets.open("body_paths.json").bufferedReader().use { it.readText() }
                val root = JSONObject(txt)
                val fOut = safePath(root.optString("frontOutline", ""))
                val bOut = safePath(root.optString("backOutline", ""))
                val fParts = parsePartArray(root.optJSONArray("front"))
                val bParts = parsePartArray(root.optJSONArray("back"))
                val parsed = ParsedBody(fOut, bOut, fParts, bParts)
                cached = parsed
                return parsed
            }
        }

        private fun parsePartArray(arr: JSONArray?): List<RawPart> {
            if (arr == null) return emptyList()
            val out = mutableListOf<RawPart>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val slug = o.getString("slug")
                val pArr = o.getJSONArray("paths")
                val list = mutableListOf<Path>()
                for (j in 0 until pArr.length()) {
                    val p = safePath(pArr.getString(j))
                    if (!p.isEmpty) list.add(p)
                }
                out.add(RawPart(slug, list))
            }
            return out
        }

        private fun safePath(d: String): Path {
            if (d.isBlank()) return Path()
            return try {
                PathParser.createPathFromPathData(d) ?: Path()
            } catch (_: Exception) {
                Path()
            }
        }

        // Volume mode: Green (trained, neglect=0) -> Gold (mid) -> Red (untrained, neglect=100).
        fun colorForNeglect(neglectScore: Int): Int {
            val t = (neglectScore / 100f).coerceIn(0f, 1f)
            return triLerp(Color.parseColor("#169C53"), Color.parseColor("#D4A024"), Color.parseColor("#D63838"), t)
        }

        // Recovery mode: Red (0% fatigued) -> Gold (50% recovering) -> Green (100% fresh & ready).
        fun colorForRecovery(recoveryPct: Int): Int {
            val t = (recoveryPct / 100f).coerceIn(0f, 1f)
            return triLerp(Color.parseColor("#D63838"), Color.parseColor("#D4A024"), Color.parseColor("#169C53"), t)
        }

        private fun triLerp(c0: Int, cMid: Int, c1: Int, t: Float): Int =
            if (t <= 0.5f) lerpColor(c0, cMid, t * 2f) else lerpColor(cMid, c1, (t - 0.5f) * 2f)

        private fun lerpColor(c1: Int, c2: Int, f: Float): Int {
            val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f).roundToInt()
            val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f).roundToInt()
            val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f).roundToInt()
            return Color.rgb(r, g, b)
        }
    }
}
