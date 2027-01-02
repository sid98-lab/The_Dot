package com.sidlab.thedot

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import android.widget.Toast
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
 *  - Once it covers the screen, Break time starts: black for the time you picked,
 *    with a countdown (see Ending.kt).
 *
 * Safety first: when in doubt, the dot hides. Anything that isn't the watched app
 * (home screen, lock screen, notification shade, another app) hides it, and so
 * does turning the screen off. It comes back when the watched app does, or on the
 * next scroll in it. Nobody can get stuck behind a black screen.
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
    private var realW = 0   // the whole display, navigation bar included (Harsh ending)
    private var realH = 0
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
    private var swipesThisJump = 0   // swipes since the last jump
    private var speedStart = DotLook.DEFAULT_SPEED // Dot customization: speed early on...
    private var speedEnd = DotLook.DEFAULT_SPEED   // ...and near the end

    /** Dot customization changed: a new colour, photo or opacity shows right away. */
    private val lookChanged = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in Prefs.LOOK_KEYS) dotView?.reloadLook()
    }
    private var listening = false
    private var lastSignalAt = 0L
    private var lastSwipeAt = 0L

    private var activePkg: String? = null
    private var lastTargetPkg: String? = null // the watched app the dot state belongs to
    private var leftAt = 0L                   // when you last left it (elapsedRealtime)
    private var growAnim: ValueAnimator? = null
    private var imePackages: Set<String> = emptySet()

    // Ending state.
    private var sessionEnding = Ending.SOFT // the ending chosen when this dot started
    private var blackEnding = Ending.SOFT // the ending in force for the current black screen
    private var cooldownUntil = 0L        // Cooldown ending: black until this time (elapsedRealtime)
    private var cooldownTotalMs = 0L      // how long this break is, for the filling ring
    private val ticker = Handler(Looper.getMainLooper())
    private val countdown = object : Runnable {
        override fun run() {
            if (cooldownUntil == 0L) return
            val left = cooldownUntil - SystemClock.elapsedRealtime()
            if (left <= 0L) {
                endCooldown()
                return
            }
            dotView?.countdown = Ending.clock(secondsLeft())
            ticker.postDelayed(this, 250L)
        }
    }

    // Screen off (power button, timeout): hide straight away, like leaving the app.
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_OFF) return
            leave()
            // Harsh ending: locking the phone is the way out, so the next visit starts fresh.
            if (sessionEnding == Ending.HARSH && cooldownUntil == 0L) lastTargetPkg = null
        }
    }
    private var receiverOn = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        density = resources.displayMetrics.density
        refreshImePackages()
        measureScreen()
        resetDot()
        if (!listening) {
            Prefs.listen(this, lookChanged)
            listening = true
        }
        if (!receiverOn) {
            val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(screenOff, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenOff, filter)
            }
            receiverOn = true
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> if (pkg in PAY_APPS) switchOffToPay() else onAppChanged(pkg, e.className?.toString())
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (pkg in Prefs.targets(this)) {
                    if (activePkg != pkg) onAppChanged(pkg)
                    onSwipeSignal()
                }
            }
        }
    }

    /**
     * Google Pay blocks payments while an Accessibility app like The Dot is on, so The Dot
     * switches itself off when Google Pay opens. Android doesn't let it switch back on by
     * itself: opening The Dot shows "Switch on The Dot".
     */
    private fun switchOffToPay() {
        leave()
        // Android may hide this message if the phone doesn't allow The Dot's notifications.
        safely {
            Toast.makeText(
                applicationContext,
                "The Dot is off so you can pay. Open The Dot to switch it back on.",
                Toast.LENGTH_LONG,
            ).show()
        }
        disableSelf()
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        shutDown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        shutDown()
        super.onDestroy()
    }

    private fun shutDown() {
        if (listening) {
            Prefs.unlisten(this, lookChanged)
            listening = false
        }
        removeOverlay()
        ticker.removeCallbacks(countdown)
        if (receiverOn) {
            safely { unregisterReceiver(screenOff) }
            receiverOn = false
        }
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
        applyDotWindowSize()
        syncView()
    }

    // ---------------------------------------------------------------- apps

    private fun onAppChanged(pkg: String, className: String? = null) {
        if (pkg in Prefs.targets(this)) {
            // Pause dot: off for 24 hours, then back by itself.
            if (AutoDot.isPaused(this)) {
                leave()
                return
            }
            if (activePkg != pkg) {
                val now = SystemClock.elapsedRealtime()
                removeOverlay()
                when {
                    // Cooldown ending still running: every watched app opens to black.
                    cooldownUntil > now -> {
                        if (pkg != lastTargetPkg) resetDot()
                        showBlack(Ending.COOLDOWN)
                    }
                    // A different watched app, or a real break since last time: start small.
                    pkg != lastTargetPkg || now - leftAt >= RESET_AWAY_MS -> resetDot()
                    // Back from a quick exit: carry on where you left off.
                    else -> restoreDot()
                }
                activePkg = pkg
                lastTargetPkg = pkg
            }
            addOverlay()
            return
        }
        // The keyboard opens over the app while you type: that's not leaving.
        if (pkg in imePackages) return
        refreshImePackages()
        if (pkg in imePackages) return
        // Our own overlay windows report themselves too. Only our real screens
        // (settings, About) count as leaving the watched app.
        if (pkg == packageName && className?.endsWith("Activity") != true) return

        // Anything else (home screen, lock screen, notification shade, a system
        // pop-up, another app) hides the dot. When in doubt, hide.
        leave()
    }

    /** Hide the dot and note the time. It keeps its size for a quick return. */
    private fun leave() {
        if (activePkg == null) return
        removeOverlay()
        activePkg = null
        leftAt = SystemClock.elapsedRealtime()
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
        swipesThisJump++
        // Dot customization can make early jumps slower or faster than later ones.
        if (swipesThisJump >= DotLook.swipesForJump(perStep, steps, speedStart, speedEnd)) {
            swipesThisJump = 0
            step()
        }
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
        // Harsh covers the whole display, navigation bar included.
        if (harshLayer()) {
            val x = cx + offsetX
            return 2f * hypot(max(x, realW - x), max(cy, realH - cy))
        }
        val farX = max(cx, screenW - cx)
        val farY = max(cy, screenH - cy)
        return 2f * hypot(farX, farY)
    }

    /** Harsh draws over the navigation bar from the start, not only when black. */
    private fun harshLayer(): Boolean = sessionEnding == Ending.HARSH

    private fun checkCovered() {
        if (!fullBlack && diameter >= coverDiameter()) goBlack()
    }

    private fun goBlack() {
        AutoDot.recordBlack(this) // Auto Dot judges each day by how often it went black
        val ending = sessionEnding
        if (ending == Ending.COOLDOWN) {
            cooldownTotalMs = Prefs.cooldownSeconds(this) * 1000L
            cooldownUntil = SystemClock.elapsedRealtime() + cooldownTotalMs
            ticker.removeCallbacks(countdown)
            ticker.post(countdown)
        }
        showBlack(ending)
    }

    /** Puts up the black screen for an ending. Touches go through, so home and back work. */
    private fun showBlack(ending: Int) {
        blackEnding = ending
        fullBlack = true
        diameter = coverDiameter() * 1.02f
        dotView?.let {
            it.countdown = currentCountdown()
            it.breakEndsAt = cooldownUntil
            it.breakTotalMs = cooldownTotalMs
            it.fullBlack = true
        }
        removeHandle() // nothing left to drag
        applyDotWindowSize()
        syncView()
    }

    /** The Cooldown ending's time is up: the dot starts small again, right where you are. */
    private fun endCooldown() {
        cooldownUntil = 0L
        ticker.removeCallbacks(countdown)
        resetDot()
        if (dotView != null) {
            applyDotWindowSize()
            addHandle()
        } else {
            lastTargetPkg = null // next visit starts fresh
        }
    }

    private fun secondsLeft(): Int {
        val left = cooldownUntil - SystemClock.elapsedRealtime()
        return ((left + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    private fun currentCountdown(): String =
        if (blackEnding == Ending.COOLDOWN && cooldownUntil > 0L) Ending.clock(secondsLeft()) else ""

    private fun resetDot() {
        growAnim?.cancel()
        growAnim = null
        sessionEnding = Prefs.ending(this)
        startDiameter = START_DP * density
        diameter = startDiameter
        // Where it starts: Dot customization (bottom right unless changed).
        val start = DotLook.startPoint(Prefs.dotPosition(this), screenW.toFloat(), screenH.toFloat(), density)
        cx = start.x
        cy = start.y
        speedStart = Prefs.speedStart(this)
        speedEnd = Prefs.speedEnd(this)
        // The slider sets swipes per jump; the jump size is set so STEPS jumps fill the screen.
        perStep = Growth.swipesPerStep(AutoDot.effectiveStop(this)) // Auto Dot's level, or the slider's
        factor = Growth.factorPerStep(startDiameter, coverDiameter())
        fullBlack = false
        swipes = 0
        steps = 0
        swipesThisJump = 0
        lastSignalAt = 0L
        lastSwipeAt = 0L
        dotView?.let {
            it.fullBlack = false
            it.pulse = 1f
            it.clearGhosts()
            it.reloadLook()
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
        v.countdown = currentCountdown()
        v.breakEndsAt = cooldownUntil
        v.breakTotalMs = cooldownTotalMs
        v.fullBlack = fullBlack
        applyDotWindowSize()
        syncView()
        if (!fullBlack) addHandle()
    }

    /**
     * The drawing layer leaves the navigation bar uncovered, except on the Harsh
     * ending's black screen, which covers the whole display.
     */
    private fun applyDotWindowSize() {
        val v = dotView ?: return
        val p = dotParams ?: return
        if (harshLayer() || (fullBlack && blackEnding == Ending.HARSH)) {
            p.x = 0
            p.width = realW
            p.height = realH
        } else {
            p.x = offsetX
            p.width = screenW
            p.height = screenH
        }
        safely { wm.updateViewLayout(v, p) }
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
            // The Harsh layer starts at the display's left edge, not after a side navigation bar.
            it.dotX = if (harshLayer() || (fullBlack && blackEnding == Ending.HARSH)) cx + offsetX else cx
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
            realW = metrics.bounds.width()
            realH = metrics.bounds.height()
            offsetX = nav.left
            screenW = metrics.bounds.width() - nav.left - nav.right
            screenH = metrics.bounds.height() - nav.bottom
        } else {
            // Older Android: the app area is the screen without the navigation bar.
            val app = DisplayMetrics()
            val real = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getMetrics(app)
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(real)
            realW = real.widthPixels
            realH = real.heightPixels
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

        // Opening one of these switches The Dot off: Google Pay in India.
        val PAY_APPS = setOf("com.google.android.apps.nbu.paisa.user")

    }
}
