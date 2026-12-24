package com.sidlab.thedot

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout

/**
 * About The Dot: a short intro, then Privacy (the full policy, in a sheet that
 * scrolls), Contact & support (a small sheet) and Rate on Google Play.
 * Everything is written into the app, so it works without internet.
 */
class AboutActivity : Activity() {

    private lateinit var ui: Ui

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        val c = ui.c
        val column = LinearLayout(this)

        column.addView(ui.backBar { finish() })
        column.addView(ui.title("About The Dot"))
        column.addView(
            ui.text(
                "The Dot is a small black dot that sits on top of the apps you scroll the most. " +
                    "The longer you scroll, the bigger it grows, until the screen goes black and " +
                    "it's time to look up. Step away for a bit and it starts fresh.",
                15f, c.muted, topDp = 16,
            ),
        )

        column.addView(ui.space(36))
        column.addView(ui.divider())
        column.addView(ui.row("Privacy") { showPrivacy() })
        column.addView(ui.divider())
        column.addView(ui.row("Contact & support") { showContact() })
        column.addView(ui.divider())
        column.addView(ui.row("Rate on Google Play") { rate() })
        column.addView(ui.divider())

        column.addView(ui.text("Version ${versionName()}  \u00B7  Made by SidLab", 13f, c.muted, topDp = 32))

        ui.page(column)
    }

    /** The full privacy policy, the same text Google Play links to. */
    private fun showPrivacy() {
        val c = ui.c
        ui.showSheet(scrolls = true) { body, _ ->
            body.addView(ui.text("Privacy policy", 28f, bold = true))
            body.addView(ui.text("The Dot \u00B7 Made by SidLab \u00B7 ${Policy.UPDATED}", 13f, c.muted, topDp = 6))
            body.addView(ui.text(Policy.INTRO, 14f, c.muted, topDp = 16))
            for (section in Policy.SECTIONS) {
                body.addView(ui.text(section.heading, 16f, bold = true, topDp = 22))
                section.lines.forEachIndexed { i, line ->
                    val bullet = line.startsWith("- ")
                    val afterBullet = i > 0 && section.lines[i - 1].startsWith("- ")
                    // Spacing from the Figma sheet: 12 under a heading, 6 between bullets, 4 after them.
                    val top = when {
                        i == 0 -> 12
                        !bullet && afterBullet -> 4
                        else -> 6
                    }
                    if (bullet) {
                        body.addView(
                            LinearLayout(this).apply {
                                orientation = LinearLayout.HORIZONTAL
                                layoutParams = ui.params(top)
                                addView(
                                    ui.text("\u2014", 14f, c.muted).apply {
                                        layoutParams = LinearLayout.LayoutParams(ui.dp(14), LinearLayout.LayoutParams.WRAP_CONTENT)
                                            .apply { marginEnd = ui.dp(10) }
                                    },
                                )
                                addView(
                                    ui.text(line.removePrefix("- "), 14f, c.muted).apply {
                                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                                    },
                                )
                            },
                        )
                    } else {
                        body.addView(ui.text(line, 14f, c.muted, topDp = top))
                    }
                }
            }
        }
    }

    private fun showContact() {
        val c = ui.c
        ui.showSheet(scrolls = false) { body, _ ->
            body.addView(ui.text("Contact & support", 28f, bold = true))
            body.addView(ui.text("Questions, ideas, or something not working? Write to us.", 14f, c.muted, topDp = 8))
            body.addView(ui.label("EMAIL", 20))
            body.addView(ui.text(SUPPORT_EMAIL, 16f, topDp = 8).apply { setTextIsSelectable(true) })
            body.addView(ui.button("Send an email") { email() })
            body.addView(ui.text("Tip: mention your phone model. It helps us fix things faster.", 13f, c.muted, topDp = 12))
        }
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
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
            } catch (e2: ActivityNotFoundException) {
                // No browser installed.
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
        name ?: "?"
    } catch (e: Exception) {
        "?"
    }

    companion object {
        // Support email, shown in the app and the privacy policy.
        const val SUPPORT_EMAIL = "sibisiddharthpnl@gmail.com"
    }
}
