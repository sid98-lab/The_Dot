package com.sidlab.thedot

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The Dot in Lite mode: the same dot, without Accessibility, so UPI and bank apps
 * don't object to it.
 *
 *  - Which app is in front: read from Usage access, checked every POLL_MS while
 *    the screen is on (so the dot appears and hides up to about half a second late).
 *  - Growth: every touch on the screen outside the dot counts as a swipe. Lite
 *    mode can't see scrolling itself.
 *  - The dot is an ordinary "display over other apps" window. Android keeps those
 *    below the status bar and navigation bar, so Harsh can't cover the navigation
 *    buttons here, and the square around the dot can't be tapped through.
 *  - Everything else matches the full version: Friction, Endings, Auto Dot, Pause,
 *    dragging with the ghost trail, the 30-second reset and the calm black screen.
 *
 * It runs as a foreground service, so Android shows a small "The Dot is on"
 * notification while Lite mode is on.
 */
class LiteService : Service() {

    private lateinit var wm: WindowManager
    private var usm: UsageStatsManager? = null
    private val main = Handler(Looper.getMainLooper())

    // The dot's window. Small (just around the dot) most of the time; the whole
    // app area while you drag it or once the screen is black.
    private var dotView: DotView? = null
    private var dotParams: WindowManager.LayoutParams? = null
    private var expanded = false
    private var dragging = false
    private var lastLayout = IntArray(4)

    // The app area: the screen without the navigation bar.
    private var screenW = 0
    private var screenH = 0
    private var offsetX = 0
    private var density = 1f

    // Dot state, in app-area pixels.
    private var cx = 0f
    private var cy = 0f
    private var diameter = 0f
    private var startDiameter = 0f
    private var factor = 1.5f
    private var perStep = 16
    private var fullBlack = false

    private var swipes = 0
    private var steps = 0
    private var lastSignalAt = 0L
    private var lastSwipeAt = 0L

    private var activePkg: String? = null
    private var lastTargetPkg: String? = null
    private var leftAt = 0L
    private var growAnim: ValueAnimator? = null

    private var sessionEnding = Ending.SOFT
    private var blackEnding = Ending.SOFT
    private var cooldownUntil = 0L
    private val countdown = object : Runnable {
        override fun run() {
            if (cooldownUntil == 0L) return
            val left = cooldownUntil - SystemClock.elapsedRealtime()
            if (left <= 0L) {
                endCooldown()
                return
            }
            dotView?.note = Ending.note(Ending.COOLDOWN, secondsLeft())
            main.postDelayed(this, 250L)
        }
    }

    // ---------------------------------------------------------------- watching the front app

