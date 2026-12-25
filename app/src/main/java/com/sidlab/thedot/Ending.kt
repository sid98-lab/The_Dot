package com.sidlab.thedot

/**
 * What happens once the dot has covered the screen: Break time.
 *
 * The screen goes black (the navigation buttons stay) and stays black for the time
 * you pick in settings, counted from the moment it went black, even if you reopen
 * the app. Then the dot starts small again.
 *
 * 1.0.0 also had Gentle and Harsh endings; they were removed in 1.0.1 because
 * testers didn't know what "ending" meant, and Break time does Gentle's job. The
 * HARSH / SOFT code paths in DotService are no longer reachable.
 *
 * The dot still hides the moment you leave the app, lock the phone or pull down
 * the notification shade, so nobody is ever stuck behind a black screen.
 */
object Ending {
    const val SOFT = 0
    const val HARSH = 1
    const val COOLDOWN = 2
    const val DEFAULT = COOLDOWN

    /** Break time lengths in seconds, with their labels. */
    val COOLDOWN_SECONDS = listOf(30, 45, 180, 300)
    val COOLDOWN_LABELS = listOf("30s", "45s", "3m", "5m")
    const val DEFAULT_COOLDOWN_SECONDS = 30

    // The black screen: a ring that fills as the break passes, these lines, then a big countdown.
    const val TITLE = "Just relax"
    const val HELPER = "The dot filled the screen.\nIt starts fresh in"

    fun clock(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}
