package com.nadiapramesti.driftdockisland.island

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
import com.nadiapramesti.driftdockisland.agenda.Agenda
import com.nadiapramesti.driftdockisland.agenda.inWords
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.media.MediaHub
import com.nadiapramesti.driftdockisland.media.MediaListener
import com.nadiapramesti.driftdockisland.media.NowPlaying
import com.nadiapramesti.driftdockisland.media.NotifHub
import androidx.compose.ui.focus.focusRequester
import com.nadiapramesti.driftdockisland.system.Torch
import com.nadiapramesti.driftdockisland.timer.TimerEngine
import com.nadiapramesti.driftdockisland.timer.TimerKind
import com.nadiapramesti.driftdockisland.timer.TimerState
import com.nadiapramesti.driftdockisland.timer.fmtClock
import com.nadiapramesti.driftdockisland.timer.Stopwatch
import com.nadiapramesti.driftdockisland.timer.StopwatchState
import com.nadiapramesti.driftdockisland.timer.fmtStopwatch
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.T
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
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

    data class Live(val kind: LiveKind) : Mode {
        override val key: String get() = "live-$kind"
    }

    data class Pop(val f: Flash) : Mode {
        override val key: String get() = "pop${f.key}"
    }

    data class Call(val c: CallInfo) : Mode {
        override val key: String get() = "call-${c.key}"
    }

    data class Reply(val t: ReplyTarget) : Mode {
        override val key: String get() = "reply-${t.key}"
    }

    data object Panel : Mode {
        override val key = "panel"
    }
}

enum class LiveKind { Music, Timer, Progress, Stopwatch, Call, Activity }

val IslandSpring = spring<Rect>(dampingRatio = 0.78f, stiffness = 380f)

/** Overlay window placement: horizontal centre (px), top, width, height. */
data class WindowBox(val centerX: Float, val top: Int, val width: Int, val height: Int)

/**
 * Where the window's left edge goes for a given width. The service and the composable both call
 * this — the composable with the width it actually got — so they always agree, frame for frame.
 */
fun windowLeft(centerX: Float, width: Int, screenW: Int): Int =
    (centerX - width / 2f).roundToInt().coerceIn(0, (screenW - width).coerceAtLeast(0))

private fun Rect.union(o: Rect) = Rect(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))

/**
 * The live overlay. The window is resized in two steps around every animation
 * (grow to fit both shapes first, shrink to the new shape after), so the pill
 * animates smoothly inside it without the window relayouting every frame.
 */
enum class Role { Small, Big }

/** Height of the invisible tap strip under the resting pill. Small on purpose: it blocks the app below. */
const val TAP_STRIP_DP = 16

/**
 * One of the two island windows.
 *
 * Small: a fixed little window that only ever shows the resting pill (idle / music / timer).
 * Big: a fixed large window where the pill grows into a flash or the panel and shrinks back.
 *
 * Neither window ever moves or resizes while animating (that is what made the pill slide on some
 * phones). The service swaps which window is visible at the exact moment the big pill is back at
 * the small pill's spot, so the swap is invisible.
 */
