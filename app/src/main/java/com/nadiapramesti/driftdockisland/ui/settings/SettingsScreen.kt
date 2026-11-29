package com.nadiapramesti.driftdockisland.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.BuildConfigLite
import com.nadiapramesti.driftdockisland.data.DEFAULT_ACCENT
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.pillSurface
import com.nadiapramesti.driftdockisland.ui.components.Eyebrow
import com.nadiapramesti.driftdockisland.ui.components.GhostButton
import com.nadiapramesti.driftdockisland.ui.components.Panel
import com.nadiapramesti.driftdockisland.ui.components.press
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T

private val Accents = listOf(
    Color(0xFFFFA94D), Color(0xFFFF8A3D), Color(0xFFFF6B6B), Color(0xFFFF4FA3),
    Color(0xFFA78BFA), Color(0xFF60A5FA), Color(0xFF34D399), Color(0xFFD9F99D),
)

const val PRIVACY_URL = "https://github.com/nadiapramesti/driftdock-island/blob/main/docs/PRIVACY.md"

@Composable
fun SettingsScreen(onBack: () -> Unit, onCalibrate: () -> Unit) {
    val ctx = LocalContext.current
    val cfg by Prefs.config.collectAsState()
    val accent = LocalAccent.current
    var btGranted by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
            android.os.Build.VERSION.SDK_INT < 31 ||
                androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }
    val btLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        btGranted = ok
        if (!ok) Prefs.update { it.copy(btPopup = false) }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(64.dp))
        GhostButton("Kembali", icon = Ic.Back, height = 40.dp, onClick = onBack)
        Spacer(Modifier.height(16.dp))
        Eyebrow("Pengaturan", color = accent)
        Spacer(Modifier.height(4.dp))
        Text("Atur pulaumu", style = T.display, color = Ink.Text)
        Spacer(Modifier.height(20.dp))

        Panel {
            Text("Gaya pil", style = T.h3, color = Ink.Text)
            Text("Kaca = gelap transparan + kilau tipis. Hitam = pekat kayak notch Windows.", style = T.small, color = Ink.Muted)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StyleOption("Kaca", 0, cfg.pillStyle == 0, Modifier.weight(1f))
                StyleOption("Hitam pekat", 1, cfg.pillStyle == 1, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Text("Warna aksen", style = T.h3, color = Ink.Text)
            Text("Dipakai di pil, equalizer, timer, dan app ini.", style = T.small, color = Ink.Muted)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Accents.forEach { c ->
                    val on = c.toArgb() == cfg.accent
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(50)).background(c)
                            .border(if (on) 3.dp else 0.dp, if (on) Ink.Text else Color.Transparent, RoundedCornerShape(50))
                            .press { Prefs.update { it.copy(accent = c.toArgb()) } },
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Ic.Check, null, tint = Ink.OnAccent, modifier = Modifier.size(16.dp)) }
                }
            }
            if (cfg.accent != DEFAULT_ACCENT) {
                Spacer(Modifier.height(12.dp))
                GhostButton("Balik ke amber Driftdock", icon = Ic.Reset, height = 44.dp) { Prefs.update { it.copy(accent = DEFAULT_ACCENT) } }
            }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Text("Fitur di pil", style = T.h3, color = Ink.Text)
            Spacer(Modifier.height(6.dp))
            Toggle(Ic.Music, "Lagu yang diputar", "Cover, equalizer, kontrol", cfg.featMedia) { v -> Prefs.update { it.copy(featMedia = v) } }
            Divider()
            Toggle(Ic.Timer, "Timer & pomodoro", "Hitung mundur live", cfg.featTimer) { v -> Prefs.update { it.copy(featTimer = v) } }
            Divider()
            Toggle(Ic.Calendar, "Agenda", "Pengingat 10 menit & pas mulai", cfg.featAgenda) { v -> Prefs.update { it.copy(featAgenda = v) } }
            Divider()
            Toggle(Ic.Bolt, "Status cepat", "Volume, charger, baterai, internet, dering", cfg.featStatus) { v -> Prefs.update { it.copy(featStatus = v) } }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Text("Efek & gestur", style = T.h3, color = Ink.Text)
            Spacer(Modifier.height(10.dp))
            Text("Cincin kamera", style = T.small.copy(fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(600)), color = Ink.Text)
            Text("Lingkaran tipis di sekeliling lensa: sisa timer, progress lagu, atau baterai.", style = T.small, color = Ink.Muted)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Otomatis" to 0, "Baterai" to 1, "Mati" to 2).forEach { (label, v) ->
                    Segment(label, cfg.ringMode == v, Modifier.weight(1f)) { Prefs.update { it.copy(ringMode = v) } }
                }
            }
            Spacer(Modifier.height(6.dp))
            Divider()
            Toggle(Ic.Sparkle, "Warna ikut cover lagu", "Aksen pil, equalizer & cincin ngikutin warna cover", cfg.coverAccent) { v -> Prefs.update { it.copy(coverAccent = v) } }
            Divider()
            Toggle(Ic.Sun, "Slider volume & kecerahan", "Di panel pil", cfg.featControls) { v -> Prefs.update { it.copy(featControls = v) } }
            Divider()
            Toggle(Ic.Eye, "Istirahat mata 20-20-20", "Tiap 20 menit layar nyala, pil ngingetin liat jauh 20 detik", cfg.eyeCare) { v -> Prefs.update { it.copy(eyeCare = v) } }
            Divider()
            Toggle(Ic.Bolt, "Animasi ngecas", "Colok charger → efek cairan naik + persen baterai", cfg.fxCharge) { v -> Prefs.update { it.copy(fxCharge = v) } }
            Divider()
            Toggle(Ic.Sparkle, "Edge lighting", "Pinggir layar nyala pas ada notifikasi", cfg.fxEdge) { v -> Prefs.update { it.copy(fxEdge = v) } }
            Divider()
            Toggle(Ic.Chat, "Notifikasi di pil", "Chat masuk → pil nunjukin app & pengirim, tap buat buka", cfg.notifPill) { v -> Prefs.update { it.copy(notifPill = v) } }
            if (cfg.notifPill) {
                Divider()
                Toggle(Ic.Lock, "Tampilkan isi pesan", "Mati = cuma nama pengirim (lebih privat)", cfg.notifContent) { v -> Prefs.update { it.copy(notifContent = v) } }
                Divider()
                Toggle(Ic.Send, "Balas dari pil", "Tap notif chat di pil → ketik balasan langsung tanpa buka app", cfg.quickReply) { v -> Prefs.update { it.copy(quickReply = v) } }
                Spacer(Modifier.height(8.dp))
                NoDoubleTip()
            }
            Divider()
            Toggle(Ic.Phone, "Telepon di pil", "Panggilan masuk: angkat / tolak dari pil, durasi saat nelpon", cfg.featCalls) { v -> Prefs.update { it.copy(featCalls = v) } }
            Divider()
            Toggle(Ic.Navigation, "Live ojol & navigasi", "Gojek, Grab, Maxim, Shopee, Maps, dll. tampil live di pil", cfg.featLive) { v -> Prefs.update { it.copy(featLive = v) } }
            Divider()
            Toggle(Ic.Headphones, "Earbuds tersambung", "Nama earbuds/headset (+ baterai kalau ada) muncul di pil", cfg.btPopup && btGranted) { v ->
                if (v && !btGranted && android.os.Build.VERSION.SDK_INT >= 31) btLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                Prefs.update { it.copy(btPopup = v) }
            }
            Divider()
            Toggle(Ic.Download, "Progress download", "Download / upload nampil di pil + cincin", cfg.progressPill) { v -> Prefs.update { it.copy(progressPill = v) } }
            Divider()
            Toggle(Ic.Swipe, "Geser buat ganti lagu", "Geser kiri/kanan di bawah pil = lagu berikutnya/sebelumnya", cfg.swipeMusic) { v -> Prefs.update { it.copy(swipeMusic = v) } }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Text("Perilaku", style = T.h3, color = Ink.Text)
            Spacer(Modifier.height(6.dp))
            Toggle(Ic.Layers, "Sembunyi pas fullscreen", "Game & video layar penuh nggak ketutupan", cfg.hideFullscreen) { v -> Prefs.update { it.copy(hideFullscreen = v) } }
            Divider()
            Toggle(Ic.Power, "Nyala otomatis", "Pas HP baru dinyalain / restart", cfg.startOnBoot) { v -> Prefs.update { it.copy(startOnBoot = v) } }
            Divider()
            Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                GhostButton("Atur posisi & ukuran", icon = Ic.Target, modifier = Modifier.fillMaxWidth(), onClick = onCalibrate)
            }
        }
        Spacer(Modifier.height(12.dp))

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Shield, null, tint = accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Privasi", style = T.h3, color = Ink.Text)
                    Text("Tanpa akun, tanpa iklan, tanpa pelacakan. Semua data cuma di HP ini.", style = T.small, color = Ink.Muted)
                }
            }
            Spacer(Modifier.height(12.dp))
            GhostButton("Baca kebijakan privasi", icon = Ic.Open, modifier = Modifier.fillMaxWidth()) {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            "Driftdock Island ${BuildConfigLite.versionName(ctx)} · dibuat oleh Nadia Pramesti",
            style = T.small.copy(fontSize = 12.sp), color = Ink.Faint,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun Divider() = HorizontalDivider(color = Ink.Line, thickness = 1.dp)

@Composable
private fun Toggle(icon: ImageVector, title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().press { onChange(!value) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (value) LocalAccent.current else Ink.Faint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.small.copy(fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(600)), color = Ink.Text)
            Text(sub, style = T.small.copy(fontSize = 12.5.sp), color = Ink.Muted)
        }
        Spacer(Modifier.width(10.dp))
        PillSwitch(value)
    }
}

