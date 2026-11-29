package com.nadiapramesti.driftdockisland.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.OverlayService
import com.nadiapramesti.driftdockisland.island.Tone
import com.nadiapramesti.driftdockisland.system.OemGuides
import com.nadiapramesti.driftdockisland.system.PermStatus
import com.nadiapramesti.driftdockisland.system.Perms
import com.nadiapramesti.driftdockisland.ui.components.DemoFlashes
import com.nadiapramesti.driftdockisland.ui.components.GhostButton
import com.nadiapramesti.driftdockisland.ui.components.IslandDemo
import com.nadiapramesti.driftdockisland.ui.components.Panel
import com.nadiapramesti.driftdockisland.ui.components.PhoneStage
import com.nadiapramesti.driftdockisland.ui.components.PrimaryButton
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T

private enum class Step { Overlay, Notif, Listener, Battery, Ready }

private fun steps(): List<Step> =
    if (Build.VERSION.SDK_INT >= 33) Step.entries.toList() else Step.entries.filter { it != Step.Notif }

private fun Step.granted(p: PermStatus, batteryAck: Boolean) = when (this) {
    Step.Overlay -> p.overlay
    Step.Notif -> p.notif
    Step.Listener -> p.listener
    Step.Battery -> p.battery || batteryAck
    Step.Ready -> true
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val perms by Perms.state.collectAsState()
    val cfg by Prefs.config.collectAsState()
    val list = remember { steps() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var notifAsks by rememberSaveable { mutableIntStateOf(0) }
    val step = list[index]
    val granted = step.granted(perms, cfg.batteryAck)
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { Perms.refresh(ctx) }
    fun next() { if (index < list.lastIndex) index++ }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        Rail(list.size, index)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            if (index > 0) {
                GhostButton("Kembali", icon = Ic.Back, height = 40.dp, onClick = { index-- })
            }
            Spacer(Modifier.weight(1f))
        }

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (fadeIn(tween(260, 80)) + slideInHorizontally(tween(320)) { it / 10 * dir }) togetherWith fadeOut(tween(110))
            },
            label = "step",
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(18.dp))
                StepBody(s, list.indexOf(s) + 1, list.size, s.granted(perms, cfg.batteryAck))
                Spacer(Modifier.height(20.dp))
            }
        }

        // actions live at the bottom
        Column(Modifier.padding(bottom = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                step == Step.Ready -> PrimaryButton("Nyalakan & pasin ke kamera", icon = Ic.Arrow) {
                    Prefs.update { it.copy(enabled = true) }
                    OverlayService.start(ctx)
                    onDone()
                }
                granted -> PrimaryButton("Lanjut", icon = Ic.Arrow) { next() }
                step == Step.Overlay -> PrimaryButton("Buka pengaturan overlay", icon = Ic.Open) { Perms.open(ctx, Perms.overlay(ctx)) }
                step == Step.Notif -> PrimaryButton(if (notifAsks >= 2) "Buka setelan notifikasi" else "Izinkan notifikasi", icon = Ic.Bell) {
                    if (notifAsks >= 2) Perms.open(ctx, Perms.appNotifications(ctx))
                    else if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    notifAsks++
                }
                step == Step.Listener -> PrimaryButton("Buka akses notifikasi", icon = Ic.Open) { Perms.open(ctx, Perms.listener(ctx)) }
                step == Step.Battery -> PrimaryButton("Udah kuatur, lanjut", icon = Ic.Check) {
                    Prefs.update { it.copy(batteryAck = true) }
                    next()
                }
            }
            if (!granted && step != Step.Overlay && step != Step.Ready && step != Step.Battery) {
                GhostButton("Lewati dulu", modifier = Modifier.fillMaxWidth(), onClick = { next() })
            }
        }
    }
}

@Composable
private fun Rail(count: Int, index: Int) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val c by animateColorAsState(
                when {
                    i < index -> accent
                    i == index -> accent.copy(alpha = 0.55f)
                    else -> Ink.Line
                },
                label = "rail",
            )
            Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(c))
        }
    }
}

