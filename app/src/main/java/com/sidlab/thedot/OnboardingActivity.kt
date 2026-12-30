package com.sidlab.thedot

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The first thing a new person sees: three screens, and The Dot is ready.
 *
 *  1. Meet The Dot: what it is, with the dot growing in a small phone.
 *  2. Switch on The Dot: the Accessibility explanation Google Play requires, then
 *     Android's Accessibility settings. Back here, it notices it's on and moves on.
 *  3. Keep it running: the one battery setting for this phone's brand.
 *
 * Leave halfway and it opens on the same screen next time.
 *
 * Later, if The Dot gets switched off (to pay with UPI, say) or the phone stops it,
 * home opens screen 2 on its own ([EXTRA_RECONNECT]); once it's on, back to home.
 */
class OnboardingActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var dots: PageDots
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var button: DotButton
    private lateinit var link: TextView
    private val brand = Phone.detect()

    private var step = 0
    /** 0 = the full welcome; OFF or STOPPED = only "Switch on The Dot", then home. */
    private var reconnect = 0
    private var buttonAction: () -> Unit = {}
    private var linkAction: () -> Unit = {}

    // Screen 2 and 3 state.
    private var switchArt: SwitchArt? = null
    private var batteryArt: BatteryArt? = null
    private var accessTitle: TextView? = null
    private var accessHint: TextView? = null
    private var batteryStatus: TextView? = null
    private var sentToAccessibility = false
    private var sentToBattery = false
    private var accessDone = false
    private var recheck = 0

    private val backCallback: Any? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            android.window.OnBackInvokedCallback { goTo(step - 1) }
        } else {
            null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        val c = ui.c

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(24), ui.dp(24), ui.dp(24), ui.dp(32))
        }
        dots = PageDots(this).apply {
            activeColor = c.text
            inactiveColor = c.future
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            addView(content)
        }
        column.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // The page dots sit just above the button, centred, so it reads as "next".
        dots.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = ui.dp(16)
        }
        column.addView(dots)

        button = ui.button("", topDp = 32) { buttonAction() }
        column.addView(button)
        link = ui.text("", 14f, c.muted, topDp = 4).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.dp(12), 0, ui.dp(4))
            isClickable = true
            isFocusable = true
            setOnClickListener { linkAction() }
        }
        column.addView(link)

        val outer = FrameLayout(this).apply {
            setBackgroundColor(c.bg)
            addView(column, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }
        ui.screen(outer)

        reconnect = intent.getIntExtra(EXTRA_RECONNECT, 0)
        step = if (reconnect != 0) 1 else Prefs.onboardStep(this).coerceIn(0, LAST)
        if (reconnect != 0) {
            dots.visibility = View.GONE
            (button.layoutParams as LinearLayout.LayoutParams).topMargin = ui.dp(16)
        }
        dots.select(step, animate = false)
        build(step)
        animateIn()
    }

    override fun onResume() {
        super.onResume()
        when (step) {
            1 -> refreshAccess(cameBack = sentToAccessibility)
            2 -> refreshBattery()
        }
    }

    // ---------------------------------------------------------------- moving between screens

    private fun goTo(target: Int) {
        if (reconnect != 0) return // a single screen: Back closes it
        if (target < 0 || target > LAST || target == step) return
        val forward = target > step
        step = target
        Prefs.setOnboardStep(this, step)
        dots.select(step, animate = true)
        updateBack()
        val shift = ui.dpf(24f) * if (forward) -1f else 1f
        content.animate().cancel()
        content.animate().alpha(0f).translationX(shift).setDuration(160L).setInterpolator(EASE)
            .withEndAction {
                content.translationX = 0f
                content.alpha = 1f
                build(step)
                scroll.scrollTo(0, 0)
                animateIn()
            }
            .start()
    }

    /** Each line rises into place, one after another. */
    private fun animateIn() {
        val rise = ui.dpf(16f)
        for (i in 0 until content.childCount) {
            val v = content.getChildAt(i)
            v.alpha = 0f
            v.translationY = rise
            v.animate().alpha(1f).translationY(0f)
                .setStartDelay(60L * i).setDuration(360L).setInterpolator(DecelerateInterpolator(2f))
                .start()
        }
        listOf(button, link).forEach { v ->
            v.alpha = 0f
            v.animate().alpha(1f).setStartDelay(60L * content.childCount).setDuration(300L).start()
        }
    }

    private fun updateBack() {
        if (reconnect != 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val cb = backCallback as android.window.OnBackInvokedCallback
            onBackInvokedDispatcher.unregisterOnBackInvokedCallback(cb)
            if (step > 0) {
                onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, cb,
                )
            }
        }
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (step > 0 && reconnect == 0) goTo(step - 1) else super.onBackPressed()
    }

    private var wentHome = false

    /** Switched on again: back to home. */
    private fun backHome() {
        if (wentHome || isFinishing) return
        wentHome = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun finishOnboarding() {
        Prefs.setOnboarded(this)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // ---------------------------------------------------------------- the three screens

    private fun build(n: Int) {
        content.removeAllViews()
        switchArt = null
        batteryArt = null
        updateBack()
        when (n) {
            0 -> buildIntro()
            1 -> buildAccess()
            else -> buildBattery()
        }
    }

    /** The art fills the same 280dp box on every screen and centres itself, so the titles line up. */
    private fun artBox(art: View): FrameLayout =
        FrameLayout(this).apply {
            layoutParams = ui.params(16).apply { height = ui.dp(ART_DP) }
            addView(art, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }

    private fun buildIntro() {
        val c = ui.c
        content.addView(
            artBox(
                StoryView(this).apply {
                    frameColor = c.text
                    screenColor = c.screen
                    outsideDotColor = c.text
                    feedColor = c.muted
                },
            ),
        )
        content.addView(ui.title("Meet The Dot", 24))
        content.addView(
            ui.text(
                "A small black dot sits on the apps you scroll the most. The longer you scroll, " +
                    "the bigger it grows, until the screen goes black and it's time to look up.",
                15f, c.muted, topDp = 12,
            ),
        )
        setButton("Get started", next = true) { goTo(1) }
        setLink(null)
    }

    private fun buildAccess() {
        val c = ui.c
        val art = SwitchArt(this).apply {
            offTrack = c.future
            offKnob = c.muted
            onTrack = c.statusOn
            onKnob = Color.WHITE
            waveColor = c.text
        }
        switchArt = art
        content.addView(artBox(art))
        accessTitle = ui.title(accessTitleText(), 24)
        content.addView(accessTitle)
        content.addView(
            ui.iconLine(
                R.drawable.ic_swipe,
                "The Dot uses Accessibility only to know which app is open and when you scroll, so the dot can grow.",
                topDp = 16,
            ),
        )
        content.addView(
            ui.iconLine(R.drawable.ic_shield, "It never reads your screen, never goes online, and collects no data.", topDp = 14),
        )
        accessHint = ui.text(accessHintText(false), 13f, c.text, topDp = 20, bold = true)
        content.addView(accessHint)
        accessDone = false
        refreshAccess(cameBack = false)
    }

    private fun accessTitleText(): String =
        if (reconnect == STOPPED) "Switch The Dot on again" else "Switch on The Dot"

    private fun accessHintText(cameBack: Boolean): String = when {
        cameBack -> "Not on yet. Tap \u201C${brand.accessibilityMenu}\u201D, then \u201CThe Dot\u201D, and switch it on."
        reconnect == STOPPED -> "Your phone stopped The Dot. In ${brand.accessibilityMenu} \u203A The Dot, switch it off and on again."
        else -> "Next: ${brand.accessibilityMenu} \u203A The Dot \u203A On"
    }

    /** Back from Accessibility settings: on means tick and move on; off means a nudge. */
    private fun refreshAccess(cameBack: Boolean) {
        // After the phone stopped it, "on" is only enough once it's running again.
        val on = Access.isOn(this) && (reconnect != STOPPED || Access.isRunning(this))
        if (!on && cameBack && Access.isOn(this) && recheck < 3) {
            // Just switched on: the service can take a moment to start. Look again, a few times.
            recheck++
            content.postDelayed({ if (step == 1) refreshAccess(cameBack = true) }, 800L)
        }
        if (on) recheck = 0
        if (on && reconnect != 0) {
            switchArt?.done = true
            accessTitle?.text = "The Dot is on"
            accessHint?.text = "Taking you back."
            setButton("Continue", next = true) { backHome() }
            setLink(null)
            if (cameBack) content.postDelayed({ backHome() }, 900L)
            return
        }
        if (on) {
            val first = !accessDone
            accessDone = true
            switchArt?.done = true
            accessTitle?.text = "The Dot is on"
            accessHint?.text = "One more setting and you're done."
            setButton("Continue", next = true) { goTo(2) }
            setLink(null)
            if (first && cameBack) {
                sentToAccessibility = false
                content.postDelayed({ if (step == 1) goTo(2) }, 900L)
            }
        } else {
            switchArt?.done = false
            accessTitle?.text = accessTitleText()
            accessHint?.text = accessHintText(cameBack)
            setButton("Agree and continue", next = true) {
                sentToAccessibility = true
                recheck = 0
                Access.openAccessibilitySettings(this)
            }
            setLink("Need help?") { startActivity(Intent(this, HelpActivity::class.java)) }
        }
    }

    private fun buildBattery() {
        val c = ui.c
        val art = BatteryArt(this).apply {
            ringColor = c.future
            iconColor = c.text
            pulseColor = c.text
            doneColor = c.statusOn
        }
        batteryArt = art
        content.addView(artBox(art))
        content.addView(ui.title("Keep it running", 24))
        content.addView(ui.text(brand.batteryNote, 15f, c.muted, topDp = 12))
        brand.batterySteps.forEachIndexed { i, line -> content.addView(ui.step(i + 1, line, if (i == 0) 16 else 8)) }
        batteryStatus = ui.text("Battery saving is off for The Dot.", 13f, c.statusOn, topDp = 16)
        content.addView(batteryStatus)
        refreshBattery()
    }

    private fun refreshBattery() {
        val free = Access.batteryFree(this)
        batteryArt?.done = free
        batteryStatus?.visibility = if (free) View.VISIBLE else View.GONE
        if (sentToBattery || free) {
            setButton("Finish", next = true) { finishOnboarding() }
            setLink("Open battery settings again") { openBattery() }
        } else {
            setButton("Open battery settings") { openBattery() }
            setLink("Skip for now") { finishOnboarding() }
        }
    }

    private fun openBattery() {
        sentToBattery = true
        Access.openBatterySettings(this)
    }

    /** The main button; "next" steps get an arrow after the label. */
    private fun setButton(label: String, next: Boolean = false, action: () -> Unit) {
        button.text = label
        button.contentDescription = label
        button.setIcon(if (next) R.drawable.ic_arrow_forward else null, atEnd = true)
        buttonAction = action
    }

    private fun setLink(label: String?, action: () -> Unit = {}) {
        link.visibility = if (label == null) View.INVISIBLE else View.VISIBLE
        link.text = label ?: ""
        linkAction = action
    }

    companion object {
        const val EXTRA_RECONNECT = "reconnect"
        const val OFF = 1
        const val STOPPED = 2
        private const val LAST = 2
        private const val ART_DP = 280
        private val EASE = PathInterpolator(0.4f, 0f, 0.2f, 1f)
    }
}

/** Three small dots above the button: where you are in the welcome screens. */
class PageDots(context: Context) : View(context) {

    var activeColor = Color.WHITE
    var inactiveColor = Color.DKGRAY
    private val count = 3
    private var pos = 0f
    private var anim: ValueAnimator? = null
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun select(i: Int, animate: Boolean) {
        anim?.cancel()
        if (!animate) {
            pos = i.toFloat()
            invalidate()
            return
        }
        anim = ValueAnimator.ofFloat(pos, i.toFloat()).apply {
            duration = 280L
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addUpdateListener {
                pos = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val d = 8f * density
        val gap = 8f * density
        setMeasuredDimension((count * d + (count - 1) * gap).toInt() + 1, d.toInt() + 1)
    }

    override fun onDraw(canvas: Canvas) {
        val d = 8f * density
        val gap = 8f * density
        for (j in 0 until count) {
            val w = max(0f, 1f - abs(pos - j))
            paint.color = blend(inactiveColor, activeColor, w)
            canvas.drawCircle(d / 2f + j * (d + gap), d / 2f, d / 2f, paint)
        }
    }
}

/**
 * A big switch that flips itself on and off, showing what happens in Accessibility
 * settings. It's a demonstration, not a control: waves ripple out from it each time
 * it flips on, and the knob stretches as it slides. Once The Dot is on for real it
 * turns green, stays on with a tick, and sends out one last green wave.
 */
class SwitchArt(context: Context) : View(context) {

    var offTrack = Color.DKGRAY
    var offKnob = Color.GRAY
    var onTrack = Color.GREEN
    var onKnob = Color.WHITE
    var waveColor = Color.WHITE

    /** On for real: stop hinting, slide on and stay. */
    var done = false
        set(value) {
            if (field == value) return
            field = value
            if (value) settleOn() else startHint()
        }

    private var t = 0f        // 0 = off, 1 = on
    private var speed = 0f    // how fast the knob moves, for the stretch
    private var wave = -1f    // 0..1 while the waves ripple out, -1 when none
    private var anim: ValueAnimator? = null
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val tick = Path()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (done) t = 1f else startHint()
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    /** Off, slide on (waves go out), hold, slide off, again. */
    private fun startHint() {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                val p = it.animatedValue as Float
                val before = t
                t = when {
                    p < 0.25f -> 0f
                    p < 0.38f -> ease((p - 0.25f) / 0.13f)
                    p < 0.82f -> 1f
                    p < 0.92f -> 1f - ease((p - 0.82f) / 0.10f)
                    else -> 0f
                }
                speed = abs(t - before)
                // The waves start as the knob arrives and take ~1.2 s to fade out.
                wave = if (p in 0.36f..0.76f) (p - 0.36f) / 0.40f else -1f
                invalidate()
            }
            start()
        }
    }

    private fun settleOn() {
        anim?.cancel()
        val from = t
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 900L
            addUpdateListener {
                val p = it.animatedValue as Float
                t = from + (1f - from) * ease(min(1f, p * 3f))
                speed = 0f
                wave = if (p < 1f) p else -1f
                invalidate()
            }
            start()
        }
    }

    private fun ease(x: Float): Float = x * x * (3f - 2f * x)

    override fun onDraw(canvas: Canvas) {
        // The switch: 104 x 56, centred in the view.
        val w = 104f * density
        val h = 56f * density
        val cx = width / 2f
        val cy = height / 2f
        val left = cx - w / 2f
        val top = cy - h / 2f
        val r = h / 2f

        // Waves: two rings rippling out from the switch, one after the other.
        if (wave >= 0f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * density
            for (k in 0..1) {
                val p = wave - k * 0.25f
                if (p < 0f || p > 1f) continue
                paint.color = if (done) onTrack else waveColor
                paint.alpha = ((1f - p) * (1f - p) * 140).toInt()
                canvas.drawCircle(cx, cy, w / 2f + p * 48f * density, paint)
            }
            paint.alpha = 255
        }

        rect.set(left, top, left + w, top + h)
        paint.style = Paint.Style.FILL
        paint.color = blend(offTrack, onTrack, t)
        canvas.drawRoundRect(rect, r, r, paint)

        // The knob stretches sideways while it slides.
        val inset = 6f * density
        val kr = r - inset
        val stretch = min(1f, speed * 14f) * 10f * density
        val kx = left + inset + kr + t * (w - 2f * (inset + kr))
        paint.color = blend(offKnob, onKnob, t)
        rect.set(kx - kr - stretch / 2f, cy - kr, kx + kr + stretch / 2f, cy + kr)
        canvas.drawRoundRect(rect, kr, kr, paint)

        if (done && t > 0.9f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = onTrack
            val s = kr * 0.45f
            tick.reset()
            tick.moveTo(kx - s, cy + 0.05f * s)
            tick.lineTo(kx - 0.3f * s, cy + 0.7f * s)
            tick.lineTo(kx + s, cy - 0.6f * s)
            canvas.drawPath(tick, paint)
        }
    }
}

/**
 * A battery in a circle with a slow pulse around it. Once battery saving is off for
 * The Dot, the circle turns green and gets a tick.
 */
class BatteryArt(context: Context) : View(context) {

    var ringColor = Color.DKGRAY
    var iconColor = Color.WHITE
    var pulseColor = Color.WHITE
    var doneColor = Color.GREEN

    var done = false
        set(value) {
            field = value
            invalidate()
        }

    private var phase = 0f
    private var anim: ValueAnimator? = null
    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = Path()
    private val icon = context.getDrawable(R.drawable.ic_battery)!!.mutate()

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = 52f * density
        val maxR = min(width, height) / 2f - 2f * density

        if (!done) {
            // The pulse: a ring that grows outwards and fades.
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * density
            paint.color = pulseColor
            paint.alpha = ((1f - phase) * 0.5f * 255).toInt()
            canvas.drawCircle(cx, cy, r + phase * (maxR - r), paint)
        }

        paint.alpha = 255
        if (done) {
            paint.style = Paint.Style.FILL
            paint.color = doneColor
            paint.alpha = 40
            canvas.drawCircle(cx, cy, r, paint)
            paint.alpha = 255
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * density
        paint.color = if (done) doneColor else ringColor
        canvas.drawCircle(cx, cy, r, paint)

        val s = (48f * density).toInt()
        icon.setTint(if (done) doneColor else iconColor)
        icon.setBounds((cx - s / 2f).toInt(), (cy - s / 2f).toInt(), (cx + s / 2f).toInt(), (cy + s / 2f).toInt())
        icon.draw(canvas)

        if (done) {
            // A small green badge with a tick, bottom right of the circle.
            val br = 14f * density
            val bx = cx + r * 0.7f
            val by = cy + r * 0.7f
            paint.style = Paint.Style.FILL
            paint.color = doneColor
            canvas.drawCircle(bx, by, br, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.25f * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = Color.WHITE
            val t = br * 0.45f
            tick.reset()
            tick.moveTo(bx - t, by + 0.05f * t)
            tick.lineTo(bx - 0.3f * t, by + 0.7f * t)
            tick.lineTo(bx + t, by - 0.6f * t)
            canvas.drawPath(tick, paint)
        }
    }
}

/** Mixes two colours: 0 = [from], 1 = [to]. */
internal fun blend(from: Int, to: Int, amount: Float): Int {
    val a = amount.coerceIn(0f, 1f)
    fun ch(shift: Int) = (((from shr shift) and 0xFF) * (1 - a) + ((to shr shift) and 0xFF) * a).toInt() shl shift
    return ch(24) or ch(16) or ch(8) or ch(0)
}
