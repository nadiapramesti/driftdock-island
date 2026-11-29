package com.nadiapramesti.driftdockisland.ui.home

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.agenda.Agenda
import com.nadiapramesti.driftdockisland.agenda.inWords
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Cover
import com.nadiapramesti.driftdockisland.island.Equalizer
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.media.MediaHub
import com.nadiapramesti.driftdockisland.island.rememberTimerLeft
import com.nadiapramesti.driftdockisland.island.timerColor
import com.nadiapramesti.driftdockisland.timer.TimerEngine
import com.nadiapramesti.driftdockisland.timer.fmtClock
import com.nadiapramesti.driftdockisland.island.OverlayService
import com.nadiapramesti.driftdockisland.system.OemGuides
import com.nadiapramesti.driftdockisland.system.Perms
import com.nadiapramesti.driftdockisland.ui.components.DemoFlashes
import com.nadiapramesti.driftdockisland.ui.components.Eyebrow
import com.nadiapramesti.driftdockisland.ui.components.GhostButton
import com.nadiapramesti.driftdockisland.ui.components.IslandDemo
import com.nadiapramesti.driftdockisland.ui.components.Panel
import com.nadiapramesti.driftdockisland.ui.components.PhoneStage
import com.nadiapramesti.driftdockisland.ui.components.PrimaryButton
import com.nadiapramesti.driftdockisland.ui.components.RoundButton
import com.nadiapramesti.driftdockisland.ui.components.StatusTag
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T

