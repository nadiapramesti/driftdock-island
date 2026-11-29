package com.nadiapramesti.driftdockisland.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.ui.theme.Ic

/**
 * Quick status moments: volume, charger, low battery, internet, ringer mode.
 * Everything is a broadcast or callback from the system, so it costs nothing while idle.
 */
class StatusWatcher(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val cm = ctx.getSystemService(ConnectivityManager::class.java)

    private var lastPct = -1
    private var lastCharging: Boolean? = null
    private var lastVolume = -1
    private var lastRinger = -1
    private var offline = false
    private var sawFirstNetwork = false

    private fun on() = Prefs.current.featStatus

    private fun pop(f: Flash, ms: Long = 2000) {
        if (on()) IslandBus.pop(f, ms)
    }

    private fun battery(): Pair<Int, Boolean>? {
        val i = ContextCompat.registerReceiver(ctx, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED) ?: return null
        return parse(i)
    }

    private fun parse(i: Intent): Pair<Int, Boolean>? {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return null
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return level * 100 / scale to (plugged || st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL)
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    val pct = battery()?.first ?: lastPct
                    lastCharging = true
                    if (Prefs.current.fxCharge) IslandBus.fx(com.nadiapramesti.driftdockisland.island.Fx.Charge(pct))
                    else pop(Flash("Mengisi daya", icon = Ic.Bolt, value = "$pct%", bar = pct / 100f, tone = Tone.Good, key = K_POWER), 2200)
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    val pct = battery()?.first ?: lastPct
                    lastCharging = false
                    pop(Flash("Charger dicabut", icon = Ic.Battery, value = "$pct%", bar = pct / 100f, key = K_POWER), 2000)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val (pct, charging) = parse(i) ?: return
                    IslandBus.battery.value = com.nadiapramesti.driftdockisland.island.BatteryInfo(pct, charging)
                    if (lastPct > 20 && pct <= 20 && !charging) {
                        pop(Flash("Baterai lemah", "Colok charger yuk", Ic.Battery, value = "$pct%", bar = pct / 100f, tone = Tone.Warn), 4000)
                    }
                    lastPct = pct
                    if (lastCharging == null) lastCharging = charging
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val mode = i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
                    if (mode == lastRinger || mode < 0) return
                    val first = lastRinger < 0
                    lastRinger = mode
                    if (first) return
                    when (mode) {
                        AudioManager.RINGER_MODE_NORMAL -> pop(Flash("Mode dering", "Suara nyala", Ic.Bell, key = K_RINGER))
                        AudioManager.RINGER_MODE_VIBRATE -> pop(Flash("Mode getar", "Cuma getar", Ic.Vibrate, key = K_RINGER))
                        AudioManager.RINGER_MODE_SILENT -> pop(Flash("Senyap", "Tanpa suara & getar", Ic.Mute, tone = Tone.Warn, key = K_RINGER))
                    }
                }
            }
        }
    }

    /** VOLUME_CHANGED_ACTION isn't public API but every Android version sends it; only used for a visual cue. */
    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val stream = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
            if (stream != AudioManager.STREAM_MUSIC) return
            val v = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (v == lastVolume) return
            lastVolume = v
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val pct = v * 100 / max
            pop(
                Flash("Volume", icon = if (v == 0) Ic.Mute else Ic.Volume, value = "$pct%", bar = v / max.toFloat(), key = K_VOLUME),
                1600,
            )
        }
    }

    private val netCallback = object : ConnectivityManager.NetworkCallback() {
        private val checkLost = Runnable {
            if (cm.activeNetwork == null && !offline) {
                offline = true
                pop(Flash("Internet putus", "Nggak ada koneksi", Ic.WifiOff, tone = Tone.Warn, key = K_NET), 3000)
            }
        }

        override fun onAvailable(network: Network) {
            main.post {
                main.removeCallbacks(checkLost)
                if (!sawFirstNetwork) {
                    sawFirstNetwork = true
                    return@post
                }
                if (offline) {
                    offline = false
                    val caps = cm.getNetworkCapabilities(network)
                    val via = when {
                        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "lewat Wi-Fi"
                        caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "lewat data seluler"
                        else -> null
                    }
                    pop(Flash("Internet nyambung lagi", via, Ic.Wifi, tone = Tone.Good, key = K_NET), 2200)
                }
            }
        }

        override fun onLost(network: Network) {
            main.post {
                sawFirstNetwork = true
                main.removeCallbacks(checkLost)
                main.postDelayed(checkLost, 1500)
            }
        }
    }

    fun start() {
        battery()?.let { (p, c) ->
            lastPct = p
            lastCharging = c
            IslandBus.battery.value = com.nadiapramesti.driftdockisland.island.BatteryInfo(p, c)
        }
        lastVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        lastRinger = audio.ringerMode
        offline = cm.activeNetwork == null
        sawFirstNetwork = offline
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        ContextCompat.registerReceiver(ctx, systemReceiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(ctx, volumeReceiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), ContextCompat.RECEIVER_EXPORTED)
        runCatching { cm.registerDefaultNetworkCallback(netCallback, main) }
    }

    fun stop() {
        runCatching { ctx.unregisterReceiver(systemReceiver) }
        runCatching { ctx.unregisterReceiver(volumeReceiver) }
        runCatching { cm.unregisterNetworkCallback(netCallback) }
        main.removeCallbacksAndMessages(null)
    }

    companion object {
        // fixed keys: repeated volume/charger events update in place instead of re-animating
        const val K_VOLUME = 9001L
        const val K_POWER = 9002L
        const val K_RINGER = 9003L
        const val K_NET = 9004L
    }
}