    private var polling = false
    private val pollTask = object : Runnable {
        override fun run() {
            if (!polling) return
            poll()
            if (polling) main.postDelayed(this, POLL_MS)
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    stopPolling()
                    leave()
                    // Harsh ending: locking the phone is the way out, so the next visit starts fresh.
                    if (sessionEnding == Ending.HARSH && cooldownUntil == 0L) {
                        lastTargetPkg = null
                        resetDot()
                    }
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> startPolling()
            }
        }
    }
    private var receiverOn = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        usm = getSystemService(UsageStatsManager::class.java)
        density = resources.displayMetrics.density
        measureScreen()
        resetDot()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        receiverOn = true
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Android needs the notification up within a few seconds of starting.
        val started = try {
            startForeground(NOTIFICATION_ID, buildNotification())
            true
        } catch (e: Exception) {
            false
        }
        if (!started || !Prefs.isLite(this) || !Prefs.liteOn(this) || !Lite.ready(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        val power = getSystemService(PowerManager::class.java)
        if (power == null || power.isInteractive) startPolling()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        stopPolling()
        removeOverlay()
        main.removeCallbacksAndMessages(null)
        if (receiverOn) {
            safely { unregisterReceiver(screenReceiver) }
            receiverOn = false
        }
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val oldW = screenW
        val oldH = screenH
        val oldX = offsetX
        measureScreen()
        if (oldW == screenW && oldH == screenH && oldX == offsetX) return
        cx = cx.coerceIn(0f, screenW.toFloat())
        cy = cy.coerceIn(0f, screenH.toFloat())
        layoutWindow(force = true)
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        main.post(pollTask)
    }

    private fun stopPolling() {
        polling = false
        main.removeCallbacks(pollTask)
    }

    /** Which app is in front: the most recent one Android says came to the front. */
    private fun poll() {
        if (!Prefs.isLite(this) || !Prefs.liteOn(this)) {
            stopSelf()
            return
        }
        if (!Lite.canDraw(this)) {
            leave() // "Display over other apps" was switched off
            return
        }
        // Never show on the lock screen. Unlocking brings the app back to the front,
        // which Android reports as a fresh event.
        if (getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true) {
            leave()
            return
        }
        val now = System.currentTimeMillis()
        val events = try {
            usm?.queryEvents(now - LOOKBACK_MS, now)
        } catch (e: Exception) {
            null
        } ?: return
        var latest: String? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == EVENT_RESUMED) latest = event.packageName
        }
        if (latest != null) frontPkg = latest
        frontPkg?.let { onAppChanged(it) }
    }

    private var frontPkg: String? = null

    // ---------------------------------------------------------------- apps

    private fun onAppChanged(pkg: String) {
        if (pkg in Prefs.targets(this)) {
            if (AutoDot.isPaused(this)) {
                leave()
                return
            }
            if (activePkg != pkg) {
                val now = SystemClock.elapsedRealtime()
                removeOverlay()
                when {
                    cooldownUntil > now -> {
                        if (pkg != lastTargetPkg) resetDot()
                        showBlack(Ending.COOLDOWN)
                    }
                    // Harsh in Lite mode can't hide the navigation buttons, so its black
                    // screen follows you into every watched app until you lock the phone.
                    fullBlack && blackEnding == Ending.HARSH -> restoreDot()
                    pkg != lastTargetPkg || now - leftAt >= DotService.RESET_AWAY_MS -> resetDot()
                    else -> restoreDot()
                }
                activePkg = pkg
                lastTargetPkg = pkg
            }
            addOverlay()
            return
        }
        // Home screen, another app, this app's own settings: hide.
        leave()
    }

    private fun leave() {
        if (activePkg == null) return
        removeOverlay()
        activePkg = null
        leftAt = SystemClock.elapsedRealtime()
    }

    // ---------------------------------------------------------------- growth (same as DotService)

    private fun onSwipeSignal() {
        if (fullBlack || dotView == null) return
        val now = SystemClock.uptimeMillis()
        val newSwipe = now - lastSignalAt > DotService.SWIPE_GAP_MS || now - lastSwipeAt > DotService.LONG_SCROLL_MS
        lastSignalAt = now
        if (!newSwipe) return
        lastSwipeAt = now
        swipes++
        if (swipes % perStep == 0) step()
    }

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
            duration = DotService.GROW_ANIM_MS
            interpolator = OvershootInterpolator(1.4f)
            addUpdateListener { a ->
                diameter = a.animatedValue as Float
                layoutWindow()
                if (a.animatedFraction >= 1f) checkCovered()
            }
            start()
        }
    }

    private fun coverDiameter(): Float {
        val farX = max(cx, screenW - cx)
        val farY = max(cy, screenH - cy)
        return 2f * hypot(farX, farY)
    }

    private fun checkCovered() {
        if (!fullBlack && diameter >= coverDiameter()) goBlack()
    }

    private fun goBlack() {
        AutoDot.recordBlack(this)
        val ending = sessionEnding
        if (ending == Ending.COOLDOWN) {
            cooldownUntil = SystemClock.elapsedRealtime() + Prefs.cooldownSeconds(this) * 1000L
            main.removeCallbacks(countdown)
            main.post(countdown)
        }
        showBlack(ending)
    }

    private fun showBlack(ending: Int) {
        blackEnding = ending
        fullBlack = true
        dragging = false
        diameter = coverDiameter() * 1.02f
        dotView?.let {
            it.note = currentNote()
            it.fullBlack = true
            it.clearGhosts()
        }
        layoutWindow(force = true)
    }

    private fun endCooldown() {
        cooldownUntil = 0L
        main.removeCallbacks(countdown)
        resetDot()
        if (dotView == null) lastTargetPkg = null
        layoutWindow(force = true)
    }

    private fun secondsLeft(): Int {
        val left = cooldownUntil - SystemClock.elapsedRealtime()
        return ((left + 999L) / 1000L).toInt().coerceAtLeast(0)
    }

    private fun currentNote(): String =
        if (blackEnding == Ending.COOLDOWN) Ending.note(Ending.COOLDOWN, secondsLeft())
        else Ending.note(blackEnding)

    private fun resetDot() {
        growAnim?.cancel()
        growAnim = null
        sessionEnding = Prefs.ending(this)
        startDiameter = DotService.START_DP * density
        diameter = startDiameter
        cx = screenW - DotService.START_RIGHT_DP * density
        cy = screenH - DotService.START_BOTTOM_DP * density
        perStep = Growth.swipesPerStep(AutoDot.effectiveStop(this))
        factor = Growth.factorPerStep(startDiameter, coverDiameter())
        fullBlack = false
        expanded = false
        dragging = false
        swipes = 0
        steps = 0
        lastSignalAt = 0L
        lastSwipeAt = 0L
        dotView?.let {
            it.fullBlack = false
            it.pulse = 1f
            it.clearGhosts()
        }
        layoutWindow(force = true)
    }

    private fun restoreDot() {
        growAnim?.cancel()
        growAnim = null
        expanded = false
        dragging = false
        diameter = when {
            fullBlack || steps >= Growth.STEPS -> coverDiameter() * 1.02f
            steps == 0 -> startDiameter
            else -> min(startDiameter * factor.pow(steps), coverDiameter() * 1.02f)
        }
        layoutWindow(force = true)
    }

    // ---------------------------------------------------------------- the window

    private fun overlayParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or      // touches outside go to the app
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or  // ...and tell us one happened
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private fun addOverlay() {
        if (dotView != null) return
        measureScreen()
        val v = DotView(this)
        v.setOnTouchListener(TouchListener())
        val p = overlayParams()
        if (!safely { wm.addView(v, p) }) return
        dotView = v
        dotParams = p
        v.note = currentNote()
        v.fullBlack = fullBlack
        layoutWindow(force = true)
    }

    private fun removeOverlay() {
        growAnim?.cancel()
        growAnim = null
        dragging = false
        expanded = false
        main.removeCallbacks(shrink)
        dotView?.let { v -> safely { wm.removeViewImmediate(v) } }
        dotView = null
        dotParams = null
    }

    /**
     * Sizes the window to the dot (plus room for its bounce), trimmed to the screen,
     * or to the whole app area while dragging or black. Ordinary overlay windows
     * block taps wherever they are, so keeping it small keeps the app usable.
     */
    private fun layoutWindow(force: Boolean = false) {
        val v = dotView ?: return
        val p = dotParams ?: return
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        if (expanded || fullBlack) {
            left = 0
            top = 0
            right = screenW
            bottom = screenH
        } else {
            val r = max(diameter / 2f * 1.2f, TOUCH_MIN_HALF_DP * density)
            left = floor(max(0f, cx - r)).toInt()
            top = floor(max(0f, cy - r)).toInt()
            right = ceil(min(screenW.toFloat(), cx + r)).toInt()
            bottom = ceil(min(screenH.toFloat(), cy + r)).toInt()
        }
        v.dotX = cx - left
        v.dotY = cy - top
        v.radius = diameter / 2f
        v.invalidate()

        val x = offsetX + left
        val w = max(1, right - left)
        val h = max(1, bottom - top)
        if (!force && lastLayout[0] == x && lastLayout[1] == top && lastLayout[2] == w && lastLayout[3] == h) return
        lastLayout = intArrayOf(x, top, w, h)
        p.x = x
        p.y = top
        p.width = w
        p.height = h
        safely { wm.updateViewLayout(v, p) }
    }

    private val shrink = Runnable {
        if (dragging || fullBlack) return@Runnable
        expanded = false
        dotView?.clearGhosts()
        layoutWindow(force = true)
    }

    private fun measureScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.maximumWindowMetrics
            val nav = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars())
            offsetX = nav.left
            screenW = metrics.bounds.width() - nav.left - nav.right
            screenH = metrics.bounds.height() - nav.bottom
        } else {
            val app = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getMetrics(app)
            offsetX = 0
            screenW = app.widthPixels
            screenH = app.heightPixels
        }
    }

    // ---------------------------------------------------------------- touches

    private inner class TouchListener : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startCx = 0f
        private var startCy = 0f
        private var onDot = false
        private var lastGhostAt = 0L

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_OUTSIDE -> onSwipeSignal() // a finger landed on the app
                MotionEvent.ACTION_DOWN -> {
                    if (fullBlack) return true
                    downX = ev.rawX
                    downY = ev.rawY
                    startCx = cx
                    startCy = cy
                    val reach = max(diameter / 2f, TOUCH_MIN_HALF_DP * density)
                    onDot = hypot(ev.rawX - offsetX - cx, ev.rawY - cy) <= reach
                    if (!onDot) onSwipeSignal() // the square around the dot: still using the app
                }
                MotionEvent.ACTION_MOVE -> {
                    if (fullBlack || !onDot) return true
                    if (!dragging) {
                        if (hypot(ev.rawX - downX, ev.rawY - downY) < DRAG_SLOP_DP * density) return true
                        dragging = true
                        expanded = true
                        main.removeCallbacks(shrink)
                        layoutWindow(force = true)
                    }
                    val now = SystemClock.uptimeMillis()
                    if (now - lastGhostAt > DotService.GHOST_EVERY_MS) {
                        dotView?.addGhost()
                        lastGhostAt = now
                    }
                    cx = (startCx + ev.rawX - downX).coerceIn(0f, screenW.toFloat())
                    cy = (startCy + ev.rawY - downY).coerceIn(0f, screenH.toFloat())
                    layoutWindow()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        dragging = false
                        dropBounce()
                        main.removeCallbacks(shrink)
                        main.postDelayed(shrink, DotView.GHOST_LIFE_MS + 80L)
                        checkCovered()
                    }
                    onDot = false
                }
            }
            return true
        }
    }

    private fun dropBounce() {
        val v = dotView ?: return
        ValueAnimator.ofFloat(1f, 1.18f, 1f).apply {
            duration = DotService.DROP_ANIM_MS
            addUpdateListener { a -> v.pulse = a.animatedValue as Float }
            start()
        }
    }

    // ---------------------------------------------------------------- notification

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "The Dot (Lite mode)", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while The Dot runs in Lite mode."
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_dot)
            .setContentTitle("The Dot is on")
            .setContentText("Lite mode. Tap to change settings.")
            .setContentIntent(open)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
    }

    private inline fun safely(block: () -> Unit): Boolean =
        try {
            block()
            true
        } catch (t: Throwable) {
            false
        }

    companion object {
        /** True while the service is alive (same process as the settings screen). */
        @Volatile
        var running = false

        const val POLL_MS = 500L
        const val LOOKBACK_MS = 10_000L
        const val TOUCH_MIN_HALF_DP = 24f
        const val DRAG_SLOP_DP = 6f
        const val NOTIFICATION_ID = 7
        const val CHANNEL_ID = "lite"

        /** "Activity resumed" (called MOVE_TO_FOREGROUND before Android 10). Same number. */
        const val EVENT_RESUMED = 1
    }
}
