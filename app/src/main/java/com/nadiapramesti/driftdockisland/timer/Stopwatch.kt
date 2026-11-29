package com.nadiapramesti.driftdockisland.timer

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Running = (startedAt != null). Elapsed = banked + (now - startedAt). Survives app restarts. */
data class StopwatchState(val bankedMs: Long, val startedAtWall: Long?) {
    val running: Boolean get() = startedAtWall != null
    fun elapsed(now: Long = System.currentTimeMillis()): Long = bankedMs + (startedAtWall?.let { now - it } ?: 0L)
}

object Stopwatch {
    private val _state = MutableStateFlow<StopwatchState?>(null)
    val state: StateFlow<StopwatchState?> = _state
    private var loaded = false

    private fun sp(ctx: Context) = ctx.applicationContext.getSharedPreferences("stopwatch", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val sp = sp(ctx)
        if (!sp.contains("banked")) return
        _state.value = StopwatchState(sp.getLong("banked", 0), if (sp.contains("started")) sp.getLong("started", 0) else null)
    }

    private fun set(ctx: Context, s: StopwatchState?) {
        _state.value = s
        val e = sp(ctx).edit().clear()
        if (s != null) {
            e.putLong("banked", s.bankedMs)
            s.startedAtWall?.let { e.putLong("started", it) }
        }
        e.apply()
    }

    fun start(ctx: Context) = set(ctx, StopwatchState(_state.value?.bankedMs ?: 0L, System.currentTimeMillis()))

    fun pause(ctx: Context) {
        val s = _state.value ?: return
        if (!s.running) return
        set(ctx, StopwatchState(s.elapsed(), null))
    }

    fun toggle(ctx: Context) {
        val s = _state.value
        if (s == null || !s.running) start(ctx) else pause(ctx)
    }

    fun reset(ctx: Context) = set(ctx, null)

}

/** 1:02:03.4 style, tenths only under an hour. */
fun fmtStopwatch(ms: Long): String {
    val totalS = ms / 1000
    val h = totalS / 3600
    val m = (totalS % 3600) / 60
    val s = totalS % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d.%d".format(m, s, (ms % 1000) / 100)
}
