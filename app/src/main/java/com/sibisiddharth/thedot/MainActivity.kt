package com.sibisiddharth.thedot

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
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView

/**
 * The only screen in the app: says whether The Dot is on, sends you to the
 * Accessibility settings to switch it on, and lets you choose which apps it watches.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var switchButton: TextView
    private lateinit var lastVisit: TextView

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
                "A tiny black dot waits in the corner of the screen. Every swipe of " +
                    "nonstop scrolling makes it grow, until it covers everything and the screen " +
                    "goes black, so your screen time becomes something you can see.",
                15f, grey, topDp = 12,
            ),
        )

        status = text("", 16f, white, topDp = 32)
        column.addView(status)
        lastVisit = text("", 12f, grey, topDp = 6)
        column.addView(lastVisit)

        switchButton = outlinedButton("Turn on in Accessibility settings") {
            // Google Play requires this disclosure, and a clear "yes", before we send
            // anyone to switch on an Accessibility service that isn't an accessibility tool.
            if (isServiceOn()) openAccessibilitySettings() else showDisclosure()
        }
        column.addView(switchButton)

        column.addView(text("GROW EVERY", 12f, grey, topDp = 36))
        val current = Prefs.growEvery(this)
        val growGroup = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        for (every in Prefs.GROW_EVERY_OPTIONS) {
            val label = (if (every == 1) "1 swipe" else "$every swipes") +
                "  ·  black after ${every * DotService.STEPS}"
            growGroup.addView(
                RadioButton(this).apply {
                    id = View.generateViewId()
                    text = label
                    textSize = 16f
                    typeface = mono
                    setTextColor(white)
                    buttonTintList = ColorStateList.valueOf(white)
                    setPadding(dp(8), dp(10), 0, dp(10))
                    isChecked = every == current
                    setOnCheckedChangeListener { _, on ->
                        if (on) Prefs.setGrowEvery(this@MainActivity, every)
                    }
                },
            )
        }
        column.addView(growGroup)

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

        column.addView(text("HOW IT WORKS", 12f, grey, topDp = 36))
        column.addView(
            text(
                "1. Open a watched app. The dot appears near the bottom-right corner.\n" +
                    "2. Swipe, and it grows one step every few swipes (your Grow every setting). " +
                    "Each step is bigger than the last.\n" +
                    "3. Drag it anywhere. It still keeps growing.\n" +
                    "4. After 12 steps the whole screen goes black.\n" +
                    "5. Leave the app and the dot is gone.",
                14f, white, topDp = 8,
            ),
        )

        column.addView(
            text(
                "Switch greyed out in settings? Open Settings > Apps > The Dot, tap the " +
                    "three dots in the top-right corner, choose Allow restricted settings, " +
                    "then try again.",
                12f, grey, topDp = 36,
            ),
        )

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
        status.text = if (on) "●  The Dot is on" else "○  The Dot is off"
        switchButton.text = if (on) "Open Accessibility settings" else "Turn on in Accessibility settings"
        val visit = Prefs.lastVisit(this)
        lastVisit.text = if (visit == null) "Last visit: none yet" else "Last visit: $visit"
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
                    "app has no internet access. The only thing it keeps is a count from your " +
                    "last visit, shown on this screen.\n\n" +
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

    private fun isServiceOn(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val me = ComponentName(this, DotService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    // ---------------------------------------------------------------- helpers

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
