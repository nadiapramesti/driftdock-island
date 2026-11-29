package com.nadiapramesti.driftdockisland.island

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import com.nadiapramesti.driftdockisland.data.Config
import com.nadiapramesti.driftdockisland.data.Prefs
import kotlin.math.max
import kotlin.math.min

/** Where the front camera is, in screen pixels (portrait). */
data class Anchor(
    val cx: Float,
    val cy: Float,
    val camW: Float,
    val camH: Float,
    val screenW: Int,
    val screenH: Int,
    val density: Float,
    val hasCutout: Boolean,
) {
    val landscape: Boolean get() = screenW > screenH
}

object Geometry {

    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun statusBarHeight(ctx: Context): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else (24 * ctx.resources.displayMetrics.density).toInt()
    }

    fun detect(ctx: Context): Anchor {
        val dm = ctx.getSystemService(DisplayManager::class.java)
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val size = Point()
        @Suppress("DEPRECATION") display.getRealSize(size)
        val density = ctx.resources.displayMetrics.density

        var rect: Rect? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            rect = display.cutout?.boundingRects
                ?.filter { it.top < size.y / 5 && it.width() > 0 }
                ?.minByOrNull { it.top }
        }
        if (rect == null) rect = parseMeasured(Prefs.current.measuredCutout)

        val sane = rect != null && rect.width() < size.x * 0.6f && size.x < size.y
        return if (sane && rect != null) {
            Anchor(
                cx = rect.exactCenterX(), cy = rect.exactCenterY(),
                camW = rect.width().toFloat(), camH = rect.height().toFloat(),
                screenW = size.x, screenH = size.y, density = density, hasCutout = true,
            )
        } else {
            Anchor(
                cx = size.x / 2f, cy = statusBarHeight(ctx) / 2f,
                camW = 0f, camH = 0f,
                screenW = size.x, screenH = size.y, density = density, hasCutout = false,
            )
        }
    }

    private fun parseMeasured(s: String): Rect? {
        val p = s.split(',').mapNotNull { it.trim().toIntOrNull() }
        return if (p.size == 4) Rect(p[0], p[1], p[2], p[3]) else null
    }
}

/** All pill sizes in px, derived from the camera position and the user's nudges. */
class PillGeo(private val a: Anchor, c: Config) {
    private val d = a.density
    /** The lens itself: cutout boxes are often taller than the hole (they reach the screen edge). */
    val lens: Float = if (a.hasCutout) min(a.camW, a.camH) else 0f
    val h: Float = clamp(lens + 5 * d, 26 * d, 34 * d) * c.scale
    val idleW: Float = max(lens + 1.9f * h, 2.6f * h)
    val compactW: Float = idleW + 1.9f * h
    /** Wider resting pill for live activities (ride status, navigation): room for a few words. */
    val liveW: Float = min(idleW + 4.2f * h, a.screenW - 40 * d)
    val flashW: Float = min(a.screenW - 24 * d, 312 * d)
    val flashH: Float = h + 36 * d
    val panelW: Float = min(a.screenW - 20 * d, 380 * d)
    val cx: Float = a.cx + c.offsetXDp * d
    /** Centre the pill on the lens: for a box touching the top edge the lens sits at its bottom. */
    val lensCy: Float = if (a.hasCutout && a.camH > a.camW * 1.2f) a.cy + (a.camH - a.camW) / 2f - (a.camH - a.camW) / 4f else a.cy
    val top: Float = max(lensCy - h / 2f, 1 * d) + c.offsetYDp * d
    val edge: Float = 10 * d
    val hasLens: Boolean = a.hasCutout
    /** The lens never moves with the user's nudges; only the pill does. */
    val lensCx: Float = a.cx
    val ringR: Float = lens * 0.42f + 3 * d

    /** Fixed horizontal anchor of the overlay window: the panel's centre. Never moves while animating. */
    val anchorX: Float get() = clamp(cx, panelW / 2f + edge, a.screenW - panelW / 2f - edge)
    val screenW: Int get() = a.screenW

    fun rect(w: Float, hh: Float): androidx.compose.ui.geometry.Rect {
        val center = clamp(cx, w / 2f + edge, a.screenW - w / 2f - edge)
        return androidx.compose.ui.geometry.Rect(center - w / 2f, top, center + w / 2f, top + hh)
    }

    private fun clamp(v: Float, lo: Float, hi: Float) = if (lo > hi) (lo + hi) / 2f else v.coerceIn(lo, hi)
}
