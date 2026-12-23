package com.sidlab.thedot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.ceil

/**
 * Auto Dot's progress: one dot per day of the plan.
 *   filled white = a good day (stepped up)
 *   grey ring    = a held day (too many black screens, or paused)
 *   white ring   = today
 *   small grey   = days still to come
 */
class DotCalendarView(context: Context) : View(context) {

    var planDays = 14
        set(value) { field = value; requestLayout(); invalidate() }
    var history = ""
        set(value) { field = value; invalidate() }
    var today = 1 // 1-based
        set(value) { field = value; invalidate() }

    private val density = resources.displayMetrics.density
    private val size = 12f * density
    private val gap = 9f * density
    private val columns = 11

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val rows = ceil(planDays / columns.toFloat()).toInt().coerceAtLeast(1)
        val w = resolveSize((columns * size + (columns - 1) * gap).toInt(), widthMeasureSpec)
        val h = (rows * size + (rows - 1) * gap + ring.strokeWidth * 2).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = size / 2f
        for (i in 0 until planDays) {
            val col = i % columns
            val row = i / columns
            val cx = ring.strokeWidth + r + col * (size + gap)
            val cy = ring.strokeWidth + r + row * (size + gap)
            when {
                i < history.length && history[i] == 'G' -> {
                    fill.color = Color.WHITE
                    canvas.drawCircle(cx, cy, r, fill)
                }
                i < history.length -> {
                    ring.color = Color.parseColor("#8A8A8A")
                    canvas.drawCircle(cx, cy, r - ring.strokeWidth, ring)
                }
                i == today - 1 -> {
                    ring.color = Color.WHITE
                    canvas.drawCircle(cx, cy, r - ring.strokeWidth, ring)
                }
                else -> {
                    fill.color = Color.parseColor("#3A3A3A")
                    canvas.drawCircle(cx, cy, r * 0.45f, fill)
                }
            }
        }
    }
}
