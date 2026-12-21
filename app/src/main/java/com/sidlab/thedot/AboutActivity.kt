package com.sidlab.thedot

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * About The Dot: how it works, privacy, version, contact & support, and rating.
 * Everything here is written into the app, so it works without internet.
 */
class AboutActivity : Activity() {

    private val white = Color.WHITE
    private val grey = Color.parseColor("#8A8A8A")
    private val mono: Typeface = Typeface.MONOSPACE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        column.addView(link("\u2190  Back", 14f) { finish() })
        column.addView(text("About The Dot", 28f, white, topDp = 24, bold = true))

        column.addView(text("HOW THE DOT WORKS", 12f, grey, topDp = 32))
        column.addView(
            text(
                "Open an app you chose, and a small black dot appears near the bottom corner.\n\n" +
                    "Every few swipes it grows. Friction sets how many: Gentle waits longer, " +
                    "Firm grows sooner.\n\n" +
                    "Keep scrolling and it covers the screen. What happens then is your Ending: " +
                    "Soft keeps the navigation buttons visible, Harsh covers them too, and Cooldown " +
                    "keeps the screen black for a time you pick.\n\n" +
                    "Going home, locking your phone or pulling down notifications hides the dot " +
                    "straight away, so you're never stuck. A quick peek doesn't reset it: only a " +
                    "short break, about 30 seconds away, starts it fresh.\n\n" +
                    "Auto Dot runs a 14, 30 or 66-day plan that makes the dot stricter by itself, " +
                    "stepping up only after a good day. Pause dot switches it off for 24 hours, " +
                    "then it comes back on its own.\n\n" +
                    "You can drag the dot anywhere. No limits, no notifications.",
                14f, white, topDp = 8,
            ),
        )

        column.addView(text("PRIVACY", 12f, grey, topDp = 32))
        column.addView(
            text(
                "The Dot uses Android's Accessibility Service only to know which app is open, " +
                    "when it scrolls, and to draw the dot on top. It also notices when your finger " +
                    "touches the screen outside the dot, but not where or what you touched.\n\n" +
                    "It never reads what is on your screen and never taps or types for you. It has no " +
                    "internet access, no ads, no analytics and no third-party code, so nothing is " +
                    "collected, shared or sent anywhere. It keeps only your settings and, if you " +
                    "use Auto Dot, your plan's progress, all on this phone. Uninstall the app and " +
                    "they are gone.",
                14f, white, topDp = 8,
            ),
        )
        if (PRIVACY_POLICY_URL.isNotEmpty()) {
            column.addView(link("Read the full privacy policy  \u2192", 14f, topDp = 12) { openUrl(PRIVACY_POLICY_URL) })
        }

        column.addView(text("CONTACT & SUPPORT", 12f, grey, topDp = 32))
        column.addView(
            text("Questions, ideas or something not working? Write to us.", 14f, white, topDp = 8),
        )
        column.addView(link(SUPPORT_EMAIL, 14f, topDp = 8) { email() })

        column.addView(text("RATE THE DOT", 12f, grey, topDp = 32))
        column.addView(
            outlinedButton("Rate on Google Play") { rate() },
        )

        column.addView(text("VERSION", 12f, grey, topDp = 32))
        column.addView(text(versionName(), 14f, white, topDp = 8))

        column.addView(text("Made by SidLab", 12f, grey, topDp = 48))

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0B0B0B"))
            addView(column)
        }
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

    // ---------------------------------------------------------------- actions

    private fun email() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))
            .putExtra(Intent.EXTRA_SUBJECT, "The Dot ${versionName()}")
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // No email app: nothing else to do; the address is shown on screen.
        }
    }

    /** Opens The Dot's page in the Play Store app, or in the browser if Play isn't there. */
    private fun rate() {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: ActivityNotFoundException) {
            openUrl("https://play.google.com/store/apps/details?id=$packageName")
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            // No browser installed.
        }
    }

    private fun versionName(): String {
        val name = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).versionName
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0).versionName
            }
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        return "Version ${name ?: "?"}"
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

    /** Underlined white text that does something when tapped. */
    private fun link(label: String, sizeSp: Float, topDp: Int = 0, onClick: () -> Unit): TextView =
        text(label, sizeSp, white, topDp).apply {
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            setPadding(0, dp(6), 0, dp(6))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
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
            ).apply { topMargin = dp(12) }
        }

    companion object {
        // Support email (shown in the app and the privacy policy) and privacy policy link.
        const val SUPPORT_EMAIL = "sibisiddharthpnl@gmail.com"
        const val PRIVACY_POLICY_URL = "" // your privacy policy link; leave empty to hide the button
    }
}
