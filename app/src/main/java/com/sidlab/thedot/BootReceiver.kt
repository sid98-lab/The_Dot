package com.sidlab.thedot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts Lite mode again after the phone restarts or the app updates. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Lite.startIfWanted(context)
        }
    }
}
