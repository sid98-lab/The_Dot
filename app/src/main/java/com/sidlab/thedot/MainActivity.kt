package com.sidlab.thedot

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * The only screen in the app: says whether The Dot is on, sends you to the
 * Accessibility settings to switch it on, and lets you choose which apps it watches.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var switchButton: TextView

    private val white = Color.WHITE
    private val grey = Color.parseColor("#8A8A8A")
    private val mono: Typeface = Typeface.MONOSPACE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        column.addView(text("The Dot", 34f, white, bold = true))
        column.addView(
            text(
                "A dot that grows as you scroll, until your screen goes black.",
                15f, grey, topDp = 12,
            ),
        )

        status = text("", 16f, white, topDp = 32)
        column.addView(status)

        switchButton = outlinedButton("Turn on in Accessibility settings") {
            // Google Play requires this disclosure, and a clear "yes", before we send
            // anyone to switch on an Accessibility service that isn't an accessibility tool.
            if (isServiceOn()) openAccessibilitySettings() else showDisclosure()
        }
        column.addView(switchButton)

        column.addView(text("FRICTION", 12f, grey, topDp = 36))
        val preview = PreviewView(this).apply {
            intensity = Prefs.intensity(this@MainActivity)
            layoutParams = LinearLayout.LayoutParams(dp(112), dp(224)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(16)
            }
        }
        column.addView(preview)
        column.addView(
            SeekBar(this).apply {
                max = Growth.MAX_STOP // 8 stops: every 32, 28, 24, 20, 16, 12, 8, 4 swipes
                progress = Prefs.intensity(this@MainActivity)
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
            },
        )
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

        // Ending: what happens once the dot covers the screen (an A/B/C test).
        column.addView(text("ENDING", 12f, grey, topDp = 36))
        val endingNote = text("", 13f, grey, topDp = 4)
        val cooldownRow = RadioGroup(this).apply {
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
        fun showEnding(ending: Int) {
            endingNote.text = Ending.DESCRIPTIONS[ending]
            cooldownRow.visibility = if (ending == Ending.COOLDOWN) View.VISIBLE else View.GONE
        }
        val endingNow = Prefs.ending(this)
        column.addView(
            RadioGroup(this).apply {
                orientation = RadioGroup.VERTICAL
                Ending.NAMES.forEachIndexed { ending, name ->
                    addView(
                        radio(name, ending == endingNow) {
                            Prefs.setEnding(this@MainActivity, ending)
                            showEnding(ending)
                        },
                    )
                }
            },
        )
        column.addView(endingNote)
        column.addView(cooldownRow)
        showEnding(endingNow)

        column.addView(text("WATCH THESE APPS", 12f, grey, topDp = 36))
        val targets = Prefs.targets(this)
        for ((pkg, label) in Prefs.APPS) {
            column.addView(
                CheckBox(this).apply {
                    text = label
                    textSize = 16f
                    typeface = mono
                    setTextColor(white)
                    buttonTintList = ColorStateList.valueOf(white)
                    isChecked = pkg in targets
                    setPadding(dp(8), dp(10), 0, dp(10))
                    setOnCheckedChangeListener { _, on -> Prefs.setTarget(this@MainActivity, pkg, on) }
                },
            )
        }

        column.addView(
            outlinedButton("About The Dot") {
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
        val on = isServiceOn()
        status.text = when {
            !on -> "○  The Dot is off"
            isServiceRunning() -> "●  The Dot is on"
            // Switched on, but Android (or a battery saver) has stopped it.
            else -> "▲  The Dot has stopped. Switch it off and on again in Accessibility settings."
        }
        switchButton.text = if (on) "Open Accessibility settings" else "Turn on in Accessibility settings"
    }

    private fun showDisclosure() {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("The Dot uses Accessibility")
            .setMessage(
                "The Dot uses Android's Accessibility Service API. It is not an " +
                    "accessibility tool. It uses this API only to:\n\n" +
                    "• know which app is open, so the dot shows only in the apps you choose\n" +
                    "• know when that app scrolls, to count your swipes and grow the dot\n" +
                    "• draw the dot on top of that app and let you drag it\n\n" +
                    "It also notices when your finger touches the screen outside the dot, " +
                    "but not where you touched or what you touched.\n\n" +
                    "The Dot never reads what is on your screen and never taps or types for " +
                    "you. Nothing is collected or shared, and nothing leaves your phone. The " +
                    "app has no internet access. The only things it keeps are your settings.\n\n" +
                    "Tap Agree, then switch on The Dot on the next screen.",
            )
            .setPositiveButton("Agree") { _, _ -> openAccessibilitySettings() }
            .setNegativeButton("No thanks", null)
            .show()
    }

    private fun openAccessibilitySettings() {
        startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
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

    // ---------------------------------------------------------------- helpers

    /** A white radio button; onPick runs when it becomes selected. */
    private fun radio(label: String, checked: Boolean, onPick: () -> Unit): RadioButton =
        RadioButton(this).apply {
            id = View.generateViewId()
            text = label
            textSize = 15f
            typeface = mono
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
        typeface = if (bold) Typeface.create(mono, Typeface.BOLD) else mono
        setLineSpacing(0f, 1.25f)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(topDp) }
    }

    private fun outlinedButton(label: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 15f
            typeface = mono
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setStroke(dp(1), white)
                cornerRadius = dp(2).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(16) }
        }
}