/** Our own switch: a tiny island that slides. */
@Composable
private fun PillSwitch(on: Boolean) {
    val accent = LocalAccent.current
    val x by animateDpAsState(if (on) 22.dp else 0.dp, spring(0.7f, 600f), label = "sw")
    Box(
        Modifier.width(50.dp).height(28.dp).clip(RoundedCornerShape(50))
            .background(if (on) accent else Ink.Surface2)
            .border(1.dp, if (on) Color.Transparent else Ink.Line, RoundedCornerShape(50))
            .padding(3.dp),
    ) {
        Box(Modifier.offset(x = x).size(22.dp).clip(RoundedCornerShape(50)).background(if (on) Ink.OnAccent else Ink.Muted))
    }
}


@Composable
private fun StyleOption(label: String, style: Int, selected: Boolean, modifier: Modifier) {
    val accent = LocalAccent.current
    Column(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF3A3346), Color(0xFF1A1720))),
            )
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else Ink.Line, RoundedCornerShape(20.dp))
            .press { Prefs.update { it.copy(pillStyle = style) } }
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(50)
        Box(Modifier.width(92.dp).height(30.dp).clip(shape).then(Modifier.pillSurface(style, small = true, shape = shape)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(Color(0xFF1B1922)))
        }
        Spacer(Modifier.height(12.dp))
        Text(label, style = T.small.copy(fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(650)), color = if (selected) Ink.Text else Ink.Muted)
    }
}

