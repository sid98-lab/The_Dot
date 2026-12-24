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

        // Turn The Dot on or off
        column.addView(ui.iconTitle(R.drawable.ic_toggle, "Turn The Dot on or off", 36))
        column.addView(ui.step(1, "Tap the button below. It opens Accessibility.", 12))
        column.addView(ui.step(2, "Tap \u201C${brand.accessibilityMenu}\u201D, then \u201CThe Dot\u201D."))
        column.addView(ui.step(3, "Switch it on, or off."))
        column.addView(ui.button("Open Accessibility settings") { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
        column.addView(ui.text("Can't find it? In Settings, search for \u201CAccessibility\u201D.", 13f, c.muted, topDp = 10))

        // Paying with UPI
        column.addView(ui.iconTitle(R.drawable.ic_rupee, "Paying with UPI", 40))
        column.addView(
            ui.text(
                "Some UPI and bank apps, like Google Pay, PhonePe and Paytm, block payments while any " +
                    "Accessibility app is on. It's their safety check, not a fault.",
                14f, c.muted, topDp = 12,
            ),
        )
        column.addView(ui.step(1, "Switch The Dot off (steps above).", 12))
        column.addView(ui.step(2, "Make your payment."))
        column.addView(ui.step(3, "Switch The Dot back on."))

        // Keep it running
        column.addView(ui.iconTitle(R.drawable.ic_battery, "Keep it running", 40))
        column.addView(ui.text(brand.batteryNote, 14f, c.muted, topDp = 12))
        brand.batterySteps.forEachIndexed { i, line -> column.addView(ui.step(i + 1, line, if (i == 0) 12 else 8)) }
        column.addView(
            ui.button("Open battery settings") {
                // The Dot's own app page: it holds Battery (and Autostart on Xiaomi and Vivo).
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            },
        )
        column.addView(ui.text("Menu names can differ a little between phone models.", 13f, c.muted, topDp = 10))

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
