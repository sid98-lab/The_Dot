package com.sidlab.thedot

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.hypot
import kotlin.math.max

/**
 * Light to dark and back, the way The Dot would do it: a small dot in the new theme's
 * colour pops out of the sun or moon icon, grows until it covers the screen, and the
 * page appears inside it.
 *
 * It lies on top of the new page and draws a picture of the old one around a growing
 * hole, so nothing has to be laid out while it moves.
 */
@SuppressLint("ViewConstructor")
class ThemeReveal private constructor(
    activity: Activity,
    before: Bitmap,
    private val centerX: Float,
    private val centerY: Float,
) : View(activity) {

    private val dotRadius = DOT_DP * resources.displayMetrics.density
    private var radius = 0f
    private var animator: ValueAnimator? = null
    private var onHalfway: (() -> Unit)? = null
    private var onEnd: (() -> Unit)? = null

    private val oldPage = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        shader = BitmapShader(before, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Lays the picture over the new page; call before the new page is first drawn. */
    fun cover(activity: Activity, dotColor: Int) {
        dot.color = dotColor
        (activity.window.decorView as ViewGroup).addView(
            this,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
    }

    /** Grows the dot. [halfway] runs once when it passes the status bar, [end] when it's gone. */
    fun start(halfway: () -> Unit, end: () -> Unit) {
        onHalfway = halfway
        onEnd = end
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            interpolator = LinearInterpolator()
            addUpdateListener { a -> moveTo(a.animatedFraction) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = finish()
            })
            start()
        }
    }

    /** Ends at once, showing the new page (also when the app is left halfway). */
    fun finish() {
        val done = onEnd ?: return
        onEnd = null
        animator?.cancel()
        runHalfway()
        (parent as? ViewGroup)?.removeView(this)
        done()
    }

    private fun runHalfway() {
        onHalfway?.invoke()
        onHalfway = null
    }

    private fun moveTo(t: Float) {
        radius = if (t < POP) {
            dotRadius * POP_EASE.getInterpolation(t / POP)
        } else {
            dotRadius + (reach() - dotRadius) * GROW_EASE.getInterpolation((t - POP) / (1f - POP))
        }
        // A solid dot first; the page inside fades in once it has grown.
        dot.alpha = (255 * (1f - ((t - SOLID_UNTIL) / (1f - SOLID_UNTIL)).coerceIn(0f, 1f))).toInt()
        if (t >= HALFWAY) runHalfway()
        invalidate()
    }

    /** From the icon to the farthest corner of the screen. */
    private fun reach(): Float =
        hypot(max(centerX, width - centerX), max(centerY, height - centerY)) + 2f

    override fun onDraw(canvas: Canvas) {
        if (radius > 0f) canvas.drawCircle(centerX, centerY, radius, dot)
        val reach = reach()
        if (radius < reach) {
            // A ring from the dot's edge to beyond the corners, filled with the old page.
            oldPage.strokeWidth = reach - radius
            canvas.drawCircle(centerX, centerY, (reach + radius) / 2f, oldPage)
        }
    }

    /** Taps wait until the new page is there. */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = true

    companion object {
        private const val DOT_DP = 11f
        private const val DURATION_MS = 760L
        private const val POP = 0.2f // the small dot covers the icon first
        private const val SOLID_UNTIL = 0.5f
        private const val HALFWAY = 0.45f
        private val POP_EASE = DecelerateInterpolator()
        private val GROW_EASE = PathInterpolator(0.55f, 0f, 0.25f, 1f)

        /**
         * Takes the picture of the page as it is now, with the dot starting at [icon].
         * Null when animations are switched off on the phone, or it can't be taken.
         */
        fun of(activity: Activity, icon: View): ThemeReveal? {
            if (!ValueAnimator.areAnimatorsEnabled()) return null
            val page = activity.window.decorView
            if (page.width == 0 || page.height == 0) return null
            return try {
                val before = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                page.draw(Canvas(before))
                val at = IntArray(2)
                icon.getLocationInWindow(at)
                ThemeReveal(activity, before, at[0] + icon.width / 2f, at[1] + icon.height / 2f)
            } catch (t: Throwable) {
                null // too little memory, say: switch without the animation
            }
        }
    }
}
