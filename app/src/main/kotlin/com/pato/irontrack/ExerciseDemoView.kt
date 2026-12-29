package com.pato.irontrack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.roundToInt

// Offline 2-frame animated exercise form player (Start <-> Peak loop every 900ms).

class ExerciseDemoView(
    context: Context,
    private val exerciseId: String
) : FrameLayout(context) {

    private var frame0: Bitmap? = null
    private var frame1: Bitmap? = null
    private var showingPeak = false
    private val handler = Handler(Looper.getMainLooper())
    private val imgView = ImageView(context)
    private val phaseBadge = TextView(context)

    private val ticker = object : Runnable {
        override fun run() {
            if (frame0 != null && frame1 != null) {
                showingPeak = !showingPeak
                imgView.setImageBitmap(if (showingPeak) frame1 else frame0)
                phaseBadge.text = if (showingPeak) "PEAK" else "START"
                handler.postDelayed(this, 900L)
            }
        }
    }

    val hasDemo: Boolean

    init {
        frame0 = loadAssetBitmap(context, "demos/${exerciseId}_0.jpg")
        frame1 = loadAssetBitmap(context, "demos/${exerciseId}_1.jpg")
        hasDemo = frame0 != null

        background = GradientDrawable().apply {
            setColor(Color.parseColor("#FAF8F2"))
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.parseColor("#E6DEC8"))
        }
        clipToOutline = true

        imgView.apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(175))
            if (frame0 != null) setImageBitmap(frame0)
        }
        addView(imgView)

        phaseBadge.apply {
            text = "START"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E5C158"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC141414"))
                cornerRadius = dp(8).toFloat()
            }
            setPadding(dp(8), dp(3), dp(8), dp(3))
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                setMargins(dp(8), dp(8), dp(8), dp(8))
            }
        }
        if (hasDemo) addView(phaseBadge)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (frame0 != null && frame1 != null) {
            handler.removeCallbacks(ticker)
            handler.postDelayed(ticker, 900L)
        }
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

    companion object {
        private fun loadAssetBitmap(context: Context, assetPath: String): Bitmap? {
            return try {
                context.assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
            } catch (_: Exception) {
                null
            }
        }
    }
}
