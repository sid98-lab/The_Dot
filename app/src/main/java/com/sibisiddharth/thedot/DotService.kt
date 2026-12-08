package com.sibisiddharth.thedot

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The heart of The Dot.
 *
 * Android tells this service which app just came to the front and when something
 * scrolled, and the dot's own window notices when a finger lands on the screen.
 * It never reads what is on screen. There is no timer: only swipes make it grow.
 *
 *  - Open a watched app (Instagram by default): a 12dp black dot appears near the
 *    bottom-right corner, where your Figma screen 1 puts it.
 *  - Every N swipes (the "Grow every" setting: 1, 2, 4 or 8) the dot takes one
 *    step bigger. After STEPS steps it covers the screen and everything goes black.
 *    Each step is bigger than the last, so it creeps at first, then takes over.
 *  - Drag it anywhere. It leaves a grey ghost trail and bounces when you let go.
 *  - Leave the app (home, recents, another app) and everything resets.
 */
class DotService : AccessibilityService() {

    private lateinit var wm: WindowManager

    // Full-screen layer that draws the dot. Touches pass straight through it.
    private var dotView: DotView? = null
    private var dotParams: WindowManager.LayoutParams? = null

    // Small invisible window on top of the dot that catches drags.
    private var handle: View? = null
    private var handleParams: WindowManager.LayoutParams? = null

    private var screenW = 0
    private var screenH = 0
    private var density = 1f

    // Dot state, in screen pixels.
    private var cx = 0f
    private var cy = 0f
    private var diameter = 0f        // what is drawn right now
    private var startDiameter = 0f
    private var stepFactor = 1.5f    // how much bigger each step makes the dot
    private var fullBlack = false

    // Swipe counting.
    private var swipes = 0
    private var steps = 0
    private var lastSignalAt = 0L
    private var lastSwipeAt = 0L

    private var activePkg: String? = null
    private var growAnim: ValueAnimator? = null
    private var imePackages: Set<String> = emptySet()

