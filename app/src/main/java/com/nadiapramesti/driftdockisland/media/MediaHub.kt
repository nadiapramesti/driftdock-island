package com.nadiapramesti.driftdockisland.media

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.graphics.scale
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val playing: Boolean,
    val pkg: String,
    val appName: String,
    val durationMs: Long,
    val positionMs: Long,
    val positionAt: Long,
    val speed: Float,
    val sessionActivity: PendingIntent?,
    /** Bright colour picked from the cover art (null if no art). */
    val tint: Int? = null,
) {
    /** Where the song is right now, extrapolated from the last report (no polling needed). */
    fun positionNow(): Long {
        if (positionMs < 0) return 0
        val p = if (playing) positionMs + ((SystemClock.elapsedRealtime() - positionAt) * speed).toLong() else positionMs
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }
}

/**
 * Follows active media sessions (Spotify, YouTube Music, YouTube, …) through MediaSessionManager.
 * Purely event-driven: callbacks fire when a session changes, nothing is polled.
 */
object MediaHub {
    private val _now = MutableStateFlow<NowPlaying?>(null)
    val now: StateFlow<NowPlaying?> = _now

    private var appCtx: Context? = null
    private var msm: MediaSessionManager? = null
    private val main = Handler(Looper.getMainLooper())
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()
    private var current: MediaController? = null
    private var lastTrackKey: String? = null
    private val artCache = mutableMapOf<String, Bitmap?>()
    private val tintCache = mutableMapOf<String, Int?>()

    /** Vibrant swatch from the cover, lifted so it reads on the dark pill. */
    private fun tintOf(key: String, art: Bitmap?): Int? = tintCache.getOrPut(key) {
        if (tintCache.size > 24) tintCache.clear()
        art ?: return@getOrPut null
        val p = runCatching { androidx.palette.graphics.Palette.from(art).maximumColorCount(16).generate() }.getOrNull() ?: return@getOrPut null
        val sw = p.vibrantSwatch ?: p.lightVibrantSwatch ?: p.dominantSwatch ?: return@getOrPut null
        var c = sw.rgb
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(c, hsl)
        if (hsl[1] < 0.18f) return@getOrPut null // greyish covers: keep the user's accent
        hsl[2] = hsl[2].coerceIn(0.58f, 0.72f)
        hsl[1] = hsl[1].coerceAtLeast(0.55f)
        c = androidx.core.graphics.ColorUtils.HSLToColor(hsl)
        c
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> bind(list.orEmpty()) }

    fun start(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        val m = app.getSystemService(MediaSessionManager::class.java) ?: return
        msm = m
        val comp = ComponentName(app, MediaListener::class.java)
        try {
            m.addOnActiveSessionsChangedListener(sessionsListener, comp, main)
            bind(m.getActiveSessions(comp))
        } catch (e: SecurityException) {
            // notification access was revoked
            IslandBus.diag("musik", "DITOLAK: akses notifikasi belum aktif")
        }
    }

