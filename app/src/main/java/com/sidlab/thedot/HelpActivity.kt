package com.sidlab.thedot

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout

/**
 * Help, written for the phone it's on: how to switch The Dot on or off, what to do
 * when a UPI app blocks a payment, and how to stop the phone from closing The Dot.
 */
class HelpActivity : Activity() {

    private lateinit var ui: Ui

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        val c = ui.c
        val brand = Phone.detect()
        val column = LinearLayout(this)

        column.addView(ui.backBar { finish() })
        column.addView(ui.title("Help"))
        column.addView(ui.chip(Phone.label(brand), 12))

        // Questions people ask, each answer folded away until you tap it.
        column.addView(ui.label("QUESTIONS", 36))
        column.addView(ui.space(8))
        column.addView(ui.divider())

        faq(column, R.drawable.ic_rupee, "My UPI payment is blocked") { body ->
            body.addView(
                ui.text(
                    "Some UPI and bank apps, like Google Pay, PhonePe and Paytm, block payments while any " +
                        "Accessibility app is on. It's their safety check, not a fault.",
                    14f, c.muted,
                ),
            )
            body.addView(ui.step(1, "Switch The Dot off: tap the button below, then \u201C${brand.accessibilityMenu}\u201D \u203A \u201CThe Dot\u201D \u203A Off.", 12))
            body.addView(ui.step(2, "Make your payment. If it's still blocked, restart your phone and try again."))
            body.addView(ui.step(3, "Open The Dot afterwards to switch it back on."))
            body.addView(ui.button("Open Accessibility settings") { Access.openAccessibilitySettings(this) })
        }

        faq(column, R.drawable.ic_toggle, "How do I switch The Dot on or off?") { body ->
            body.addView(ui.step(1, "Tap the button below. It opens Accessibility.", 0))
            body.addView(ui.step(2, "Tap \u201C${brand.accessibilityMenu}\u201D, then \u201CThe Dot\u201D."))
            body.addView(ui.step(3, "Switch it on, or off."))
            body.addView(ui.button("Open Accessibility settings") { Access.openAccessibilitySettings(this) })
            body.addView(ui.text("Can't find it? In Settings, search for \u201CAccessibility\u201D.", 13f, c.muted, topDp = 10))
        }

        faq(column, R.drawable.ic_battery, "The dot stopped showing up") { body ->
            body.addView(ui.text(brand.batteryNote, 14f, c.muted))
            brand.batterySteps.forEachIndexed { i, line -> body.addView(ui.step(i + 1, line, if (i == 0) 12 else 8)) }
            body.addView(
                ui.button("Open battery settings") {
                    // The Dot's own app page: it holds Battery (and Autostart on Xiaomi and Vivo).
                    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                },
            )
            body.addView(ui.text("Menu names can differ a little between phone models.", 13f, c.muted, topDp = 10))
        }

        faq(column, R.drawable.ic_tune, "Can I change how the dot looks?") { body ->
            body.addView(
                ui.text(
                    "Yes. On the home screen, tap Dot customization to pick its colour or a photo, " +
                        "soften its edge, choose where it starts and how fast it grows.",
                    14f, c.muted,
                ),
            )
            body.addView(
                ui.button("Open Dot customization", icon = R.drawable.ic_tune) {
                    startActivity(Intent(this, CustomizeActivity::class.java))
                },
            )
        }

        column.addView(
            ui.link("Still stuck? Write to us", 40) {
                val subject = "The Dot ${versionName()} help \u00B7 ${brand.displayName}, Android ${Build.VERSION.RELEASE}"
                open(
                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${AboutActivity.SUPPORT_EMAIL}"))
                        .putExtra(Intent.EXTRA_SUBJECT, subject),
                    settingsIfMissing = false,
                )
            },
        )

        ui.page(column)
    }

    /**
     * One question: a row with an icon, the question and a chevron. Tapping it folds the
     * answer open (or shut) underneath, with the chevron turning to match.
     */
    private fun faq(column: LinearLayout, iconRes: Int, question: String, answer: (LinearLayout) -> Unit) {
        val c = ui.c
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(34), 0, 0, ui.dp(20))
            visibility = android.view.View.GONE
            layoutParams = ui.params()
        }
        answer(body)
        val chevron = ui.icon(R.drawable.ic_expand_more, 24, c.muted)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, ui.dp(18), 0, ui.dp(18))
            isClickable = true
            isFocusable = true
            layoutParams = ui.params()
            addView(ui.icon(iconRes, 22))
            addView(
                ui.text(question, 16f).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                        .apply { marginStart = ui.dp(12); marginEnd = ui.dp(12) }
                },
            )
            addView(chevron)
            contentDescription = "$question. Tap to show the answer."
            setOnClickListener {
                val open = body.visibility != android.view.View.VISIBLE
                body.visibility = if (open) android.view.View.VISIBLE else android.view.View.GONE
                chevron.animate().rotation(if (open) 180f else 0f).setDuration(200L).start()
                contentDescription = "$question. " + if (open) "Tap to hide the answer." else "Tap to show the answer."
                if (open) {
                    body.alpha = 0f
                    body.translationY = -ui.dpf(8f)
                    body.animate().alpha(1f).translationY(0f).setDuration(220L).start()
                }
            }
        }
        column.addView(row)
        column.addView(body)
        column.addView(ui.divider())
    }

    /** Opens [intent]; if this phone has no such screen, opens Settings instead (or nothing). */
    private fun open(intent: Intent, settingsIfMissing: Boolean = true) {
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            if (!settingsIfMissing) return
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: ActivityNotFoundException) {
                // Nothing to open on this phone.
            }
        }
    }

    private fun versionName(): String = try {
        val name: String? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0)).versionName
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        }
        name ?: ""
    } catch (e: Exception) {
        ""
    }
}
