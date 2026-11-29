package com.nadiapramesti.driftdockisland.island

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nadiapramesti.driftdockisland.data.Prefs

/**
 * Invisible one-frame activity: opening it from a notification action or a Quick Settings tile
 * makes Android fold the notification shade, then we pop the island panel open and vanish.
 */
class PanelTrampoline : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!IslandBus.running.value) {
            Prefs.update { it.copy(enabled = true) }
            OverlayService.start(this)
        }
        IslandBus.expanded.value = true
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        fun intent(ctx: Context) = Intent(ctx, PanelTrampoline::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        fun pending(ctx: Context): PendingIntent = PendingIntent.getActivity(
            ctx, 5, intent(ctx), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/** Quick Settings tile "Driftdock": pull down the shade, tap it, the panel opens. */
class IslandTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = if (IslandBus.running.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PanelTrampoline.pending(this))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(PanelTrampoline.intent(this))
        }
    }
}
