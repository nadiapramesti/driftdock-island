package com.nadiapramesti.driftdockisland.system

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.ui.theme.Ic

/** Earbuds / headset connected → the pill shows its name (and battery, when the phone reports it). */
class BtWatcher(private val ctx: Context) {
    private var lastName: String? = null
    private var lastAt = 0L

    fun allowed(): Boolean = Build.VERSION.SDK_INT < 31 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    private fun device(i: Intent): BluetoothDevice? = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    @SuppressLint("MissingPermission")
    private fun isAudio(d: BluetoothDevice): Boolean = runCatching {
        val c = d.bluetoothClass ?: return@runCatching true
        c.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO || c.hasService(BluetoothClass.Service.AUDIO)
    }.getOrDefault(true)

    /** Ignore anything that isn't one of the user's own paired devices (guards against spoofed broadcasts). */
    @SuppressLint("MissingPermission")
    private fun isPaired(d: BluetoothDevice): Boolean = runCatching {
        val adapter = ctx.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter ?: return@runCatching false
        adapter.isEnabled && adapter.bondedDevices.any { it.address == d.address }
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun name(d: BluetoothDevice): String = runCatching {
        if (Build.VERSION.SDK_INT >= 30) d.alias ?: d.name else d.name
    }.getOrNull()?.ifBlank { null } ?: "Earbuds"

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (!Prefs.current.btPopup || !allowed()) return
            val d = device(i) ?: return
            if (!isAudio(d) || !isPaired(d)) return
            val n = name(d)
            when (i.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    lastName = n
                    lastAt = System.currentTimeMillis()
                    IslandBus.pop(Flash("$n tersambung", "Audio pindah ke sini", Ic.Headphones, tone = Tone.Accent, key = K_BT), 2600)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                    IslandBus.pop(Flash("$n terputus", icon = Ic.Headphones, key = K_BT + 1), 1800)
                ACTION_BATTERY -> {
                    val level = i.getIntExtra(EXTRA_BATTERY, -1)
                    // only right after connecting, so we don't pop on every battery tick
                    if (level in 0..100 && n == lastName && System.currentTimeMillis() - lastAt < 15_000) {
                        IslandBus.pop(Flash("$n tersambung", icon = Ic.Headphones, value = "$level%", bar = level / 100f, tone = Tone.Accent, key = K_BT), 2600)
                    }
                }
            }
        }
    }

    fun start() {
        val f = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(ACTION_BATTERY)
        }
        runCatching { ContextCompat.registerReceiver(ctx, receiver, f, ContextCompat.RECEIVER_EXPORTED) }
    }

    fun stop() {
        runCatching { ctx.unregisterReceiver(receiver) }
    }

    companion object {
        // not public API constants, but sent by Android since 8.1 for headsets that report battery
        private const val ACTION_BATTERY = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BATTERY = "android.bluetooth.device.extra.BATTERY_LEVEL"
        private const val K_BT = 9100L
    }
}
