package com.nadiapramesti.driftdockisland.island

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow

enum class Tone { Neutral, Accent, Good, Warn }

/** A short "something happened" moment: the pill widens for a bit, then settles back. */
data class Flash(
    val title: String,
    val sub: String? = null,
    val icon: ImageVector? = null,
    val art: Bitmap? = null,
    val value: String? = null,
    /** 0..1 progress bar (volume, battery). */
    val bar: Float? = null,
    val tone: Tone = Tone.Neutral,
    /** Custom circle colour (agenda kinds). Overrides [tone]. */
    val tint: Color? = null,
    /** Tapping the pill while this flash shows opens this (e.g. the chat that just arrived). */
    val tap: android.app.PendingIntent? = null,
    /** If set, tapping opens an inline reply box instead of the app. */
    val reply: ReplyTarget? = null,
    val key: Long = System.nanoTime(),
)

data class BatteryInfo(val pct: Int, val charging: Boolean)

/** A running download/upload taken from another app's progress notification. */
data class ProgressInfo(val key: String, val pkg: String, val title: String, val pct: Int, val icon: Bitmap?)

/** A phone call taken from the dialer's notification (any calling app). */
data class CallInfo(
    val key: String,
    val name: String,
    val app: String,
    val incoming: Boolean,
    val startedAt: Long,
    val avatar: Bitmap?,
    val answer: android.app.PendingIntent?,
    val decline: android.app.PendingIntent?,
    val open: android.app.PendingIntent?,
)

/** Live status from ride-hailing, delivery and navigation apps (like an iOS Live Activity). */
data class LiveInfo(
    val key: String,
    val pkg: String,
    val app: String,
    val title: String,
    val text: String,
    val icon: Bitmap?,
    val open: android.app.PendingIntent?,
)

/** A chat that can be answered from the pill through the notification's own "Reply" action. */
data class ReplyTarget(
    val key: String,
    val app: String,
    val sender: String,
    val text: String,
    val icon: Bitmap?,
    val action: android.app.Notification.Action,
    val open: android.app.PendingIntent?,
)

/** Full-screen one-shot effects. */
sealed interface Fx {
    data class Charge(val pct: Int) : Fx
    data class Edge(val color: Color) : Fx
}

/** In-process state shared by the overlay, the notification listener and the app screens. */
object IslandBus {
    val running = MutableStateFlow(false)
    val expanded = MutableStateFlow(false)
    val flash = MutableStateFlow<Flash?>(null)
    val calibrating = MutableStateFlow(false)
    /** True while the pill is auto-hidden (landscape / fullscreen app). */
    val hidden = MutableStateFlow(false)
    val battery = MutableStateFlow<BatteryInfo?>(null)
    val progress = MutableStateFlow<ProgressInfo?>(null)
    val call = MutableStateFlow<CallInfo?>(null)
    val live = MutableStateFlow<LiveInfo?>(null)
    val reply = MutableStateFlow<ReplyTarget?>(null)

    private val fxRequests = MutableSharedFlow<Fx>(extraBufferCapacity = 4)
    val fx: SharedFlow<Fx> = fxRequests
    fun fx(e: Fx) {
        fxRequests.tryEmit(e)
    }
    /** Last time the pill itself received a tap (used by the touch test on the calibration screen). */
    val lastTap = MutableStateFlow(0L)

    /** Plain-text diagnostics shown on the calibration screen (what the overlay is actually doing). */
    val diag = MutableStateFlow<Map<String, String>>(emptyMap())
    fun diag(key: String, value: String) {
        diag.value = diag.value + (key to value)
    }

    private val requests = MutableSharedFlow<Pair<Flash, Long>>(extraBufferCapacity = 8)
    val flashRequests: SharedFlow<Pair<Flash, Long>> = requests

    fun pop(flash: Flash, millis: Long = 2200L) {
        requests.tryEmit(flash to millis)
    }
}
