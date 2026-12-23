package com.sidlab.thedot

import android.content.Context

/** Which apps The Dot watches. Instagram is on by default. */
object Prefs {

    /** Package name to the name shown in the app. */
    val APPS: List<Pair<String, String>> = listOf(
        "com.instagram.android" to "Instagram",
        "com.google.android.youtube" to "YouTube",
        "com.facebook.katana" to "Facebook",
        "com.snapchat.android" to "Snapchat",
        "com.twitter.android" to "X",
        "com.reddit.frontpage" to "Reddit",
    )

    private const val FILE = "the_dot"
    private const val KEY_TARGETS = "targets"
    private val DEFAULT = setOf("com.instagram.android")

    fun targets(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_TARGETS, DEFAULT)?.toSet() ?: DEFAULT
    }

    /** Intensity slider stop: 0 = Gentle (grow every 32 swipes) ... 7 = Harsh (every 4). */
    private const val KEY_INTENSITY = "intensity_stop" // new scale, so old saved values don't carry over

    fun intensity(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_INTENSITY, Growth.DEFAULT_STOP)
            .coerceIn(0, Growth.MAX_STOP)

    fun setIntensity(context: Context, stop: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_INTENSITY, stop.coerceIn(0, Growth.MAX_STOP))
            .apply()
    }

    /** Which ending to use once the dot covers the screen (see Ending). */
    private const val KEY_ENDING = "ending"
    private const val KEY_COOLDOWN = "cooldown_seconds"

    fun ending(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_ENDING, Ending.DEFAULT)
            .takeIf { it in Ending.SOFT..Ending.COOLDOWN } ?: Ending.DEFAULT

    fun setEnding(context: Context, ending: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ENDING, ending)
            .apply()
    }

    fun cooldownSeconds(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_COOLDOWN, Ending.DEFAULT_COOLDOWN_SECONDS)
            .takeIf { it in Ending.COOLDOWN_SECONDS } ?: Ending.DEFAULT_COOLDOWN_SECONDS

    fun setCooldownSeconds(context: Context, seconds: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_COOLDOWN, seconds)
            .apply()
    }

    fun setTarget(context: Context, pkg: String, on: Boolean) {
        val next = targets(context).toMutableSet()
        if (on) next.add(pkg) else next.remove(pkg)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_TARGETS, next)
            .apply()
    }

    /**
     * How The Dot runs: FULL uses Accessibility (DotService), LITE uses Usage access
     * plus "Display over other apps" (LiteService), so UPI and bank apps don't object.
     */
    const val MODE_FULL = 0
    const val MODE_LITE = 1
    private const val KEY_MODE = "mode"
    private const val KEY_LITE_ON = "lite_on"

    fun mode(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY_MODE, MODE_FULL)

    fun isLite(context: Context): Boolean = mode(context) == MODE_LITE

    fun setMode(context: Context, mode: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(KEY_MODE, mode).apply()
    }

    /** Lite mode switched on by the user (it starts again after a restart). */
    fun liteOn(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_LITE_ON, false)

    fun setLiteOn(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_LITE_ON, on).apply()
    }
}