@Composable
fun IslandOverlay(
    anchor: Anchor,
    role: Role,
    onWindow: (IntRect) -> Unit,
    onBigWanted: (Boolean) -> Unit,
    onOpenIntent: (android.app.PendingIntent) -> Boolean,
    onOpenApp: (media: Boolean) -> Unit,
    onCalibrate: () -> Unit,
) {
    val cfg by Prefs.config.collectAsState()
    val now by MediaHub.now.collectAsState()
    val listenerOn by MediaListener.connected.collectAsState()
    val timer by TimerEngine.state.collectAsState()
    val expanded by IslandBus.expanded.collectAsState()
    val flash by IslandBus.flash.collectAsState()
    val calibrating by IslandBus.calibrating.collectAsState()
    val progress by IslandBus.progress.collectAsState()
    val stopwatch by Stopwatch.state.collectAsState()
    val call by IslandBus.call.collectAsState()
    val live by IslandBus.live.collectAsState()
    val reply by IslandBus.reply.collectAsState()
    val coverTint = now?.tint?.takeIf { cfg.coverAccent && cfg.featMedia && now?.playing == true }
    val accent by androidx.compose.animation.animateColorAsState(
        if (coverTint != null) Color(coverTint) else Color(cfg.accent), tween(600), label = "accent",
    )
    val haptics = LocalHapticFeedback.current
    val dens = LocalDensity.current

    val geo = remember(anchor, cfg.offsetXDp, cfg.offsetYDp, cfg.scale) { PillGeo(anchor, cfg) }
    val d = anchor.density
    val f = flash
    val c = call
    val smallMode: Mode = when {
        cfg.featCalls && c != null && !c.incoming -> Mode.Live(LiveKind.Call)
        cfg.featTimer && timer != null -> Mode.Live(LiveKind.Timer)
        cfg.featLive && live != null -> Mode.Live(LiveKind.Activity)
        cfg.progressPill && progress != null -> Mode.Live(LiveKind.Progress)
        cfg.featTimer && stopwatch?.running == true -> Mode.Live(LiveKind.Stopwatch)
        cfg.featMedia && now?.playing == true -> Mode.Live(LiveKind.Music)
        else -> Mode.Idle
    }
    val rp = reply
    val fullMode: Mode = when {
        rp != null -> Mode.Reply(rp)
        expanded -> Mode.Panel
        cfg.featCalls && c != null && c.incoming -> Mode.Call(c)
        f != null -> Mode.Pop(f)
        else -> smallMode
    }
    val bigActive = fullMode is Mode.Pop || fullMode == Mode.Panel || fullMode is Mode.Call || fullMode is Mode.Reply
    val mode = if (role == Role.Small) smallMode else fullMode

    val showMedia = cfg.featMedia
    val showTimer = cfg.featTimer
    val showAgenda = cfg.featAgenda
    val showControls = cfg.featControls
    val showLive = cfg.featLive && live != null
    val panelH = geo.h + (
        12 + (if (showLive) LIVE_H + 12 else 0) + (if (showMedia) MEDIA_H + 12 else 0) + (if (showTimer) TIMER_H + 12 else 0) +
            (if (showControls) CONTROLS_H + 12 else 0) +
            (if (showAgenda) AGENDA_H + 12 else 0) + 46 + 16
        ) * d
    fun sizeOf(m: Mode): Pair<Float, Float> = when (m) {
        Mode.Idle -> geo.idleW to geo.h
        is Mode.Live -> (if (m.kind == LiveKind.Activity) geo.liveW else geo.compactW) to geo.h
        is Mode.Pop -> geo.flashW to geo.flashH
        is Mode.Call -> geo.flashW to geo.flashH
        is Mode.Reply -> geo.panelW to geo.h + REPLY_H * d
        Mode.Panel -> geo.panelW to panelH
    }
    fun rectOf(m: Mode): Rect = sizeOf(m).let { (w, h) -> geo.rect(w, h) }
    val target = rectOf(mode)

    // Fixed window for this role: big enough for every shape it will ever draw.
    // Small window: hug the pill tightly so it never covers buttons of the app underneath.
    // Only a thin strip under the pill stays tappable (the status bar eats taps on the pill itself).
    val small = role == Role.Small
    val padX = (if (small) 4 else 22) * d
    val padTop = (if (small) 2 else 6) * d
    val padBottom = (if (small) TAP_STRIP_DP + 2 else 50) * d
    val shapes = if (role == Role.Small) {
        listOf(rectOf(Mode.Idle), rectOf(Mode.Live(LiveKind.Music)), rectOf(Mode.Live(LiveKind.Activity)))
    } else {
        listOf(rectOf(Mode.Idle), rectOf(Mode.Live(LiveKind.Music)), rectOf(Mode.Live(LiveKind.Activity)), geo.rect(geo.flashW, geo.flashH), geo.rect(geo.panelW, panelH), geo.rect(geo.panelW, geo.h + REPLY_H * d))
    }
    val box = shapes.reduce { a, b -> a.union(b) }
    val win = IntRect(
        floor(box.left - padX).toInt().coerceAtLeast(0), floor(box.top - padTop).toInt(),
        ceil(box.right + padX).toInt().coerceAtMost(geo.screenW), ceil(box.bottom + padBottom).toInt(),
    )
    LaunchedEffect(win) { onWindow(win) }

    val anim = remember { Animatable(target, Rect.VectorConverter) }
    LaunchedEffect(target) { anim.animateTo(target, IslandSpring) }
    if (role == Role.Big) {
        val want = bigActive || anim.isRunning
        LaunchedEffect(want) { onBigWanted(want) }
    }

    val modeNow by rememberUpdatedState(fullMode)
    val callNow by rememberUpdatedState(call)
    val liveNow by rememberUpdatedState(live)
    val longPressOpensMedia by rememberUpdatedState(cfg.featMedia && now != null && !(cfg.featTimer && timer != null))
    val swipeOn by rememberUpdatedState(cfg.swipeMusic && cfg.featMedia && now != null)
    val r = anim.value
    val wDp = with(dens) { r.width.toDp() }
    val hDp = with(dens) { r.height.toDp() }
    val shape = RoundedCornerShape((hDp / 2).coerceAtMost(30.dp))
    val idleHDp = with(dens) { geo.h.toDp() }
    val resting = mode == Mode.Idle || mode is Mode.Live

    if (role == Role.Small) {
        LaunchedEffect(Unit) { IslandBus.diag("gambar", "compose jalan") }
        SideEffect { IslandBus.diag("ukuran", "kecil ${win.width}x${win.height} · pil ${r.width.toInt()}x${r.height.toInt()}") }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .offset { IntOffset((r.left - win.left).roundToInt(), (r.top - win.top).roundToInt()) }
                .size(wDp, hDp + TAP_STRIP_DP.dp) // thin tap strip under the pill: the status bar eats taps on the pill itself on some phones
                .pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            val th = 36.dp.toPx()
                            if (swipeOn && total < -th) {
                                MediaHub.next()
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else if (swipeOn && total > th) {
                                MediaHub.prev()
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                    ) { change, dx ->
                        total += dx
                        change.consume()
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            IslandBus.lastTap.value = System.currentTimeMillis()
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val mn = modeNow
                            val rt = (mn as? Mode.Pop)?.f?.reply
                            if (rt != null) {
                                IslandBus.flash.value = null
                                IslandBus.reply.value = rt
                                return@detectTapGestures
                            }
                            if (mn is Mode.Reply) return@detectTapGestures
                            val pi = when {
                                mn is Mode.Pop -> mn.f.tap
                                mn is Mode.Live && mn.kind == LiveKind.Call -> callNow?.open
                                mn is Mode.Live && mn.kind == LiveKind.Activity -> liveNow?.open
                                else -> null
                            }
                            if (pi != null && onOpenIntent(pi)) {
                                IslandBus.flash.value = null
                                return@detectTapGestures
                            }
                            IslandBus.expanded.value = modeNow != Mode.Panel
                        },
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            IslandBus.expanded.value = false
                            onOpenApp(longPressOpensMedia)
                        },
                    )
                },
        ) {
            Box(
                Modifier
                    .size(wDp, hDp)
                    .shadow(if (resting) 0.dp else 22.dp, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(shape)
                    .pillSurface(cfg.pillStyle, small = resting, shape = shape)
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
                            is Mode.Live -> when (m.kind) {
                                LiveKind.Timer -> LiveTimer(timer, accent, idleHDp)
                                LiveKind.Progress -> LiveProgress(progress, accent, idleHDp)
                                LiveKind.Music -> LiveMusic(now, accent, idleHDp)
                                LiveKind.Stopwatch -> LiveStopwatch(stopwatch, accent, idleHDp)
                                LiveKind.Call -> LiveCall(call, idleHDp)
                                LiveKind.Activity -> LiveActivity(live, accent, idleHDp, geo)
                            }
                            is Mode.Pop -> FlashContent(m.f, accent, idleHDp)
                            is Mode.Call -> CallContent(m.c, idleHDp, onOpenIntent)
                            is Mode.Reply -> ReplyContent(m.t, accent, idleHDp, onOpenIntent)
                            Mode.Panel -> PanelContent(
                                accent, idleHDp, if (showMedia) now else null, showMedia, listenerOn, showTimer, timer, showAgenda, showControls, stopwatch, showLive, live,
                                onOpenApp = { onOpenApp(false) }, onCalibrate = onCalibrate,
                            )
                        }
                    }
                }
                if (resting) CameraRing(geo, r, cfg, timer, now, if (cfg.progressPill) progress else null, accent)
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
    val toneColor = f.tint ?: when (f.tone) {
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
                val iconTint = if (f.tone == Tone.Neutral && f.tint == null) Color.White else Color(0xFF130D06)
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
private fun PanelContent(
    accent: Color,
    cameraBand: Dp,
    np: NowPlaying?,
    showMedia: Boolean,
    listenerOn: Boolean,
    showTimer: Boolean,
    timer: TimerState?,
    showAgenda: Boolean,
    showControls: Boolean,
    stopwatch: StopwatchState?,
    showLive: Boolean,
    live: LiveInfo?,
    onOpenApp: () -> Unit,
    onCalibrate: () -> Unit,
) {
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
        if (showMedia) {
            MediaSection(np, accent, listenerOn)
            Spacer(Modifier.height(12.dp))
        }
        if (showLive) {
            LiveSection(live, accent)
            Spacer(Modifier.height(12.dp))
        }
        if (showTimer) {
            TimerSection(timer, stopwatch, accent)
            Spacer(Modifier.height(12.dp))
        }
        if (showAgenda) {
            AgendaSection()
            Spacer(Modifier.height(12.dp))
        }
        if (showControls) {
            ControlsSection(accent)
            Spacer(Modifier.height(12.dp))
        }
        Shortcuts(accent, onOpenApp, onCalibrate)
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

const val MEDIA_H = 150

/** Compact idle: cover on the left of the camera, equalizer on the right. */
@Composable
private fun LiveMusic(np: NowPlaying?, accent: Color, band: Dp) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((band - 22.dp) / 2).coerceAtLeast(6.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(np?.art, 22.dp, 7.dp, accent)
        Spacer(Modifier.weight(1f))
        Equalizer(np?.playing == true, accent, 13.dp)
    }
}

@Composable
fun Cover(art: android.graphics.Bitmap?, size: Dp, radius: Dp, accent: Color) {
    if (art != null) {
        Image(art.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(RoundedCornerShape(radius)))
    } else {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(radius))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(accent, Color(0xFF3A1F45)))),
            contentAlignment = Alignment.Center,
        ) { Icon(Ic.Music, null, tint = Color.White, modifier = Modifier.size(size * 0.5f)) }
    }
}