@Composable
private fun Segment(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Box(
        modifier.height(44.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Ink.Surface2)
            .border(1.dp, if (selected) accent else Ink.Line, RoundedCornerShape(14.dp))
            .press(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = T.small.copy(fontSize = 13.5.sp), color = if (selected) Ink.Text else Ink.Muted)
    }
}

/** Known chatty apps; only the installed ones get a button. */
private val ChatApps = listOf(
    "com.whatsapp" to "WhatsApp",
    "com.whatsapp.w4b" to "WA Business",
    "com.instagram.android" to "Instagram",
    "org.telegram.messenger" to "Telegram",
    "com.zhiliaoapp.musically" to "TikTok",
    "com.ss.android.ugc.trill" to "TikTok",
    "com.google.android.gm" to "Gmail",
    "com.discord" to "Discord",
    "jp.naver.line.android" to "LINE",
    "com.shopee.id" to "Shopee",
)

/** Pill + the phone's own pop-up = double. Show how to turn the phone's pop-up off per app. */
@Composable
private fun NoDoubleTip() {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val installed = androidx.compose.runtime.remember {
        ChatApps.filter { (pkg, _) -> runCatching { ctx.packageManager.getApplicationInfo(pkg, 0) }.isSuccess }
            .distinctBy { it.second }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Text("Notif jadi dobel?", style = T.h3.copy(fontSize = 15.sp), color = accent)
        Spacer(Modifier.height(4.dp))
        Text(
            "Pop-up bawaan HP nggak bisa disembunyiin app lain. Matiin “Banner / Notifikasi mengambang / Pop-up” di app yang sering kirim notif — notifnya tetap masuk ke panel, yang muncul cuma pil.",
            style = T.small.copy(fontSize = 13.sp, lineHeight = 18.sp), color = Ink.Text,
        )
        Spacer(Modifier.height(10.dp))
        installed.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (pkg, name) ->
                    GhostButton(name, icon = Ic.Open, height = 44.dp, modifier = Modifier.weight(1f)) {
                        com.nadiapramesti.driftdockisland.system.Perms.open(
                            ctx,
                            listOf(
                                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, pkg),
                                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")),
                            ),
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
        GhostButton("Setelan notifikasi HP", icon = Ic.Bell, height = 44.dp, modifier = Modifier.fillMaxWidth()) {
            com.nadiapramesti.driftdockisland.system.Perms.open(ctx, listOf(Intent(android.provider.Settings.ACTION_SETTINGS)))
        }
    }
}
