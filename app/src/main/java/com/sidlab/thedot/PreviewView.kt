package com.sidlab.thedot

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * A small phone in the settings screen that plays the dot growing at the chosen
 * intensity. Pretend swipes come every SWIPE_MS, and the dot jumps every
 * "swipes per jump" of them, so Gentle jumps slowly and Harsh jumps fast. After the
 * last jump the screen goes black, holds, then it starts again.
 */
class PreviewView(context: Context) : View(context) {

    var intensity: Int = Growth.DEFAULT_STOP
        set(value) {
            field = value
            restart()
        }

    private val density = resources.displayMetrics.density

    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EDEDED") }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

    /** Phone outline and screen colours for the current theme. The dot stays black. */
    fun setColors(frameColor: Int, screenColor: Int) {
        framePaint.color = frameColor
        screenPaint.color = screenColor
        invalidate()
    }

    private val frame = RectF()
    private val screen = RectF()
    private val clip = Path()

    private var cx = 0f
    private var cy = 0f
    private var startDiameter = 0f
    private var diameter = 0f
    private var factor = 1.5f
    private var perStep = 16
    private var steps = 0
    private var black = false

    private val ticker = Handler(Looper.getMainLooper())
    private var anim: ValueAnimator? = null
    private val tick = Runnable { swipe() }
    private val again = Runnable { restart() }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val inset = framePaint.strokeWidth
        frame.set(inset, inset, w - inset, h - inset)
        val pad = 5f * density
        screen.set(frame.left + pad, frame.top + pad, frame.right - pad, frame.bottom - pad)
        clip.reset()
        clip.addRoundRect(screen, 10f * density, 10f * density, Path.Direction.CW)
        restart()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        restart()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun stop() {
        ticker.removeCallbacks(tick)
        ticker.removeCallbacks(again)
        anim?.cancel()
        anim = null
    }

    private fun restart() {
        stop()
        if (screen.width() <= 0f) return
        // Same spot and size as on a real phone, scaled down to this little screen.
        val scale = screen.width() / PHONE_W_DP
        cx = screen.right - DotService.START_RIGHT_DP * scale
        cy = screen.bottom - DotService.START_BOTTOM_DP * scale
        startDiameter = max(DotService.START_DP * scale, 3f * density) // keep it visible
        diameter = startDiameter
        perStep = Growth.swipesPerStep(intensity)
        factor = Growth.factorPerStep(startDiameter, cover())
        steps = 0
        black = false
        invalidate()
        ticker.postDelayed(tick, jumpMs())
    }

    private fun cover(): Float {
        val farX = max(cx - screen.left, screen.right - cx)
        val farY = max(cy - screen.top, screen.bottom - cy)
        return 2f * hypot(farX, farY)
    }

    /** Time between jumps: the swipes one jump takes, at the pretend swipe speed. */
    private fun jumpMs(): Long = perStep * SWIPE_MS

    private fun swipe() {
        steps++
        val target = if (steps >= Growth.STEPS) {
            cover() * 1.02f
        } else {
            min(startDiameter * factor.pow(steps), cover() * 1.02f)
        }
        anim?.cancel()
        anim = ValueAnimator.ofFloat(diameter, target).apply {
            duration = min(jumpMs() - 20, 260L)
            interpolator = OvershootInterpolator(1.4f)
            addUpdateListener { a ->
                diameter = a.animatedValue as Float
                invalidate()
            }
            start()
        }
        if (steps >= Growth.STEPS) {
            black = true
            ticker.postDelayed(again, HOLD_BLACK_MS)
        } else {
            ticker.postDelayed(tick, jumpMs())
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.clipPath(clip)
        canvas.drawRect(screen, if (black && diameter >= cover()) dotPaint else screenPaint)
        canvas.drawCircle(cx, cy, diameter / 2f, dotPaint)
        canvas.restore()
        canvas.drawRoundRect(frame, 14f * density, 14f * density, framePaint)
    }

    companion object {
        private const val PHONE_W_DP = 393f
        private const val SWIPE_MS = 40L // one pretend swipe; Gentle ~15 s to black, Harsh ~2 s
        private const val HOLD_BLACK_MS = 900L
    }
}
