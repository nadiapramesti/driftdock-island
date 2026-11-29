package com.nadiapramesti.driftdockisland.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

const val DEFAULT_ACCENT: Int = 0xFFFFA94D.toInt()

/** Everything the user can tweak. Stored locally in SharedPreferences, nothing leaves the phone. */
data class Config(
    val enabled: Boolean = false,
    val onboarded: Boolean = false,
    val batteryAck: Boolean = false,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val scale: Float = 1f,
    val accent: Int = DEFAULT_ACCENT,
    /** 0 = Kaca (glassy, default), 1 = Hitam pekat (solid black, like the Windows notch). */
    val pillStyle: Int = 0,
    val featMedia: Boolean = true,
    val featTimer: Boolean = true,
    val featAgenda: Boolean = true,
    val featStatus: Boolean = true,
    val hideFullscreen: Boolean = true,
    val startOnBoot: Boolean = true,
    /** Cutout measured by the activity on Android 9 (no Display.getCutout there): "l,t,r,b". */
    val measuredCutout: String = "",
)

object Prefs {
    private lateinit var sp: SharedPreferences
    private val state = MutableStateFlow(Config())
    val config: StateFlow<Config> = state
    val current: Config get() = state.value

    fun init(ctx: Context) {
        if (::sp.isInitialized) return
        sp = ctx.applicationContext.getSharedPreferences("island", Context.MODE_PRIVATE)
        state.value = read()
    }

    @Synchronized
    fun update(change: (Config) -> Config) {
        val next = change(state.value)
        if (next == state.value) return
        state.value = next
        write(next)
    }

    private fun read(): Config {
        val d = Config()
        return Config(
            enabled = sp.getBoolean("enabled", d.enabled),
            onboarded = sp.getBoolean("onboarded", d.onboarded),
            batteryAck = sp.getBoolean("batteryAck", d.batteryAck),
            offsetXDp = sp.getFloat("offsetX", d.offsetXDp),
            offsetYDp = sp.getFloat("offsetY", d.offsetYDp),
            scale = sp.getFloat("scale", d.scale),
            accent = sp.getInt("accent", d.accent),
            pillStyle = sp.getInt("pillStyle", d.pillStyle),
            featMedia = sp.getBoolean("featMedia", d.featMedia),
            featTimer = sp.getBoolean("featTimer", d.featTimer),
            featAgenda = sp.getBoolean("featAgenda", d.featAgenda),
            featStatus = sp.getBoolean("featStatus", d.featStatus),
            hideFullscreen = sp.getBoolean("hideFullscreen", d.hideFullscreen),
            startOnBoot = sp.getBoolean("startOnBoot", d.startOnBoot),
            measuredCutout = sp.getString("measuredCutout", d.measuredCutout) ?: "",
        )
    }

    private fun write(c: Config) {
        sp.edit()
            .putBoolean("enabled", c.enabled)
            .putBoolean("onboarded", c.onboarded)
            .putBoolean("batteryAck", c.batteryAck)
            .putFloat("offsetX", c.offsetXDp)
            .putFloat("offsetY", c.offsetYDp)
            .putFloat("scale", c.scale)
            .putInt("accent", c.accent)
            .putInt("pillStyle", c.pillStyle)
            .putBoolean("featMedia", c.featMedia)
            .putBoolean("featTimer", c.featTimer)
            .putBoolean("featAgenda", c.featAgenda)
            .putBoolean("featStatus", c.featStatus)
            .putBoolean("hideFullscreen", c.hideFullscreen)
            .putBoolean("startOnBoot", c.startOnBoot)
            .putString("measuredCutout", c.measuredCutout)
            .apply()
    }
}
