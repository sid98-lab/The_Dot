package com.sidlab.thedot

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Welcome screen 1: the dot's little story, on a loop.
 *
 * A phone (140 x 280dp) stands there. The dot (white outside the phone, like the dot on the black
 * screen) hops towards it, bumps into the side and bounces back, gathers itself, then
 * leaps in through the glass with a ripple. Inside it turns black, rolls to the
 * bottom-right corner and, as the feed scrolls, grows in steps until the screen is
 * black. A pause, then it starts again.
 */
class StoryView(context: Context) : View(context) {

    var frameColor = Color.WHITE
    var screenColor = Color.LTGRAY
    var outsideDotColor = Color.WHITE
    var feedColor = Color.GRAY

    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val phone = RectF()
    private val screen = RectF()
    private val clip = Path()
    private var t = 0f // seconds into the loop
    private var anim: ValueAnimator? = null

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim = ValueAnimator.ofFloat(0f, LOOP).apply {
            duration = (LOOP * 1000).toLong()
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                t = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        // A 140 x 280 phone, centred, a little to the right so the dot has room to hop.
        // Fits inside the view with room for the outline's stroke.
        val ph = min(280f * d, h - 4f * d)
        val pw = ph / 2f
        val left = (w - pw) / 2f + 14f * d
        val top = (h - ph) / 2f
        phone.set(left, top, left + pw, top + ph)
        val inset = 5f * d
        screen.set(phone.left + inset, phone.top + inset, phone.right - inset, phone.bottom - inset)
        clip.reset()
        clip.addRoundRect(screen, 10f * d, 10f * d, Path.Direction.CW)
    }

    // ---------------------------------------------------------------- the timeline

    private fun seg(from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)
    private fun smooth(x: Float): Float = x * x * (3f - 2f * x)

