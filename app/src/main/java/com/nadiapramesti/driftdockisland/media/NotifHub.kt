package com.nadiapramesti.driftdockisland.media

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.drawable.toBitmap
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.Fx
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.ProgressInfo
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.ui.theme.Ic

/**
 * Turns other apps' notifications into island moments: a chat pops into the pill, the screen
 * edge glows, a download shows its progress. Nothing is stored or sent anywhere; the text only
 * lives in memory for the few seconds it is on screen.
 */
object NotifHub {
    private val progress = linkedMapOf<String, ProgressInfo>()
    private val recent = mutableMapOf<String, Long>()
    private val icons = mutableMapOf<String, Bitmap?>()

    private fun appIcon(ctx: Context, pkg: String): Bitmap? = icons.getOrPut(pkg) {
        if (icons.size > 40) icons.clear()
        runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96) }.getOrNull()
    }

    private fun appName(ctx: Context, pkg: String): String = runCatching {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.'))

    fun posted(ctx: Context, sbn: StatusBarNotification, ranking: NotificationListenerService.Ranking?) {
        if (sbn.packageName == ctx.packageName) return
        val n = sbn.notification ?: return
        val ex = n.extras ?: return
        val cfg = Prefs.current

        // 1) progress (downloads, uploads, installs)
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val indeterminate = ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (max > 0 && !indeterminate) {
            val cur = ex.getInt(Notification.EXTRA_PROGRESS, 0)
            val pct = (cur * 100 / max).coerceIn(0, 100)
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: appName(ctx, sbn.packageName)
            if (pct >= 100) finishProgress(ctx, sbn.key, title) else {
                progress[sbn.key] = ProgressInfo(sbn.key, sbn.packageName, title, pct, appIcon(ctx, sbn.packageName))
                publish()
            }
            return
        } else if (progress.containsKey(sbn.key)) {
            // progress bar gone but notification still there = usually "done"
            finishProgress(ctx, sbn.key, ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "")
            return
        }

        // 2) regular alerts (chats etc.)
        if (sbn.isOngoing) return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (ex.containsKey(Notification.EXTRA_MEDIA_SESSION)) return
        val cat = n.category
        if (cat == Notification.CATEGORY_SERVICE || cat == Notification.CATEGORY_TRANSPORT ||
            cat == Notification.CATEGORY_PROGRESS || cat == Notification.CATEGORY_SYSTEM
        ) return
        if (ranking != null && ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return

        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        // apps re-post the same notification a lot; only react to genuinely new content
        val sig = "${sbn.key}|$title|$text"
        val now = System.currentTimeMillis()
        recent.entries.removeAll { now - it.value > 60_000 }
        if (recent.containsKey(sig)) return
        recent[sig] = now

        val app = appName(ctx, sbn.packageName)
        if (cfg.notifPill && !IslandBus.expanded.value) {
            IslandBus.pop(
                Flash(
                    title = title.ifEmpty { app },
                    sub = if (cfg.notifContent && text.isNotEmpty()) text else app,
                    art = appIcon(ctx, sbn.packageName),
                    icon = Ic.Chat,
                    tone = Tone.Neutral,
                    tap = n.contentIntent,
                ),
                3800,
            )
        }
        if (cfg.fxEdge) {
            val c = n.color
            val color = if (c != 0 && (c ushr 24) != 0) Color(c) else Color(cfg.accent)
            IslandBus.fx(Fx.Edge(color))
        }
    }

    fun removed(ctx: Context, sbn: StatusBarNotification) {
        if (progress.remove(sbn.key) != null) publish()
    }

    private fun finishProgress(ctx: Context, key: String, title: String) {
        val p = progress.remove(key) ?: return
        publish()
        if (Prefs.current.progressPill) {
            IslandBus.pop(Flash("Selesai", title.ifEmpty { p.title }, art = p.icon, icon = Ic.Check, tone = Tone.Good), 2600)
        }
    }

    private fun publish() {
        IslandBus.progress.value = progress.values.lastOrNull()
    }

    fun clear() {
        progress.clear()
        publish()
    }
}
