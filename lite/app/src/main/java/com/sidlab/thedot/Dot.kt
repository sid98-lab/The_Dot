package com.sidlab.thedot

/** The dot's fixed numbers: where it starts, how swipes are counted, animation timing. */
object Dot {
    // Where and how big the dot starts.
    const val START_DP = 12f
    const val START_RIGHT_DP = 17f
    const val START_BOTTOM_DP = 40f // above the navigation bar, beside the app's own tab bar

    // Timing that decides what counts as one swipe.
    const val SWIPE_GAP_MS = 350L
    const val LONG_SCROLL_MS = 700L

    const val GROW_ANIM_MS = 320L
    const val DROP_ANIM_MS = 260L
    const val GHOST_EVERY_MS = 35L

    // How long you must stay out of the app before the dot starts fresh.
    const val RESET_AWAY_MS = 30_000L
}
