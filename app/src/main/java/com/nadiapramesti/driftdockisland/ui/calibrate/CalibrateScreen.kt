package com.nadiapramesti.driftdockisland.ui.calibrate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.Geometry
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.OverlayService
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.system.Perms
import com.nadiapramesti.driftdockisland.ui.components.Eyebrow
import com.nadiapramesti.driftdockisland.ui.components.GhostButton
import com.nadiapramesti.driftdockisland.ui.components.Panel
import com.nadiapramesti.driftdockisland.ui.components.PrimaryButton
import com.nadiapramesti.driftdockisland.ui.components.RoundButton
import com.nadiapramesti.driftdockisland.ui.components.StatusTag
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T
import kotlin.math.roundToInt

@Composable
fun CalibrateScreen(onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val cfg by Prefs.config.collectAsState()
    val running by IslandBus.running.collectAsState()
    val perms by Perms.state.collectAsState()
    val accent = LocalAccent.current
    val hasCutout = remember { Geometry.detect(ctx).hasCutout }
    val enteredAt = remember { System.currentTimeMillis() }
    val lastTap by IslandBus.lastTap.collectAsState()
    val tapOk = lastTap > enteredAt

    DisposableEffect(Unit) {
        IslandBus.calibrating.value = true
        onDispose { IslandBus.calibrating.value = false }
    }
    LaunchedEffect(Unit) {
        if (!running && Perms.state.value.overlay) {
            Prefs.update { it.copy(enabled = true) }
            OverlayService.start(ctx)
        }
    }
    fun nudge(dx: Float, dy: Float) = Prefs.update {
        it.copy(offsetXDp = (it.offsetXDp + dx).coerceIn(-90f, 90f), offsetYDp = (it.offsetYDp + dy).coerceIn(-30f, 90f))
    }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(72.dp))
            Eyebrow("Kalibrasi", color = accent)
            Spacer(Modifier.height(6.dp))
            Text("Pas-in ke kamera", style = T.display, color = Ink.Text)
            Spacer(Modifier.height(8.dp))
            Text(
                "Lihat pil di atas layar. Geser sampai lubang kamera ada di tengah pil. Titik amber cuma muncul selama kamu di layar ini.",
                style = T.body, color = Ink.Muted,
            )
            if (!hasCutout) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "HP ini nggak ngasih tau posisi kameranya, jadi pil mulai dari tengah atas. Geser manual ya.",
                    style = T.small, color = accent,
                )
            }
            if (!running && !perms.overlay) {
                Spacer(Modifier.height(12.dp))
                GhostButton("Izinkan overlay dulu", icon = Ic.Open, modifier = Modifier.fillMaxWidth()) { Perms.open(ctx, Perms.overlay(ctx)) }
            }
            Spacer(Modifier.height(22.dp))

            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tes sentuh", style = T.h3, color = Ink.Text, modifier = Modifier.weight(1f))
                    StatusTag(tapOk, "kena", "belum")
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (tapOk) "Mantap, tap kamu nyampe ke pil. Posisi ini aman."
                    else "Tap tepat DI BAWAH pil (sejari di bawah kamera). Di banyak HP, status bar “makan” tap yang pas di kamera, jadi area sentuhnya dibikin nyambung ke bawah pil. Masih nggak bisa? Turunin pil pakai “Atas – bawah”, atau buka panel lewat notifikasi “Buka panel” / tile Driftdock di panel cepat.",
                    style = T.small.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    color = if (tapOk) Ink.Good else Ink.Muted,
                )
            }
            Spacer(Modifier.height(12.dp))

            Panel {
                Text("Geser halus", style = T.h3, color = Ink.Text)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { RoundButton(Ic.Up) { nudge(0f, -1f) } }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(Ic.Left) { nudge(-1f, 0f) }
                    RoundButton(Ic.Reset, filled = true) { Prefs.update { it.copy(offsetXDp = 0f, offsetYDp = 0f, scale = 1f) } }
                    RoundButton(Ic.Right) { nudge(1f, 0f) }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { RoundButton(Ic.Down) { nudge(0f, 1f) } }
                Spacer(Modifier.height(12.dp))
                Text(
                    "X ${signed(cfg.offsetXDp)} dp  ·  Y ${signed(cfg.offsetYDp)} dp  ·  ${(cfg.scale * 100).roundToInt()}%",
                    style = T.num.copy(fontSize = 13.sp), color = Ink.Muted,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    "Tombol tengah = balik ke posisi kamera otomatis",
                    style = T.small.copy(fontSize = 12.sp), color = Ink.Faint,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp),
                )
            }
            Spacer(Modifier.height(12.dp))

            Panel {
                LabeledSlider("Kiri – kanan", cfg.offsetXDp, -90f..90f) { v -> Prefs.update { it.copy(offsetXDp = v.roundToInt().toFloat()) } }
                LabeledSlider("Atas – bawah", cfg.offsetYDp, -30f..90f) { v -> Prefs.update { it.copy(offsetYDp = v.roundToInt().toFloat()) } }
                LabeledSlider("Ukuran", cfg.scale, 0.8f..1.3f) { v -> Prefs.update { it.copy(scale = (v * 100).roundToInt() / 100f) } }
                Spacer(Modifier.height(6.dp))
                GhostButton("Coba animasi melebar", icon = Ic.Sparkle, modifier = Modifier.fillMaxWidth()) {
                    IslandBus.pop(Flash("Begini kalau ada kejadian", "Pil melebar sebentar, terus balik", Ic.Sparkle, tone = Tone.Accent), 2600)
                }
            }
            Spacer(Modifier.height(12.dp))
            val diag by IslandBus.diag.collectAsState()
            Panel {
                Text("Info teknis", style = T.h3, color = Ink.Text)
                Text("Screenshot bagian ini kalau pil nggak muncul.", style = T.small, color = Ink.Muted)
                Spacer(Modifier.height(10.dp))
                Text(
                    "berjalan: $running\n" + diag.entries.joinToString("\n") { "${it.key}: ${it.value}" },
                    style = T.num.copy(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(500)),
                    color = Ink.Text,
                )
                Spacer(Modifier.height(12.dp))
                GhostButton("Mulai ulang pulau", icon = Ic.Reset, modifier = Modifier.fillMaxWidth()) {
                    OverlayService.stop(ctx)
                    Prefs.update { it.copy(enabled = true) }
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ OverlayService.start(ctx) }, 600)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Pil kadang nggak bisa di-tap persis di area status bar (Android naro overlay di bawah status bar). Area sentuhnya udah dilebihin ke bawah; kalau masih susah, turunin dikit pakai “Atas – bawah”.",
                style = T.small.copy(fontSize = 12.5.sp, lineHeight = 18.sp), color = Ink.Faint,
            )
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            PrimaryButton("Simpan posisi", icon = Ic.Check, onClick = onSaved)
        }
    }
}

private fun signed(v: Float): String {
    val i = v.roundToInt()
    return if (i > 0) "+$i" else "$i"
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val accent = LocalAccent.current
    Text(label, style = T.small.copy(fontSize = 14.sp), color = Ink.Text)
    Slider(
        value = value.coerceIn(range.start, range.endInclusive),
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = accent, activeTrackColor = accent,
            inactiveTrackColor = Ink.Line, activeTickColor = accent, inactiveTickColor = Ink.Line,
        ),
        modifier = Modifier.fillMaxWidth().height(40.dp),
    )
}
