package com.nadiapramesti.driftdockisland.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.island.Flash
import com.nadiapramesti.driftdockisland.island.FlashContent
import com.nadiapramesti.driftdockisland.island.pillSurface
import androidx.compose.runtime.collectAsState
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T
import kotlinx.coroutines.delay

/** The top of a phone, drawn as a stage for island demos. The signature visual of the app. */
@Composable
fun PhoneStage(modifier: Modifier = Modifier, height: Dp = 210.dp, content: @Composable BoxScope.() -> Unit) {
    val accent = LocalAccent.current
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(topStart = 42.dp, topEnd = 42.dp, bottomStart = 26.dp, bottomEnd = 26.dp))
            .background(Color(0xFF1B1820))
            .padding(start = 7.dp, end = 7.dp, top = 7.dp),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(Color(0xFF060507))
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.15f),
                            radius = size.width * 0.75f,
                        ),
                    )
                },
        ) {
            // fake status bar
            Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("20.55", style = T.num.copy(fontSize = 13.sp), color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.weight(1f))
                Icon(Ic.Wifi, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Icon(Ic.Battery, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
            }
            // faux app content, so the island reads as floating over something
            Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 96.dp)) {
                Box(Modifier.width(120.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.07f)))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.045f)))
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(0.7f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color.White.copy(alpha = 0.045f)))
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter, content = content)
        }
    }
}

/** A drawn pill (not the real overlay) that morphs between demo states. */
@Composable
fun DemoPill(flash: Flash?, maxWidth: Dp = 280.dp) {
    val accent = LocalAccent.current
    val h = 34.dp
    val w by animateDpAsState(if (flash == null) 104.dp else maxWidth, spring(0.78f, 380f), label = "w")
    val hh by animateDpAsState(if (flash == null) h else h + 36.dp, spring(0.78f, 380f), label = "h")
    val shape = RoundedCornerShape((hh / 2).coerceAtMost(30.dp))
    val style = com.nadiapramesti.driftdockisland.data.Prefs.config.collectAsState().value.pillStyle
    Box(
        Modifier
            .size(w, hh)
            .shadow(if (flash == null) 0.dp else 16.dp, shape, clip = false)
            .clip(shape)
            .pillSurface(style, small = flash == null, shape = shape),
        contentAlignment = Alignment.TopCenter,
    ) {
        // the camera
        Box(Modifier.padding(top = 11.dp).size(12.dp).clip(RoundedCornerShape(50)).background(Color(0xFF16141C)))
        AnimatedContent(
            targetState = flash,
            contentKey = { it?.key },
            transitionSpec = { fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90)) },
            contentAlignment = Alignment.TopCenter,
            label = "demo",
        ) { f ->
            if (f != null) Box(Modifier.requiredSize(maxWidth, h + 36.dp)) { FlashContent(f, accent, h) }
            else Box(Modifier.requiredSize(104.dp, h))
        }
    }
}

/** Loops through a few island moments forever. */
@Composable
fun IslandDemo(flashes: List<Flash>, maxWidth: Dp = 280.dp, holdMs: Long = 2600) {
    var i by remember { mutableIntStateOf(0) }
    LaunchedEffect(flashes) {
        while (true) {
            delay(1300)
            i = (i + 1) % (flashes.size * 2)
            delay(holdMs)
            i = (i + 1) % (flashes.size * 2)
        }
    }
    DemoPill(if (i % 2 == 1) flashes[i / 2] else null, maxWidth)
}

val DemoFlashes = listOf(
    Flash("Midnight Drive", "Lagi diputar · Spotify", Ic.Music, tone = com.nadiapramesti.driftdockisland.island.Tone.Accent, key = 1),
    Flash("Mengisi daya", icon = Ic.Bolt, value = "82%", bar = 0.82f, tone = com.nadiapramesti.driftdockisland.island.Tone.Good, key = 2),
    Flash("Fokus selesai", "Istirahat 5 menit dimulai", Ic.Focus, tone = com.nadiapramesti.driftdockisland.island.Tone.Accent, key = 3),
    Flash("Meeting klien", "10 menit lagi", Ic.Calendar, key = 4),
)