    override fun onDraw(canvas: Canvas) {
        val r = 7f * d
        val ground = phone.bottom - r // the dot rests on the same line as the phone's foot
        val startX = phone.left - 74f * d
        val wallX = phone.left - r // touching the phone's side
        val insideX = screen.left + r + 8f * d
        val cornerX = screen.right - r
        val cornerY = screen.bottom - r

        // Phone and screen.
        paint.style = Paint.Style.FILL
        paint.color = screenColor
        canvas.drawPath(clip, paint)

        // Feed lines, scrolling while the dot grows.
        val scrolling = t in GROW_START..GROW_END
        val scroll = if (t < GROW_START) 0f else (min(t, GROW_END) - GROW_START) * 46f * d
        canvas.save()
        canvas.clipPath(clip)
        paint.color = feedColor
        paint.alpha = 70
        val gap = 54f * d
        for (i in -1..6) {
            var y = screen.top + 18f * d + i * gap - (scroll % gap)
            if (!scrolling && t < GROW_START) y = screen.top + 18f * d + i * gap
            canvas.drawRoundRect(screen.left + 12f * d, y, screen.right - 12f * d, y + 30f * d, 6f * d, 6f * d, paint)
        }
        paint.alpha = 255

        // Inside the screen: roll to the corner, then grow.
        val fade = 1f - seg(RESET, LOOP)
        if (t >= LAND) {
            val roll = smooth(seg(LAND, ROLL_END))
            var x = insideX + (cornerX - insideX) * roll
            val y = cornerY
            var radius = r
            if (t >= GROW_START) {
                // Six pops, each a step bigger, with a little overshoot.
                val steps = 6
                val g = ((t - GROW_START) / (GROW_END - GROW_START)).coerceIn(0f, 1f) * steps
                val k = g.toInt().coerceAtMost(steps)
                val within = g - k
                val full = hypot(screen.width(), screen.height())
                fun size(n: Int) = r + (full - r) * (n.toFloat() / steps).pow(1.7f)
                val pop = if (k < steps) smooth(min(1f, within * 4f)) else 0f
                val over = if (k < steps) sin(min(1f, within * 4f) * Math.PI).toFloat() * 0.06f else 0f
                radius = size(k) + (size(min(k + 1, steps)) - size(k)) * pop
                radius *= 1f + over
                x = cornerX
            }
            paint.color = Color.BLACK
            paint.alpha = (fade * 255).toInt()
            canvas.drawCircle(x, y, radius, paint)
            paint.alpha = 255
        }
        canvas.restore()

        // The glass ripple where the dot broke in.
        if (t in CROSS..CROSS + 0.6f) {
            val p = seg(CROSS, CROSS + 0.6f)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * d
            paint.color = frameColor
            paint.alpha = ((1f - p) * 200).toInt()
            canvas.drawCircle(phone.left + 2f * d, crossY(), 6f * d + p * 26f * d, paint)
            paint.alpha = 255
            paint.style = Paint.Style.FILL
        }

        // Phone outline on top.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * d
        paint.color = frameColor
        canvas.drawRoundRect(phone, 14f * d, 14f * d, paint)
        paint.style = Paint.Style.FILL

        // Outside the phone: hop, bump, bounce back, leap in.
        if (t < LAND) {
            var x: Float
            var y = ground
            var sx = 1f
            var sy = 1f
            val appear = seg(0f, 0.3f)
            when {
                t < 0.3f -> x = startX
                t < 0.75f -> { val p = seg(0.3f, 0.75f); x = startX + 22f * d * p; y = ground - hop(p, 26f) }
                t < 1.2f -> { val p = seg(0.75f, 1.2f); x = startX + 22f * d + 22f * d * p; y = ground - hop(p, 26f) }
                t < 1.45f -> {
                    // The try: jump at the phone's side...
                    val p = seg(1.2f, 1.45f)
                    x = startX + 44f * d + (wallX - startX - 44f * d) * p
                    y = ground - 40f * d * sin(p * Math.PI.toFloat() * 0.5f)
                }
                t < 1.55f -> {
                    // ...squash against it...
                    val p = seg(1.45f, 1.55f)
                    x = wallX + 2f * d * sin(p * Math.PI.toFloat())
                    y = ground - 40f * d
                    sx = 1f - 0.35f * sin(p * Math.PI.toFloat())
                    sy = 1f + 0.3f * sin(p * Math.PI.toFloat())
                }
                t < 1.95f -> {
                    // ...and bounce back down.
                    val p = seg(1.55f, 1.95f)
                    x = wallX - 30f * d * p
                    y = ground - 40f * d * (1f - p * p)
                }
                t < 2.25f -> {
                    // Gather: squat before the big leap.
                    val p = seg(1.95f, 2.25f)
                    x = wallX - 30f * d
                    val squat = sin(p * Math.PI.toFloat())
                    sx = 1f + 0.3f * squat
                    sy = 1f - 0.3f * squat
                    y = ground + r * 0.3f * squat
                }
                else -> {
                    // The leap: up and in through the glass.
                    val p = seg(2.25f, LAND)
                    x = wallX - 30f * d + (insideX - wallX + 30f * d) * p
                    y = ground - hop(p, 70f) + (cornerY - ground) * p
                }
            }
            // White outside, black once inside the screen.
            val inside = x > screen.left + r
            paint.color = if (inside) Color.BLACK else outsideDotColor
            paint.alpha = (appear * 255).toInt()
            canvas.save()
            if (inside) canvas.clipPath(clip)
            canvas.scale(sx, sy, x, y + r)
            canvas.drawCircle(x, y, r, paint)
            canvas.restore()
            paint.alpha = 255
        }
    }

    /** Height of a hop at progress [p], peaking at [heightDp]. */
    private fun hop(p: Float, heightDp: Float): Float = 4f * p * (1f - p) * heightDp * d

    /** Where the leap crosses the phone's side. */
    private fun crossY(): Float {
        val r = 7f * d
        val ground = phone.bottom - r
        val wallX = phone.left - r
        val insideX = screen.left + r + 8f * d
        val p = ((phone.left - (wallX - 30f * d)) / (insideX - wallX + 30f * d)).coerceIn(0f, 1f)
        return ground - hop(p, 70f) + (screen.bottom - r - ground) * p
    }

    companion object {
        private const val LAND = 2.85f       // lands inside the screen
        private const val CROSS = 2.6f       // passes through the glass
        private const val ROLL_END = 3.3f    // reaches the corner
        private const val GROW_START = 3.5f
        private const val GROW_END = 6.4f    // the screen is black
        private const val RESET = 7.2f       // fade out...
        private const val LOOP = 7.6f        // ...and start again
    }
}
