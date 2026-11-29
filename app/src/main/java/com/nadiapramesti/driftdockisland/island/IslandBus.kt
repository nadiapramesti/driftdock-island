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
    val key: Long = System.nanoTime(),
)

data class BatteryInfo(val pct: Int, val charging: Boolean)

/** In-process state shared by the overlay, the notification listener and the app screens. */
object IslandBus {
    val running = MutableStateFlow(false)
    val expanded = MutableStateFlow(false)
    val flash = MutableStateFlow<Flash?>(null)
    val calibrating = MutableStateFlow(false)
    /** True while the pill is auto-hidden (landscape / fullscreen app). */
    val hidden = MutableStateFlow(false)
    val battery = MutableStateFlow<BatteryInfo?>(null)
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
