package com.sibisiddharth.thedot

/**
 * Turns the Intensity slider into how often the dot grows. Shared by the real dot
 * and the preview in settings, so both always agree.
 *
 * The dot takes STEPS jumps from its starting size to a black screen. The slider
 * has 8 stops, in steps of 4 swipes per jump:
 *
 *   stop:          0   1   2   3   4   5   6   7
 *   every N:      32  28  24  20  16  12   8   4
 *   black after: 384 336 288 240 192 144  96  48 swipes
 *
 * Stop 0 is Gentle (left), stop 7 is Harsh (right). New users start at stop 4 (16).
 */
object Growth {
    const val STEPS = 12
    const val GENTLE_EVERY = 32
    const val HARSH_EVERY = 4
    const val STEP_SIZE = 4
    const val MAX_STOP = (GENTLE_EVERY - HARSH_EVERY) / STEP_SIZE // 7, so 8 stops
    const val DEFAULT_STOP = 4 // every 16 swipes

    fun swipesPerStep(stop: Int): Int = GENTLE_EVERY - STEP_SIZE * stop.coerceIn(0, MAX_STOP)

    /** How much bigger each jump makes the dot, so STEPS jumps go from start to cover. */
    fun factorPerStep(startDiameter: Float, coverDiameter: Float): Float =
        if (coverDiameter > startDiameter) {
            Math.pow((coverDiameter / startDiameter).toDouble(), 1.0 / STEPS).toFloat()
        } else {
            1.5f
        }
}