@Composable
fun Equalizer(playing: Boolean, color: Color, height: Dp) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "eq")
    Row(Modifier.height(height), horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.Bottom) {
        repeat(4) { i ->
            val v by t.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    tween(380 + i * 85, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    androidx.compose.animation.core.RepeatMode.Reverse,
                    androidx.compose.animation.core.StartOffset(i * 120),
                ),
                label = "bar$i",
            )
            Box(Modifier.width(3.dp).fillMaxHeight(if (playing) v else 0.28f).clip(RoundedCornerShape(50)).background(color))
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun MediaSection(np: NowPlaying?, accent: Color, listenerOn: Boolean) {
    var pos by remember { mutableStateOf(np?.positionNow() ?: 0L) }
    LaunchedEffect(np) {
        pos = np?.positionNow() ?: 0L
        while (np?.playing == true) {
            kotlinx.coroutines.delay(1000)
            pos = np.positionNow()
        }
    }
    Column(Modifier.fillMaxWidth().height(MEDIA_H.dp).padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(np?.art, 56.dp, 14.dp, accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    np?.title ?: "Belum ada lagu",
                    style = T.h3.copy(fontSize = 15.5.sp, lineHeight = 20.sp), color = Color.White,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        np != null -> listOf(np.artist, np.appName).filter { it.isNotBlank() }.joinToString(" · ")
                        !listenerOn -> "Izinkan akses notifikasi di app dulu"
                        else -> "Putar sesuatu di Spotify, YouTube Music, dll."
                    },
                    style = T.small.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.55f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (np != null) {
                Spacer(Modifier.width(10.dp))
                Equalizer(np.playing, accent, 16.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
        val dur = np?.durationMs ?: 0L
        val frac = if (dur > 0) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
        Box(
            Modifier.fillMaxWidth().height(12.dp)
                .pointerInput(np?.pkg) { detectTapGestures { o -> MediaHub.seekTo(o.x / size.width) } },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac).clip(RoundedCornerShape(50)).background(accent))
            }
        }
        Row(Modifier.fillMaxWidth().height(16.dp)) {
            Text(if (dur > 0) fmt(pos) else "", style = T.num.copy(fontSize = 11.sp), color = Color.White.copy(alpha = 0.45f))
            Spacer(Modifier.weight(1f))
            Text(if (dur > 0) "-" + fmt(dur - pos) else "", style = T.num.copy(fontSize = 11.sp), color = Color.White.copy(alpha = 0.45f))
        }
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().height(52.dp),
            horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val on = np != null
            Ctl(Ic.Prev, 44.dp, false, on) { MediaHub.prev() }
            Ctl(if (np?.playing == true) Ic.Pause else Ic.Play, 52.dp, true, on) { MediaHub.playPause() }
            Ctl(Ic.Next, 44.dp, false, on) { MediaHub.next() }
        }
    }
}

