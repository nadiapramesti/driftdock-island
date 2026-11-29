package com.nadiapramesti.driftdockisland.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.T
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** Plug in -> warm liquid rises to the battery level, big number in the middle, then it all fades. */
@Composable
fun ChargeFx(pct: Int, accent: Color, onDone: () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val level = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(320))
        level.animateTo(pct / 100f, tween(1100, easing = FastOutSlowInEasing))
        delay(1300)
        alpha.animateTo(0f, tween(420))
        onDone()
    }
    val wave = rememberInfiniteTransition(label = "wave")
    val phase by wave.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "phase")
    val liquidTop = if (pct <= 20) Ink.Warn else Ink.Good
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xCC000000), Color(0xF2060508))))
            // liquid: fills up to ~55% of the screen at 100%
            val fillH = size.height * 0.55f * level.value
            val top = size.height - fillH
            val amp = 14.dp.toPx()
            val path = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, top)
                val steps = 48
                for (i in 0..steps) {
                    val x = size.width * i / steps
                    val y = top + amp * sin((i.toFloat() / steps * 2f * PI.toFloat()) + phase * 2f * PI.toFloat())
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(path, Brush.verticalGradient(listOf(liquidTop.copy(alpha = 0.9f), accent.copy(alpha = 0.55f)), startY = top, endY = size.height))
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Ic.Bolt, null, tint = liquidTop, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(10.dp))
            Text("${(level.value * 100).toInt().coerceAtMost(pct)}%", style = T.display.copy(fontSize = 76.sp, lineHeight = 80.sp, fontFeatureSettings = "tnum"), color = Color.White)
            Text("Mengisi daya", style = T.h3, color = Color.White.copy(alpha = 0.7f))
        }
    }
}

/** A notification lights the rim of the screen: two soft pulses, then gone. */
@Composable
fun EdgeFx(color: Color, corner: Dp, onDone: () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        repeat(2) {
            a.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
            a.animateTo(0.15f, tween(420, easing = FastOutSlowInEasing))
        }
        a.animateTo(0f, tween(300))
        onDone()
    }
    Canvas(Modifier.fillMaxSize()) {
        val r = corner.toPx()
        listOf(16.dp to 0.10f, 9.dp to 0.25f, 4.dp to 0.55f, 1.8.dp to 1f).forEach { (w, al) ->
            val sw = w.toPx()
            drawRoundRect(
                color = color.copy(alpha = al * a.value),
                topLeft = Offset(sw / 2f, sw / 2f),
                size = Size(size.width - sw, size.height - sw),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(sw),
            )
        }
    }
}
