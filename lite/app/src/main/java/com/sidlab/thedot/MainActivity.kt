package com.sidlab.thedot

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * The Dot Lite's only screen: switch it on (two Android permissions, no
 * Accessibility), pause it, and set Auto Dot, Friction, Ending and which apps it watches.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var switchButton: TextView
    private lateinit var pauseNote: TextView
    private lateinit var pauseButton: TextView
    private lateinit var autoBox: LinearLayout
    private lateinit var preview: PreviewView
    private lateinit var seekBar: SeekBar
    private lateinit var lockNote: TextView
    private lateinit var endingNote: TextView
    private lateinit var cooldownRow: RadioGroup
    private var endingNow = Ending.DEFAULT

    // Lite mode setup: which permission screen we sent you to, so we can carry on when you're back.
    private var pendingLite = false
    private var askedFor = ""

    private val white = Color.WHITE
    private val grey = Color.parseColor("#8A8A8A")
    // Inter, bundled with the app. Lazy because the app's files aren't ready until onCreate.
    private val fontRegular: Typeface by lazy { Fonts.inter(this) }
    private val fontBold: Typeface by lazy { Fonts.inter(this, Fonts.SEMIBOLD) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        column.addView(text("The Dot Lite", 34f, white, bold = true))
        column.addView(
            text(
                "A dot that grows as you scroll, until your screen goes black.",
                15f, grey, topDp = 12,
            ),
        )

        status = text("", 16f, white, topDp = 32)
        column.addView(status)

        switchButton = outlinedButton("Turn on The Dot Lite") { liteButton() }
        column.addView(switchButton)

        // Pay with UPI while it's on: Lite needs no Accessibility, so payment apps don't object.
        column.addView(
            text(
                "Works with UPI and bank apps: The Dot Lite doesn't use Accessibility.",
                13f, grey, topDp = 12,
            ),
        )

        // Pause dot: off for 24 hours, then back by itself.
        pauseNote = text("", 13f, grey, topDp = 12)
        column.addView(pauseNote)
        pauseButton = outlinedButton("Pause the dot for 24 hours") {
            if (AutoDot.isPaused(this)) {
                AutoDot.resume(this)
                refresh()
            } else {
                confirmPause()
            }
        }
        column.addView(pauseButton)

        // Auto Dot: a plan that makes the dot stricter by itself.
        column.addView(text("AUTO DOT", 12f, grey, topDp = 36))
        autoBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(autoBox)

        column.addView(text("FRICTION", 12f, grey, topDp = 36))
        preview = PreviewView(this).apply {
            intensity = AutoDot.effectiveStop(this@MainActivity)
            layoutParams = LinearLayout.LayoutParams(dp(112), dp(224)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(16)
            }
        }
        column.addView(preview)
        seekBar = SeekBar(this).apply {
                max = Growth.MAX_STOP // 8 stops: every 32, 28, 24, 20, 16, 12, 8, 4 swipes
                progress = AutoDot.effectiveStop(this@MainActivity)
                progressTintList = ColorStateList.valueOf(white)
                progressBackgroundTintList = ColorStateList.valueOf(grey)
                thumbTintList = ColorStateList.valueOf(white)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(20) }
                setOnSeekBarChangeListener(
                    object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                            if (!fromUser) return
                            preview.intensity = value
                            Prefs.setIntensity(this@MainActivity, value)
                        }
                        override fun onStartTrackingTouch(bar: SeekBar) {}
                        override fun onStopTrackingTouch(bar: SeekBar) {}
                    },
                )
            }
        column.addView(seekBar)
        column.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(dp(16), dp(4), dp(16), 0)
                for ((label, align) in listOf(
                    "Gentle" to Gravity.START,
                    "Medium" to Gravity.CENTER_HORIZONTAL,
                    "Firm" to Gravity.END,
                )) {
                    addView(
                        text(label, 12f, grey).apply {
                            gravity = align
                            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        },
                    )
                }
            },
        )
        lockNote = text("Auto Dot is setting this while your plan runs.", 12f, grey, topDp = 8)
        column.addView(lockNote)

        // Ending: what happens once the dot covers the screen (an A/B/C test).
        column.addView(text("ENDING", 12f, grey, topDp = 36))
        endingNote = text("", 13f, grey, topDp = 4)
        cooldownRow = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            val current = Prefs.cooldownSeconds(this@MainActivity)
            Ending.COOLDOWN_SECONDS.forEachIndexed { i, seconds ->
                addView(
                    radio(Ending.COOLDOWN_LABELS[i], seconds == current) {
                        Prefs.setCooldownSeconds(this@MainActivity, seconds)
                    },
                )
            }
        }
        endingNow = Prefs.ending(this)
        column.addView(
            RadioGroup(this).apply {
                orientation = RadioGroup.VERTICAL
                Ending.NAMES.forEachIndexed { ending, name ->
                    addView(
                        radio(name, ending == endingNow) {
                            Prefs.setEnding(this@MainActivity, ending)
                            endingNow = ending
                            showEnding()
                        },
                    )
                }
            },
        )
        column.addView(endingNote)
        column.addView(cooldownRow)
        showEnding()

        column.addView(text("WATCH THESE APPS", 12f, grey, topDp = 36))
        val targets = Prefs.targets(this)
        for ((pkg, label) in Prefs.APPS) {
            column.addView(
                CheckBox(this).apply {
                    text = label
                    textSize = 16f
                    typeface = fontRegular
                    setTextColor(white)
                    buttonTintList = ColorStateList.valueOf(white)
                    isChecked = pkg in targets
                    setPadding(dp(8), dp(10), 0, dp(10))
                    setOnCheckedChangeListener { _, on -> Prefs.setTarget(this@MainActivity, pkg, on) }
                },
            )
        }

        column.addView(
            outlinedButton("About The Dot Lite") {
                startActivity(Intent(this, AboutActivity::class.java))
            }.apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(40) },
        )
        column.addView(text("Made by SidLab", 12f, grey, topDp = 24))

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0B0B"))
            addView(column)
        }
        // Keep the content clear of the status bar and navigation bar.
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom,
                )
            }
            insets
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        if (pendingLite) {
            // Back from a permission screen: carry on if you allowed it, otherwise stop asking.
            val granted = when (askedFor) {
                "usage" -> Lite.hasUsageAccess(this)
                "overlay" -> Lite.canDraw(this)
                else -> false
            }
            if (granted) continueLite() else pendingLite = false
        } else if (Prefs.liteOn(this) && !LiteService.running) {
            // Lite mode should be on but isn't (the phone stopped it): start it again.
            Lite.startIfWanted(this)
        }
        refresh()
        status.postDelayed({ refresh() }, 600L) // the service takes a moment to start
    }

    /** Brings every part of the screen up to date. */
    private fun refresh() {
        showEnding()

        val wanted = Prefs.liteOn(this)
        val ready = Lite.ready(this)
        val active = wanted && ready
        status.text = when {
            !wanted -> "\u25CB  The Dot Lite is off"
            !ready -> "\u25B2  The Dot Lite needs its permissions again."
            LiteService.running -> "\u25CF  The Dot Lite is on"
            else -> "\u25B2  The Dot Lite has stopped. Tap below to start it again."
        }
        switchButton.text = when {
            !wanted -> "Turn on The Dot Lite"
            !ready -> "Give permissions"
            LiteService.running -> "Turn off The Dot Lite"
            else -> "Start The Dot Lite"
        }

        // Pause dot.
        val until = AutoDot.pausedUntil(this)
        pauseNote.visibility = if (active && until > 0L) View.VISIBLE else View.GONE
        pauseNote.text = "Paused until ${whenText(until)}. It turns back on by itself."
        pauseButton.visibility = if (active) View.VISIBLE else View.GONE
        pauseButton.text = if (until > 0L) "Resume now" else "Pause the dot for 24 hours"

        // Auto Dot.
        val plan = AutoDot.state(this)
        autoBox.removeAllViews()
        when {
            plan.active -> {
                autoBox.addView(
                    text(
                        "Day ${plan.dayNumber} of ${plan.planDays}  \u00B7  grows every " +
                            "${Growth.swipesPerStep(plan.stop)} swipes",
                        15f, white, topDp = 8,
                    ),
                )
                autoBox.addView(
                    DotCalendarView(this).apply {
                        planDays = plan.planDays
                        history = plan.history
                        today = plan.dayNumber
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { topMargin = dp(16) }
                    },
                )
                autoBox.addView(
                    text(
                        "It steps up only after a good day: one black screen or fewer.",
                        13f, grey, topDp = 14,
                    ),
                )
                autoBox.addView(outlinedButton("Stop Auto Dot") { confirmStopPlan() })
            }
            plan.doneStop >= 0 -> {
                autoBox.addView(
                    text(
                        "Plan complete: ${plan.doneDays} days. You finished at every " +
                            "${Growth.swipesPerStep(plan.doneStop)} swipes. Keep it, or change it below.",
                        14f, white, topDp = 8,
                    ),
                )
                autoBox.addView(
                    outlinedButton("Done") {
                        AutoDot.dismissDone(this)
                        refresh()
                    },
                )
            }
            else -> {
                autoBox.addView(
                    text(
                        "Let The Dot get stricter by itself, a little at a time. " +
                            "It only steps up after a good day.",
                        14f, white, topDp = 8,
                    ),
                )
                var chosen = AutoDot.PLANS[0]
                autoBox.addView(
                    RadioGroup(this).apply {
                        orientation = RadioGroup.VERTICAL
                        AutoDot.PLANS.forEachIndexed { i, days ->
                            addView(radio(AutoDot.PLAN_LABELS[i], i == 0) { chosen = days })
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                        ).apply { topMargin = dp(8) }
                    },
                )
                autoBox.addView(outlinedButton("Start Auto Dot") { confirmStartPlan(chosen) })
            }
        }

        // Friction slider: locked while a plan runs.
        val stopNow = AutoDot.effectiveStop(this)
        seekBar.progress = stopNow
        preview.intensity = stopNow
        seekBar.isEnabled = !plan.active
        seekBar.alpha = if (plan.active) 0.35f else 1f
        lockNote.visibility = if (plan.active) View.VISIBLE else View.GONE
    }

    private fun showEnding() {
        endingNote.text = Ending.description(endingNow, Prefs.isLite(this))
        cooldownRow.visibility = if (endingNow == Ending.COOLDOWN) View.VISIBLE else View.GONE
    }

    // ---------------------------------------------------------------- switching on

    /** The main button: turn on (with the steps), start again, or turn off. */
    private fun liteButton() {
        val wanted = Prefs.liteOn(this)
        when {
            wanted && Lite.ready(this) && LiteService.running -> {
                Prefs.setLiteOn(this, false)
                Lite.stop(this)
                refresh()
                status.postDelayed({ refresh() }, 600L)
            }
            !wanted -> showLiteDisclosure()
            else -> {
                pendingLite = true
                continueLite()
            }
        }
    }

    /** The next Lite step: usage access, then display over other apps, then start. */
    private fun continueLite() {
        when {
            !Lite.hasUsageAccess(this) -> {
                pendingLite = true
                askedFor = "usage"
                openSettings(Lite.usageAccessIntent(this), Lite.usageAccessListIntent())
            }
            !Lite.canDraw(this) -> {
                pendingLite = true
                askedFor = "overlay"
                openSettings(Lite.overlayIntent(this), null)
            }
            else -> {
                pendingLite = false
                askedFor = ""
                askForNotifications()
                Prefs.setLiteOn(this, true)
                Lite.startIfWanted(this)
                refresh()
                status.postDelayed({ refresh() }, 600L)
            }
        }
    }

    private fun openSettings(intent: Intent, fallback: Intent?) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            if (fallback != null) {
                try {
                    startActivity(fallback)
                } catch (e2: Exception) {
                    pendingLite = false
                }
            } else {
                pendingLite = false
            }
        }
    }

    /** Android 13+: ask once to show Lite mode's notification. It works either way. */
    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun showLiteDisclosure() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Before you turn it on")
            .setMessage(
                "The Dot Lite doesn't use Accessibility. It needs two permissions:\n\n" +
                    "\u2022 Usage access: to know which app is open, so the dot shows only in the apps you choose\n" +
                    "\u2022 Display over other apps: to draw the dot on top of that app\n\n" +
                    "It also notices when your finger touches the screen outside the dot, but not " +
                    "where you touched or what you touched. Android shows a small notification " +
                    "while it's on.\n\n" +
                    "Nothing is collected or shared, and nothing leaves your phone.\n\n" +
                    "Tap Agree, then find The Dot in each list and allow it.",
            )
            .setPositiveButton("Agree") { _, _ ->
                pendingLite = true
                continueLite()
            }
            .setNegativeButton("No thanks", null)
            .show()
    }

    private fun confirmPause() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Pause the dot for 24 hours?")
            .setMessage(
                "The dot stays away until ${whenText(System.currentTimeMillis() + AutoDot.PAUSE_MS)}, " +
                    "then comes back by itself. If you're on an Auto Dot plan, today won't " +
                    "count as a good day.",
            )
            .setPositiveButton("Pause") { _, _ ->
                AutoDot.pause(this)
                refresh()
            }
            .setNegativeButton("Keep it on", null)
            .show()
    }

    private fun confirmStartPlan(days: Int) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Start a $days-day plan?")
            .setMessage(
                "The dot starts gentle and gets stricter by itself, but only after a good " +
                    "day. The Friction slider locks while the plan runs. You can pause the " +
                    "dot for 24 hours, or stop the plan, any time.",
            )
            .setPositiveButton("Start") { _, _ ->
                AutoDot.start(this, days)
                refresh()
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    private fun confirmStopPlan() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Stop Auto Dot?")
            .setMessage(
                "Your progress so far ends here. The Friction slider unlocks at the level " +
                    "you've reached.",
            )
            .setPositiveButton("Stop plan") { _, _ ->
                AutoDot.stop(this)
                refresh()
            }
            .setNegativeButton("Keep going", null)
            .show()
    }

    /** "3:40 pm today" or "3:40 pm tomorrow". */
    private fun whenText(millis: Long): String {
        if (millis <= 0L) return ""
        val time = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(millis))
        val day = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        return if (day == java.time.LocalDate.now()) "$time today" else "$time tomorrow"
    }

    // ---------------------------------------------------------------- helpers

    /** A white radio button; onPick runs when it becomes selected. */
    private fun radio(label: String, checked: Boolean, onPick: () -> Unit): RadioButton =
        RadioButton(this).apply {
            id = View.generateViewId()
            text = label
            textSize = 15f
            typeface = fontRegular
            setTextColor(white)
            buttonTintList = ColorStateList.valueOf(white)
            setPadding(dp(6), dp(8), dp(12), dp(8))
            isChecked = checked
            setOnCheckedChangeListener { _, on -> if (on) onPick() }
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun text(
        value: String,
        sizeSp: Float,
        color: Int,
        topDp: Int = 0,
        bold: Boolean = false,
    ): TextView = TextView(this).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        typeface = if (bold) fontBold else fontRegular
        if (bold && sizeSp >= 24f) letterSpacing = -0.02f
        if (sizeSp <= 12f && value == value.uppercase()) letterSpacing = 0.08f
        setLineSpacing(0f, 1.25f)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(topDp) }
    }

    /** The Dot's button: a white dot fills it from the corner when tapped (see DotButton). */
    private fun outlinedButton(label: String, onClick: () -> Unit): TextView =
        DotButton(this).apply {
            text = label
            textSize = 15f
            typeface = fontRegular
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setStroke(dp(1), white)
                cornerRadius = dp(2).toFloat()
            }
            onTap(onClick)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) }
        }
}
