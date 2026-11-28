package com.nadiapramesti.driftdockisland.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T

/** Squash a little while pressed; every tappable thing in the app gets this. */
@Composable
fun Modifier.press(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.965f else 1f, spring(0.6f, 900f), label = "press")
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val accent = LocalAccent.current
    Row(
        modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (enabled) accent else Ink.Surface2)
            .press(enabled, onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (enabled) Ink.OnAccent else Ink.Faint
        Text(text, style = T.button, color = fg)
        if (icon != null) {
            Spacer(Modifier.width(10.dp))
            Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = Ink.Text,
    height: Dp = 52.dp,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(Ink.Surface2)
            .border(1.dp, Ink.Line, RoundedCornerShape(18.dp))
            .press(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = T.button.copy(fontSize = 15.sp), color = tint)
    }
}

/** Round icon button, used for nudge pads and media controls in the app. */
@Composable
fun RoundButton(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 52.dp, filled: Boolean = false, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(50))
            .background(if (filled) accent else Ink.Surface2)
            .border(1.dp, if (filled) Color.Transparent else Ink.Line, RoundedCornerShape(50))
            .press(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (filled) Ink.OnAccent else Ink.Text, modifier = Modifier.size(size * 0.42f))
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Ink.Surface)
            .border(BorderStroke(1.dp, Ink.Line), RoundedCornerShape(26.dp))
            .padding(padding),
        content = content,
    )
}

@Composable
fun Eyebrow(text: String, color: Color = Ink.Muted, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = T.label, color = color, modifier = modifier)
}

/** Little status dot + word, e.g. "AKTIF". */
@Composable
fun StatusTag(on: Boolean, onText: String, offText: String) {
    val c = if (on) Ink.Good else Ink.Warn
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(c.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(c))
        Spacer(Modifier.width(6.dp))
        Text((if (on) onText else offText).uppercase(), style = T.label.copy(letterSpacing = 1.1.sp), color = c)
    }
}
