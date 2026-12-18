package com.sibisiddharth.thedot

import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Turns the Intensity slider (0 = Gentle, 100 = Harsh) into how many swipes it
 * takes for the dot to black out the screen. Shared by the real dot and the
 * preview in settings, so both always agree.
 */
object Growth {
    const val GENTLE_SWIPES = 120 // slider all the way left
    const val HARSH_SWIPES = 10   // slider all the way right

    /**
     * Curved, not straight: each step of the slider changes the swipe count by the
     * same proportion, so the slider feels even from end to end.
     */
    fun swipesToBlack(intensity: Int): Int {
        val t = intensity.coerceIn(0, 100) / 100.0
        val swipes = GENTLE_SWIPES * (HARSH_SWIPES.toDouble() / GENTLE_SWIPES).pow(t)
        return swipes.roundToInt().coerceIn(HARSH_SWIPES, GENTLE_SWIPES)
    }

    /** How much bigger each swipe makes the dot, so `total` swipes go from start to cover. */
    fun factorPerSwipe(startDiameter: Float, coverDiameter: Float, total: Int): Float =
        if (coverDiameter > startDiameter && total > 0) {
            (coverDiameter / startDiameter).toDouble().pow(1.0 / total).toFloat()
        } else {
            1.2f
        }
}
