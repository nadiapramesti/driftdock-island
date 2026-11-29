package com.nadiapramesti.driftdockisland.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 20-20-20 rule: after 20 minutes of screen-on time, look 20 feet (6 m) away for 20 seconds.
 * Counts only while the screen is on; turning the screen off resets the clock.
 */
class EyeCare(private val ctx: Context, private val scope: CoroutineScope) {
    private var job: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_ON -> restart()
                Intent.ACTION_SCREEN_OFF -> { job?.cancel(); job = null }
            }
        }
    }

    private fun restart() {
        job?.cancel()
        job = scope.launch {
            while (true) {
                delay(20 * 60_000L)
                if (!Prefs.current.eyeCare) continue
                IslandBus.pop(Flash("Istirahat mata 👀", "Liat sesuatu yang jauh ±6 m selama 20 detik", Ic.Eye, tone = Tone.Good), 20_000)
            }
        }
    }

    fun start() {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(ctx, receiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (ctx.getSystemService(PowerManager::class.java).isInteractive) restart()
    }

    fun stop() {
        job?.cancel()
        runCatching { ctx.unregisterReceiver(receiver) }
    }
}