@Composable
private fun Ctl(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Dp, big: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier.size(size).clip(RoundedCornerShape(50))
            .background(if (big) Color.White.copy(alpha = if (enabled) 1f else 0.2f) else Color.White.copy(alpha = 0.09f))
            .clickable(enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (big) Color.Black else Color.White.copy(alpha = if (enabled) 1f else 0.35f), modifier = Modifier.size(size * 0.42f))
    }
}

const val TIMER_H = 56

/** Ticks once per second, only while someone is looking at a countdown. */
@Composable
fun rememberTimerLeft(t: TimerState?): Long {
    var left by remember { mutableStateOf(t?.left() ?: 0L) }
    LaunchedEffect(t) {
        left = t?.left() ?: 0L
        while (t != null && !t.paused) {
            val now = System.currentTimeMillis()
            left = t.left(now)
            kotlinx.coroutines.delay(((left % 1000).takeIf { it > 0 } ?: 1000L).coerceAtLeast(50))
        }
    }
    return left
}

fun timerColor(kind: TimerKind?, accent: Color): Color = if (kind == TimerKind.Break) Ink.Break else accent

fun timerIcon(kind: TimerKind?) = when (kind) {
    TimerKind.Focus -> Ic.Focus
    TimerKind.Break -> Ic.Coffee
    else -> Ic.Timer
}

