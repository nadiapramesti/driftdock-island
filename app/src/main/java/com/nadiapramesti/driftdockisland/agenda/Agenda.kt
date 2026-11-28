package com.nadiapramesti.driftdockisland.agenda

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nadiapramesti.driftdockisland.R
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.system.Notifs
import com.nadiapramesti.driftdockisland.timer.TimerEngine
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class Kind(val label: String, val color: Color) {
    Meeting("Meeting", Color(0xFF60A5FA)),
    Payout("Payout", Color(0xFF34D399)),
    Renewal("Renewal", Color(0xFFF472B6)),
    Other("Lainnya", Color(0xFFFBBF24)),
}

enum class Repeat(val label: String) { None("Sekali"), Weekly("Mingguan"), Monthly("Bulanan"), Yearly("Tahunan") }

data class Event(
    val id: Long,
    val title: String,
    val kind: Kind,
    val date: LocalDate,
    val time: LocalTime,
    val repeat: Repeat,
) {
    fun occursOn(d: LocalDate): Boolean {
        if (d == date) return true
        if (d.isBefore(date)) return false
        return when (repeat) {
            Repeat.None -> false
            Repeat.Weekly -> d.dayOfWeek == date.dayOfWeek
            Repeat.Monthly -> d.dayOfMonth == date.dayOfMonth
            Repeat.Yearly -> d.dayOfMonth == date.dayOfMonth && d.month == date.month
        }
    }

    /** First start time at or after [from]. */
    fun nextAt(from: LocalDateTime): LocalDateTime? {
        var d = from.toLocalDate()
        for (i in 0 until 400) {
            if (occursOn(d)) {
                val at = LocalDateTime.of(d, time)
                if (!at.isBefore(from)) return at
            }
            d = d.plusDays(1)
        }
        return null
    }
}

data class Upcoming(val event: Event, val at: LocalDateTime)

fun inWords(at: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): String {
    val m = Duration.between(now, at).toMinutes()
    return when {
        m <= 0 -> "sekarang"
        m < 60 -> "$m menit lagi"
        m < 24 * 60 -> "${m / 60} jam${if (m % 60 > 0) " ${m % 60} mnt" else ""} lagi"
        else -> "${m / (24 * 60)} hari lagi"
    }
}

object Agenda {
    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events
    private var loaded = false

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("agenda", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val raw = sp(ctx).getString("events", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val list = mutableListOf<Event>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            runCatching {
                list += Event(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    kind = Kind.valueOf(o.getString("kind")),
                    date = LocalDate.parse(o.getString("date")),
                    time = LocalTime.parse(o.getString("time")),
                    repeat = Repeat.valueOf(o.getString("repeat")),
                )
            }
        }
        _events.value = list
    }

    private fun save(ctx: Context, list: List<Event>) {
        _events.value = list
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id).put("title", it.title).put("kind", it.kind.name)
                    .put("date", it.date.toString()).put("time", it.time.toString()).put("repeat", it.repeat.name),
            )
        }
        sp(ctx).edit().putString("events", arr.toString()).apply()
        schedule(ctx)
    }

    fun add(ctx: Context, e: Event) = save(ctx, _events.value + e)
    fun remove(ctx: Context, id: Long) = save(ctx, _events.value.filter { it.id != id })

    fun onDay(d: LocalDate): List<Event> = _events.value.filter { it.occursOn(d) }.sortedBy { it.time }

    fun upcoming(limit: Int, now: LocalDateTime = LocalDateTime.now()): List<Upcoming> =
        _events.value.mapNotNull { e -> e.nextAt(now.minusMinutes(1))?.let { Upcoming(e, it) } }
            .sortedBy { it.at }.take(limit)

    // --- reminders: one alarm for the next "10 minutes before" or "starting now" moment ------

    private fun reminderTimes(now: LocalDateTime): List<Triple<Event, LocalDateTime, Boolean>> =
        _events.value.flatMap { e ->
            val out = mutableListOf<Triple<Event, LocalDateTime, Boolean>>()
            e.nextAt(now)?.let { at ->
                out += Triple(e, at, true)
                val pre = at.minusMinutes(10)
                if (pre.isAfter(now)) out += Triple(e, pre, false)
            }
            // the following occurrence's 10-min warning may come before this one's start
            e.nextAt(now.plusMinutes(10))?.let { at2 -> out += Triple(e, at2.minusMinutes(10), false) }
            out
        }.filter { it.second.isAfter(now) }

    fun schedule(ctx: Context) {
        val app = ctx.applicationContext
        val next = reminderTimes(LocalDateTime.now()).minByOrNull { it.second } ?: run {
            app.getSystemService(AlarmManager::class.java).cancel(alarmIntent(app))
            return
        }
        val ms = next.second.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val am = app.getSystemService(AlarmManager::class.java)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, alarmIntent(app))
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, alarmIntent(app))
        }
    }

    fun onAlarm(ctx: Context) {
        load(ctx)
        val now = LocalDateTime.now()
        val sp = sp(ctx)
        val fired = sp.getStringSet("fired", emptySet())!!.toMutableSet()
        val featOn = Prefs.current.featAgenda
        for (e in _events.value) {
            val at = e.nextAt(now.minusMinutes(3)) ?: continue
            val mins = Duration.between(now, at).toMinutes()
            val keyStart = "${e.id}@$at:0"
            val keyPre = "${e.id}@$at:10"
            if (mins <= 0 && keyStart !in fired) {
                fired += keyStart
                if (featOn) remind(ctx, e, "Mulai sekarang", 6000)
            } else if (mins in 1..10 && keyPre !in fired) {
                fired += keyPre
                if (featOn) remind(ctx, e, "$mins menit lagi · ${at.toLocalTime()}", 5000)
            }
        }
        sp.edit().putStringSet("fired", fired.toList().takeLast(60).toSet()).apply()
        schedule(ctx)
    }

    private fun remind(ctx: Context, e: Event, sub: String, ms: Long) {
        TimerEngine.alert(ctx)
        IslandBus.pop(Flash(e.title, sub, Ic.Calendar, tint = e.kind.color), ms)
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(ctx, Notifs.CH_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_island)
            .setContentTitle(e.title)
            .setContentText("${e.kind.label} · $sub")
            .setColor(0xFFFFA94D.toInt())
            .setSilent(true)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission")
        runCatching { nm.notify((e.id % 100000).toInt() + 1000, n) }
    }

    private fun alarmIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 77, Intent(ctx, AgendaReceiver::class.java).setAction(AgendaReceiver.ACTION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class AgendaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION -> Agenda.onAlarm(context)
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> { Agenda.load(context); Agenda.schedule(context) }
        }
    }

    companion object {
        const val ACTION = "com.nadiapramesti.driftdockisland.AGENDA_DUE"
    }
}
