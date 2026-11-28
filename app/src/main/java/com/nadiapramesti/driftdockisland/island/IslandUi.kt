package com.nadiapramesti.driftdockisland.island

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.using
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.T
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

sealed interface Mode {
    val key: String

    data object Idle : Mode {
        override val key = "idle"
    }

    data class Pop(val f: Flash) : Mode {
        override val key: String get() = "pop${f.key}"
    }

    data object Panel : Mode {
        override val key = "panel"
    }
}

val IslandSpring = spring<Rect>(dampingRatio = 0.78f, stiffness = 380f)

private fun Rect.union(o: Rect) = Rect(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))

/**
 * The live overlay. The window is resized in two steps around every animation
 * (grow to fit both shapes first, shrink to the new shape after), so the pill
 * animates smoothly inside it without the window relayouting every frame.
 */
@Composable
fun IslandOverlay(
    anchor: Anchor,
    onWindow: (IntRect) -> Unit,
    onOpenApp: () -> Unit,
    onCalibrate: () -> Unit,
) {
    val cfg by Prefs.config.collectAsState()
    val expanded by IslandBus.expanded.collectAsState()
    val flash by IslandBus.flash.collectAsState()
    val calibrating by IslandBus.calibrating.collectAsState()
    val accent = Color(cfg.accent)
    val haptics = LocalHapticFeedback.current
    val dens = LocalDensity.current

    val geo = remember(anchor, cfg.offsetXDp, cfg.offsetYDp, cfg.scale) { PillGeo(anchor, cfg) }
    val d = anchor.density
    val f = flash
    val mode: Mode = when {
        expanded -> Mode.Panel
        f != null -> Mode.Pop(f)
        else -> Mode.Idle
    }
    val panelH = geo.h + (12 + 46 + 16) * d
    fun sizeOf(m: Mode): Pair<Float, Float> = when (m) {
        Mode.Idle -> geo.idleW to geo.h
        is Mode.Pop -> geo.flashW to geo.flashH
        Mode.Panel -> geo.panelW to panelH
    }
    val (tw, th) = sizeOf(mode)
    val target = geo.rect(tw, th)

    val anim = remember { Animatable(target, Rect.VectorConverter) }
    var origin by remember { mutableStateOf(IntOffset.Zero) }
    val padX = 18 * d
    val padTop = 6 * d
    val padBottom = 26 * d
    fun push(r: Rect) {
        val ir = IntRect(
            floor(r.left - padX).toInt(), floor(r.top - padTop).toInt(),
            ceil(r.right + padX).toInt(), ceil(r.bottom + padBottom).toInt(),
        )
        origin = ir.topLeft
        onWindow(ir)
    }
    LaunchedEffect(target) {
        push(anim.value.union(target))
        withFrameNanos { }
        anim.animateTo(target, IslandSpring)
        push(target)
    }

    val modeNow by rememberUpdatedState(mode)
    val r = anim.value
    val wDp = with(dens) { r.width.toDp() }
    val hDp = with(dens) { r.height.toDp() }
    val shape = RoundedCornerShape((hDp / 2).coerceAtMost(30.dp))
    val idleHDp = with(dens) { geo.h.toDp() }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset((r.left - origin.x).roundToInt(), (r.top - origin.y).roundToInt()) }
                .size(wDp, hDp + 16.dp) // invisible tap strip under the pill (status bar may eat taps on top)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            IslandBus.expanded.value = modeNow != Mode.Panel
                        },
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            IslandBus.expanded.value = false
                            onOpenApp()
                        },
                    )
                },
        ) {
            Box(
                Modifier
                    .size(wDp, hDp)
                    .shadow(if (mode == Mode.Idle) 0.dp else 18.dp, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .background(Color.Black)
                    .then(if (calibrating) Modifier.border(1.5.dp, accent, shape) else Modifier),
            ) {
                AnimatedContent(
                    targetState = mode,
                    contentKey = { it.key },
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        (fadeIn(tween(200, delayMillis = 90)) + scaleIn(tween(280, delayMillis = 60), initialScale = 0.94f)) togetherWith
                            fadeOut(tween(90)) using null
                    },
                    label = "island",
                ) { m ->
                    val (cw, ch) = sizeOf(m)
                    Box(Modifier.requiredSize(with(dens) { cw.toDp() }, with(dens) { ch.toDp() })) {
                        when (m) {
                            Mode.Idle -> if (calibrating) CalibrateMarks(accent) else Unit
                            is Mode.Pop -> FlashContent(m.f, accent, idleHDp)
                            Mode.Panel -> PanelContent(accent, idleHDp, onOpenApp, onCalibrate)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrateMarks(accent: Color) {
    Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(accent))
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(accent))
    }
}

/** Short "something happened" layout. Top band stays empty for the camera, content sits underneath. */
@Composable
fun FlashContent(f: Flash, accent: Color, cameraBand: Dp) {
    val toneColor = when (f.tone) {
        Tone.Neutral -> Color.White.copy(alpha = 0.12f)
        Tone.Accent -> accent
        Tone.Good -> Ink.Good
        Tone.Warn -> Ink.Warn
    }
    Row(
        Modifier
            .fillMaxSize()
            .padding(start = 12.dp, end = 16.dp, bottom = 10.dp, top = (cameraBand - 4.dp).coerceAtLeast(0.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            f.art != null -> Image(
                f.art.asImageBitmap(), null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)),
            )
            f.icon != null -> Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(50)).background(toneColor),
                contentAlignment = Alignment.Center,
            ) {
                val iconTint = if (f.tone == Tone.Neutral) Color.White else Color(0xFF130D06)
                Icon(f.icon, null, tint = iconTint, modifier = Modifier.size(19.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.title, style = T.h3.copy(fontSize = 14.5.sp, lineHeight = 18.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (f.bar != null) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f))) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth(f.bar.coerceIn(0f, 1f)).clip(RoundedCornerShape(50))
                            .background(if (f.tone == Tone.Warn) Ink.Warn else accent),
                    )
                }
            } else if (f.sub != null) {
                Text(f.sub, style = T.small.copy(fontSize = 12.5.sp, lineHeight = 16.sp), color = Color.White.copy(alpha = 0.58f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (f.value != null) {
            Spacer(Modifier.width(10.dp))
            Text(f.value, style = T.num.copy(fontSize = 14.sp), color = Color.White)
        }
    }
}

private data class BatterySnap(val pct: Int, val charging: Boolean)

private fun readBattery(ctx: Context): BatterySnap? {
    val i = ContextCompat.registerReceiver(ctx, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED) ?: return null
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    if (level < 0 || scale <= 0) return null
    return BatterySnap(level * 100 / scale, status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL)
}

@Composable
private fun PanelContent(accent: Color, cameraBand: Dp, onOpenApp: () -> Unit, onCalibrate: () -> Unit) {
    val ctx = LocalContext.current
    val battery = remember { readBattery(ctx) }
    val date = remember { SimpleDateFormat("EEE, d MMM", Locale.forLanguageTag("id-ID")).format(Date()) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().height(cameraBand).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(date, style = T.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(600)), color = Color.White.copy(alpha = 0.62f))
            Spacer(Modifier.weight(1f))
            if (battery != null) {
                val low = !battery.charging && battery.pct <= 20
                Icon(if (battery.charging) Ic.Bolt else Ic.Battery, null, tint = if (low) Ink.Warn else if (battery.charging) Ink.Good else Color.White.copy(alpha = 0.62f), modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("${battery.pct}%", style = T.num.copy(fontSize = 13.sp), color = if (low) Ink.Warn else Color.White.copy(alpha = 0.8f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IslandAction("Buka app", Ic.Open, accent, onOpenApp)
            IslandAction("Atur posisi", Ic.Target, accent, onCalibrate)
        }
    }
}

@Composable
private fun RowScope.IslandAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .weight(1f)
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.09f))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = T.small.copy(fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(650)), color = Color.White)
    }
}
