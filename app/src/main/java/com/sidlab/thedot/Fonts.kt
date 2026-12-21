package com.sidlab.thedot

import android.content.Context
import android.graphics.Typeface

/**
 * Inter, bundled in assets/fonts (SIL Open Font License, see Inter-OFL.txt).
 * It's one variable font file, so each weight is picked with the 'wght' axis.
 */
object Fonts {
    const val REGULAR = 400
    const val MEDIUM = 500
    const val SEMIBOLD = 600
    const val BOLD = 700

    private val cache = HashMap<Int, Typeface>()

    fun inter(context: Context, weight: Int = REGULAR): Typeface =
        cache.getOrPut(weight) {
            try {
                Typeface.Builder(context.assets, "fonts/Inter.ttf")
                    .setFontVariationSettings("'wght' $weight")
                    .setFallback("sans-serif")
                    .build() ?: Typeface.SANS_SERIF
            } catch (e: Exception) {
                Typeface.SANS_SERIF
            }
        }
}
