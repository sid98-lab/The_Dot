package com.sidlab.thedot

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
import android.view.WindowInsets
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
 *  - Every few swipes it jumps bigger. The Intensity slider (Gentle to Harsh)
 *    sets how many: every 32, 28, 24 ... down to 4 swipes. After Growth.STEPS jumps it
 *    covers the screen. Each jump is bigger than the last, so it creeps at first,
 *    then takes over.
 *  - Drag it anywhere. It leaves a grey ghost trail and bounces when you let go.
 *  - Leave the app and the dot hides, but remembers its size. Come back within
 *    RESET_AWAY_MS and it's exactly as before (still black, if it was). Only a
 *    real break, away from the app for RESET_AWAY_MS or more, starts it fresh.
 *    So brushing the gesture bar or peeking at another app doesn't reset it.
 */
class DotService : AccessibilityService() {

    private lateinit var wm: WindowManager

    // Full-screen layer that draws the dot. Touches pass straight through it.
    private var dotView: DotView? = null
    private var dotParams: WindowManager.LayoutParams? = null

    // Small invisible window on top of the dot that catches drags.
    private var handle: View? = null
    private var handleParams: WindowManager.LayoutParams? = null

    // The area the dot may cover: the whole screen except the navigation bar, so
    // Back / Home / Recents buttons (or the gesture bar) always stay visible.
    private var screenW = 0
    private var screenH = 0
    private var offsetX = 0 // navigation bar on the left (some phones in landscape)
    private var density = 1f

    // Dot state, in screen pixels.
    private var cx = 0f
    private var cy = 0f
    private var diameter = 0f        // what is drawn right now
    private var startDiameter = 0f
    private var factor = 1.5f        // how much bigger each jump makes the dot
    private var perStep = 16         // swipes per jump, from the Intensity slider
    private var fullBlack = false

    // Swipe counting.
    private var swipes = 0
    private var steps = 0
    private var lastSignalAt = 0L
    private var lastSwipeAt = 0L

    private var activePkg: String? = null
    private var lastTargetPkg: String? = null // the watched app the dot state belongs to
    private var leftAt = 0L                   // when you last left it (elapsedRealtime)
    private var growAnim: ValueAnimator? = null
    private var imePackages: Set<String> = emptySet()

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
        val oldX = offsetX
        measureScreen()
        if (oldW == screenW && oldH == screenH && oldX == offsetX) return
        cx = cx.coerceIn(0f, screenW.toFloat())
        cy = cy.coerceIn(0f, screenH.toFloat())
        val v = dotView
        val p = dotParams
        if (v != null && p != null) {
            p.x = offsetX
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
                // A different watched app, or a real break since last time: start small.
                // Otherwise you're back from a quick exit: carry on where you left off.
                val now = SystemClock.elapsedRealtime()
                val fresh = pkg != lastTargetPkg || now - leftAt >= RESET_AWAY_MS
                removeOverlay()
                if (fresh) resetDot() else restoreDot()
                activePkg = pkg
                lastTargetPkg = pkg
            }
            addOverlay()
            return
        }
        // Keyboard, notification shade and our own windows don't count as leaving.
        if (isPassThrough(pkg)) return

        // Anything else means you left the app: hide the dot, but keep its size and
        // note the time. The reset happens only if you stay away long enough.
        if (activePkg != null) {
            removeOverlay()
            activePkg = null
            leftAt = SystemClock.elapsedRealtime()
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
        if (swipes % perStep == 0) step()
    }

    /** One jump bigger. The last jump always covers the whole screen. */
    private fun step() {
        steps++
        val target = if (steps >= Growth.STEPS) {
            coverDiameter() * 1.02f
        } else {
            min(startDiameter * factor.pow(steps), coverDiameter() * 1.02f)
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
        // The slider sets swipes per jump; the jump size is set so STEPS jumps fill the screen.
        perStep = Growth.swipesPerStep(Prefs.intensity(this))
        factor = Growth.factorPerStep(startDiameter, coverDiameter())
        fullBlack = false
        swipes = 0
        steps = 0
        lastSignalAt = 0L
        lastSwipeAt = 0L
        dotView?.let {
            it.fullBlack = false
            it.pulse = 1f
            it.clearGhosts()
        }
        syncView()
    }

    /** Back from a quick exit: same spot, same size, same black screen if it was black. */
    private fun restoreDot() {
        growAnim?.cancel()
        growAnim = null
        diameter = when {
            fullBlack || steps >= Growth.STEPS -> coverDiameter() * 1.02f
            steps == 0 -> startDiameter
            else -> min(startDiameter * factor.pow(steps), coverDiameter() * 1.02f)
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
            // Reach all the way to the top edge: over the status bar and around the
            // camera cutout. (The navigation bar is left out by the window's size.)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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
        p.x = offsetX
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
        p.x = offsetX + left.toInt()
        p.y = top.toInt()
        p.width = max(1, (right - left).toInt())
        p.height = max(1, (bottom - top).toInt())
        safely { wm.updateViewLayout(h, p) }
    }

    private fun measureScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.maximumWindowMetrics
            val nav = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            offsetX = nav.left
            screenW = metrics.bounds.width() - nav.left - nav.right
            screenH = metrics.bounds.height() - nav.bottom
        } else {
            // Older Android: the app area is the screen without the navigation bar.
            val app = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getMetrics(app)
            offsetX = 0
            screenW = app.widthPixels
            screenH = app.heightPixels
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
        const val START_BOTTOM_DP = 40f // above the navigation bar, beside the app's own tab bar

        // Timing that decides what counts as one swipe.
        const val SWIPE_GAP_MS = 350L
        const val LONG_SCROLL_MS = 700L

        const val GROW_ANIM_MS = 320L
        const val DROP_ANIM_MS = 260L
        const val GHOST_EVERY_MS = 35L
        const val HANDLE_MIN_HALF_DP = 24f

        // How long you must stay out of the app before the dot starts fresh.
        const val RESET_AWAY_MS = 30_000L

        // System windows that pop up over an app without you leaving it.
        val PASS_THROUGH = setOf(
            "android",
            "com.android.systemui",
            "com.samsung.android.app.cocktailbarservice", // Samsung Edge panel
        )
    }
}
