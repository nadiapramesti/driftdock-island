package com.nadiapramesti.driftdockisland.media

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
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
import com.nadiapramesti.driftdockisland.island.CallInfo
import com.nadiapramesti.driftdockisland.island.LiveInfo
import com.nadiapramesti.driftdockisland.island.ReplyTarget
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

    /** Ride-hailing, delivery and maps apps whose ongoing notifications become a live pill. */
    private val LIVE_APPS = setOf(
        "com.gojek.app", "com.grabtaxi.passenger", "com.taxsee.taxsee", "sinet.startup.inDriver",
        "com.shopee.id", "com.tokopedia.tkpd", "hk.easyvan.app.client", "com.lazada.android",
        "com.google.android.apps.maps", "com.waze", "id.co.maxim.client",
    )
    private val lives = linkedMapOf<String, LiveInfo>()

    /** Banks & e-wallets: never show their text (amounts, balances, codes) in the pill. */
    private val SENSITIVE_APPS = setOf(
        "id.co.bri.brimo", "com.bca", "com.bca.mybca.omni.android", "com.bcadigital.blu", "id.bmri.livin",
        "src.com.bni", "id.co.bni.wondr", "id.co.btn.mobilebanking.android", "id.co.bankbkemobile.digitalbank",
        "com.jago.digitalBanking", "id.co.bsi.mobile", "com.cimbniaga.mobile.octo", "id.co.permatabank.mobile",
        "com.ocbcnisp.onemobileapp", "id.co.danamon.d_bank", "com.hanabank.ebk.channel.android.cpb",
        "com.btpn.dc", "id.dana", "ovo.id", "com.gojek.gopay", "com.shopeepay.id", "id.linkaja.app",
        "com.google.android.apps.walletnfcrel", "com.isaku.android", "id.co.flip",
    )
    private val OTP_WORDS = Regex("(?i)(otp|kode|code|verifikasi|verification|token|pin|sandi|password|passcode)")
    private val OTP_DIGITS = Regex("\\b\\d{4,8}\\b")

    private fun looksSecret(pkg: String, title: String, text: String): Boolean {
        if (pkg in SENSITIVE_APPS) return true
        val all = "$title $text"
        return OTP_WORDS.containsMatchIn(all) && OTP_DIGITS.containsMatchIn(all)
    }

    @Suppress("DEPRECATION")
    private fun pi(ex: android.os.Bundle, key: String): PendingIntent? =
        runCatching { ex.getParcelable<PendingIntent>(key) }.getOrNull()

    private fun largeIcon(ctx: Context, n: Notification): Bitmap? =
        runCatching { n.getLargeIcon()?.loadDrawable(ctx)?.toBitmap(96, 96) }.getOrNull()

    private fun handleCall(ctx: Context, sbn: StatusBarNotification, n: Notification, ex: android.os.Bundle): Boolean {
        val callType = ex.getInt("android.callType", 0) // 1 incoming, 2 ongoing, 3 screening (Android 12+)
        if (n.category != Notification.CATEGORY_CALL && callType == 0) return false
        if (!Prefs.current.featCalls) return true
        val acts = n.actions.orEmpty()
        fun act(vararg words: String) = acts.firstOrNull { a -> words.any { a.title?.toString()?.lowercase()?.contains(it) == true } }?.actionIntent
        val answer = pi(ex, "android.answerIntent") ?: act("jawab", "angkat", "terima", "answer", "accept")
        val decline = pi(ex, "android.declineIntent") ?: pi(ex, "android.hangUpIntent") ?: act("tolak", "tutup", "akhiri", "decline", "reject", "hang up", "end")
        val incoming = when (callType) {
            1 -> true
            2 -> false
            else -> answer != null && !ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        }
        val prev = IslandBus.call.value?.takeIf { it.key == sbn.key }
        IslandBus.call.value = CallInfo(
            key = sbn.key,
            name = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.ifBlank { null } ?: "Panggilan",
            app = appName(ctx, sbn.packageName),
            incoming = incoming,
            startedAt = if (!incoming && n.`when` > 0 && ex.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)) n.`when`
            else prev?.takeIf { !it.incoming }?.startedAt ?: System.currentTimeMillis(),
            avatar = largeIcon(ctx, n) ?: appIcon(ctx, sbn.packageName),
            answer = answer,
            decline = decline,
            open = n.fullScreenIntent ?: n.contentIntent,
        )
        return true
    }

    private fun handleLive(ctx: Context, sbn: StatusBarNotification, n: Notification, ex: android.os.Bundle): Boolean {
        val nav = n.category == Notification.CATEGORY_NAVIGATION
        if (sbn.packageName !in LIVE_APPS && !nav) return false
        if (!sbn.isOngoing && !nav) return false
        if (!Prefs.current.featLive) return true
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_TEXT) ?: ex.getCharSequence(Notification.EXTRA_SUB_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return true
        lives[sbn.key] = LiveInfo(
            key = sbn.key, pkg = sbn.packageName, app = appName(ctx, sbn.packageName),
            title = title.ifEmpty { text }, text = if (title.isEmpty()) "" else text,
            icon = largeIcon(ctx, n) ?: appIcon(ctx, sbn.packageName),
            open = n.contentIntent,
        )
        IslandBus.live.value = lives.values.lastOrNull()
        return true
    }

    fun posted(ctx: Context, sbn: StatusBarNotification, ranking: NotificationListenerService.Ranking?) {
        if (sbn.packageName == ctx.packageName) return
        val n = sbn.notification ?: return
        val ex = n.extras ?: return
        val cfg = Prefs.current
        if (handleCall(ctx, sbn, n, ex)) return
        if (handleLive(ctx, sbn, n, ex)) return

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
        val secret = looksSecret(sbn.packageName, title, text)
        val replyAction = n.actions.orEmpty().firstOrNull { a ->
            a.remoteInputs?.any { it.allowFreeFormInput } == true && a.actionIntent != null
        }
        val replyTarget = if (cfg.quickReply && replyAction != null && !secret) {
            ReplyTarget(sbn.key, app, title.ifEmpty { app }, text, appIcon(ctx, sbn.packageName), replyAction, n.contentIntent)
        } else {
            null
        }
        if (cfg.notifPill && !IslandBus.expanded.value && IslandBus.reply.value == null) {
            IslandBus.pop(
                Flash(
                    // banks/e-wallets: even the title can be an amount, so only the app name
                    title = if (sbn.packageName in SENSITIVE_APPS) app else title.ifEmpty { app },
                    sub = when {
                        secret -> "Isi disembunyiin (kode / info rahasia)"
                        cfg.notifContent && text.isNotEmpty() -> text
                        else -> app
                    },
                    art = appIcon(ctx, sbn.packageName),
                    icon = Ic.Chat,
                    tone = Tone.Neutral,
                    tap = n.contentIntent,
                    reply = replyTarget,
                ),
                if (replyTarget != null) 5000 else 3800,
            )
        }
        if (cfg.fxEdge) {
            val c = n.color
            val color = if (c != 0 && (c ushr 24) != 0) Color(c) else Color(cfg.accent)
            IslandBus.fx(Fx.Edge(color))
        }
    }

    /** Fill the notification's RemoteInput and fire its Reply action (same as replying from the shade). */
    fun sendReply(ctx: Context, t: ReplyTarget, message: String): Boolean = runCatching {
        val inputs = t.action.remoteInputs ?: return false
        val intent = android.content.Intent()
        val results = android.os.Bundle()
        inputs.forEach { results.putCharSequence(it.resultKey, message) }
        android.app.RemoteInput.addResultsToIntent(inputs, intent, results)
        t.action.actionIntent.send(ctx, 0, intent)
    }.isSuccess

    fun removed(ctx: Context, sbn: StatusBarNotification) {
        if (IslandBus.call.value?.key == sbn.key) IslandBus.call.value = null
        if (lives.remove(sbn.key) != null) IslandBus.live.value = lives.values.lastOrNull()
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
        IslandBus.call.value = null
        lives.clear()
        IslandBus.live.value = null
        progress.clear()
        publish()
    }
}
