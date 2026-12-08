package com.sibisiddharth.thedot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.View

/**
 * A full-screen, see-through layer that draws:
 *  - the dot itself,
 *  - the grey ghost trail left behind while you drag it (your screen 3),
 *  - the whole screen in black once the dot has taken over (your screen 4).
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

    var fullBlack = false
        set(value) { field = value; invalidate() }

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

    companion object {
        const val GHOST_LIFE_MS = 450L
        const val GHOST_MAX_ALPHA = 0.45f
    }
}