@Composable
private fun LiveTimer(t: TimerState?, accent: Color, band: Dp) {
    val left = rememberTimerLeft(t)
    val c = timerColor(t?.kind, accent)
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((band - 20.dp) / 2).coerceAtLeast(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (t?.paused == true) Ic.Pause else timerIcon(t?.kind), null, tint = c, modifier = Modifier.size(17.dp))
        Spacer(Modifier.weight(1f))
        Text(
            fmtClock(left),
            style = T.num.copy(fontSize = 14.5.sp, lineHeight = 16.sp),
            color = if (t?.paused == true) Color.White.copy(alpha = 0.5f) else c,
        )
    }
}

@Composable
private fun TimerSection(t: TimerState?, sw: StopwatchState?, accent: Color) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxWidth().height(TIMER_H.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        if (t == null && sw != null) {
            val ms = rememberStopwatchMs(sw)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(Ic.Stopwatch, null, tint = accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (sw.running) "Stopwatch" else "Stopwatch · jeda", style = T.small.copy(fontSize = 12.5.sp), color = Color.White.copy(alpha = 0.55f))
                    Text(fmtStopwatch(ms), style = T.num.copy(fontSize = 24.sp, lineHeight = 26.sp), color = Color.White)
                }
                Ctl(if (sw.running) Ic.Pause else Ic.Play, 44.dp, false, true) { Stopwatch.toggle(ctx) }
                Spacer(Modifier.width(10.dp))
                Ctl(Ic.Reset, 44.dp, false, true) { Stopwatch.reset(ctx) }
            }
        } else if (t == null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15).forEach { m -> TimerChip("$m", accent, Modifier.weight(1f)) { TimerEngine.startQuick(ctx, m) } }
                TimerChip("Fokus 25", accent, Modifier.weight(1.6f), filled = true) { TimerEngine.startFocus(ctx) }
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.09f))
                        .clickable { Stopwatch.start(ctx) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Ic.Stopwatch, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
            }
        } else {
            val left = rememberTimerLeft(t)
            val c = timerColor(t.kind, accent)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(timerIcon(t.kind), null, tint = c, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (t.paused) "${t.label} · jeda" else t.label, style = T.small.copy(fontSize = 12.5.sp), color = Color.White.copy(alpha = 0.55f))
                    Text(fmtClock(left), style = T.num.copy(fontSize = 24.sp, lineHeight = 26.sp), color = Color.White)
                }
                Ctl(if (t.paused) Ic.Play else Ic.Pause, 44.dp, false, true) { TimerEngine.toggle(ctx) }
                Spacer(Modifier.width(10.dp))
                Ctl(Ic.Stop, 44.dp, false, true) { TimerEngine.stop(ctx) }
            }
        }
    }
}

@Composable
private fun TimerChip(text: String, accent: Color, modifier: Modifier, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (filled) accent else Color.White.copy(alpha = 0.09f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = T.small.copy(fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = if (filled) Color(0xFF1C1206) else Color.White)
    }
}

const val AGENDA_H = 44

@Composable
private fun AgendaSection() {
    val events by Agenda.events.collectAsState()
    val next = remember(events) {
        Agenda.upcoming(1).firstOrNull()?.takeIf { java.time.Duration.between(java.time.LocalDateTime.now(), it.at).toHours() < 24 }
    }
    Row(
        Modifier.fillMaxWidth().height(AGENDA_H.dp).padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.06f)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (next == null) {
            Icon(Ic.Calendar, null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Text("Nggak ada agenda 24 jam ke depan", style = T.small.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.5f))
        } else {
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(next.event.kind.color))
            Spacer(Modifier.width(10.dp))
            Text(next.event.title, style = T.small.copy(fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(650)), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(inWords(next.at), style = T.small.copy(fontSize = 12.5.sp), color = Color.White.copy(alpha = 0.55f))
        }
    }
}

/**
 * The pill's skin. "Kaca": smoky see-through glass with a hairline rim that catches light at the
 * top and a soft sheen — the idle pill stays almost opaque so the camera hole melts into it.
 * "Hitam pekat": pure black, same as the Windows notch.
 */
fun Modifier.pillSurface(style: Int, small: Boolean, shape: androidx.compose.ui.graphics.Shape): Modifier =
    if (style == 1) {
        this.background(Color.Black)
    } else {
        val top = if (small) 0xF20B0A0E else 0xD914121A
        val bottom = if (small) 0xFA060508 else 0xE60A090D
        this
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(top), Color(bottom))))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (small) 0.05f else 0.09f),
                    0.45f to Color.Transparent,
                ),
            )
            .border(
                1.dp,
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (small) 0.16f else 0.22f), Color.White.copy(alpha = 0.04f)),
                ),
                shape,
            )
    }

