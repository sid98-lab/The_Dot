package com.sidlab.thedot

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/** Is The Dot switched on, is it running, is battery saving off for it, and how to get to those settings. */
object Access {

    /** Switched on in Android's Accessibility settings. */
    fun isOn(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val me = ComponentName(context, DotService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    /**
     * Switched on in settings is not the same as running: some phones stop the
     * service (after an update, or to save battery) while the switch still says on.
     * Android only lists services it is actually running here.
     */
    fun isRunning(context: Context): Boolean {
        val am = context.getSystemService(AccessibilityManager::class.java) ?: return false
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            it.resolveInfo?.serviceInfo?.let { info ->
                info.packageName == context.packageName && info.name == DotService::class.java.name
            } == true
        }
    }

    /**
     * Opens Accessibility settings and asks Settings to point out The Dot: on Pixel-style
     * Settings it scrolls to The Dot and flashes it. Each Settings entry is keyed by the
     * service's name, which is what these extras pass. Phones whose Settings app
     * doesn't support it (some Xiaomi and Samsung versions) just open Accessibility.
     */
    fun openAccessibilitySettings(activity: Activity) {
        val key = ComponentName(activity, DotService::class.java).flattenToString()
        val args = android.os.Bundle().apply { putString(EXTRA_FRAGMENT_ARG_KEY, key) }
        open(
            activity,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .putExtra(EXTRA_FRAGMENT_ARG_KEY, key)
                .putExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS, args),
        )
    }

    // Settings' own extra names for "highlight this entry".
    private const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
    private const val EXTRA_SHOW_FRAGMENT_ARGUMENTS = ":settings:show_fragment_args"

    /**
     * Android's own battery saving is off for The Dot ("Unrestricted"). Brand extras
     * like Xiaomi's Autostart can't be checked by any app, so this can't see those.
     */
    fun batteryFree(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * The Dot's own App info page: Battery is there on every phone, and Autostart
     * too on Xiaomi, Vivo and Oppo-family phones. (The one-tap "Allow" battery popup
     * is avoided on purpose: Google Play only allows it for some kinds of apps.)
     */
    fun openBatterySettings(activity: Activity) {
        open(activity, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}")))
    }

    private fun open(activity: Activity, intent: Intent) {
        try {
            activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            try {
                activity.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e2: ActivityNotFoundException) {
                // Nothing to open on this phone.
            }
        } catch (e: SecurityException) {
            // Some phones refuse; nothing more to do.
        }
    }
}
