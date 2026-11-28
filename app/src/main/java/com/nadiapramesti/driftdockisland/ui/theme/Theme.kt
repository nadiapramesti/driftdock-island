@file:OptIn(ExperimentalTextApi::class)

package com.nadiapramesti.driftdockisland.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nadiapramesti.driftdockisland.R
import com.nadiapramesti.driftdockisland.data.Prefs

object Ink {
    val Bg = Color(0xFF0D0C10)
    val Surface = Color(0xFF16141A)
    val Surface2 = Color(0xFF1F1C25)
    val Line = Color(0xFF2B2732)
    val Text = Color(0xFFF5F0EA)
    val Muted = Color(0xFF9E97A6)
    val Faint = Color(0xFF68626F)
    val Good = Color(0xFF3DDC97)
    val Warn = Color(0xFFFF5D6C)
    val Break = Color(0xFF6EE7B7)
    val OnAccent = Color(0xFF1C1206)
}

private fun onest(w: Int) = Font(
    R.font.onest,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

val Onest = FontFamily(onest(400), onest(500), onest(600), onest(700), onest(800))

object T {
    private val base = TextStyle(fontFamily = Onest, color = Color.Unspecified)
    val display = base.copy(fontWeight = FontWeight(800), fontSize = 40.sp, lineHeight = 42.sp, letterSpacing = (-1.4).sp)
    val title = base.copy(fontWeight = FontWeight(700), fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.6).sp)
    val h3 = base.copy(fontWeight = FontWeight(650), fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp)
    val body = base.copy(fontWeight = FontWeight(400), fontSize = 15.sp, lineHeight = 22.sp)
    val small = base.copy(fontWeight = FontWeight(500), fontSize = 13.sp, lineHeight = 18.sp)
    val label = base.copy(fontWeight = FontWeight(700), fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.4.sp)
    val button = base.copy(fontWeight = FontWeight(700), fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = (-0.1).sp)
    val num = base.copy(fontWeight = FontWeight(700), fontFeatureSettings = "tnum")
}

val LocalAccent = compositionLocalOf { Color(0xFFFFA94D) }

@Composable
fun DriftTheme(content: @Composable () -> Unit) {
    val cfg by Prefs.config.collectAsState()
    val accent = Color(cfg.accent)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent, onPrimary = Ink.OnAccent,
            background = Ink.Bg, onBackground = Ink.Text,
            surface = Ink.Surface, onSurface = Ink.Text,
            surfaceVariant = Ink.Surface2, onSurfaceVariant = Ink.Muted,
            outline = Ink.Line,
        ),
    ) {
        CompositionLocalProvider(LocalAccent provides accent, LocalContentColor provides Ink.Text) {
            content()
        }
    }
}