    /**
     * Second route in: every media notification carries its session token, so we can attach to
     * the player straight from the notification even when getActiveSessions() comes back empty
     * (happens on some ROMs, e.g. ColorOS/HyperOS).
     */
    fun addToken(ctx: Context, token: android.media.session.MediaSession.Token) {
        if (appCtx == null) appCtx = ctx.applicationContext
        if (callbacks.keys.any { it.sessionToken == token }) {
            refresh()
            return
        }
        val c = runCatching { MediaController(ctx.applicationContext, token) }.getOrNull() ?: return
        IslandBus.diag("musik (notif)", "sesi dari notifikasi ${c.packageName.substringAfterLast('.')}")
        val cb = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
            override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
            override fun onSessionDestroyed() {
                callbacks.remove(c)?.let { c.unregisterCallback(it) }
                refresh()
            }
        }
        c.registerCallback(cb, main)
        callbacks[c] = cb
        refresh()
    }

    /** Re-ask Android for sessions (cheap); used when the app/service comes back to the front. */
    fun resync() {
        val m = msm ?: return
        val ctx = appCtx ?: return
        runCatching {
            val list = m.getActiveSessions(ComponentName(ctx, MediaListener::class.java))
            IslandBus.diag("musik (android)", "${list.size} sesi aktif" + if (list.isNotEmpty()) ": " + list.joinToString { it.packageName.substringAfterLast('.') } else "")
            bind(list)
        }
            .onFailure { IslandBus.diag("musik", "DITOLAK: ${it.javaClass.simpleName}") }
    }

    fun stop() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
        current = null
        _now.value = null
    }

    private fun bind(list: List<MediaController>) {
        // only forget sessions that are really gone (no playback state at all)
        val tokens = list.map { it.sessionToken }.toSet()
        callbacks.keys.filter { it.sessionToken !in tokens && it.playbackState == null }.forEach { c ->
            callbacks.remove(c)?.let { c.unregisterCallback(it) }
        }
        for (c in list) {
            if (callbacks.keys.any { it.sessionToken == c.sessionToken }) continue
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
                override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
                override fun onSessionDestroyed() = refresh()
            }
            c.registerCallback(cb, main)
            callbacks[c] = cb
        }
        refresh()
    }

    private fun isPlaying(c: MediaController) = c.playbackState?.state.let {
        it == PlaybackState.STATE_PLAYING || it == PlaybackState.STATE_BUFFERING
    }

    private fun refresh() {
        val ctx = appCtx ?: return
        val all = callbacks.keys.toList()
        IslandBus.diag(
            "musik",
            if (all.isEmpty()) "tersambung · belum ada sesi musik"
            else all.joinToString(", ") { c ->
                val st = when (c.playbackState?.state) {
                    PlaybackState.STATE_PLAYING -> "main"
                    PlaybackState.STATE_PAUSED -> "jeda"
                    PlaybackState.STATE_BUFFERING -> "buffer"
                    PlaybackState.STATE_STOPPED -> "stop"
                    null -> "?"
                    else -> "lain"
                }
                val t = if (c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()) "tanpa judul" else "ada judul"
                "${c.packageName.substringAfterLast('.')}($st, $t)"
            },
        )
        // prefer whatever is playing; otherwise stick with the last one that had a song
        val pick = all.firstOrNull { isPlaying(it) && it.metadata != null }
            ?: current?.takeIf { cur -> all.any { it.sessionToken == cur.sessionToken } && cur.metadata != null }
            ?: all.firstOrNull { it.metadata != null }
        current = pick
        if (pick == null) {
            _now.value = null
            return
        }
        val md = pick.metadata
        val st = pick.playbackState
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        if (title.isBlank()) {
            _now.value = null
            return
        }
        val key = "${pick.packageName}|$title|$artist"
        val art = artCache.getOrPut(key) {
            if (artCache.size > 12) artCache.clear()
            val raw = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            raw?.let { shrink(it) }
        }
        val playing = isPlaying(pick)
        val np = NowPlaying(
            title = title,
            artist = artist,
            art = art,
            playing = playing,
            pkg = pick.packageName,
            appName = label(ctx, pick.packageName),
            durationMs = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            positionMs = st?.position ?: 0L,
            positionAt = st?.lastPositionUpdateTime?.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(),
            speed = st?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            sessionActivity = pick.sessionActivity,
            tint = tintOf(key, art),
        )
        _now.value = np

        if (playing && key != lastTrackKey) {
            lastTrackKey = key
            if (Prefs.current.featMedia && !IslandBus.expanded.value) {
                IslandBus.pop(
                    Flash(title, artist.ifBlank { np.appName }, icon = if (art == null) Ic.Music else null, art = art, tone = Tone.Accent),
                    3000,
                )
            }
        }
    }

    private fun shrink(b: Bitmap): Bitmap {
        val side = 192
        if (b.width <= side && b.height <= side) return b
        val f = side.toFloat() / maxOf(b.width, b.height)
        return runCatching { b.scale((b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1)) }.getOrDefault(b)
    }

    private fun label(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        pkg.substringAfterLast('.')
    }

    // --- transport controls -------------------------------------------------

    fun playPause() {
        val c = current ?: return
        if (isPlaying(c)) c.transportControls.pause() else c.transportControls.play()
    }

    fun next() { current?.transportControls?.skipToNext() }

    fun prev() { current?.transportControls?.skipToPrevious() }

    fun seekTo(fraction: Float) {
        val n = _now.value ?: return
        if (n.durationMs <= 0) return
        current?.transportControls?.seekTo((n.durationMs * fraction.coerceIn(0f, 1f)).toLong())
    }

}
