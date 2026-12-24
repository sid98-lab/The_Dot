package com.sidlab.thedot

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView

/**
 * The settings screen: status, switching on, pausing, Friction, what happens when
 * it's full, and which apps the dot watches. Help and the theme switch sit top right.
 */
class MainActivity : Activity() {

    private lateinit var ui: Ui
    private lateinit var statusDot: StatusDotView
    private lateinit var statusText: TextView
    private lateinit var noteAbove: TextView
    private lateinit var mainButton: DotButton
    private lateinit var noteBelow: TextView
    private lateinit var preview: PreviewView
    private lateinit var stepper: FrictionStepper
    private lateinit var endingNote: TextView
    private lateinit var cooldownRow: RadioGroup
    private var endingNow = Ending.DEFAULT
    private var darkAtStart = false

    /** What the main button does right now. */
    private var action = TURN_ON

    /** Refreshes the screen when a timed pause ends while it's open. */
    private val pauseEnds = Runnable { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                    ui.iconButton(R.drawable.ic_help, "Help") {
                        startActivity(Intent(this@MainActivity, HelpActivity::class.java))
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
        noteAbove = ui.text("", 13f, c.muted, topDp = 10)
        column.addView(noteAbove)
        mainButton = ui.button("Turn on The Dot") { onMainButton() }
        column.addView(mainButton)
        noteBelow = ui.text("", 13f, c.muted, topDp = 10)
        column.addView(noteBelow)

        // Friction: the live preview and the 7-stop stepper.
        column.addView(ui.label("FRICTION", 36))
        val stopNow = AutoDot.effectiveStop(this)
        preview = PreviewView(this).apply {
            setColors(c.text, c.screen)
            intensity = stopNow
            layoutParams = LinearLayout.LayoutParams(ui.dp(112), ui.dp(224)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = ui.dp(16)
            }
        }
        column.addView(preview)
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
        column.addView(stepper)

        // When it's full: Gentle, Harsh or Cooldown.
        column.addView(ui.label("WHEN IT'S FULL", 36))
        endingNow = Prefs.ending(this)
        column.addView(
            RadioGroup(this).apply {
                orientation = RadioGroup.VERTICAL
                layoutParams = ui.params(4)
                Ending.NAMES.forEachIndexed { ending, name ->
                    addView(
                        ui.radio(name, ending == endingNow) {
                            Prefs.setEnding(this@MainActivity, ending)
                            endingNow = ending
                            showEnding()
                        },
                    )
                }
            },
        )
        endingNote = ui.text("", 13f, c.muted, topDp = 4)
        column.addView(endingNote)
        cooldownRow = RadioGroup(this).apply {
            orientation = RadioGroup.HORIZONTAL
            layoutParams = ui.params(4)
            val current = Prefs.cooldownSeconds(this@MainActivity)
            Ending.COOLDOWN_SECONDS.forEachIndexed { i, seconds ->
                addView(
                    ui.radio(Ending.COOLDOWN_LABELS[i], seconds == current) {
                        Prefs.setCooldownSeconds(this@MainActivity, seconds)
                    },
                )
            }
        }
        column.addView(cooldownRow)
        showEnding()

        // Which apps it watches.
        column.addView(ui.label("WATCH THESE APPS", 36))
        val targets = Prefs.targets(this)
        for ((pkg, name) in Prefs.APPS) {
            column.addView(ui.checkbox(name, pkg in targets) { on -> Prefs.setTarget(this, pkg, on) })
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
                show(noteAbove, null)
                mainButton.text = "Turn on The Dot"
                show(noteBelow, Phone.switchOnPath())
                action = TURN_ON
            }
            !running -> {
                // Switched on in settings, but the phone (or a battery saver) has stopped it.
                statusDot.state = StatusDotView.OFF
                statusText.text = "The Dot has stopped"
                show(noteAbove, null)
                mainButton.text = "Open Accessibility settings"
                show(noteBelow, "Your phone stopped it. Switch it off and on again there, or tap ? for help.")
                action = OPEN_SETTINGS
            }
            paused -> {
                statusDot.state = StatusDotView.PAUSED
                statusText.text = "The Dot is paused"
                val until = AutoDot.pausedUntil(this)
                if (AutoDot.pausedUntilResumed(this)) {
                    show(noteAbove, "Paused until you resume it.")
                } else {
                    show(noteAbove, "Paused until ${whenText(until)}. It comes back on by itself.")
                    statusText.postDelayed(pauseEnds, (until - System.currentTimeMillis() + 500L).coerceAtLeast(500L))
                }
                mainButton.text = "Resume now"
                show(noteBelow, null)
                action = RESUME
            }
            else -> {
                statusDot.state = StatusDotView.ON
                statusText.text = "The Dot is on"
                show(noteAbove, null)
                mainButton.text = "Pause the dot"
                show(noteBelow, "To switch it off, tap ? for the steps.")
                action = PAUSE
            }
        }
        mainButton.contentDescription = mainButton.text
    }

    private fun show(view: TextView, value: String?) {
        view.visibility = if (value == null) View.GONE else View.VISIBLE
        if (value != null) view.text = value
    }

    private fun showEnding() {
        endingNote.text = Ending.DESCRIPTIONS[endingNow]
        cooldownRow.visibility = if (endingNow == Ending.COOLDOWN) View.VISIBLE else View.GONE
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
        ui.showDialog { body, dialog ->
            body.addView(ui.text("Pause the dot", 16f, bold = true))
            body.addView(ui.text("For how long?", 13f, ui.c.muted, topDp = 6))
            body.addView(ui.space(8))
            AutoDot.PAUSE_OPTIONS.forEachIndexed { i, length ->
                body.addView(
                    ui.text(AutoDot.PAUSE_LABELS[i], 16f).apply {
                        setPadding(0, ui.dp(13), 0, ui.dp(13))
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
                ui.text("CANCEL", 13f, ui.c.muted, topDp = 4).apply {
                    gravity = Gravity.END
                    letterSpacing = 0.04f
                    setPadding(0, ui.dp(10), 0, 0)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { dialog.dismiss() }
                },
            )
        }
    }

    // ---------------------------------------------------------------- Accessibility

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /**
     * Switched on in settings is not the same as running: some phones stop the
     * service (after an update, or to save battery) while the switch still says on.
     * Android only lists services it is actually running here.
     */
    private fun isServiceRunning(): Boolean {
        val am = getSystemService(AccessibilityManager::class.java) ?: return false
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            it.resolveInfo?.serviceInfo?.let { info ->
                info.packageName == packageName && info.name == DotService::class.java.name
            } == true
        }
    }

    private fun isServiceOn(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val me = ComponentName(this, DotService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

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