/** Little quick-action row at the bottom of the panel. */
@Composable
private fun Shortcuts(accent: Color, onOpenApp: () -> Unit, onCalibrate: () -> Unit) {
    val ctx = LocalContext.current
    val torchOn by Torch.on.collectAsState()
    val audio = remember { ctx.getSystemService(android.media.AudioManager::class.java) }
    var ringer by remember { mutableStateOf(audio.ringerMode) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (Torch.available) Shortcut(Ic.Torch, torchOn, accent) { Torch.toggle() }
        Shortcut(Ic.Camera, false, accent) {
            IslandBus.expanded.value = false
            runCatching {
                ctx.startActivity(
                    Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        Shortcut(if (ringer == android.media.AudioManager.RINGER_MODE_NORMAL) Ic.Bell else Ic.Vibrate, ringer != android.media.AudioManager.RINGER_MODE_NORMAL, accent) {
            val next = if (ringer == android.media.AudioManager.RINGER_MODE_NORMAL) android.media.AudioManager.RINGER_MODE_VIBRATE else android.media.AudioManager.RINGER_MODE_NORMAL
            runCatching { audio.ringerMode = next }
            ringer = audio.ringerMode
        }
        Shortcut(Ic.Target, false, accent, onCalibrate)
        Shortcut(Ic.Open, false, accent, onOpenApp)
    }
}

@Composable
private fun RowScope.Shortcut(icon: androidx.compose.ui.graphics.vector.ImageVector, active: Boolean, accent: Color, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .weight(1f)
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) accent else Color.White.copy(alpha = 0.09f))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (active) Color(0xFF1C1206) else Color.White, modifier = Modifier.size(19.dp))
    }
}

/**
 * Thin ring hugging the camera lens: timer left > song progress > battery (auto),
 * or battery only. Lives inside the resting pill.
 */
@Composable
private fun CameraRing(
    geo: PillGeo,
    r: Rect,
    cfg: com.nadiapramesti.driftdockisland.data.Config,
    timer: TimerState?,
    now: NowPlaying?,
    prog: ProgressInfo?,
    accent: Color,
) {
    if (!geo.hasLens || cfg.ringMode == 2) return
    val battery by IslandBus.battery.collectAsState()
    val auto = cfg.ringMode == 0
    val t = if (auto && cfg.featTimer) timer else null
    val timerLeft = rememberTimerLeft(t)
    val musicOn = auto && t == null && cfg.featMedia && now != null && now.playing && now.durationMs > 0
    var musicPos by remember { mutableStateOf(0L) }
    LaunchedEffect(musicOn, now) {
        while (musicOn && now != null) {
            musicPos = now.positionNow()
            kotlinx.coroutines.delay(1000)
        }
    }
    val b = battery
    val pick: Pair<Float, Color>? = when {
        t != null && t.totalMs > 0 -> (1f - timerLeft.toFloat() / t.totalMs) to timerColor(t.kind, accent)
        auto && prog != null -> (prog.pct / 100f) to accent
        musicOn && now != null -> (musicPos.toFloat() / now.durationMs) to accent
        b != null -> (b.pct / 100f) to when {
            b.charging -> Ink.Good
            b.pct <= 20 -> Ink.Warn
            else -> Color.White.copy(alpha = 0.78f)
        }
        else -> null
    }
    if (pick == null) return
    val frac by androidx.compose.animation.core.animateFloatAsState(pick.first.coerceIn(0f, 1f), tween(700), label = "ring")
    val color = pick.second
    val rest = geo.rect(geo.idleW, geo.h)
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        // the resting pill is what the user lined up with the lens, so the ring follows it
        val c = androidx.compose.ui.geometry.Offset(rest.center.x - r.left, rest.center.y - r.top)
        val rad = (geo.h / 2f - 4.dp.toPx()).coerceAtLeast(4.dp.toPx())
        val sw = 2.2.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.10f), rad, c, style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        drawArc(
            color, -90f, 360f * frac, false,
            topLeft = androidx.compose.ui.geometry.Offset(c.x - rad, c.y - rad),
            size = androidx.compose.ui.geometry.Size(rad * 2, rad * 2),
            style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round),
        )
    }
}

/** Compact: the downloading app's icon on the left, percent on the right. */
@Composable
private fun LiveProgress(p: ProgressInfo?, accent: Color, band: Dp) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((band - 20.dp) / 2).coerceAtLeast(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (p?.icon != null) {
            Image(p.icon.asImageBitmap(), null, modifier = Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)))
        } else {
            Icon(Ic.Download, null, tint = accent, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.weight(1f))
        Text("${p?.pct ?: 0}%", style = T.num.copy(fontSize = 14.sp, lineHeight = 16.sp), color = accent)
    }
}

