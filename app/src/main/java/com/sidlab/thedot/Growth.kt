package com.sidlab.thedot

/**
 * Turns the Friction stepper into how often the dot grows. Shared by the real dot
 * and the preview in settings, so both always agree.
 *
 * The dot takes STEPS jumps from its starting size to a black screen. The stepper
 * has 7 stops, in steps of 4 swipes per jump:
 *
 *   stop:          0   1   2   3   4   5   6
 *   every N:      28  24  20  16  12   8   4
 *   black after: 336 288 240 192 144  96  48 swipes
 *
 * Stop 0 is Gentle (left), stop 3 Medium (middle), stop 6 Firm (right).
 * New users start on Medium.
 */
object Growth {
    const val STEPS = 12
    const val GENTLE_EVERY = 28
    const val HARSH_EVERY = 4
    const val STEP_SIZE = 4
    const val MAX_STOP = (GENTLE_EVERY - HARSH_EVERY) / STEP_SIZE // 6, so 7 stops
    const val DEFAULT_STOP = 3 // Medium: every 16 swipes

    fun swipesPerStep(stop: Int): Int = GENTLE_EVERY - STEP_SIZE * stop.coerceIn(0, MAX_STOP)

    /** How much bigger each jump makes the dot, so STEPS jumps go from start to cover. */
    fun factorPerStep(startDiameter: Float, coverDiameter: Float): Float =
        if (coverDiameter > startDiameter) {
            Math.pow((coverDiameter / startDiameter).toDouble(), 1.0 / STEPS).toFloat()
        } else {
            1.5f
        }
}
