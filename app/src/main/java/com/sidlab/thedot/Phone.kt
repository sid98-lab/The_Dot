package com.sidlab.thedot

import android.os.Build

/**
 * What Help and the switch-on hints say depends on the phone: menu names and
 * battery settings differ by brand (and a little by Android version). Each brand
 * gets its best general wording; Help always adds a "can't find it?" fallback.
 */
object Phone {

    class Brand(
        /** Shown on Help: "Your phone: Xiaomi · Android 14". */
        val displayName: String,
        /** The Accessibility submenu that lists The Dot. */
        val accessibilityMenu: String,
        /** One line on why the phone may stop The Dot. */
        val batteryNote: String,
        /** What to change so it keeps running. */
        val batterySteps: List<String>,
    )

    fun detect(): Brand {
        val maker = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        return when {
            listOf("xiaomi", "redmi", "poco").any { it in maker } -> Brand(
                displayName = "Xiaomi",
                accessibilityMenu = "Downloaded apps",
                batteryNote = "Xiaomi phones can stop The Dot in the background to save battery. These keep it running:",
                batterySteps = listOf(
                    "Turn Autostart on.",
                    "Set Battery saver to \u201CNo restrictions\u201D.",
                    "Lock The Dot in recent apps: open recents, hold The Dot, then tap the lock.",
                ),
            )
            "samsung" in maker -> Brand(
                displayName = "Samsung",
                accessibilityMenu = "Installed apps",
                batteryNote = "Samsung phones can put apps to sleep to save battery. These keep it running:",
                batterySteps = listOf(
                    "Set Battery to \u201CUnrestricted\u201D.",
                    "Check The Dot isn't in \u201CSleeping apps\u201D (Settings \u203A Battery \u203A Background usage limits).",
                ),
            )
            "vivo" in maker || "iqoo" in maker -> Brand(
                displayName = "Vivo",
                accessibilityMenu = "Downloaded apps",
                batteryNote = "Vivo phones can stop apps in the background to save battery. These keep it running:",
                batterySteps = listOf(
                    "Set Battery to \u201CAllow background activity\u201D.",
                    "Turn Autostart on.",
                ),
            )
            "oneplus" in maker || "oppo" in maker || "realme" in maker -> {
                val name = when {
                    "oneplus" in maker -> "OnePlus"
                    "realme" in maker -> "Realme"
                    else -> "Oppo"
                }
                Brand(
                    displayName = name,
                    accessibilityMenu = "Downloaded apps",
                    batteryNote = "$name phones can stop apps in the background to save battery. These keep it running:",
                    batterySteps = listOf(
                        "Set Battery usage to \u201CAllow background activity\u201D.",
                        "Turn on \u201CAllow auto launch\u201D.",
                    ),
                )
            }
            else -> {
                val name = when {
                    "google" in maker -> "Pixel"
                    "motorola" in maker -> "Motorola"
                    "nothing" in maker -> "Nothing"
                    else -> Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
                }
                Brand(
                    displayName = name,
                    accessibilityMenu = "Downloaded apps",
                    batteryNote = "Some phones stop apps in the background to save battery. This keeps it running:",
                    batterySteps = listOf("Set Battery to \u201CUnrestricted\u201D."),
                )
            }
        }
    }

    /** "Your phone: Xiaomi · Android 14" */
    fun label(brand: Brand = detect()): String =
        "Your phone: ${brand.displayName} \u00B7 Android ${Build.VERSION.RELEASE}"

    /** "Accessibility › Downloaded apps › The Dot › On" */
    fun switchOnPath(brand: Brand = detect()): String =
        "Accessibility \u203A ${brand.accessibilityMenu} \u203A The Dot \u203A On"
}
