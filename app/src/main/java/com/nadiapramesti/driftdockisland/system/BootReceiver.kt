package com.nadiapramesti.driftdockisland.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.OverlayService

/** Brings the island back after a restart (or after an app update). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Prefs.init(context)
        val c = Prefs.current
        val update = intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (c.enabled && (c.startOnBoot || update)) {
            runCatching { OverlayService.start(context) }
        }
    }
}
