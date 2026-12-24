package com.sidlab.thedot

import android.content.Context
import java.time.LocalDate
import java.time.ZoneId

/**
 * Auto Dot: a plan of 14, 30 or 66 days in which The Dot gets stricter by itself.
 *
 *  - It starts at Gentle (grow every 32 swipes) and steps toward Firm (every 4).
 *  - It only steps up after a good day: the screen went black once or not at all,
 *    and the dot wasn't paused. After a bad day it holds the same level.
 *  - It never runs ahead of the plan's schedule, so it reaches Firm near the end.
 *  - While a plan runs, the Friction slider is locked.
 *  - When the plan ends, the slider unlocks at the level reached.
 *
 * Auto Dot is hidden in 1.0.1 (ENABLED = false), kept for a later in-app purchase.
 * While hidden it changes nothing: the dot uses your own Friction setting.
 *
 * Pause dot: switches the dot off for 15 minutes, 1 hour, 2 hours, or until you
 * resume it. A paused day doesn't count as a good day.
 *
 * Everything here stays on the phone, in the app's own settings.
 */
object AutoDot {

    val PLANS = listOf(14, 30, 66)
    val PLAN_LABELS = listOf("14 days", "30 days", "66 days \u00B7 habit")

    /** A day is good if the screen went black this many times or fewer. */
    const val GOOD_DAY_MAX_BLACKS = 1

    /** Off in 1.0.1: no plan UI, and plans have no effect. */
    const val ENABLED = false

    /** Pause lengths offered, in ms. UNTIL_RESUMED = until you tap Resume. */
    const val UNTIL_RESUMED = Long.MAX_VALUE
    val PAUSE_OPTIONS = listOf(15L * 60_000, 60L * 60_000, 120L * 60_000, UNTIL_RESUMED)
    val PAUSE_LABELS = listOf("For 15 minutes", "For 1 hour", "For 2 hours", "Until I resume")

    private const val FILE = "the_dot_auto"
    private const val K_DAYS = "plan_days"           // 0 = no plan running
    private const val K_START = "plan_start_day"     // epoch day the plan started
    private const val K_STOP = "plan_stop"           // current Friction stop, 0..Growth.MAX_STOP
    private const val K_LAST = "plan_last_day"       // last day already added to history
    private const val K_HISTORY = "plan_history"     // one letter per finished day: G good, H held
    private const val K_BLACK_DAY = "black_day"      // the day black_count belongs to
    private const val K_BLACK_COUNT = "black_count"  // black screens that day
    private const val K_DONE_STOP = "done_stop"      // stop reached by a finished plan, -1 = none
    private const val K_DONE_DAYS = "done_days"
    private const val K_PAUSE_FROM = "pause_from"    // wall-clock ms
    private const val K_PAUSE_UNTIL = "pause_until"

