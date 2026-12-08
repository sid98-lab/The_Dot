package com.sibisiddharth.thedot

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

    /** "Grow every" choices: the dot takes one step bigger every this many swipes. */
    val GROW_EVERY_OPTIONS = listOf(1, 2, 4, 8)
    private const val KEY_GROW_EVERY = "grow_every"
    private const val DEFAULT_GROW_EVERY = 4

    fun growEvery(context: Context): Int {
        val value = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getInt(KEY_GROW_EVERY, DEFAULT_GROW_EVERY)
        return if (value in GROW_EVERY_OPTIONS) value else DEFAULT_GROW_EVERY
    }

    fun setGrowEvery(context: Context, swipes: Int) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_GROW_EVERY, swipes)
            .apply()
    }

    /** A one-line summary of the last visit to a watched app, for troubleshooting. */
    fun saveLastVisit(context: Context, summary: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_VISIT, summary)
            .apply()
    }

    fun lastVisit(context: Context): String? =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_LAST_VISIT, null)

    private const val KEY_LAST_VISIT = "last_visit"

    fun setTarget(context: Context, pkg: String, on: Boolean) {
        val next = targets(context).toMutableSet()
        if (on) next.add(pkg) else next.remove(pkg)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_TARGETS, next)
            .apply()
    }
}
