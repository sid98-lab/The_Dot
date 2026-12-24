package com.sidlab.thedot

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.abs

/**
 * The body of a bottom sheet that you can pull down to close.
 *
 * Drag down from the handle, or from anywhere once the content is scrolled to the
 * top, and the sheet follows your finger. Let go past a quarter of its height, or
 * flick down, and it slides away; otherwise it springs back.
 */
@SuppressLint("ViewConstructor")
class SheetFrame(context: Context) : LinearLayout(context) {

    /** The sheet's scrolling content, if it scrolls. Pulling down only closes once it's at the top. */
    var scroll: ScrollView? = null

    /** Called with how far the sheet is pulled, 0 (open) to 1 (gone). */
    var onPull: ((Float) -> Unit)? = null

    /** Called once the sheet has slid off the bottom. */
    var onClosed: (() -> Unit)? = null

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private val flingSpeed = 1000f * resources.displayMetrics.density // px per second
    private val ease = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    private var downX = 0f
    private var downY = 0f
    private var startY = 0f
    private var dragging = false
    private var velocity: VelocityTracker? = null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                dragging = false
                track(ev, reset = true)
            }
            MotionEvent.ACTION_MOVE -> {
                track(ev)
                val dy = ev.rawY - downY
                val dx = ev.rawX - downX
                val atTop = scroll?.canScrollVertically(-1) != true
                if (dy > slop && dy > abs(dx) && atTop) {
                    startDrag(ev)
                    return true
                }
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            // A touch on the handle or an empty part of the sheet lands here.
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                dragging = false
                track(ev, reset = true)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                track(ev)
                if (!dragging && ev.rawY - downY > slop) startDrag(ev)
                if (dragging) {
                    animate().cancel()
                    translationY = (ev.rawY - startY).coerceAtLeast(0f)
                    onPull?.invoke(pulled())
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                track(ev)
                if (dragging) {
                    velocity?.computeCurrentVelocity(1000)
                    val speed = velocity?.yVelocity ?: 0f
                    val close = ev.actionMasked == MotionEvent.ACTION_UP &&
                        (speed > flingSpeed || (translationY > height * 0.25f && speed > -flingSpeed))
                    if (close) slideAway() else springBack()
                }
                dragging = false
                velocity?.recycle()
                velocity = null
                return true
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun startDrag(ev: MotionEvent) {
        dragging = true
        startY = ev.rawY - translationY
        parent?.requestDisallowInterceptTouchEvent(true)
    }

    private fun pulled(): Float = if (height == 0) 0f else (translationY / height).coerceIn(0f, 1f)

    /** Velocity in screen coordinates, so it isn't thrown off by the sheet moving. */
    private fun track(ev: MotionEvent, reset: Boolean = false) {
        if (reset || velocity == null) {
            velocity?.recycle()
            velocity = VelocityTracker.obtain()
        }
        val copy = MotionEvent.obtain(ev)
        copy.setLocation(ev.rawX, ev.rawY)
        velocity?.addMovement(copy)
        copy.recycle()
    }

    private fun slideAway() {
        animate().translationY(height.toFloat()).setDuration(200L).setInterpolator(ease)
            .setUpdateListener { onPull?.invoke(pulled()) }
            .withEndAction { onClosed?.invoke() }
            .start()
    }

    private fun springBack() {
        animate().translationY(0f).setDuration(220L).setInterpolator(ease)
            .setUpdateListener { onPull?.invoke(pulled()) }
            .start()
    }
}