    data class State(
        val active: Boolean,
        val planDays: Int,
        val dayNumber: Int,   // 1-based day of the plan
        val stop: Int,
        val history: String,
        val doneStop: Int,    // -1 unless a plan just finished
        val doneDays: Int,
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun today(): Long = LocalDate.now().toEpochDay()

    // ---------------------------------------------------------------- plan

    fun start(ctx: Context, days: Int) {
        val t = today()
        prefs(ctx).edit()
            .putInt(K_DAYS, days)
            .putLong(K_START, t)
            .putInt(K_STOP, 0)
            .putLong(K_LAST, t)
            .putString(K_HISTORY, "")
            .putLong(K_BLACK_DAY, t)
            .putInt(K_BLACK_COUNT, 0)
            .putInt(K_DONE_STOP, -1)
            .apply()
    }

    /** Stop the plan early. The slider unlocks at the level the plan had reached. */
    fun stop(ctx: Context) {
        val p = prefs(ctx)
        Prefs.setIntensity(ctx, p.getInt(K_STOP, 0))
        p.edit().putInt(K_DAYS, 0).apply()
    }

    fun dismissDone(ctx: Context) {
        prefs(ctx).edit().putInt(K_DONE_STOP, -1).apply()
    }

    fun state(ctx: Context): State {
        rollover(ctx)
        val p = prefs(ctx)
        val days = p.getInt(K_DAYS, 0)
        val start = p.getLong(K_START, today())
        return State(
            active = days > 0,
            planDays = days,
            dayNumber = (today() - start + 1).toInt().coerceAtLeast(1),
            stop = p.getInt(K_STOP, 0),
            history = p.getString(K_HISTORY, "") ?: "",
            doneStop = p.getInt(K_DONE_STOP, -1),
            doneDays = p.getInt(K_DONE_DAYS, 0),
        )
    }

    /** The slider stop the dot should use right now: the plan's, or the user's own. */
    fun effectiveStop(ctx: Context): Int {
        if (!ENABLED) return Prefs.intensity(ctx)
        val s = state(ctx)
        return if (s.active) s.stop else Prefs.intensity(ctx)
    }

    /** Called each time the screen goes fully black. */
    fun recordBlack(ctx: Context) {
        if (!ENABLED) return
        rollover(ctx)
        val p = prefs(ctx)
        val t = today()
        val count = if (p.getLong(K_BLACK_DAY, -1L) == t) p.getInt(K_BLACK_COUNT, 0) + 1 else 1
        p.edit().putLong(K_BLACK_DAY, t).putInt(K_BLACK_COUNT, count).apply()
    }

    /**
     * Brings the plan up to today: judges each finished day, steps up after good
     * days, and finishes the plan when its days are over.
     */
    private fun rollover(ctx: Context) {
        val p = prefs(ctx)
        val days = p.getInt(K_DAYS, 0)
        if (days <= 0) return
        val start = p.getLong(K_START, today())
        var last = p.getLong(K_LAST, start)
        var stop = p.getInt(K_STOP, 0)
        val history = StringBuilder(p.getString(K_HISTORY, "") ?: "")
        val t = today()
        if (last >= t) return

        val blackDay = p.getLong(K_BLACK_DAY, -1L)
        val blackCount = p.getInt(K_BLACK_COUNT, 0)
        while (last < t && history.length < days) {
            val blacks = if (blackDay == last) blackCount else 0
            val good = blacks <= GOOD_DAY_MAX_BLACKS && !pausedOn(ctx, last)
            history.append(if (good) 'G' else 'H')
            if (good) stop = minOf(scheduledStop(days, (last - start + 1).toInt()), stop + 1)
            last++
        }
        val e = p.edit()
            .putLong(K_LAST, t)
            .putInt(K_STOP, stop)
            .putString(K_HISTORY, history.toString())
        if (t - start >= days) {
            // Plan finished: unlock the slider at the level reached.
            e.putInt(K_DAYS, 0).putInt(K_DONE_STOP, stop).putInt(K_DONE_DAYS, days)
            Prefs.setIntensity(ctx, stop)
        }
        e.apply()
    }

    /** Where the plan is allowed to be on a given day: Gentle on day 0, Firm near the end. */
    private fun scheduledStop(planDays: Int, dayIndex: Int): Int =
        (dayIndex * (Growth.MAX_STOP + 1) / planDays).coerceIn(0, Growth.MAX_STOP)

    // ---------------------------------------------------------------- pause

    /** Pause for [durationMs] (one of PAUSE_OPTIONS), or UNTIL_RESUMED. */
    fun pause(ctx: Context, durationMs: Long) {
        val now = System.currentTimeMillis()
        val until = if (durationMs == UNTIL_RESUMED) UNTIL_RESUMED else now + durationMs
        prefs(ctx).edit().putLong(K_PAUSE_FROM, now).putLong(K_PAUSE_UNTIL, until).apply()
    }

    /** Paused with no end time: only Resume brings it back. */
    fun pausedUntilResumed(ctx: Context): Boolean = pausedUntil(ctx) == UNTIL_RESUMED

    fun resume(ctx: Context) {
        prefs(ctx).edit().putLong(K_PAUSE_UNTIL, System.currentTimeMillis()).apply()
    }

    /** When the pause ends (wall-clock ms), or 0 if the dot isn't paused. */
    fun pausedUntil(ctx: Context): Long {
        val until = prefs(ctx).getLong(K_PAUSE_UNTIL, 0L)
        return if (until > System.currentTimeMillis()) until else 0L
    }

    fun isPaused(ctx: Context): Boolean = pausedUntil(ctx) > 0L

    /** True if any part of that day fell inside a pause. */
    private fun pausedOn(ctx: Context, epochDay: Long): Boolean {
        val p = prefs(ctx)
        val from = p.getLong(K_PAUSE_FROM, 0L)
        val until = p.getLong(K_PAUSE_UNTIL, 0L)
        if (from == 0L || until <= from) return false
        val zone = ZoneId.systemDefault()
        val dayStart = LocalDate.ofEpochDay(epochDay).atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = LocalDate.ofEpochDay(epochDay + 1).atStartOfDay(zone).toInstant().toEpochMilli()
        return from < dayEnd && until > dayStart
    }
}
