package com.sidlab.thedot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.util.TypedValue
import android.view.View

/**
 * A full-screen, see-through layer that draws:
 *  - the dot itself,
 *  - the grey ghost trail left behind while you drag it (your screen 3),
 *  - the whole screen in black once the dot has taken over, with a small white dot,
 *    "Just relax.", a short line, and a big countdown to when it starts fresh.
 *
 * This layer never catches touches. Dragging is handled by a small invisible
 * "handle" window that sits on the dot (see DotService).
 */
class DotView(context: Context) : View(context) {

    /** Dot center and radius, in screen pixels. */
    var dotX = 0f
    var dotY = 0f
    var radius = 0f

    /** Short bounce when you drop the dot. 1 = normal size. */
    var pulse = 1f
        set(value) { field = value; invalidate() }

    /** The black screen's words: title, a helper (can have several lines), and the countdown. */
    var title: String = Ending.TITLE
    var helper: String = Ending.HELPER
    var countdown: String = ""
        set(value) { field = value; invalidate() }

    var fullBlack = false
        set(value) {
            if (value && !field) blackAt = SystemClock.uptimeMillis()
            field = value
            invalidate()
        }

    private var blackAt = 0L

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Fonts.inter(context, Fonts.SEMIBOLD)
        textSize = sp(28f)
        letterSpacing = -0.02f
    }
    private val helperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#8A8A8A")
        textAlign = Paint.Align.CENTER
        typeface = Fonts.inter(context)
        textSize = sp(16f)
    }
    private val countdownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Fonts.inter(context, Fonts.SEMIBOLD)
        textSize = sp(64f)
        letterSpacing = -0.02f
        fontFeatureSettings = "tnum" // digits the same width, so the timer doesn't wobble
    }
    private val whiteDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    private class Ghost(val x: Float, val y: Float, val r: Float, val bornAt: Long)
    private val ghosts = ArrayList<Ghost>()

    /** Leaves a fading copy of the dot where it is right now. */
    fun addGhost() {
        if (radius <= 0f) return
        ghosts.add(Ghost(dotX, dotY, radius, SystemClock.uptimeMillis()))
        invalidate()
    }

    fun clearGhosts() {
        ghosts.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (fullBlack) {
            canvas.drawColor(Color.BLACK)
            drawCalmMessage(canvas)
            return
        }

        val now = SystemClock.uptimeMillis()
        val iterator = ghosts.iterator()
        while (iterator.hasNext()) {
            val g = iterator.next()
            val age = now - g.bornAt
            if (age >= GHOST_LIFE_MS) {
                iterator.remove()
                continue
            }
            val strength = (1f - age.toFloat() / GHOST_LIFE_MS) * GHOST_MAX_ALPHA
            ghostPaint.alpha = (strength * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(g.x, g.y, g.r, ghostPaint)
        }

        if (radius > 0f) {
            canvas.drawCircle(dotX, dotY, radius * pulse, dotPaint)
        }

        // Keep redrawing while ghosts are still fading out.
        if (ghosts.isNotEmpty()) postInvalidateOnAnimation()
    }

    /** Fades in after a short pause, so the black still lands before the reassurance. */
    private fun drawCalmMessage(canvas: Canvas) {
        val age = SystemClock.uptimeMillis() - blackAt - MESSAGE_DELAY_MS
        if (age < 0) {
            postInvalidateOnAnimation()
            return
        }
        val alpha = (age.toFloat() / MESSAGE_FADE_MS).coerceIn(0f, 1f)
        val a = (alpha * 255).toInt()
        titlePaint.alpha = a
        helperPaint.alpha = a
        countdownPaint.alpha = a
        whiteDotPaint.alpha = a

        // Stack, top to bottom: white dot, title, helper lines, countdown, centred as a block.
        val dotR = sp(8f)
        val gapDot = sp(28f)
        val titleH = titlePaint.fontSpacing
        val gapTitle = sp(12f)
        val lines = helper.split('\n')
        val lineH = sp(24f)
        val gapHelper = sp(8f)
        val countH = if (countdown.isEmpty()) 0f else countdownPaint.fontSpacing
        val total = 2f * dotR + gapDot + titleH + gapTitle + lines.size * lineH + gapHelper + countH
        val x = width / 2f
        var top = (height - total) / 2f

        canvas.drawCircle(x, top + dotR, dotR, whiteDotPaint)
        top += 2f * dotR + gapDot
        canvas.drawText(title, x, top - titlePaint.ascent(), titlePaint)
        top += titleH + gapTitle
        lines.forEach { line ->
            canvas.drawText(line, x, top + (lineH - helperPaint.descent() - helperPaint.ascent()) / 2f, helperPaint)
            top += lineH
        }
        top += gapHelper
        if (countdown.isNotEmpty()) canvas.drawText(countdown, x, top - countdownPaint.ascent(), countdownPaint)
        if (alpha < 1f) postInvalidateOnAnimation()
    }

    companion object {
        const val MESSAGE_DELAY_MS = 500L
        const val MESSAGE_FADE_MS = 400L
        const val GHOST_LIFE_MS = 450L
        const val GHOST_MAX_ALPHA = 0.45f
    }
}
