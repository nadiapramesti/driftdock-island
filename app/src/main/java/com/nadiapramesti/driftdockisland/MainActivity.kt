package com.nadiapramesti.driftdockisland

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.island.IslandBus
import com.nadiapramesti.driftdockisland.island.OverlayService
import com.nadiapramesti.driftdockisland.media.MediaListener
import com.nadiapramesti.driftdockisland.system.Perms
import com.nadiapramesti.driftdockisland.ui.agenda.AgendaScreen
import com.nadiapramesti.driftdockisland.ui.calibrate.CalibrateScreen
import com.nadiapramesti.driftdockisland.ui.home.HomeScreen
import com.nadiapramesti.driftdockisland.ui.onboarding.OnboardingScreen
import com.nadiapramesti.driftdockisland.ui.settings.SettingsScreen
import com.nadiapramesti.driftdockisland.ui.theme.DriftTheme
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val request = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        request.value = intent.getStringExtra(EXTRA_SCREEN)
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.P) measureCutoutAndroid9()
        setContent { DriftTheme { Root(request) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request.value = intent.getStringExtra(EXTRA_SCREEN)
    }

    override fun onResume() {
        super.onResume()
        Perms.refresh(this)
        com.nadiapramesti.driftdockisland.media.MediaHub.resync()
        if (!MediaListener.connected.value) IslandBus.diag("musik", if (Perms.state.value.listener) "izin ada, tapi layanan belum nyambung" else "akses notifikasi MATI")
        if (Perms.state.value.listener && !MediaListener.connected.value) {
            runCatching { NotificationListenerService.requestRebind(ComponentName(this, MediaListener::class.java)) }
        }
        if (Prefs.current.enabled && !IslandBus.running.value) OverlayService.start(this)
    }

    /** Android 9 has no Display.getCutout(), so read it once from our own window. */
    private fun measureCutoutAndroid9() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        window.decorView.post {
            val rect = window.decorView.rootWindowInsets?.displayCutout?.boundingRects?.minByOrNull { it.top }
            if (rect != null) Prefs.update { it.copy(measuredCutout = "${rect.left},${rect.top},${rect.right},${rect.bottom}") }
        }
    }

    companion object {
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_ONBOARD = "onboard"
        const val SCREEN_HOME = "home"
        const val SCREEN_CALIBRATE = "calibrate"
        const val SCREEN_AGENDA = "agenda"
        const val SCREEN_SETTINGS = "settings"
    }
}

@Composable
private fun Root(request: MutableStateFlow<String?>) {
    val cfg by Prefs.config.collectAsState()
    val accent = LocalAccent.current
    var screen by rememberSaveable { mutableStateOf(if (cfg.onboarded) MainActivity.SCREEN_HOME else MainActivity.SCREEN_ONBOARD) }
    val req by request.collectAsState()
    LaunchedEffect(req) {
        val r = req
        if (r != null) {
            screen = r
            request.value = null
        }
    }
    BackHandler(enabled = (screen == MainActivity.SCREEN_CALIBRATE && cfg.onboarded) || screen == MainActivity.SCREEN_AGENDA || screen == MainActivity.SCREEN_SETTINGS) {
        screen = MainActivity.SCREEN_HOME
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink.Bg)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.02f),
                        radius = size.width * 1.05f,
                    ),
                )
            },
    ) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(tween(260, 60)) + slideInVertically(tween(320)) { it / 18 }) togetherWith fadeOut(tween(120))
            },
            label = "screen",
        ) { s ->
            when (s) {
                MainActivity.SCREEN_ONBOARD -> OnboardingScreen(onDone = { screen = MainActivity.SCREEN_CALIBRATE })
                MainActivity.SCREEN_CALIBRATE -> CalibrateScreen(onSaved = {
                    Prefs.update { it.copy(onboarded = true) }
                    screen = MainActivity.SCREEN_HOME
                })
                MainActivity.SCREEN_AGENDA -> AgendaScreen(onBack = { screen = MainActivity.SCREEN_HOME })
                MainActivity.SCREEN_SETTINGS -> SettingsScreen(
                    onBack = { screen = MainActivity.SCREEN_HOME },
                    onCalibrate = { screen = MainActivity.SCREEN_CALIBRATE },
                )
                else -> HomeScreen(
                    onCalibrate = { screen = MainActivity.SCREEN_CALIBRATE },
                    onAgenda = { screen = MainActivity.SCREEN_AGENDA },
                    onSettings = { screen = MainActivity.SCREEN_SETTINGS },
                )
            }
        }
    }
}