/** Ticks ~10x a second while visible and running. */
@Composable
fun rememberStopwatchMs(sw: StopwatchState?): Long {
    var ms by remember { mutableStateOf(sw?.elapsed() ?: 0L) }
    LaunchedEffect(sw) {
        ms = sw?.elapsed() ?: 0L
        while (sw != null && sw.running) {
            kotlinx.coroutines.delay(100)
            ms = sw.elapsed()
        }
    }
    return ms
}

@Composable
private fun LiveStopwatch(sw: StopwatchState?, accent: Color, band: Dp) {
    // whole seconds in the compact pill: calmer to look at
    val ms = rememberStopwatchMs(sw)
    val s = ms / 1000
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((band - 20.dp) / 2).coerceAtLeast(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.Stopwatch, null, tint = accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.weight(1f))
        Text(if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60), style = T.num.copy(fontSize = 14.5.sp, lineHeight = 16.sp), color = accent)
    }
}

const val CONTROLS_H = 76

/** Volume + brightness sliders. */
@Composable
private fun ControlsSection(accent: Color) {
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(android.media.AudioManager::class.java) }
    val maxVol = remember { audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableStateOf(audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / maxVol) }
    val canWrite = remember { android.provider.Settings.System.canWrite(ctx) }
    var bright by remember {
        mutableStateOf(
            runCatching {
                val v = android.provider.Settings.System.getInt(ctx.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f
                Math.pow(v.coerceIn(0f, 1f).toDouble(), 1 / 2.2).toFloat()
            }.getOrDefault(0.5f),
        )
    }
    Column(Modifier.fillMaxWidth().height(CONTROLS_H.dp).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PillSlider(if (vol <= 0f) Ic.Mute else Ic.Volume, vol, accent) { f ->
            vol = f
            runCatching { audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (f * maxVol).roundToInt(), 0) }
        }
        if (canWrite) {
            PillSlider(Ic.Sun, bright, accent) { f ->
                bright = f
                runCatching {
                    val cr = ctx.contentResolver
                    android.provider.Settings.System.putInt(cr, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                    // perceptual curve: the slider feels even instead of jumping at the low end
                    val v = (Math.pow(f.toDouble(), 2.2) * 255).roundToInt().coerceIn(2, 255)
                    android.provider.Settings.System.putInt(cr, android.provider.Settings.System.SCREEN_BRIGHTNESS, v)
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.07f))
                    .clickable {
                        IslandBus.expanded.value = false
                        runCatching {
                            ctx.startActivity(
                                Intent(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.Sun, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text("Izinkan atur kecerahan", style = T.small.copy(fontSize = 12.5.sp), color = Color.White.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun PillSlider(icon: androidx.compose.ui.graphics.vector.ImageVector, value: Float, accent: Color, onChange: (Float) -> Unit) {
    val change by rememberUpdatedState(onChange)
    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.weight(1f).fillMaxHeight()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        change((down.position.x / size.width).coerceIn(0f, 1f))
                        down.consume()
                        drag(down.id) { c ->
                            change((c.position.x / size.width).coerceIn(0f, 1f))
                            c.consume()
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.13f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(value.coerceIn(0f, 1f)).clip(RoundedCornerShape(50)).background(accent))
            }
        }
    }
}

const val LIVE_H = 52

private fun fmtDur(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** Ongoing call: green phone on the left, running duration on the right. */
@Composable
private fun LiveCall(c: CallInfo?, band: Dp) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(c?.key) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((band - 20.dp) / 2).coerceAtLeast(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ic.Phone, null, tint = Ink.Good, modifier = Modifier.size(16.dp))
        Spacer(Modifier.weight(1f))
        Text(fmtDur(now - (c?.startedAt ?: now)), style = T.num.copy(fontSize = 14.5.sp, lineHeight = 16.sp), color = Ink.Good)
    }
}

/** Incoming call: who, from which app, decline / answer. */
@Composable
private fun CallContent(c: CallInfo, cameraBand: Dp, onOpenIntent: (android.app.PendingIntent) -> Boolean) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxSize().padding(start = 12.dp, end = 10.dp, bottom = 8.dp, top = (cameraBand - 6.dp).coerceAtLeast(0.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (c.avatar != null) {
            Image(c.avatar.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(50)))
        } else {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(50)).background(Ink.Good), contentAlignment = Alignment.Center) {
                Icon(Ic.Phone, null, tint = Color.Black, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, style = T.h3.copy(fontSize = 14.5.sp, lineHeight = 18.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Panggilan masuk · ${c.app}", style = T.small.copy(fontSize = 12.sp, lineHeight = 15.sp), color = Color.White.copy(alpha = 0.55f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val decline = c.decline
        if (decline != null) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(Ink.Warn).clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenIntent(decline)
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Phone, null, tint = Color.White, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = 135f }) }
            Spacer(Modifier.width(8.dp))
        }
        val answer = c.answer
        if (answer != null) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(Ink.Good).clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenIntent(answer)
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Phone, null, tint = Color.Black, modifier = Modifier.size(18.dp)) }
        }
    }
}

