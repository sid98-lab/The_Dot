package com.sidlab.thedot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.SeekBar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The Dot's status, as a 12dp mark beside "The Dot is on":
 * OFF = an empty ring, ON = a green dot, PAUSED = a yellow dot split like a pause sign.
 */
class StatusDotView(context: Context) : View(context) {

    var state: Int = OFF
        set(value) {
            field = value
            invalidate()
        }

    var ringColor: Int = Color.WHITE
    var onColor: Int = Color.GREEN
    var pausedColor: Int = Color.YELLOW

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO // the words beside it say it
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = (12 * density).toInt()
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = minOf(w, h) / 2f
        when (state) {
            ON -> {
                paint.style = Paint.Style.FILL
                paint.color = onColor
                canvas.drawCircle(w / 2f, h / 2f, r, paint)
            }
            PAUSED -> {
                // Two half discs with a small gap between them.
                val gap = 1.5f * density
                paint.style = Paint.Style.FILL
                paint.color = pausedColor
                val rr = r - gap / 2f
                oval.set(w / 2f - rr - gap / 2f, h / 2f - rr, w / 2f + rr - gap / 2f, h / 2f + rr)
                canvas.drawArc(oval, 90f, 180f, true, paint)
                oval.offset(gap, 0f)
                canvas.drawArc(oval, 270f, 180f, true, paint)
            }
            else -> {
                val stroke = 1.5f * density
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = stroke
                paint.color = ringColor
                canvas.drawCircle(w / 2f, h / 2f, r - stroke / 2f, paint)
            }
        }
    }

    companion object {
        const val OFF = 0
        const val ON = 1
        const val PAUSED = 2
    }
}

/**
 * A row of equally spaced stops on a line, the chosen one larger, with labels centred
 * under the first, middle and last stops. Tap or drag to choose. TalkBack users can
 * step it up and down like a slider.
 *
 * By default it's How fast it grows: 7 stops, Slow / Medium / Fast. Dot
 * customization uses it with 5 stops and its own labels.
 */
class FrictionStepper(
    context: Context,
    val stops: Int = Growth.MAX_STOP + 1,
    private val startLabel: String = "Slow",
    private val midLabel: String = "Medium",
    private val endLabel: String = "Fast",
    private val name: String = "How fast it grows",
) : View(context) {

    var stop: Int = Growth.DEFAULT_STOP.coerceIn(0, stops - 1)
        set(value) {
            field = value.coerceIn(0, stops - 1)
            contentDescription = "$name, ${describe(field)}"
            invalidate()
        }

    /** Called when you pick a different stop. */
    var onChange: ((Int) -> Unit)? = null

    var activeColor: Int = Color.WHITE
    var inactiveColor: Int = Color.DKGRAY
    var labelColor: Int = Color.GRAY

    private val density = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }

    private val trackY get() = 12f * density

    init {
        isFocusable = true
        isClickable = true
        contentDescription = "$name, ${describe(stop)}"
    }

    fun setTypeface(typeface: Typeface) {
        labelPaint.typeface = typeface
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (52 * density).toInt())
    }

    /** Space at each end, so the labels centred under the end stops still fit. */
    private fun inset(): Float = max(
        12f * density,
        max(labelPaint.measureText(startLabel), labelPaint.measureText(endLabel)) / 2f,
    )

    private fun x(i: Int): Float {
        val l = inset()
        val span = width - 2f * l
        return l + span * i / (stops - 1)
    }

    override fun onDraw(canvas: Canvas) {
        val y = trackY
        line.color = inactiveColor
        canvas.drawLine(x(0), y, x(stops - 1), y, line)
        if (stop > 0) {
            line.color = activeColor
            canvas.drawLine(x(0), y, x(stop), y, line)
        }
        for (i in 0 until stops) {
            dot.color = if (i <= stop) activeColor else inactiveColor
            canvas.drawCircle(x(i), y, (if (i == stop) 10f else 4f) * density, dot)
        }
        labelPaint.color = labelColor
        val base = 30f * density - labelPaint.ascent()
        canvas.drawText(startLabel, x(0), base, labelPaint)
        if (midLabel.isNotEmpty()) canvas.drawText(midLabel, (x(0) + x(stops - 1)) / 2f, base, labelPaint)
        canvas.drawText(endLabel, x(stops - 1), base, labelPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false // locked while the dot is paused
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true) // don't let the page scroll away the drag
                pick(event.x)
            }
            MotionEvent.ACTION_MOVE -> pick(event.x)
            MotionEvent.ACTION_UP -> {
                pick(event.x)
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun pick(px: Float) {
        val l = inset()
        val step = (width - 2f * l) / (stops - 1)
        if (step <= 0f) return
        val i = ((px - l) / step).roundToInt().coerceIn(0, stops - 1)
        choose(i)
    }

    private fun choose(target: Int) {
        val i = target.coerceIn(0, stops - 1)
        if (i == stop) return
        stop = i
        onChange?.invoke(i)
        sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SELECTED)
    }

    private fun describe(i: Int): String {
        val mid = (stops - 1) / 2
        val middle = midLabel.ifEmpty { "middle" }
        val where = when {
            i == 0 -> startLabel
            i == stops - 1 -> endLabel
            i == mid -> middle
            abs(i - mid) == 1 && i < mid -> "between $startLabel and $middle"
            i < mid -> "near $startLabel"
            abs(i - mid) == 1 -> "between $middle and $endLabel"
            else -> "near $endLabel"
        }
        return "$where, stop ${i + 1} of $stops"
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = SeekBar::class.java.name
        if (stop > 0) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
        if (stop < stops - 1) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        if (!isEnabled) return super.performAccessibilityAction(action, arguments)
        when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> {
                choose(stop + 1)
                return true
            }
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> {
                choose(stop - 1)
                return true
            }
        }
        return super.performAccessibilityAction(action, arguments)
    }
}

