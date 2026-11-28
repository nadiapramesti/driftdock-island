package com.nadiapramesti.driftdockisland.island

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nadiapramesti.driftdockisland.MainActivity
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.media.MediaHub
import com.nadiapramesti.driftdockisland.system.Notifs
import com.nadiapramesti.driftdockisland.system.StatusWatcher
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Hosts the island window. Runs as a foreground service so Android keeps it alive. */
class OverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private var root: TouchRoot? = null
    private var lp: WindowManager.LayoutParams? = null
    private val owner = OverlayOwner()
    private val anchor = MutableStateFlow<Anchor?>(null)
    private val landscape = MutableStateFlow(false)
    private var status: StatusWatcher? = null
    private var probe: View? = null
    private val fullscreen = MutableStateFlow(false)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        wm = getSystemService(WindowManager::class.java)
        IslandBus.diag.value = emptyMap()
        IslandBus.diag("layanan", "mulai")
        goForeground()
        if (!Settings.canDrawOverlays(this)) {
            IslandBus.diag("layanan", "berhenti: izin overlay belum ada")
            stopSelf()
            return
        }
        owner.start()
        refreshAnchor()
        attach()
        IslandBus.running.value = true
        status = StatusWatcher(this).also { it.start() }
        attachProbe()

        scope.launch {
            IslandBus.flashRequests.collectLatest { (f, ms) ->
                IslandBus.flash.value = f
                delay(ms)
                IslandBus.flash.value = null
            }
        }
        scope.launch {
            combine(landscape, fullscreen, IslandBus.calibrating, Prefs.config) { land, full, cal, cfg ->
                !cal && (land || (full && cfg.hideFullscreen))
            }.collect { hide ->
                IslandBus.hidden.value = hide
                IslandBus.diag("tampil", if (hide) "disembunyiin" else "ya")
                root?.visibility = if (hide) View.GONE else View.VISIBLE
                if (hide) IslandBus.expanded.value = false
            }
        }
        scope.launch {
            delay(450)
            IslandBus.pop(Flash("Driftdock Island aktif", "Tap pil buat buka panel", Ic.Island, tone = Tone.Accent), 2400)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.update { it.copy(enabled = false) }
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        refreshAnchor()
    }

    private fun refreshAnchor() {
        val a = Geometry.detect(this)
        IslandBus.diag(
            "kamera",
            (if (a.hasCutout) "terdeteksi" else "nggak terdeteksi") +
                " cx=${a.cx.toInt()} cy=${a.cy.toInt()} ${a.camW.toInt()}x${a.camH.toInt()} layar=${a.screenW}x${a.screenH}",
        )
        landscape.value = a.landscape
        if (!a.landscape) anchor.value = a
    }

    private fun goForeground() {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, Notifs.ONGOING_ID, Notifs.ongoing(this), type)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attach() {
        val view = TouchRoot(this) { IslandBus.expanded.value = false }
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val a = anchor.collectAsState().value
                if (a != null) {
                    IslandOverlay(
                        anchor = a,
                        onWindow = ::applyWindow,
                        onOpenApp = { media -> if (!media || !openMediaApp()) openApp(null) },
                        onCalibrate = { IslandBus.expanded.value = false; openApp(MainActivity.SCREEN_CALIBRATE) },
                    )
                }
            }
        }
        view.addView(compose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "DriftdockIsland"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            // Don't let the system push the window below the status bar.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        }
        // Set these BEFORE addView: Compose may ask for the first resize while addView is still running.
        root = view
        lp = params
        runCatching { wm.addView(view, params) }.onFailure {
            root = null
            lp = null
            IslandBus.diag("jendela", "GAGAL dipasang: ${it.javaClass.simpleName} ${it.message}")
            stopSelf()
            return
        }
        attached = true
        IslandBus.diag("jendela", "terpasang")
        pending?.let { pending = null; applyWindow(it) }
    }

    private var attached = false
    private var pending: WindowBox? = null

    /**
     * A 1px invisible, untouchable window that is laid out *inside* the system bars.
     * When another app goes fullscreen the status bar disappears, the probe slides to y=0,
     * and we know to hide. No accessibility service needed.
     */
    @Suppress("DEPRECATION")
    private fun attachProbe() {
        val v = View(this)
        val p = WindowManager.LayoutParams(
            1, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSPARENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0f
            title = "DriftdockIslandProbe"
        }
        val loc = IntArray(2)
        var probeWorks = false
        v.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            view.getLocationOnScreen(loc)
            // Some phones never push overlay windows below the status bar. Then y is always 0 and
            // the probe can't tell anything -> only trust it after we've seen it sit below the bar once.
            if (loc[1] > 0) probeWorks = true
            fullscreen.value = probeWorks && loc[1] <= 0
        }
        if (runCatching { wm.addView(v, p) }.isSuccess) probe = v
    }

    private fun applyWindow(b: WindowBox) {
        val v = root
        val p = lp
        if (v == null || p == null || !attached) {
            pending = b // not on screen yet; apply right after addView
            return
        }
        val screenW = anchor.value?.screenW ?: return
        val w = b.width.coerceIn(1, screenW)
        val h = b.height.coerceAtLeast(1)
        val x = windowLeft(b.centerX, w, screenW)
        if (p.x == x && p.y == b.top && p.width == w && p.height == h && v.width > 1) return
        p.x = x
        p.y = b.top
        p.width = w
        p.height = h
        val res = runCatching { wm.updateViewLayout(v, p) }
        IslandBus.diag("posisi", "x=$x y=${b.top} ${w}x$h" + (res.exceptionOrNull()?.let { " ERR ${it.javaClass.simpleName}" } ?: ""))
    }

    private fun openApp(screen: String?) {
        val i = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (screen != null) i.putExtra(MainActivity.EXTRA_SCREEN, screen)
        runCatching { startActivity(i) }
    }

    /** Long-press while music is around: jump into the player (Spotify, YT Music, …). */
    private fun openMediaApp(): Boolean {
        val np = MediaHub.now.value ?: return false
        val pi = np.sessionActivity
        if (pi != null) {
            val ok = runCatching {
                if (Build.VERSION.SDK_INT >= 34) {
                    @Suppress("DEPRECATION")
                    val opts = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    pi.send(opts.toBundle())
                } else {
                    pi.send()
                }
            }.isSuccess
            if (ok) return true
        }
        val launch = packageManager.getLaunchIntentForPackage(np.pkg) ?: return false
        return runCatching { startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    override fun onDestroy() {
        scope.cancel()
        status?.stop()
        probe?.let { runCatching { wm.removeViewImmediate(it) } }
        probe = null
        root?.let { runCatching { wm.removeViewImmediate(it) } }
        root = null
        owner.stop()
        IslandBus.running.value = false
        IslandBus.hidden.value = false
        IslandBus.expanded.value = false
        IslandBus.flash.value = null
        super.onDestroy()
    }

    /** Catches taps outside the island to fold the panel back. */
    private class TouchRoot(ctx: Context, val onOutside: () -> Unit) : FrameLayout(ctx) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutside()
                return true
            }
            return super.dispatchTouchEvent(ev)
        }
    }

    companion object {
        const val ACTION_STOP = "stop"

        fun start(ctx: Context) {
            if (!Settings.canDrawOverlays(ctx)) return
            ContextCompat.startForegroundService(ctx, Intent(ctx, OverlayService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, OverlayService::class.java))
        }
    }
}