/** Resting live pill: app/turn icon on the left, the short status on the right. */
@Composable
private fun LiveActivity(l: LiveInfo?, accent: Color, band: Dp, geo: PillGeo) {
    val dens = LocalDensity.current
    val textMax = with(dens) { ((geo.liveW - geo.lens) / 2f).toDp() } - 18.dp
    Row(
        Modifier.fillMaxSize().padding(horizontal = ((band - 22.dp) / 2).coerceAtLeast(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (l?.icon != null) {
            Image(l.icon.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)))
        } else {
            Icon(Ic.Navigation, null, tint = accent, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(
            l?.title.orEmpty(),
            style = T.small.copy(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(650)),
            color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = textMax.coerceAtLeast(40.dp)),
        )
    }
}

/** Panel row with the full live status; tap opens the app (Gojek, Maps, …). */
@Composable
private fun LiveSection(l: LiveInfo?, accent: Color) {
    l ?: return
    Row(
        Modifier.fillMaxWidth().height(LIVE_H.dp).padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = 0.14f))
            .clickable {
                IslandBus.expanded.value = false
                runCatching { l.open?.send() }
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (l.icon != null) {
            Image(l.icon.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(l.title, style = T.small.copy(fontSize = 13.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(650)), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOf(l.text, l.app).filter { it.isNotBlank() }.joinToString(" · "), style = T.small.copy(fontSize = 12.sp), color = Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Ic.Arrow, null, tint = accent, modifier = Modifier.size(16.dp))
    }
}

const val REPLY_H = 150

/** Inline reply: the message, a text box (keyboard opens), send. */
@Composable
private fun ReplyContent(t: ReplyTarget, accent: Color, cameraBand: Dp, onOpenIntent: (android.app.PendingIntent) -> Boolean) {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var msg by remember(t.key) { mutableStateOf("") }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(t.key) {
        kotlinx.coroutines.delay(250) // let the window become focusable first
        runCatching { focus.requestFocus() }
        keyboard?.show()
    }
    fun send() {
        val m = msg.trim()
        if (m.isEmpty()) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val ok = NotifHub.sendReply(ctx, t, m)
        IslandBus.reply.value = null
        IslandBus.pop(
            if (ok) Flash("Terkirim ke ${t.sender}", m, Ic.Check, tone = Tone.Good)
            else Flash("Gagal ngirim", "Buka ${t.app} buat balas", Ic.Close, tone = Tone.Warn),
            1800,
        )
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(cameraBand).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.app, style = T.small.copy(fontSize = 12.5.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(600)), color = Color.White.copy(alpha = 0.6f))
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(26.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f))
                    .clickable { IslandBus.reply.value = null },
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Close, null, tint = Color.White, modifier = Modifier.size(13.dp)) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.Top) {
            if (t.icon != null) {
                Image(t.icon.asImageBitmap(), null, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(t.sender, style = T.h3.copy(fontSize = 14.5.sp, lineHeight = 18.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.text, style = T.small.copy(fontSize = 13.sp, lineHeight = 17.sp), color = Color.White.copy(alpha = 0.7f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.height(30.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f))
                    .clickable {
                        IslandBus.reply.value = null
                        t.open?.let { onOpenIntent(it) }
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Buka", style = T.small.copy(fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(650)), color = Color.White) }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(
                value = msg,
                onValueChange = { msg = it.take(1000) },
                singleLine = true,
                textStyle = T.body.copy(color = Color.White, fontSize = 15.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Send,
                ),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSend = { send() }),
                modifier = Modifier.weight(1f).focusRequester(focus),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.1f))
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (msg.isEmpty()) Text("Ketik balasan… (contoh: otw 5 menit)", style = T.body.copy(fontSize = 15.sp), color = Color.White.copy(alpha = 0.4f), maxLines = 1)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(50)).background(if (msg.isBlank()) Color.White.copy(alpha = 0.15f) else accent)
                    .clickable { send() },
                contentAlignment = Alignment.Center,
            ) { Icon(Ic.Send, null, tint = if (msg.isBlank()) Color.White.copy(alpha = 0.5f) else Color(0xFF1C1206), modifier = Modifier.size(18.dp)) }
        }
    }
}