@Composable
private fun StepBody(step: Step, number: Int, total: Int, granted: Boolean) {
    val ctx = LocalContext.current
    val accent = LocalAccent.current
    val copy = copyFor(step)

    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = accent)) { append(number.toString().padStart(2, '0')) }
            withStyle(SpanStyle(color = Ink.Faint, fontSize = 18.sp)) { append("  /  ${total.toString().padStart(2, '0')}") }
        },
        style = T.display,
    )
    Spacer(Modifier.height(10.dp))
    Text(copy.title, style = T.title, color = Ink.Text)
    Spacer(Modifier.height(8.dp))
    Text(copy.body, style = T.body, color = Ink.Muted)
    Spacer(Modifier.height(18.dp))

    PhoneStage(height = 168.dp) { IslandDemo(copy.demo, maxWidth = 264.dp, holdMs = 2400) }
    Spacer(Modifier.height(16.dp))

    if (step != Step.Ready) {
        GrantedRow(granted, if (step == Step.Battery) "Optimasi baterai dimatikan" else "Udah diizinkan")
        Spacer(Modifier.height(12.dp))
    }

    Panel {
        copy.points.forEachIndexed { i, (icon, text) ->
            if (i > 0) Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(Ink.Surface2), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(text, style = T.small.copy(fontSize = 14.sp, lineHeight = 20.sp), color = Ink.Text, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }

    if (step == Step.Listener && Build.VERSION.SDK_INT >= 33) {
        Spacer(Modifier.height(12.dp))
        TipBox(
            "Tombolnya abu-abu / muncul “Setelan dibatasi”?",
            "Android ngunci izin ini buat app yang dipasang dari APK. Buka Info aplikasi → titik tiga ⋮ di pojok kanan atas → “Izinkan setelan terbatas”, lalu balik ke sini dan tap lagi tombol di bawah.",
            "Buka Info aplikasi",
        ) { Perms.open(ctx, Perms.appDetails(ctx)) }
    }

    if (step == Step.Battery) {
        val guide = remember { OemGuides.forThisPhone(ctx) }
        Spacer(Modifier.height(12.dp))
        Panel {
            Text("HP kamu: ${guide.brand}", style = T.h3, color = Ink.Text)
            Spacer(Modifier.height(12.dp))
            guide.steps.forEachIndexed { i, s ->
                if (i > 0) Spacer(Modifier.height(10.dp))
                Row {
                    Text("${i + 1}", style = T.num.copy(fontSize = 14.sp), color = accent, modifier = Modifier.width(22.dp))
                    Text(s, style = T.small.copy(fontSize = 14.sp, lineHeight = 20.sp), color = Ink.Text)
                }
            }
            Spacer(Modifier.height(16.dp))
            GhostButton("Buka setelan ${guide.brand.substringBefore(' ')}", icon = Ic.Open, modifier = Modifier.fillMaxWidth()) {
                Perms.open(ctx, guide.intents)
            }
            Spacer(Modifier.height(10.dp))
            GhostButton("Daftar optimasi baterai", icon = Ic.Battery, modifier = Modifier.fillMaxWidth()) {
                Perms.open(ctx, Perms.batteryList(ctx))
            }
        }
    }
}

@Composable
private fun GrantedRow(granted: Boolean, okText: String) {
    val c = if (granted) Ink.Good else Ink.Muted
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (granted) Ink.Good.copy(alpha = 0.10f) else Ink.Surface)
            .border(1.dp, if (granted) Ink.Good.copy(alpha = 0.3f) else Ink.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (granted) Ic.Check else Ic.Lock, null, tint = c, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(if (granted) okText else "Belum diizinkan", style = T.small.copy(fontSize = 14.sp), color = c)
    }
}

@Composable
private fun TipBox(title: String, body: String, action: String, onAction: () -> Unit) {
    val accent = LocalAccent.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) {
        Text(title, style = T.h3.copy(fontSize = 15.sp), color = accent)
        Spacer(Modifier.height(6.dp))
        Text(body, style = T.small.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = Ink.Text)
        Spacer(Modifier.height(12.dp))
        GhostButton(action, icon = Ic.Open, height = 46.dp, onClick = onAction)
    }
}

private data class StepCopy(
    val title: String,
    val body: String,
    val points: List<Pair<ImageVector, String>>,
    val demo: List<Flash>,
)

private fun copyFor(step: Step): StepCopy = when (step) {
    Step.Overlay -> StepCopy(
        "Tampil di atas app lain",
        "Pil Driftdock nempel di sekitar kamera depan dan tetap kelihatan di app apa pun. Buat itu Android minta izin overlay.",
        listOf(
            Ic.Island to "Cuma pil kecil di atas; sisa layar tetap bisa kamu sentuh normal.",
            Ic.Shield to "Nggak bisa baca isi layar atau ketikan kamu.",
        ),
        listOf(Flash("Driftdock Island aktif", "Pil siap nempel di kamera", Ic.Island, tone = Tone.Accent, key = 11)),
    )
    Step.Notif -> StepCopy(
        "Notifikasi kecil",
        "Android wajibin app yang jalan terus nampilin satu notifikasi diam. Ini juga dipakai buat bunyi timer & pengingat agenda.",
        listOf(
            Ic.Bell to "Satu notifikasi senyap “Pulau aktif”, bisa dimatikan dari situ.",
            Ic.Timer to "Pengingat waktu timer selesai & acara mulai.",
        ),
        listOf(Flash("Timer selesai", "15 menit udah lewat", Ic.Timer, tone = Tone.Accent, key = 21)),
    )
    Step.Listener -> StepCopy(
        "Lagu & notifikasi",
        "Biar pil bisa nunjukin lagu (judul, artis, cover + kontrol), chat yang masuk, edge lighting, dan progress download.",
        listOf(
            Ic.Music to "Dipakai buat lagu yang diputar, notifikasi di pil, dan progress download.",
            Ic.Shield to "Isi notifikasi cuma tampil sebentar di pil — nggak disimpan, nggak dikirim. Tanpa akun, tanpa internet.",
        ),
        listOf(DemoFlashes[0]),
    )
    Step.Battery -> StepCopy(
        "Jangan dibunuh baterai",
        "Banyak HP (terutama Xiaomi, OPPO, vivo, Samsung) suka matiin app yang jalan di belakang. Atur sekali biar pil nggak tiba-tiba hilang.",
        listOf(
            Ic.Battery to "Driftdock hemat: nggak ngecek-ngecek terus, cuma bangun pas ada kejadian.",
            Ic.Lock to "Tips: kunci app di layar Terbaru biar nggak ikut dibersihin.",
        ),
        listOf(DemoFlashes[1]),
    )
    Step.Ready -> StepCopy(
        "Siap meluncur",
        "Habis ini pil langsung nyala. Kita pas-in dulu posisinya ke kamera HP kamu — cuma 10 detik.",
        listOf(
            Ic.Island to "Tap pil → panel. Tahan pil → buka app-nya.",
            Ic.Sparkle to "Ada kejadian (lagu ganti, charger, timer) → pil melebar sebentar.",
        ),
        DemoFlashes,
    )
}
