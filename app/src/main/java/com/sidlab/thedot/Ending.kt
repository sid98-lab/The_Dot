package com.sidlab.thedot

/**
 * What happens once the dot has covered the screen. Three versions to compare
 * (an A/B/C test), chosen in settings:
 *
 *  SOFT      Black everywhere except the navigation bar. Leave the app for a short
 *            break (DotService.RESET_AWAY_MS) and the dot starts fresh.
 *  HARSH     The dot draws over everything from the start, navigation bar included.
 *            The way out is the power button: lock, unlock, and the dot starts
 *            fresh. (The hidden buttons and gestures still work underneath, as a
 *            safety net; some phones, like Xiaomi, keep their navigation bar on top.)
 *  COOLDOWN  Black except the navigation bar, and it stays black for a time you
 *            pick, counted from the moment it went black, even if you reopen the app.
 *
 * In every version the dot hides the moment you leave the app, lock the phone or
 * pull down the notification shade, so nobody is ever stuck behind a black screen.
 */
object Ending {
    const val SOFT = 0
    const val HARSH = 1
    const val COOLDOWN = 2
    const val DEFAULT = SOFT

    val NAMES = listOf("Soft", "Harsh", "Cooldown")

    val DESCRIPTIONS = listOf(
        "The screen goes black, but the navigation buttons stay. Close the app and take a short break to start fresh.",
        "The dot covers everything from the start, navigation buttons too. Once it's black, press the power button and unlock to start fresh.",
        "The screen goes black and stays black for the time you pick, even if you reopen the app.",
    )

    /** Lite mode can't draw over the navigation buttons, so Harsh works a little differently there. */
    const val HARSH_LITE =
        "Once it's black, every watched app stays black until you press the power button and unlock. (Lite mode can't cover the navigation buttons.)"

    fun description(ending: Int, lite: Boolean): String =
        if (lite && ending == HARSH) HARSH_LITE else DESCRIPTIONS[ending]

    /** Cooldown lengths in seconds, with their labels. */
    val COOLDOWN_SECONDS = listOf(30, 60, 120, 180, 300)
    val COOLDOWN_LABELS = listOf("30s", "1m", "2m", "3m", "5m")
    const val DEFAULT_COOLDOWN_SECONDS = 30

    // Black-screen copy: reassure, say what happened, say exactly what to do.
    const val TITLE = "Your phone is fine."
    private const val CAUSE = "The dot filled the screen."

    /** The lines under TITLE on the black screen. */
    fun note(ending: Int, secondsLeft: Int = 0): String {
        val away = (DotService.RESET_AWAY_MS / 1000L).toInt()
        val action = when (ending) {
            HARSH -> "Press the power button, then unlock."
            COOLDOWN -> "Back to normal in ${clock(secondsLeft)}."
            else -> "Close the app for $away seconds to reset."
        }
        return "$CAUSE\n$action"
    }

    fun clock(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}
