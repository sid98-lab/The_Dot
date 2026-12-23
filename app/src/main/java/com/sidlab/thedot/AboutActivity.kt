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
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * About The Dot, in three pages: About (how it works + links), Privacy, and Contact & support.
 * One activity shows all three; which one depends on the PAGE extra.
 * Everything is written into the app, so it works without internet.
 */
class AboutActivity : Activity() {

    private val white = Color.WHITE
    private val grey = Color.parseColor("#8A8A8A")
    private val line = Color.parseColor("#262626")

    private val fontRegular: Typeface by lazy { Fonts.inter(this) }
    private val fontBold: Typeface by lazy { Fonts.inter(this, Fonts.SEMIBOLD) }

    private lateinit var column: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }
        column.addView(link("\u2190  Back", 14f) { finish() })

        when (intent.getStringExtra(EXTRA_PAGE)) {
            PAGE_PRIVACY -> privacyPage()
            PAGE_CONTACT -> contactPage()
            else -> aboutPage()
        }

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

    // ---------------------------------------------------------------- pages

    private fun aboutPage() {
        column.addView(title("About The Dot"))

        column.addView(label("HOW IT WORKS", topDp = 36))
        HOW_IT_WORKS.forEachIndexed { i, line -> column.addView(step(i + 1, line)) }

        column.addView(space(36))
        column.addView(divider())
        column.addView(row("Privacy") { open(PAGE_PRIVACY) })
        column.addView(divider())
        column.addView(row("Contact & support") { open(PAGE_CONTACT) })
        column.addView(divider())
        column.addView(row("Rate on Google Play") { rate() })
        column.addView(divider())

        column.addView(text("${versionName()}  \u00B7  Made by SidLab", 13f, grey, topDp = 32))
    }

    private fun privacyPage() {
        column.addView(title("Privacy"))
        column.addView(text("The Dot works only on your phone. Nothing leaves it.", 16f, white, topDp = 16))

        column.addView(label("WHAT IT USES", topDp = 36))
        column.addView(
            text(
                "Full mode: Android's Accessibility Service, only to know which app is open, when it " +
                    "scrolls, and that your finger touched the screen. Not where, and not what. " +
                    "It also lets the dot be drawn on top.",
                15f, white, topDp = 10,
            ),
        )
        column.addView(
            text(
                "Lite mode: Usage access, only to know which app is open, and permission to display " +
                    "over other apps, to draw the dot. It also notices that your finger touched the " +
                    "screen. Not where, and not what.",
                15f, white, topDp = 12,
            ),
        )

        column.addView(label("WHAT IT NEVER DOES", topDp = 32))
        for (item in listOf(
            "Read what's on your screen",
            "Tap or type for you",
            "Go online. It has no internet access",
            "Show ads, track you or use third-party code",
        )) {
            column.addView(bullet(item))
        }

        column.addView(label("WHAT IT KEEPS", topDp = 32))
        column.addView(
            text(
                "Your settings and, if you use Auto Dot, your plan's progress. Both stay on this " +
                    "phone. Uninstall the app and they're gone.",
                15f, white, topDp = 10,
            ),
        )

        if (PRIVACY_POLICY_URL.isNotEmpty()) {
            column.addView(link("Read the full privacy policy  \u2192", 14f, topDp = 24) { openUrl(PRIVACY_POLICY_URL) })
        }
        column.addView(text("Questions about privacy? Write to $SUPPORT_EMAIL", 13f, grey, topDp = 40))
    }

    private fun contactPage() {
        column.addView(title("Contact & support"))
        column.addView(
            text("Questions, ideas, or something not working? Write to us.", 16f, white, topDp = 16),
        )

        column.addView(label("EMAIL", topDp = 36))
        column.addView(
            text(SUPPORT_EMAIL, 16f, white, topDp = 10).apply { setTextIsSelectable(true) },
        )
        column.addView(outlinedButton("Send an email") { email() })

        column.addView(
            text("Tip: mention your phone model. It helps us fix things faster.", 13f, grey, topDp = 16),
        )
        column.addView(text("${versionName()}  \u00B7  Made by SidLab", 13f, grey, topDp = 40))
    }

    // ---------------------------------------------------------------- actions

    private fun open(page: String) {
        startActivity(Intent(this, AboutActivity::class.java).putExtra(EXTRA_PAGE, page))
    }

    private fun email() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$SUPPORT_EMAIL"))
            .putExtra(Intent.EXTRA_SUBJECT, "The Dot ${versionName()}")
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // No email app: the address is on screen and can be copied.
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

    private fun params(topDp: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(topDp) }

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
        setLineSpacing(0f, 1.3f)
        layoutParams = params(topDp)
    }

    private fun title(value: String): TextView =
        text(value, 28f, white, topDp = 24, bold = true).apply { letterSpacing = -0.02f }

    /** Small grey capitals above a section. */
    private fun label(value: String, topDp: Int): TextView =
        text(value, 12f, grey, topDp = topDp).apply { letterSpacing = 0.08f }

    /** "1   Open an app you picked..." */
    private fun step(number: Int, value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = params(14)
            addView(
                text("$number", 15f, grey).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT)
                },
            )
            addView(
                text(value, 15f, white).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                },
            )
        }

    private fun bullet(value: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = params(10)
            addView(
                text("\u2014", 15f, grey).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT)
                },
            )
            addView(
                text(value, 15f, white).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                },
            )
        }

    /** A full-width tappable row: label on the left, arrow on the right. */
    private fun row(value: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = params()
            setPadding(0, dp(18), 0, dp(18))
            addView(
                text(value, 16f, white).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                },
            )
            addView(
                text("\u2192", 16f, grey).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    )
                },
            )
            isClickable = true
            isFocusable = true
            contentDescription = value
            setOnClickListener { onClick() }
        }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(line)
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun space(heightDp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp))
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
            layoutParams = params(20)
        }

    companion object {
        // Support email (shown in the app and the privacy policy) and privacy policy link.
        const val SUPPORT_EMAIL = "sibisiddharthpnl@gmail.com"
        const val PRIVACY_POLICY_URL = "" // your privacy policy link; leave empty to hide the link

        const val EXTRA_PAGE = "page"
        const val PAGE_PRIVACY = "privacy"
        const val PAGE_CONTACT = "contact"

        /** The whole "how it works", in four short lines. */
        val HOW_IT_WORKS = listOf(
            "Open an app you picked. A small dot appears.",
            "Scroll, and it grows.",
            "Keep going, and the screen goes black.",
            "Step away for 30 seconds. It starts fresh.",
        )
    }
}
