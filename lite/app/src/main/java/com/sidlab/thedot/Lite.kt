package com.sidlab.thedot

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/** Lite mode's two permissions, and starting or stopping its service. */
object Lite {

    /** Usage access: lets Lite mode see which app is in front. */
    fun hasUsageAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** "Display over other apps": lets Lite mode draw the dot. */
    fun canDraw(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun ready(context: Context): Boolean = hasUsageAccess(context) && canDraw(context)

    fun usageAccessIntent(context: Context): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            // Some phones jump straight to The Dot's switch with this; the rest show the list.
            data = Uri.parse("package:${context.packageName}")
        }

    fun usageAccessListIntent(): Intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun overlayIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    /** Starts Lite mode if it should be running. Safe to call any time. */
    fun startIfWanted(context: Context) {
        if (!Prefs.isLite(context) || !Prefs.liteOn(context) || !ready(context)) return
        try {
            context.startForegroundService(Intent(context, LiteService::class.java))
        } catch (e: Exception) {
            // Android refused a start from the background; it starts next time the app opens.
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, LiteService::class.java))
    }
}
