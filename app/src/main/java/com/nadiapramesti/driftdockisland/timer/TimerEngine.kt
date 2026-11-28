package com.nadiapramesti.driftdockisland.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nadiapramesti.driftdockisland.R
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.system.Notifs
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class TimerKind { Quick, Focus, Break }

data class TimerState(
    val kind: TimerKind,
    val totalMs: Long,
    /** Wall-clock end time while running. */
    val endAt: Long,
    /** Remaining time while paused, null while running. */
    val pausedLeft: Long? = null,
) {
    val paused: Boolean get() = pausedLeft != null
    fun left(now: Long = System.currentTimeMillis()): Long = (pausedLeft ?: (endAt - now)).coerceAtLeast(0)
    val label: String
        get() = when (kind) {
            TimerKind.Quick -> "Timer ${totalMs / 60_000} mnt"
            TimerKind.Focus -> "Fokus"
            TimerKind.Break -> "Istirahat"
        }
}

const val FOCUS_MIN = 25
const val BREAK_MIN = 5

fun fmtClock(ms: Long): String {
    val s = (ms + 999) / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/**
 * One timer at a time. Finishing is driven by an AlarmManager alarm (works with the screen off)
 * plus an in-process coroutine (instant when the screen is on). No polling.
 */
object TimerEngine {
    private val _state = MutableStateFlow<TimerState?>(null)
    val state: StateFlow<TimerState?> = _state

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var restored = false

    fun restore(ctx: Context) {
        if (restored) return
        restored = true
        val sp = sp(ctx)
        val kind = sp.getString("kind", null)?.let { runCatching { TimerKind.valueOf(it) }.getOrNull() } ?: return
        val s = TimerState(
            kind = kind,
            totalMs = sp.getLong("total", 0),
            endAt = sp.getLong("endAt", 0),
            pausedLeft = if (sp.contains("pausedLeft")) sp.getLong("pausedLeft", 0) else null,
        )
        _state.value = s
        if (!s.paused) {
            if (s.left() <= 0) finish(ctx) else schedule(ctx, s)
        }
    }

    fun startQuick(ctx: Context, minutes: Int) = start(ctx, TimerKind.Quick, minutes, true)
    fun startFocus(ctx: Context) = start(ctx, TimerKind.Focus, FOCUS_MIN, true)

    private fun start(ctx: Context, kind: TimerKind, minutes: Int, announce: Boolean) {
        val total = minutes * 60_000L
        val s = TimerState(kind, total, System.currentTimeMillis() + total)
        set(ctx, s)
        schedule(ctx, s)
        if (announce) {
            val (icon, title) = when (kind) {
                TimerKind.Quick -> Ic.Timer to "Timer $minutes menit"
                TimerKind.Focus -> Ic.Focus to "Fokus $minutes menit"
                TimerKind.Break -> Ic.Coffee to "Istirahat $minutes menit"
            }
            IslandBus.pop(Flash(title, "Mulai sekarang", icon, tone = Tone.Accent), 1800)
        }
    }

    fun pause(ctx: Context) {
        val s = _state.value ?: return
        if (s.paused) return
        cancel(ctx)
        set(ctx, s.copy(pausedLeft = s.left()))
    }

    fun resume(ctx: Context) {
        val s = _state.value ?: return
        val left = s.pausedLeft ?: return
        val r = s.copy(endAt = System.currentTimeMillis() + left, pausedLeft = null)
        set(ctx, r)
        schedule(ctx, r)
    }

    fun toggle(ctx: Context) {
        val s = _state.value ?: return
        if (s.paused) resume(ctx) else pause(ctx)
    }

    fun stop(ctx: Context) {
        cancel(ctx)
        set(ctx, null)
    }

    /** Called by the alarm and by the coroutine; whichever comes first wins. */
    fun onDue(ctx: Context) {
        val s = _state.value ?: run { restore(ctx); _state.value } ?: return
        if (s.paused || s.left() > 1500) return
        finish(ctx)
    }

    private fun finish(ctx: Context) {
        val s = _state.value ?: return
        cancel(ctx)
        alert(ctx)
        when (s.kind) {
            TimerKind.Focus -> {
                start(ctx, TimerKind.Break, BREAK_MIN, false)
                IslandBus.pop(Flash("Fokus selesai 🎉", "Istirahat $BREAK_MIN menit dimulai", Ic.Coffee, tone = Tone.Good), 6000)
                notify(ctx, "Fokus selesai", "Istirahat $BREAK_MIN menit dimulai")
            }
            TimerKind.Break -> {
                set(ctx, null)
                IslandBus.pop(Flash("Istirahat selesai", "Siap lanjut fokus?", Ic.Focus, tone = Tone.Accent), 6000)
                notify(ctx, "Istirahat selesai", "Siap lanjut fokus?")
            }
            TimerKind.Quick -> {
                set(ctx, null)
                IslandBus.pop(Flash("Waktu habis!", "${s.label} selesai", Ic.Timer, tone = Tone.Accent), 6000)
                notify(ctx, "Waktu habis!", "${s.label} selesai")
            }
        }
    }

    // --- plumbing ------------------------------------------------------------

    private fun set(ctx: Context, s: TimerState?) {
        _state.value = s
        val e = sp(ctx).edit().clear()
        if (s != null) {
            e.putString("kind", s.kind.name).putLong("total", s.totalMs).putLong("endAt", s.endAt)
            s.pausedLeft?.let { e.putLong("pausedLeft", it) }
        }
        e.apply()
    }

    private fun schedule(ctx: Context, s: TimerState) {
        job?.cancel()
        val app = ctx.applicationContext
        job = scope.launch {
            delay(s.left())
            onDue(app)
        }
        val am = app.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(app)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endAt, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endAt, pi)
        }
    }

    private fun cancel(ctx: Context) {
        job?.cancel()
        job = null
        val app = ctx.applicationContext
        app.getSystemService(AlarmManager::class.java).cancel(alarmIntent(app))
    }

    private fun alarmIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 42, Intent(ctx, TimerReceiver::class.java).setAction(TimerReceiver.ACTION_DUE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("timer", Context.MODE_PRIVATE)

    fun alert(ctx: Context) {
        val app = ctx.applicationContext
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= 31) {
                app.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION") app.getSystemService(Vibrator::class.java)
            }
            vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 120, 220, 120, 420), -1))
        }
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(app, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                play()
            }
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notify(ctx: Context, title: String, text: String) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(ctx, Notifs.CH_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle(title)
            .setContentText(text)
            .setColor(0xFFFFA94D.toInt())
            .setSilent(true) // sound + vibration are played by alert()
            .setAutoCancel(true)
            .setTimeoutAfter(10 * 60_000L)
            .build()
        runCatching { nm.notify(43, n) }
    }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_DUE) TimerEngine.onDue(context)
    }

    companion object {
        const val ACTION_DUE = "com.nadiapramesti.driftdockisland.TIMER_DUE"
    }
}