/**
 * The round marks used by checkboxes and radio buttons, drawn like the Figma components.
 * Checkbox: a ring, or a filled circle with a tick. Radio: a ring, with a dot when picked.
 */
class ChoiceMark(
    private val density: Float,
    private val radio: Boolean,
    private val checked: Boolean,
    private val ink: Int,
    private val tick: Int,
) : android.graphics.drawable.Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val size = (20 * density).toInt()

    override fun getIntrinsicWidth(): Int = size
    override fun getIntrinsicHeight(): Int = size

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val r = size / 2f
        val stroke = 1.5f * density
        if (!radio && checked) {
            paint.style = Paint.Style.FILL
            paint.color = ink
            canvas.drawCircle(cx, cy, r, paint)
            // The tick, 10 x 7 like the Figma vector.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.75f * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = tick
            val path = android.graphics.Path().apply {
                moveTo(cx - 5f * density, cy + 0.2f * density)
                lineTo(cx - 1.6f * density, cy + 3.5f * density)
                lineTo(cx + 5f * density, cy - 3.5f * density)
            }
            canvas.drawPath(path, paint)
            return
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.color = ink
        canvas.drawCircle(cx, cy, r - stroke / 2f, paint)
        if (radio && checked) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(cx, cy, 5f * density, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT

    companion object {
        /** A checked / unchecked pair for a CompoundButton. */
        fun states(density: Float, radio: Boolean, ink: Int, tick: Int): android.graphics.drawable.StateListDrawable =
            android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_checked), ChoiceMark(density, radio, true, ink, tick))
                addState(intArrayOf(), ChoiceMark(density, radio, false, ink, tick))
            }
    }
}

/**
 * Lays its children out in a row and moves to the next row when the screen is too
 * narrow, so nothing gets cut off (Break time's 30s 45s 3m 5m on small phones).
 */
class WrapLayout(context: Context) : android.view.ViewGroup(context) {

    var gapX = 0
    var gapY = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowH = 0
        var widest = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            measureChild(child, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), heightMeasureSpec)
            val w = child.measuredWidth
            if (x > 0 && x + w > maxW) {
                x = 0
                y += rowH + gapY
                rowH = 0
            }
            x += w + gapX
            rowH = max(rowH, child.measuredHeight)
            widest = max(widest, x - gapX)
        }
        val h = y + rowH + paddingTop + paddingBottom
        val wMode = MeasureSpec.getMode(widthMeasureSpec)
        val outW = if (wMode == MeasureSpec.EXACTLY) MeasureSpec.getSize(widthMeasureSpec) else widest + paddingLeft + paddingRight
        setMeasuredDimension(outW, resolveSize(h, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowH = 0
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue
            val w = child.measuredWidth
            if (x > 0 && x + w > maxW) {
                x = 0
                y += rowH + gapY
                rowH = 0
            }
            child.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + w, paddingTop + y + child.measuredHeight)
            x += w + gapX
            rowH = max(rowH, child.measuredHeight)
        }
    }
}

/**
 * The page background: the theme colour with a faint grid of small dots, like a
 * dotted notebook, so The Dot's pages don't look like the phone's own settings.
 */
class DotGridDrawable(private val bg: Int, dotColor: Int, private val density: Float) :
    android.graphics.drawable.Drawable() {

    // One 16dp tile with a dot in the middle, repeated, so scrolling stays cheap.
    private val paint = Paint().apply {
        val step = (16f * density).roundToInt().coerceAtLeast(4)
        val tile = android.graphics.Bitmap.createBitmap(step, step, android.graphics.Bitmap.Config.ARGB_8888)
        val c = Canvas(tile)
        c.drawColor(bg)
        c.drawCircle(step / 2f, step / 2f, 1f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })
        shader = android.graphics.BitmapShader(tile, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    }

    override fun draw(canvas: Canvas) {
        canvas.drawRect(bounds, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.OPAQUE
}
