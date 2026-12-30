package com.sidlab.thedot

/**
 * The privacy policy, as shown in About › Privacy. Keep it the same as
 * store/privacy-policy.html, the copy Google Play links to.
 */
object Policy {

    const val UPDATED = "Last updated 24 December 2026"

    const val INTRO =
        "The Dot puts a small black dot over the apps you choose. It grows as you scroll, " +
            "until the screen goes black. In short: it doesn't collect, sell or share any " +
            "personal data, and it has no internet access, so nothing can leave your phone."

    /** A section: its heading, then paragraphs; a paragraph starting with "- " is a bullet. */
    class Section(val heading: String, val lines: List<String>)

    val SECTIONS = listOf(
        Section(
            "Accessibility Service",
            listOf(
                "The Dot uses Android's Accessibility Service API. It is not an accessibility tool. It uses it only to:",
                "- know which app is open, so the dot appears only in the apps you choose",
                "- know when that app scrolls, so the dot can grow",
                "- draw the dot on top of that app and let you drag it",
                "It also notices when your finger touches the screen outside the dot, but not where " +
                    "or what you touched. It never reads the text, images or anything else on your " +
                    "screen, and never taps, types or acts for you. You switch it on yourself in " +
                    "Android's Accessibility settings, after The Dot explains it, and can switch it " +
                    "off there at any time.",
            ),
        ),
        Section(
            "No third parties",
            listOf("No ads, no analytics, no account and no third-party code. No one else receives anything from the app."),
        ),
        Section(
            "What stays on your phone",
            listOf(
                "A few small settings: your apps, how fast the dot grows, your break time, how the " +
                    "dot looks (and the photo, if you pick one for it), whether the dot is paused, and " +
                    "light or dark. A photo is copied into The Dot's own private storage. None of it leaves your " +
                    "phone. Clear The Dot's storage or uninstall the app and it's gone. There's nothing " +
                    "stored anywhere else.",
            ),
        ),
        Section(
            "Your choices",
            listOf(
                "Switch The Dot off at any time in Accessibility settings, untick your apps, " +
                    "or uninstall it to remove it completely.",
            ),
        ),
        Section("Children", listOf("The Dot is not directed at children under 13.")),
        Section(
            "Changes",
            listOf(
                "If this policy changes, the new version will appear here and on our privacy policy " +
                    "page, with a new date.",
            ),
        ),
        Section("Contact", listOf("Questions: ${AboutActivity.SUPPORT_EMAIL}")),
    )
}
