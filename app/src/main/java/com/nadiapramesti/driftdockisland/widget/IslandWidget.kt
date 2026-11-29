package com.nadiapramesti.driftdockisland.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.nadiapramesti.driftdockisland.MainActivity
import com.nadiapramesti.driftdockisland.R
import com.nadiapramesti.driftdockisland.agenda.Agenda
import com.nadiapramesti.driftdockisland.agenda.inWords
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.media.MediaHub
import com.nadiapramesti.driftdockisland.timer.TimerEngine
import com.nadiapramesti.driftdockisland.timer.TimerKind
import com.nadiapramesti.driftdockisland.timer.fmtClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val White = ColorProvider(Color.White)
private val Muted = ColorProvider(Color(0xFF9E97A6))
private val ActionKey = ActionParameters.Key<String>("a")

/** Home-screen widget: now playing + controls, timer, next agenda — Driftdock style. */
class IslandWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Prefs.init(context)
        Agenda.load(context)
        TimerEngine.restore(context)
        provideContent { Content(context) }
    }

    @Composable
    private fun Content(ctx: Context) {
        val accent = ColorProvider(Color(Prefs.current.accent))
        val np = MediaHub.now.value
        val t = TimerEngine.state.value
        val next = Agenda.upcoming(1).firstOrNull()

        Column(
            GlanceModifier.fillMaxSize()
                .background(ImageProvider(R.drawable.widget_bg))
                .cornerRadius(28.dp)
                .padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Text("DRIFTDOCK", style = TextStyle(color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(10.dp))

            // now playing
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val art = np?.art
                if (art != null) {
                    Image(ImageProvider(art), "cover", GlanceModifier.size(46.dp).cornerRadius(12.dp))
                } else {
                    Box(GlanceModifier.size(46.dp).background(ImageProvider(R.drawable.widget_chip)).cornerRadius(12.dp), contentAlignment = Alignment.Center) {
                        Image(ImageProvider(R.drawable.ic_w_music), null, GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(accent))
                    }
                }
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text(np?.title ?: "Belum ada lagu", maxLines = 1, style = TextStyle(color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    Text(np?.artist?.ifBlank { np.appName } ?: "Putar sesuatu", maxLines = 1, style = TextStyle(color = Muted, fontSize = 12.sp))
                }
                if (np != null) {
                    Btn(R.drawable.ic_w_prev, "prev")
                    Spacer(GlanceModifier.width(4.dp))
                    Box(
                        GlanceModifier.size(40.dp).background(ImageProvider(R.drawable.widget_play_bg))
                            .clickable(actionRunCallback<WidgetAction>(actionParametersOf(ActionKey to "play"))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(ImageProvider(if (np.playing) R.drawable.ic_w_pause else R.drawable.ic_w_play), "play", GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(ColorProvider(Color.Black)))
                    }
                    Spacer(GlanceModifier.width(4.dp))
                    Btn(R.drawable.ic_w_next, "next")
                }
            }
            Spacer(GlanceModifier.height(10.dp))

            // timer
            Row(
                GlanceModifier.fillMaxWidth().background(ImageProvider(R.drawable.widget_chip)).cornerRadius(16.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(ImageProvider(R.drawable.ic_w_timer), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(accent))
                Spacer(GlanceModifier.width(10.dp))
                if (t == null) {
                    Text("Timer", style = TextStyle(color = White, fontSize = 13.sp), modifier = GlanceModifier.defaultWeight())
                    Chip("5 mnt", "q5")
                    Spacer(GlanceModifier.width(6.dp))
                    Chip("Fokus 25", "focus")
                } else {
                    val label = when (t.kind) {
                        TimerKind.Focus -> "Fokus"
                        TimerKind.Break -> "Istirahat"
                        TimerKind.Quick -> "Timer"
                    }
                    val detail = if (t.paused) "dijeda · ${fmtClock(t.left())}" else "selesai " + SimpleDateFormat("HH.mm", Locale.forLanguageTag("id-ID")).format(Date(t.endAt))
                    Column(GlanceModifier.defaultWeight()) {
                        Text(label, style = TextStyle(color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                        Text(detail, style = TextStyle(color = Muted, fontSize = 12.sp))
                    }
                    Btn(R.drawable.ic_w_stop, "stop")
                }
            }
            Spacer(GlanceModifier.height(8.dp))

            // agenda
            Row(
                GlanceModifier.fillMaxWidth().background(ImageProvider(R.drawable.widget_chip)).cornerRadius(16.dp).padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(ImageProvider(R.drawable.ic_w_calendar), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(accent))
                Spacer(GlanceModifier.width(10.dp))
                if (next == null) {
                    Text("Nggak ada agenda", style = TextStyle(color = Muted, fontSize = 13.sp))
                } else {
                    Text(next.event.title, maxLines = 1, style = TextStyle(color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight())
                    Text(inWords(next.at), style = TextStyle(color = Muted, fontSize = 12.sp))
                }
            }
        }
    }

    @Composable
    private fun Btn(res: Int, action: String) {
        Box(
            GlanceModifier.size(34.dp).clickable(actionRunCallback<WidgetAction>(actionParametersOf(ActionKey to action))),
            contentAlignment = Alignment.Center,
        ) {
            Image(ImageProvider(res), action, GlanceModifier.size(17.dp), colorFilter = ColorFilter.tint(White))
        }
    }

    @Composable
    private fun Chip(text: String, action: String) {
        Box(
            GlanceModifier.background(ImageProvider(R.drawable.widget_chip)).cornerRadius(12.dp).padding(horizontal = 10.dp, vertical = 6.dp)
                .clickable(actionRunCallback<WidgetAction>(actionParametersOf(ActionKey to action))),
        ) {
            Text(text, style = TextStyle(color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }
    }
}

class WidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        when (parameters[ActionKey]) {
            "play" -> MediaHub.playPause()
            "prev" -> MediaHub.prev()
            "next" -> MediaHub.next()
            "q5" -> TimerEngine.startQuick(context, 5)
            "focus" -> TimerEngine.startFocus(context)
            "stop" -> TimerEngine.stop(context)
        }
        IslandWidget().updateAll(context)
    }
}

class IslandWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = IslandWidget()
}

/** Keeps widgets in step with the island (song, timer, agenda, accent), throttled. */
object WidgetSync {
    private var started = false

    @OptIn(FlowPreview::class)
    fun start(ctx: Context) {
        if (started) return
        started = true
        val app = ctx.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(
                MediaHub.now.map { it?.let { n -> Triple(n.title, n.artist, n.playing) } },
                TimerEngine.state,
                Agenda.events,
                Prefs.config.map { it.accent },
            ) { a, b, c, d -> listOf(a, b, c, d) }
                .distinctUntilChanged()
                .debounce(700)
                .collect { runCatching { IslandWidget().updateAll(app) } }
        }
    }
}
