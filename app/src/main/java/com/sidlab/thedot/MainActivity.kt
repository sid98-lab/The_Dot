package com.sidlab.thedot

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The settings screen: status, switching on, pausing, Friction, what happens when
 * it's full, and which apps the dot watches. Help and the theme switch sit top right.
 */
class MainActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var statusDot: StatusDotView
    private lateinit var statusText: TextView
    private lateinit var mainButton: DotButton
    private lateinit var noteBelow: TextView
    private lateinit var preview: PreviewView
    private lateinit var stepper: FrictionStepper
    private lateinit var lockedNote: TextView
    private lateinit var controls: LinearLayout
    private var darkAtStart = false

    /** What the main button does right now. */
    private var action = TURN_ON

    /** Refreshes the screen when a timed pause ends while it's open. */
    private val pauseEnds = Runnable { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // First time: the three welcome screens switch everything on, then come back here.
        if (!Prefs.onboarded(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }
        ui = Ui(this)
        darkAtStart = ui.c.dark
        val c = ui.c
        val column = LinearLayout(this)

        // Top bar: title, theme switch, Help.
        column.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = ui.params()
                addView(
                    ui.text("The Dot", 34f, bold = true).apply {
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    },
                )
                addView(
                    ui.iconButton(
                        if (c.dark) R.drawable.ic_light_mode else R.drawable.ic_dark_mode,
                        if (c.dark) "Switch to light theme" else "Switch to dark theme",
                    ) { toggleTheme() },
                )
                addView(
                    ui.iconButton(R.drawable.ic_help, "Help", iconDp = 26) {
                        startActivity(Intent(this@MainActivity, HelpActivity::class.java))
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)).apply { marginStart = ui.dp(4) }
                    },
                )
            },
        )
        column.addView(ui.text("A dot that grows as you scroll, until your screen goes black.", 15f, c.muted, topDp = 8))

        // Status: ring (off), green dot (on), yellow split dot (paused).
        statusDot = StatusDotView(this).apply {
            ringColor = c.text
            onColor = c.statusOn
            pausedColor = c.statusPaused
        }
        statusText = ui.text("", 16f).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = ui.dp(12) }
        }
        column.addView(
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = ui.params(28)
                addView(statusDot)
                addView(statusText)
            },
        )
        mainButton = ui.button("Turn on The Dot") { onMainButton() }
        column.addView(mainButton)
        noteBelow = ui.text("", 13f, c.muted, topDp = 10)
        column.addView(noteBelow)

        // Everything below is locked while the dot is paused.
        lockedNote = ui.text("Resume to change these.", 13f, c.muted, topDp = 36)
        column.addView(lockedNote)
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ui.params()
        }
        column.addView(controls)

        // How fast it grows: the live preview and the 7-stop stepper.
        controls.addView(ui.label("HOW FAST IT GROWS", 36))
        val stopNow = AutoDot.effectiveStop(this)
        preview = PreviewView(this).apply {
            setColors(c.text, c.screen)
            intensity = stopNow
            layoutParams = LinearLayout.LayoutParams(ui.dp(112), ui.dp(224)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = ui.dp(16)
            }
        }
        controls.addView(preview)
        stepper = FrictionStepper(this).apply {
            activeColor = c.text
            inactiveColor = c.future
            labelColor = c.muted
            setTypeface(ui.regular)
            stop = stopNow
            onChange = { s ->
                Prefs.setIntensity(this@MainActivity, s)
                preview.intensity = s
            }
            layoutParams = ui.params(24)
        }
        controls.addView(stepper)

        // Break time: how long the screen stays black once the dot fills it.
        controls.addView(ui.label("BREAK TIME", 36))
        controls.addView(ui.text("When the screen goes fully black, it stays black for:", 13f, c.muted, topDp = 8))
        val current = Prefs.cooldownSeconds(this)
        val choices = ArrayList<android.widget.RadioButton>()
        controls.addView(
            WrapLayout(this).apply {
                gapX = ui.dp(8)
                setPadding(ui.dp(6), 0, 0, 0) // rings line up with the checkboxes' left edge, as in Figma
                layoutParams = ui.params(4)
                Ending.COOLDOWN_SECONDS.forEachIndexed { i, seconds ->
                    val choice = ui.radio(Ending.COOLDOWN_LABELS[i], seconds == current) {
                        Prefs.setCooldownSeconds(this@MainActivity, seconds)
                        choices.forEachIndexed { j, other -> if (j != i) other.isChecked = false }
                    }
                    choice.layoutParams = android.view.ViewGroup.MarginLayoutParams(
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    )
                    choices.add(choice)
                    addView(choice)
                }
            },
        )

        // Your apps: where the dot appears.
        controls.addView(ui.label("YOUR APPS", 36))
        val targets = Prefs.targets(this)
        for ((pkg, name) in Prefs.APPS) {
            controls.addView(ui.checkbox(name, pkg in targets) { on -> Prefs.setTarget(this, pkg, on) })
        }

        column.addView(
            ui.button("About The Dot", topDp = 40) {
                startActivity(Intent(this, AboutActivity::class.java))
            },
        )
        column.addView(ui.text("Made by SidLab", 13f, c.muted, topDp = 24))

        ui.page(column)
    }

    override fun onResume() {
        super.onResume()
        if (!::ui.isInitialized) return
        // The phone switched between dark and light while The Dot follows it.
        if (Palette.isDark(this) != darkAtStart) {
            recreate()
            return
        }
        refresh()
        statusText.postDelayed({ refresh() }, 600L) // the service can take a moment to start
    }

    override fun onPause() {
        super.onPause()
        if (!::ui.isInitialized) return
        statusText.removeCallbacks(pauseEnds)
    }

    /** Brings the status, the main button and its notes up to date. */
    private fun refresh() {
        val on = isServiceOn()
        val running = on && isServiceRunning()
        val paused = on && AutoDot.isPaused(this)
        statusText.removeCallbacks(pauseEnds)

        when {
            !on -> {
                statusDot.state = StatusDotView.OFF
                statusText.text = "The Dot is off"
                mainButton.text = "Turn on The Dot"
                show(noteBelow, Phone.switchOnPath())
                action = TURN_ON
            }
            !running -> {
                // Switched on in settings, but the phone (or a battery saver) has stopped it.
                statusDot.state = StatusDotView.OFF
                statusText.text = "The Dot has stopped"
                mainButton.text = "Open Accessibility settings"
                show(noteBelow, "Your phone stopped it. Switch it off and on again there, or tap ? for help.")
                action = OPEN_SETTINGS
            }
            paused -> {
                statusDot.state = StatusDotView.PAUSED
                statusText.text = "The Dot is paused"
                val until = AutoDot.pausedUntil(this)
                mainButton.text = "Resume now"
                if (AutoDot.pausedUntilResumed(this)) {
                    show(noteBelow, "Paused until you resume it.")
                } else {
                    show(noteBelow, "Paused until ${whenText(until)}. It comes back on by itself.")
                    statusText.postDelayed(pauseEnds, (until - System.currentTimeMillis() + 500L).coerceAtLeast(500L))
                }
                action = RESUME
            }
            else -> {
                statusDot.state = StatusDotView.ON
                statusText.text = "The Dot is on"
                mainButton.text = "Pause the dot"
                show(noteBelow, "To switch it off, tap ? for the steps.")
                action = PAUSE
            }
        }
        lockControls(paused)
        mainButton.contentDescription = mainButton.text
    }

    private fun show(view: TextView, value: String?) {
        view.visibility = if (value == null) View.GONE else View.VISIBLE
        if (value != null) view.text = value
    }

    /** Paused: the settings below are greyed out and can't be changed until you resume. */
    private fun lockControls(locked: Boolean) {
        lockedNote.visibility = if (locked) View.VISIBLE else View.GONE
        controls.alpha = if (locked) 0.35f else 1f
        setEnabledDeep(controls, !locked)
        controls.importantForAccessibility =
            if (locked) View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }

    private fun setEnabledDeep(view: View, enabled: Boolean) {
        view.isEnabled = enabled
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) setEnabledDeep(view.getChildAt(i), enabled)
        }
    }

    private fun onMainButton() {
        when (action) {
            TURN_ON -> showAccessibilityDialog()
            OPEN_SETTINGS -> openAccessibilitySettings()
            PAUSE -> showPauseOptions()
            RESUME -> {
                AutoDot.resume(this)
                refresh()
            }
        }
    }

    private fun toggleTheme() {
        Prefs.setTheme(this, if (ui.c.dark) Prefs.THEME_LIGHT else Prefs.THEME_DARK)
        recreate()
    }

    // ---------------------------------------------------------------- dialogs

    /**
     * Google Play requires this explanation, and a clear "yes", before anyone is sent
     * to switch on an Accessibility service that isn't an accessibility tool.
     * Back (or a tap outside) cancels.
     */
    private fun showAccessibilityDialog() {
        ui.showDialog { body, dialog ->
            body.addView(ui.text("How The Dot uses Accessibility", 16f, bold = true))
            body.addView(
                ui.iconLine(
                    R.drawable.ic_swipe,
                    "The Dot uses Accessibility only to know which app is open and when you scroll, so the dot can grow.",
                    topDp = 16,
                ),
            )
            body.addView(
                ui.iconLine(
                    R.drawable.ic_shield,
                    "It never reads your screen, never goes online, and collects no data.",
                    topDp = 14,
                ),
            )
            val menu = Phone.detect().accessibilityMenu
            body.addView(ui.text("Next: $menu \u203A The Dot \u203A On", 13f, ui.c.muted, topDp = 20))
            body.addView(
                ui.button("Agree and continue", topDp = 12) {
                    dialog.dismiss()
                    openAccessibilitySettings()
                },
            )
        }
    }

    private fun showPauseOptions() {
        ui.showDialog(radiusDp = 8f, bottomDp = 12) { body, dialog ->
            body.addView(ui.text("Pause the dot", 16f, bold = true))
            body.addView(ui.text("For how long?", 13f, ui.c.muted, topDp = 6))
            body.addView(ui.space(8))
            AutoDot.PAUSE_OPTIONS.forEachIndexed { i, length ->
                body.addView(
                    ui.text(AutoDot.PAUSE_LABELS[i], 16f).apply {
                        setPadding(0, ui.dp(14), 0, ui.dp(14))
                        isClickable = true
                        isFocusable = true
                        setOnClickListener {
                            AutoDot.pause(this@MainActivity, length)
                            dialog.dismiss()
                            refresh()
                        }
                    },
                )
            }
            body.addView(
                ui.text("CANCEL", 14f, ui.c.muted, topDp = 4).apply {
                    gravity = Gravity.END
                    setPadding(0, ui.dp(12), 0, ui.dp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { dialog.dismiss() }
                },
            )
        }
    }

    // ---------------------------------------------------------------- Accessibility

    private fun openAccessibilitySettings() = Access.openAccessibilitySettings(this)

    private fun isServiceRunning(): Boolean = Access.isRunning(this)

    private fun isServiceOn(): Boolean = Access.isOn(this)

    /** "1:45 pm", or "1:45 am tomorrow". */
    private fun whenText(millis: Long): String {
        val time = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(millis))
        val day = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        return if (day == java.time.LocalDate.now()) time else "$time tomorrow"
    }

    companion object {
        private const val TURN_ON = 0
        private const val OPEN_SETTINGS = 1
        private const val PAUSE = 2
        private const val RESUME = 3
    }
}
