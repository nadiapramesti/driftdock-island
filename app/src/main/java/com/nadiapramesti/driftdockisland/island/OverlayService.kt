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
import androidx.compose.ui.unit.IntRect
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
    /** One overlay window (small = resting pill, big = flash/panel). */
    private class Win(val role: Role, val root: TouchRoot, val lp: WindowManager.LayoutParams) {
        var attached = false
        var pending: IntRect? = null
    }

    private var small: Win? = null
    private var big: Win? = null
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private var hiddenNow = false
    private var showSmall = true
    private var showBig = false
    private var swap: Runnable? = null
    private val owner = OverlayOwner()
    private val anchor = MutableStateFlow<Anchor?>(null)
    private val landscape = MutableStateFlow(false)
    private var status: StatusWatcher? = null
    private var eye: com.nadiapramesti.driftdockisland.system.EyeCare? = null
    private var bt: com.nadiapramesti.driftdockisland.system.BtWatcher? = null
    private var probe: View? = null
    private val fullscreen = MutableStateFlow(false)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        wm = getSystemService(WindowManager::class.java)
        IslandBus.diag.value = IslandBus.diag.value.filterKeys { it.startsWith("musik") }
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
        com.nadiapramesti.driftdockisland.system.Torch.init(this)
        com.nadiapramesti.driftdockisland.timer.Stopwatch.load(this)
        eye = com.nadiapramesti.driftdockisland.system.EyeCare(this, scope).also { it.start() }
        bt = com.nadiapramesti.driftdockisland.system.BtWatcher(this).also { it.start() }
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
                hiddenNow = hide
                applyVisibility()
                if (hide) IslandBus.expanded.value = false
            }
        }
        scope.launch { IslandBus.fx.collect { showFx(it) } }
        scope.launch { IslandBus.reply.collect { setBigFocusable(it != null) } }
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

    private fun attach() {
        small = makeWindow(Role.Small) ?: run { stopSelf(); return }
        big = makeWindow(Role.Big)
        applyVisibility()
        IslandBus.diag("jendela", if (big != null) "terpasang (2)" else "terpasang (kecil saja)")
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeWindow(role: Role): Win? {
        val view = TouchRoot(this) {
            if (role == Role.Big) {
                IslandBus.expanded.value = false
                IslandBus.reply.value = null
            }
        }
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val a = anchor.collectAsState().value
                if (a != null) {
                    IslandOverlay(
                        anchor = a,
                        role = role,
                        onWindow = { r -> applyWindow(role, r) },
                        onBigWanted = ::setBigWanted,
                        onOpenIntent = { pi -> sendPending(pi) },
                        onOpenApp = { media -> if (!media || !openMediaApp()) openApp(null) },
                        onCalibrate = { IslandBus.expanded.value = false; openApp(MainActivity.SCREEN_CALIBRATE) },
                    )
                }
            }
        }
        view.addView(compose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        if (role == Role.Big) view.visibility = View.GONE

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (role == Role.Big) flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        val params = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = if (role == Role.Big) "DriftdockIslandBig" else "DriftdockIsland"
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
        val win = Win(role, view, params)
        // register before addView: Compose may ask for the first size while addView is still running
        if (role == Role.Big) big = win else small = win
        val ok = runCatching { wm.addView(view, params) }
        if (ok.isFailure) {
            if (role == Role.Big) big = null else small = null
            IslandBus.diag("jendela ${role.name}", "GAGAL: ${ok.exceptionOrNull()?.javaClass?.simpleName}")
            return null
        }
        win.attached = true
        win.pending?.let { win.pending = null; applyWindow(role, it) }
        return win
    }

    /**
     * Swap windows without a gap: show the incoming one first, hide the outgoing one a few
     * frames later. Both draw the pill at the very same spot at that moment, so nothing flickers.
     */
    private fun setBigWanted(want: Boolean) {
        swap?.let { ui.removeCallbacks(it) }
        if (want) {
            showBig = true
            applyVisibility()
            swap = Runnable { showSmall = false; applyVisibility() }
        } else {
            showSmall = true
            applyVisibility()
            swap = Runnable { showBig = false; applyVisibility() }
        }
        ui.postDelayed(swap!!, 60)
    }

    /** The big window only takes keyboard focus while you're typing a reply. */
    private fun setBigFocusable(on: Boolean) {
        val w = big ?: return
        val p = w.lp
        val nf = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        p.flags = if (on) p.flags and nf.inv() else p.flags or nf
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING or
            (if (on) WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE else WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        if (w.attached) runCatching { wm.updateViewLayout(w.root, p) }
    }

    private var fxView: View? = null

    /** Full-screen, untouchable, 80% opacity (Android lets touches pass through at that level). */
    @Suppress("DEPRECATION")
    private fun showFx(e: Fx) {
        if (hiddenNow) return
        fxView?.let { runCatching { wm.removeViewImmediate(it) } }
        fxView = null
        val accent = androidx.compose.ui.graphics.Color(Prefs.current.accent)
        val corner = screenCornerDp()
        val holder = FrameLayout(this)
        holder.setViewTreeLifecycleOwner(owner)
        holder.setViewTreeSavedStateRegistryOwner(owner)
        val remove = {
            if (fxView === holder) {
                runCatching { wm.removeViewImmediate(holder) }
                fxView = null
            }
        }
        holder.addView(
            ComposeView(this).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    when (e) {
                        is Fx.Charge -> ChargeFx(e.pct, accent) { ui.post { remove() } }
                        is Fx.Edge -> EdgeFx(e.color, corner) { ui.post { remove() } }
                    }
                }
            },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            title = "DriftdockIslandFx"
            alpha = 0.8f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
        }
        fxView = holder
        if (runCatching { wm.addView(holder, p) }.isFailure) fxView = null
        // safety: never leave a full-screen layer behind
        ui.postDelayed({ remove() }, 6000)
    }

    private fun screenCornerDp(): androidx.compose.ui.unit.Dp {
        val d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val disp = getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(android.view.Display.DEFAULT_DISPLAY)
            val rc = disp?.getRoundedCorner(android.view.RoundedCorner.POSITION_TOP_LEFT)
            if (rc != null && rc.radius > 0) return androidx.compose.ui.unit.Dp(rc.radius / d)
        }
        return androidx.compose.ui.unit.Dp(36f)
    }

    private fun applyVisibility() {
        small?.root?.visibility = if (!hiddenNow && showSmall) View.VISIBLE else View.GONE
        big?.root?.visibility = if (!hiddenNow && showBig) View.VISIBLE else View.GONE
        if (hiddenNow) IslandBus.expanded.value = false
    }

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

    private fun applyWindow(role: Role, r: IntRect) {
        val win = (if (role == Role.Big) big else small) ?: return
        if (!win.attached) {
            win.pending = r // not on screen yet; apply right after addView
            return
        }
        val p = win.lp
        val w = r.width.coerceAtLeast(1)
        val h = r.height.coerceAtLeast(1)
        if (p.x == r.left && p.y == r.top && p.width == w && p.height == h) return
        p.x = r.left
        p.y = r.top
        p.width = w
        p.height = h
        val res = runCatching { wm.updateViewLayout(win.root, p) }
        IslandBus.diag("posisi ${if (role == Role.Big) "besar" else "kecil"}", "x=${r.left} y=${r.top} ${w}x$h" + (res.exceptionOrNull()?.let { " ERR ${it.javaClass.simpleName}" } ?: ""))
    }

    private fun openApp(screen: String?) {
        val i = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (screen != null) i.putExtra(MainActivity.EXTRA_SCREEN, screen)
        runCatching { startActivity(i) }
    }

    private fun sendPending(pi: android.app.PendingIntent): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 34) {
            @Suppress("DEPRECATION")
            val opts = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            pi.send(opts.toBundle())
        } else {
            pi.send()
        }
    }.isSuccess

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
        eye?.stop()
        bt?.stop()
        com.nadiapramesti.driftdockisland.system.Torch.release()
        probe?.let { runCatching { wm.removeViewImmediate(it) } }
        probe = null
        swap?.let { ui.removeCallbacks(it) }
        listOfNotNull(small, big).forEach { w -> runCatching { wm.removeViewImmediate(w.root) } }
        fxView?.let { runCatching { wm.removeViewImmediate(it) } }
        fxView = null
        small = null
        big = null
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

        override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
            if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                if (event.action == android.view.KeyEvent.ACTION_UP) onOutside()
                return true
            }
            return super.dispatchKeyEvent(event)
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
