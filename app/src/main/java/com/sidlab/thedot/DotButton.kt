package com.sidlab.thedot

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.TextView
import kotlin.math.hypot

/**
 * The Dot's button. Outlined at rest. When pressed, a white dot grows out of the
 * bottom-right corner (where the real dot starts on screen) and fills the button,
 * turning the label black. The action runs once the fill completes, then the
 * button empties again.
 *
 * It can carry an icon beside its label (pause, play, an arrow...), so it reads as
 * something to tap rather than a box of information. Label and icon stay centred
 * together, and the icon inverts with the label as the dot fills.
 */
class DotButton(context: Context) : TextView(context) {

    private var onTap: (() -> Unit)? = null
    private var clickPending = false

    /** 0 = empty, 1 = completely filled. */
    private var progress = 0f
        set(value) { field = value; invalidate() }

    private var animator: ValueAnimator? = null

    /** The dot's colour (the text colour of the theme). */
    var fillColor: Int
        get() = fillPaint.color
        set(value) { fillPaint.color = value; invalidate() }

    /** The label's colour where the dot has covered it (the background colour). */
    var inkColor: Int = Color.BLACK
    /** Corner radius of the outline, in px; the press fill keeps inside it. */
    var cornerRadius: Float = 0f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val circle = Path()

    private var icon: android.graphics.drawable.Drawable? = null
    private var iconAtEnd = false
    private var basePadLeft = -1
    private var basePadRight = -1
    private val iconSize get() = (18f * resources.displayMetrics.density).toInt()
    private val iconGap get() = (8f * resources.displayMetrics.density).toInt()

    /** Puts an icon before the label, or after it with [atEnd] (an arrow for "next"). Null removes it. */
    fun setIcon(res: Int?, atEnd: Boolean = false) {
        if (basePadLeft < 0) {
            basePadLeft = paddingLeft
            basePadRight = paddingRight
        }
        icon = res?.let { context.getDrawable(it)?.mutate() }
        iconAtEnd = atEnd
        // Make room on one side; the label shifts by half, so icon + label sit centred.
        val room = if (icon != null) iconSize + iconGap else 0
        setPadding(
            basePadLeft + if (!atEnd) room else 0,
            paddingTop,
            basePadRight + if (atEnd) room else 0,
            paddingBottom,
        )
        invalidate()
    }

    private fun drawIcon(canvas: Canvas, tint: Int) {
        val d = icon ?: return
        val textLayout = layout ?: return
        val left = compoundPaddingLeft + textLayout.getLineLeft(0) - scrollX
        val right = compoundPaddingLeft + textLayout.getLineRight(0) - scrollX
        val x = if (iconAtEnd) right + iconGap else left - iconGap - iconSize
        val y = (height - iconSize) / 2f
        d.setTint(tint)
        d.setBounds(x.toInt(), y.toInt(), x.toInt() + iconSize, y.toInt() + iconSize)
        d.draw(canvas)
    }

    init {
        isClickable = true
        isFocusable = true
        super.setOnClickListener { handleClick() }
    }

    /** What the button does. It runs after the fill animation finishes. */
    fun onTap(action: () -> Unit) {
        onTap = action
    }

    override fun setOnClickListener(l: View.OnClickListener?) {
        onTap = l?.let { listener -> { listener.onClick(this) } }
    }

    // ---------------------------------------------------------------- behaviour

    private fun handleClick() {
        if (clickPending) return
        clickPending = true
        animateTo(1f, GROW_MS) {
            onTap?.invoke()
            clickPending = false
            // Empty again after a beat: behind a dialog, or by the time you come back.
            postDelayed({ if (!clickPending && !isPressed) animateTo(0f, EMPTY_MS) }, HOLD_MS)
        }
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        if (isPressed) {
            if (!clickPending) animateTo(1f, GROW_MS)
        } else {
            // A tap's click is queued before its "unpressed" update, so wait one step
            // and only shrink back if the finger slid off instead of tapping.
            post { if (!clickPending && !isPressed) animateTo(0f, EMPTY_MS) }
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != View.VISIBLE && !clickPending) {
            animator?.cancel()
            progress = 0f
        }
    }

    private fun animateTo(target: Float, fullDurationMs: Long, then: (() -> Unit)? = null) {
        animator?.removeAllListeners()
        animator?.cancel()
        val distance = kotlin.math.abs(target - progress)
        if (distance < 0.001f) {
            progress = target
            then?.invoke()
            return
        }
        animator = ValueAnimator.ofFloat(progress, target).apply {
            duration = (fullDurationMs * distance).toLong().coerceAtLeast(1L)
            interpolator = EASE
            addUpdateListener { progress = it.animatedValue as Float }
            if (then != null) {
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) { then() }
                })
            }
            start()
        }
    }

    // ---------------------------------------------------------------- drawing

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas) // outline + white label
        drawIcon(canvas, currentTextColor)
        if (progress <= 0f) return

        val w = width.toFloat()
        val h = height.toFloat()
        val radius = hypot(w, h) * progress

        val save = canvas.save()
        // Stay inside the rounded outline.
        val corner = cornerRadius
        if (corner > 0f) {
            circle.reset()
            circle.addRoundRect(0f, 0f, w, h, corner, corner, Path.Direction.CW)
            canvas.clipPath(circle)
        } else {
            canvas.clipRect(0f, 0f, w, h)
        }
        circle.reset()
        circle.addCircle(w, h, radius, Path.Direction.CW)
        canvas.clipPath(circle)
        canvas.drawPaint(fillPaint)
        drawIcon(canvas, inkColor)

        // The same label again, in the background colour, only where the dot has reached.
        val textLayout = layout
        if (textLayout != null) {
            val p = paint
            val white = p.color
            p.color = inkColor
            val boxTop = extendedPaddingTop
            val boxH = h - boxTop - extendedPaddingBottom
            val dy = if ((gravity and Gravity.VERTICAL_GRAVITY_MASK) == Gravity.CENTER_VERTICAL) {
                ((boxH - textLayout.height) / 2f).coerceAtLeast(0f)
            } else {
                0f
            }
            canvas.translate(compoundPaddingLeft.toFloat() - scrollX, boxTop + dy)
            textLayout.draw(canvas)
            p.color = white
        }
        canvas.restoreToCount(save)
    }

    companion object {
        const val GROW_MS = 380L
        const val EMPTY_MS = 260L
        const val HOLD_MS = 350L

        /** Fast at first, then settles gently (Material's standard easing). */
        private val EASE = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    }
}