    // What the dot noticed in this visit. Shown in The Dot app to help find problems.
    private var sessionScrolls = 0
    private var sessionTouches = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        density = resources.displayMetrics.density
        refreshImePackages()
        measureScreen()
        resetDot()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onAppChanged(pkg)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (pkg in Prefs.targets(this)) {
                    if (activePkg != pkg) onAppChanged(pkg)
                    sessionScrolls++
                    onSwipeSignal()
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        removeOverlay()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::wm.isInitialized) return
        val oldW = screenW
        val oldH = screenH
        measureScreen()
        if (oldW == screenW && oldH == screenH) return
        cx = cx.coerceIn(0f, screenW.toFloat())
        cy = cy.coerceIn(0f, screenH.toFloat())
        val v = dotView
        val p = dotParams
        if (v != null && p != null) {
            p.width = screenW
            p.height = screenH
            safely { wm.updateViewLayout(v, p) }
        }
        syncView()
    }

    // ---------------------------------------------------------------- apps

    private fun onAppChanged(pkg: String) {
        if (pkg in Prefs.targets(this)) {
            if (activePkg != pkg) {
                // Coming in fresh (or switching between two watched apps): start small.
                removeOverlay()
                resetDot()
                activePkg = pkg
            }
            addOverlay()
            return
        }
        // Keyboard, notification shade and our own windows don't count as leaving.
        if (isPassThrough(pkg)) return

        // Anything else means you left the app: the dot is gone and starts over next time.
        if (activePkg != null) {
            removeOverlay() // saves the visit summary, so it still needs activePkg
            activePkg = null
            resetDot()
        }
    }

    private fun isPassThrough(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg in PASS_THROUGH) return true
        if (pkg in imePackages) return true
        refreshImePackages()
        return pkg in imePackages
    }

    private fun refreshImePackages() {
        val imm = getSystemService(InputMethodManager::class.java)
        imePackages = imm?.enabledInputMethodList?.map { it.packageName }?.toSet() ?: emptySet()
    }

    // ---------------------------------------------------------------- growth

    /**
     * Called for every hint that you're swiping: a scroll the app reports, or a
     * finger touching the screen anywhere outside the dot.
     */
    private fun onSwipeSignal() {
        if (fullBlack || dotView == null) return
        val now = SystemClock.uptimeMillis()
        // A pause between signals means a new swipe. A touch and the scroll it
        // causes arrive close together, so they count once. A long, unbroken
        // fling counts as another swipe every LONG_SCROLL_MS.
        val newSwipe = now - lastSignalAt > SWIPE_GAP_MS || now - lastSwipeAt > LONG_SCROLL_MS
        lastSignalAt = now
        if (!newSwipe) return
        lastSwipeAt = now

        swipes++
        if (swipes % Prefs.growEvery(this) == 0) step()
    }

    /** One step bigger. The last step always covers the whole screen. */
    private fun step() {
        steps++
        val target = if (steps >= STEPS) {
            coverDiameter() * 1.02f
        } else {
            min(startDiameter * stepFactor.pow(steps), coverDiameter() * 1.02f)
        }
        animateTo(target)
    }

    private fun animateTo(target: Float) {
        growAnim?.cancel()
        growAnim = ValueAnimator.ofFloat(diameter, target).apply {
            duration = GROW_ANIM_MS
            interpolator = OvershootInterpolator(1.4f) // a small "gulp"
            addUpdateListener { a ->
                diameter = a.animatedValue as Float
                syncView()
                if (a.animatedFraction >= 1f) checkCovered()
            }
            start()
        }
    }

    /** The size the dot needs to cover every corner of the screen from where it is. */
    private fun coverDiameter(): Float {
        val farX = max(cx, screenW - cx)
        val farY = max(cy, screenH - cy)
        return 2f * hypot(farX, farY)
    }

    private fun checkCovered() {
        if (!fullBlack && diameter >= coverDiameter()) goBlack()
    }

    private fun goBlack() {
        fullBlack = true
        dotView?.fullBlack = true
        // Nothing left to drag. Touches go through, so home and back still work.
        removeHandle()
    }

    private fun resetDot() {
        growAnim?.cancel()
        growAnim = null
        startDiameter = START_DP * density
        diameter = startDiameter
        cx = screenW - START_RIGHT_DP * density
        cy = screenH - START_BOTTOM_DP * density
        // Pick the step size so that STEPS steps from the start spot fill the screen.
        val cover = coverDiameter()
        stepFactor = if (cover > startDiameter) {
            (cover / startDiameter).toDouble().pow(1.0 / STEPS).toFloat()
        } else {
            1.5f
        }
        fullBlack = false
        swipes = 0
        steps = 0
        lastSignalAt = 0L
        lastSwipeAt = 0L
        sessionScrolls = 0
        sessionTouches = 0
        dotView?.let {
            it.fullBlack = false
            it.pulse = 1f
            it.clearGhosts()
        }
        syncView()
    }

    // ---------------------------------------------------------------- windows

    private fun overlayParams(width: Int, height: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        flags = if (touchable) {
            // NOT_TOUCH_MODAL lets touches outside the dot reach the app below.
            // WATCH_OUTSIDE_TOUCH still tells us each time a finger lands there,
            // without seeing where or what it touched.
            flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        } else {
            flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun addOverlay() {
        if (dotView != null) return
        measureScreen()
        val v = DotView(this)
        val p = overlayParams(screenW, screenH, touchable = false)
        if (!safely { wm.addView(v, p) }) return
        dotView = v
        dotParams = p
        v.fullBlack = fullBlack
        syncView()
        if (!fullBlack) addHandle()
    }

    private fun addHandle() {
        if (handle != null) return
        val h = View(this)
        h.setOnTouchListener(DragListener())
        val p = overlayParams(1, 1, touchable = true)
        if (!safely { wm.addView(h, p) }) return
        handle = h
        handleParams = p
        layoutHandle()
    }

    private fun removeHandle() {
        handle?.let { h -> safely { wm.removeViewImmediate(h) } }
        handle = null
        handleParams = null
    }

    private fun removeOverlay() {
        if (dotView != null) saveStats()
        growAnim?.cancel()
        growAnim = null
        removeHandle()
        dotView?.let { v -> safely { wm.removeViewImmediate(v) } }
        dotView = null
        dotParams = null
    }

    /** Pushes the current dot position and size to the screen. */
    private fun syncView() {
        dotView?.let {
            it.dotX = cx
            it.dotY = cy
            it.radius = diameter / 2f
            it.invalidate()
        }
        layoutHandle()
    }

    /**
     * The drag handle is the square that fits inside the dot (never smaller than a
     * 48dp touch target), trimmed to the screen. Keeping it inside the circle means
     * the parts of the app you can still see stay usable.
     */
    private fun layoutHandle() {
        val h = handle ?: return
        val p = handleParams ?: return
        val half = max(diameter / 2f / sqrt(2f), HANDLE_MIN_HALF_DP * density)
        val left = max(0f, cx - half)
        val top = max(0f, cy - half)
        val right = min(screenW.toFloat(), cx + half)
        val bottom = min(screenH.toFloat(), cy + half)
        p.x = left.toInt()
        p.y = top.toInt()
        p.width = max(1, (right - left).toInt())
        p.height = max(1, (bottom - top).toInt())
        safely { wm.updateViewLayout(h, p) }
    }

    private fun measureScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            screenW = bounds.width()
            screenH = bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels
            screenH = dm.heightPixels
        }
    }

    // ---------------------------------------------------------------- drag & drop

    private inner class DragListener : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startCx = 0f
        private var startCy = 0f
        private var lastGhostAt = 0L

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> {
                    // A finger landed somewhere else on the screen: you're using the app.
                    sessionTouches++
                    onSwipeSignal()
                }
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startCx = cx
                    startCy = cy
                }
                MotionEvent.ACTION_MOVE -> {
                    val now = SystemClock.uptimeMillis()
                    if (now - lastGhostAt > GHOST_EVERY_MS) {
                        dotView?.addGhost() // left behind at the old position
                        lastGhostAt = now
                    }
                    cx = (startCx + ev.rawX - downX).coerceIn(0f, screenW.toFloat())
                    cy = (startCy + ev.rawY - downY).coerceIn(0f, screenH.toFloat())
                    syncView()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dropBounce()
                    checkCovered()
                }
            }
            return true
        }
    }

    /** The "drop" in Dot & Drop: a quick bounce when you let go. */
    private fun dropBounce() {
        val v = dotView ?: return
        ValueAnimator.ofFloat(1f, 1.18f, 1f).apply {
            duration = DROP_ANIM_MS
            addUpdateListener { a -> v.pulse = a.animatedValue as Float }
            start()
        }
    }

    private fun saveStats() {
        val app = Prefs.APPS.firstOrNull { it.first == activePkg }?.second ?: (activePkg ?: "?")
        Prefs.saveLastVisit(
            this,
            "$app: $swipes swipes, $steps of $STEPS steps " +
                "($sessionScrolls scrolls, $sessionTouches touches)",
        )
    }

    private inline fun safely(block: () -> Unit): Boolean =
        try {
            block()
            true
        } catch (t: Throwable) {
            false
        }

    companion object {
        // Where and how big the dot starts (from your Figma screen 1).
        const val START_DP = 12f
        const val START_RIGHT_DP = 17f
        const val START_BOTTOM_DP = 64f

        // Size jumps from the starting dot to a black screen. With "Grow every"
        // set to 1, 2, 4 or 8 swipes, that's 12, 24, 48 or 96 swipes.
        const val STEPS = 12

        // Timing that decides what counts as one swipe.
        const val SWIPE_GAP_MS = 350L
        const val LONG_SCROLL_MS = 700L

        const val GROW_ANIM_MS = 320L
        const val DROP_ANIM_MS = 260L
        const val GHOST_EVERY_MS = 35L
        const val HANDLE_MIN_HALF_DP = 24f

        // System windows that pop up over an app without you leaving it.
        val PASS_THROUGH = setOf(
            "android",
            "com.android.systemui",
            "com.samsung.android.app.cocktailbarservice", // Samsung Edge panel
        )
    }
}
