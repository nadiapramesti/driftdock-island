package com.nadiapramesti.driftdockisland.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.nadiapramesti.driftdockisland.MainActivity
import com.nadiapramesti.driftdockisland.R
import com.nadiapramesti.driftdockisland.island.OverlayService

object Notifs {
    const val CH_ONGOING = "island"
    const val CH_ALERTS = "alerts"
    const val ONGOING_ID = 7

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_ONGOING, "Pulau aktif", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notifikasi kecil yang menjaga pil tetap hidup."
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, "Timer & agenda", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Pengingat waktu timer selesai dan acara mulai."
            },
        )
    }

    fun ongoing(ctx: Context): Notification {
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            ctx, 1, Intent(ctx, OverlayService::class.java).setAction(OverlayService.ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(ctx, CH_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle("Pulau aktif")
            .setContentText("Tap “Buka panel” kalau pil susah di-tap")
            .setColor(0xFFFFA94D.toInt())
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(open)
            .addAction(0, "Buka panel", com.nadiapramesti.driftdockisland.island.PanelTrampoline.pending(ctx))
            .addAction(0, "Matikan", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