@Composable
fun HomeScreen(onCalibrate: () -> Unit, onAgenda: () -> Unit, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val running by IslandBus.running.collectAsState()
    val hidden by IslandBus.hidden.collectAsState()
    val perms by Perms.state.collectAsState()
    val accent = LocalAccent.current

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            // leave the very top free: the real island lives there
            Spacer(Modifier.height(64.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Eyebrow("Driftdock Island", color = accent, modifier = Modifier.weight(1f))
                GhostButton("Pengaturan", icon = Ic.Gear, height = 40.dp, onClick = onSettings)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (running) "Pulau nyala" else "Pulau mati", style = T.display, color = Ink.Text)
                Spacer(Modifier.weight(1f))
                StatusTag(running, "aktif", "off")
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    running && hidden -> "Pil lagi disembunyiin (layar miring / app fullscreen). Bisa dimatiin di Pengaturan → Sembunyi pas fullscreen."
                    running -> "Tap pil di kamera buat buka panel, tahan buat buka app-nya."
                    else -> "Nyalain biar pil nempel di kamera depan, di atas semua app."
                },
                style = T.body, color = if (running && hidden) LocalAccent.current else Ink.Muted,
            )
            Spacer(Modifier.height(20.dp))
            PhoneStage { IslandDemo(DemoFlashes) }
            Spacer(Modifier.height(14.dp))

            NowPlayingCard(perms.listener)
            Spacer(Modifier.height(12.dp))
            TimerCard()
            Spacer(Modifier.height(12.dp))
            AgendaCard(onAgenda)
            Spacer(Modifier.height(12.dp))

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Ic.Target)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Posisi & ukuran pil", style = T.h3, color = Ink.Text)
                        Text("Geser sampai pas ngelilingin kamera.", style = T.small, color = Ink.Muted)
                    }
                }
                Spacer(Modifier.height(14.dp))
                GhostButton("Atur posisi", icon = Ic.Sliders, modifier = Modifier.fillMaxWidth(), onClick = onCalibrate)
            }
            Spacer(Modifier.height(12.dp))

            Panel {
                Text("Izin", style = T.h3, color = Ink.Text)
                Spacer(Modifier.height(4.dp))
                Text("Semua data cuma di HP ini. Tanpa akun, tanpa pelacakan.", style = T.small, color = Ink.Muted)
                Spacer(Modifier.height(10.dp))
                PermRow("Tampil di atas app lain", perms.overlay) { Perms.open(ctx, Perms.overlay(ctx)) }
                PermRow("Akses notifikasi (lagu)", perms.listener) { Perms.open(ctx, Perms.listener(ctx)) }
                if (Build.VERSION.SDK_INT >= 33) PermRow("Kirim notifikasi", perms.notif) { Perms.open(ctx, Perms.appNotifications(ctx)) }
                if (Build.VERSION.SDK_INT >= 31) PermRow("Alarm tepat waktu (timer)", perms.exactAlarm) { Perms.open(ctx, Perms.exactAlarm(ctx)) }
                PermRow("Bebas optimasi baterai", perms.battery, last = true) {
                    if (!Perms.open(ctx, OemGuides.forThisPhone(ctx).intents)) Perms.open(ctx, Perms.batteryList(ctx))
                }
            }
            Spacer(Modifier.height(12.dp))

            Panel {
                Text("Gestur", style = T.h3, color = Ink.Text)
                Spacer(Modifier.height(10.dp))
                Gesture("Tap", "Buka / tutup panel")
                Gesture("Tahan", "Buka app-nya")
                Gesture("Tap di luar", "Lipat panel lagi")
            }
            Spacer(Modifier.height(20.dp))
        }

        Box(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            if (running) {
                GhostButton("Matikan pulau", icon = Ic.Power, tint = Ink.Warn, height = 58.dp, modifier = Modifier.fillMaxWidth()) {
                    Prefs.update { it.copy(enabled = false) }
                    OverlayService.stop(ctx)
                }
            } else {
                PrimaryButton("Nyalakan pulau", icon = Ic.Power) {
                    if (!perms.overlay) {
                        Perms.open(ctx, Perms.overlay(ctx))
                    } else {
                        Prefs.update { it.copy(enabled = true) }
                        OverlayService.start(ctx)
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTile(icon: ImageVector) {
    val accent = LocalAccent.current
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun PermRow(label: String, ok: Boolean, last: Boolean = false, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(if (ok) Ink.Good else Ink.Warn))
        Spacer(Modifier.width(12.dp))
        Text(label, style = T.small.copy(fontSize = 14.5.sp), color = Ink.Text, modifier = Modifier.weight(1f))
        if (ok) {
            Icon(Ic.Check, null, tint = Ink.Good, modifier = Modifier.size(18.dp))
        } else {
            GhostButton("Perbaiki", height = 38.dp, onClick = onFix)
        }
    }
    if (!last) HorizontalDivider(color = Ink.Line, thickness = 1.dp)
}

@Composable
private fun Gesture(what: String, does: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            what, style = T.label, color = Ink.Text,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Ink.Surface2).padding(horizontal = 10.dp, vertical = 6.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(does, style = T.small.copy(fontSize = 14.sp), color = Ink.Muted)
    }
}

@Composable
private fun NowPlayingCard(listenerAllowed: Boolean) {
    val ctx = LocalContext.current
    val np by MediaHub.now.collectAsState()
    val accent = LocalAccent.current
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(np?.art, 52.dp, 14.dp, accent)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Eyebrow(if (np?.playing == true) "Lagi diputar" else "Lagu", color = if (np?.playing == true) accent else Ink.Muted)
                Spacer(Modifier.height(2.dp))
                Text(np?.title ?: "Belum ada lagu", style = T.h3, color = Ink.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    np?.let { listOf(it.artist, it.appName).filter { s -> s.isNotBlank() }.joinToString(" · ") }
                        ?: if (listenerAllowed) "Putar di Spotify, YouTube Music, YouTube…" else "Butuh akses notifikasi",
                    style = T.small, color = Ink.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (np != null) Equalizer(np?.playing == true, accent, 16.dp)
        }
        Spacer(Modifier.height(14.dp))
        if (!listenerAllowed) {
            GhostButton("Izinkan akses notifikasi", icon = Ic.Open, modifier = Modifier.fillMaxWidth()) { Perms.open(ctx, Perms.listener(ctx)) }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Ic.Prev, size = 48.dp) { MediaHub.prev() }
                RoundButton(if (np?.playing == true) Ic.Pause else Ic.Play, size = 58.dp, filled = true) { MediaHub.playPause() }
                RoundButton(Ic.Next, size = 48.dp) { MediaHub.next() }
            }
        }
    }
}

