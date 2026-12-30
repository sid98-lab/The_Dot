package com.sidlab.thedot

import android.content.Context

/** The Dot's settings, all kept on the phone: apps, Friction, ending, theme. */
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

    /** Friction stop: 0 = Gentle (grow every 28 swipes) ... 6 = Firm (every 4). */
    private const val KEY_INTENSITY = "friction_stop"
    // 1.0.0 had 8 stops (every 32 ... 4 swipes) saved under this key.
    private const val KEY_OLD_INTENSITY = "intensity_stop"

    fun intensity(context: Context): Int {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_INTENSITY) && prefs.contains(KEY_OLD_INTENSITY)) {
            // Same number of swipes where it still exists; 32 becomes 28, the gentlest now.
            val old = prefs.getInt(KEY_OLD_INTENSITY, Growth.DEFAULT_STOP + 1)
            prefs.edit()
                .putInt(KEY_INTENSITY, (old - 1).coerceIn(0, Growth.MAX_STOP))
                .remove(KEY_OLD_INTENSITY)
                .apply()
        }
        return prefs.getInt(KEY_INTENSITY, Growth.DEFAULT_STOP).coerceIn(0, Growth.MAX_STOP)
    }

    fun setIntensity(context: Context, stop: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_INTENSITY, stop.coerceIn(0, Growth.MAX_STOP))
            .apply()
    }

    /** Which ending to use once the dot covers the screen (see Ending). */
    private const val KEY_ENDING = "ending"
    private const val KEY_COOLDOWN = "cooldown_seconds"

    /** Only Break time is left (1.0.1); Gentle and Harsh users move to it. */
    @Suppress("UNUSED_PARAMETER")
    fun ending(context: Context): Int = Ending.COOLDOWN

    fun setEnding(context: Context, ending: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ENDING, ending)
            .apply()
    }

    /** Break time, in seconds. A 1.0.0 choice that's gone (1m, 2m) moves to the nearest one. */
    fun cooldownSeconds(context: Context): Int {
        val saved = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_COOLDOWN, Ending.DEFAULT_COOLDOWN_SECONDS)
        return Ending.COOLDOWN_SECONDS.minByOrNull { kotlin.math.abs(it - saved) } ?: Ending.DEFAULT_COOLDOWN_SECONDS
    }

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

    /** Light or dark. SYSTEM follows the phone's own setting until you pick one. */
    const val THEME_SYSTEM = 0
    const val THEME_DARK = 1
    const val THEME_LIGHT = 2
    private const val KEY_THEME = "theme"

    fun theme(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY_THEME, THEME_SYSTEM)

    fun setTheme(context: Context, theme: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(KEY_THEME, theme).apply()
    }

    // ---------------------------------------------------------------- onboarding

    private const val KEY_ONBOARDED = "onboarded"
    private const val KEY_ONBOARD_STEP = "onboard_step"

    /** The three welcome screens are done (or were skipped by an upgrade that's already set up). */
    fun onboarded(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_ONBOARDED, false)

    fun setOnboarded(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ONBOARDED, true).remove(KEY_ONBOARD_STEP).apply()
    }

    /** Which welcome screen to come back to, if the person left halfway. */
    fun onboardStep(context: Context): Int =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt(KEY_ONBOARD_STEP, 0)

    fun setOnboardStep(context: Context, step: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt(KEY_ONBOARD_STEP, step).apply()
    }

    // ---------------------------------------------------------------- dot customization

    private const val KEY_DOT_COLOR = "dot_color"
    private const val KEY_DOT_IMAGE = "dot_image"
    private const val KEY_DOT_OPACITY = "dot_opacity"
    private const val KEY_DOT_POSITION = "dot_position"
    private const val KEY_SPEED_START = "dot_speed_start"
    private const val KEY_SPEED_END = "dot_speed_end"

    /** Keys whose change should redraw the dot right away. */
    val LOOK_KEYS = setOf(KEY_DOT_COLOR, KEY_DOT_IMAGE, KEY_DOT_OPACITY)

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun dotColor(context: Context): Int = prefs(context).getInt(KEY_DOT_COLOR, 0)
    fun setDotColor(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_DOT_COLOR, index).putBoolean(KEY_DOT_IMAGE, false).apply()
    }

    fun dotUsesImage(context: Context): Boolean = prefs(context).getBoolean(KEY_DOT_IMAGE, false)
    fun setDotUsesImage(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(KEY_DOT_IMAGE, on).apply()
    }

    fun dotOpacity(context: Context): Int =
        prefs(context).getInt(KEY_DOT_OPACITY, DotLook.DEFAULT_OPACITY).coerceIn(0, DotLook.OPACITY_STOPS - 1)
    fun setDotOpacity(context: Context, stop: Int) {
        prefs(context).edit().putInt(KEY_DOT_OPACITY, stop).apply()
    }

    fun dotPosition(context: Context): Int =
        prefs(context).getInt(KEY_DOT_POSITION, DotLook.DEFAULT_POSITION).coerceIn(0, DotLook.POSITION_LABELS.size - 1)
    fun setDotPosition(context: Context, position: Int) {
        prefs(context).edit().putInt(KEY_DOT_POSITION, position).apply()
    }

    fun speedStart(context: Context): Int =
        prefs(context).getInt(KEY_SPEED_START, DotLook.DEFAULT_SPEED).coerceIn(0, DotLook.SPEED_STOPS - 1)
    fun setSpeedStart(context: Context, stop: Int) {
        prefs(context).edit().putInt(KEY_SPEED_START, stop).apply()
    }

    fun speedEnd(context: Context): Int =
        prefs(context).getInt(KEY_SPEED_END, DotLook.DEFAULT_SPEED).coerceIn(0, DotLook.SPEED_STOPS - 1)
    fun setSpeedEnd(context: Context, stop: Int) {
        prefs(context).edit().putInt(KEY_SPEED_END, stop).apply()
    }

    /** Back to the plain black dot, bottom right, normal speed. Removes the photo too. */
    fun resetLook(context: Context) {
        prefs(context).edit()
            .remove(KEY_DOT_COLOR).remove(KEY_DOT_IMAGE).remove(KEY_DOT_OPACITY)
            .remove(KEY_DOT_POSITION).remove(KEY_SPEED_START).remove(KEY_SPEED_END)
            .apply()
        DotLook.imageFile(context).delete()
    }

    fun listen(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unlisten(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }
}
