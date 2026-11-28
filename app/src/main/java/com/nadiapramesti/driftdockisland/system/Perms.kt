package com.nadiapramesti.driftdockisland.system

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nadiapramesti.driftdockisland.media.MediaListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class PermStatus(
    val overlay: Boolean = false,
    val listener: Boolean = false,
    val notif: Boolean = false,
    val battery: Boolean = false,
    val exactAlarm: Boolean = true,
)

object Perms {
    private val _state = MutableStateFlow(PermStatus())
    val state: StateFlow<PermStatus> = _state

    fun refresh(ctx: Context) {
        _state.value = PermStatus(
            overlay = Settings.canDrawOverlays(ctx),
            listener = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName),
            notif = notifGranted(ctx),
            battery = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName),
            exactAlarm = Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        )
    }

    private fun notifGranted(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        }

    private fun pkg(ctx: Context) = Uri.parse("package:${ctx.packageName}")

    fun overlay(ctx: Context) = listOf(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg(ctx)),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    )

    fun listener(ctx: Context): List<Intent> {
        val list = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            list += Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(ctx, MediaListener::class.java).flattenToString(),
                )
        }
        list += Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        return list
    }

    fun exactAlarm(ctx: Context): List<Intent> =
        if (Build.VERSION.SDK_INT >= 31) listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg(ctx))) + appDetails(ctx)
        else appDetails(ctx)

    fun appDetails(ctx: Context) = listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(ctx)))

    fun appNotifications(ctx: Context) = listOf(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(ctx)),
    )

    fun batteryList(ctx: Context) = listOf(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg(ctx)),
    )

    /** Tries each intent in order; OEM screens move around a lot between versions. */
    fun open(ctx: Context, intents: List<Intent>): Boolean {
        for (i in intents) {
            try {
                ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }
        return false
    }
}