@Composable
private fun TimerCard() {
    val ctx = LocalContext.current
    val t by TimerEngine.state.collectAsState()
    val accent = LocalAccent.current
    val left = rememberTimerLeft(t)
    Panel {
        val cur = t
        if (cur == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Ic.Timer)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Timer & pomodoro", style = T.h3, color = Ink.Text)
                    Text("Hitung mundurnya tampil live di pil.", style = T.small, color = Ink.Muted)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15).forEach { m ->
                    GhostButton("$m mnt", modifier = Modifier.weight(1f), height = 50.dp) { TimerEngine.startQuick(ctx, m) }
                }
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton("Fokus 25 mnt + istirahat 5", icon = Ic.Focus) { TimerEngine.startFocus(ctx) }
            Spacer(Modifier.height(8.dp))
            val sw by com.nadiapramesti.driftdockisland.timer.Stopwatch.state.collectAsState()
            val swMs = com.nadiapramesti.driftdockisland.island.rememberStopwatchMs(sw)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton(
                    when {
                        sw == null -> "Stopwatch"
                        sw?.running == true -> com.nadiapramesti.driftdockisland.timer.fmtStopwatch(swMs) + "  · jeda"
                        else -> com.nadiapramesti.driftdockisland.timer.fmtStopwatch(swMs) + "  · lanjut"
                    },
                    icon = Ic.Stopwatch, modifier = Modifier.weight(1f),
                ) { com.nadiapramesti.driftdockisland.timer.Stopwatch.toggle(ctx) }
                if (sw != null) GhostButton("Reset", icon = Ic.Reset) { com.nadiapramesti.driftdockisland.timer.Stopwatch.reset(ctx) }
            }
        } else {
            val c = timerColor(cur.kind, accent)
            Eyebrow(if (cur.paused) "${cur.label} · dijeda" else cur.label, color = c)
            Spacer(Modifier.height(4.dp))
            Text(fmtClock(left), style = T.display.copy(fontSize = 56.sp, lineHeight = 58.sp, fontFeatureSettings = "tnum"), color = Ink.Text)
            Spacer(Modifier.height(10.dp))
            val frac = if (cur.totalMs > 0) 1f - left.toFloat() / cur.totalMs else 0f
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Ink.Line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(frac.coerceIn(0f, 1f)).clip(RoundedCornerShape(50)).background(c))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton(if (cur.paused) "Lanjut" else "Jeda", icon = if (cur.paused) Ic.Play else Ic.Pause, modifier = Modifier.weight(1f)) { TimerEngine.toggle(ctx) }
                GhostButton("Stop", icon = Ic.Stop, tint = Ink.Warn, modifier = Modifier.weight(1f)) { TimerEngine.stop(ctx) }
            }
        }
    }
}

@Composable
private fun AgendaCard(onOpen: () -> Unit) {
    val events by Agenda.events.collectAsState()
    val list = remember(events) { Agenda.upcoming(3) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Ic.Calendar)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Agenda", style = T.h3, color = Ink.Text)
                Text("Diingetin 10 menit sebelum & pas mulai.", style = T.small, color = Ink.Muted)
            }
        }
        if (list.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            list.forEach { u ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(u.event.kind.color))
                    Spacer(Modifier.width(10.dp))
                    Text(u.event.title, style = T.small.copy(fontSize = 14.5.sp), color = Ink.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(inWords(u.at), style = T.small, color = Ink.Muted)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GhostButton(if (list.isEmpty()) "Tambah agenda" else "Buka kalender", icon = if (list.isEmpty()) Ic.Plus else Ic.Calendar, modifier = Modifier.fillMaxWidth(), onClick = onOpen)
    }
}
