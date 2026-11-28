package com.nadiapramesti.driftdockisland.ui.agenda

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nadiapramesti.driftdockisland.agenda.Agenda
import com.nadiapramesti.driftdockisland.agenda.Event
import com.nadiapramesti.driftdockisland.agenda.Kind
import com.nadiapramesti.driftdockisland.agenda.Repeat
import com.nadiapramesti.driftdockisland.ui.components.Eyebrow
import com.nadiapramesti.driftdockisland.ui.components.GhostButton
import com.nadiapramesti.driftdockisland.ui.components.Panel
import com.nadiapramesti.driftdockisland.ui.components.PrimaryButton
import com.nadiapramesti.driftdockisland.ui.components.RoundButton
import com.nadiapramesti.driftdockisland.ui.components.press
import com.nadiapramesti.driftdockisland.ui.theme.Ic
import com.nadiapramesti.driftdockisland.ui.theme.Ink
import com.nadiapramesti.driftdockisland.ui.theme.LocalAccent
import com.nadiapramesti.driftdockisland.ui.theme.T
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ID = Locale.forLanguageTag("id-ID")
private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", ID)
private val DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM", ID)
private val WEEK = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@Composable
fun AgendaScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val events by Agenda.events.collectAsState()
    val today = remember { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selEpoch by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val sel = LocalDate.ofEpochDay(selEpoch)

    var title by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(Kind.Meeting) }
    var repeat by rememberSaveable { mutableStateOf(Repeat.None) }
    var minuteOfDay by rememberSaveable { mutableStateOf(9 * 60) }
    var picking by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(64.dp))
            GhostButton("Kembali", icon = Ic.Back, height = 40.dp, onClick = onBack)
            Spacer(Modifier.height(16.dp))
            Eyebrow("Agenda", color = LocalAccent.current)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(MONTH).replaceFirstChar { it.uppercase() }, style = T.title, color = Ink.Text, modifier = Modifier.weight(1f))
                RoundButton(Ic.Left, size = 42.dp) { month = month.minusMonths(1) }
                Spacer(Modifier.width(8.dp))
                RoundButton(Ic.Right, size = 42.dp) { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(14.dp))
            Panel(padding = 12.dp) {
                MonthGrid(month, sel, today, events) { selEpoch = it.toEpochDay() }
            }
            Spacer(Modifier.height(16.dp))

            Text(sel.format(DAY).replaceFirstChar { it.uppercase() }, style = T.h3, color = Ink.Text)
            Spacer(Modifier.height(10.dp))
            val day = events.filter { it.occursOn(sel) }.sortedBy { it.time }
            if (day.isEmpty()) {
                Text("Belum ada acara di hari ini.", style = T.small, color = Ink.Muted)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    day.forEach { e -> EventRow(e) { Agenda.remove(ctx, e.id) } }
                }
            }
            Spacer(Modifier.height(18.dp))

            Panel {
                Text("Tambah acara", style = T.h3, color = Ink.Text)
                Spacer(Modifier.height(12.dp))
                Field(title, { title = it.take(60) }, "contoh: Meeting klien Asteria")
                Spacer(Modifier.height(14.dp))
                Eyebrow("Jenis")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Kind.entries.forEach { k -> Chip(k.label, kind == k, k.color, Modifier.weight(1f)) { kind = k } }
                }
                Spacer(Modifier.height(14.dp))
                Eyebrow("Ulangi")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Repeat.entries.forEach { r -> Chip(r.label, repeat == r, null, Modifier.weight(1f)) { repeat = r } }
                }
                Spacer(Modifier.height(14.dp))
                Eyebrow("Jam")
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    "%02d.%02d  ·  %s".format(minuteOfDay / 60, minuteOfDay % 60, sel.format(DateTimeFormatter.ofPattern("d MMM", ID))),
                    icon = Ic.Timer, modifier = Modifier.fillMaxWidth(),
                ) { picking = true }
                Spacer(Modifier.height(8.dp))
                Text("Pil bakal ngingetin 10 menit sebelum & pas acaranya mulai.", style = T.small.copy(fontSize = 12.5.sp), color = Ink.Faint)
            }
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            PrimaryButton("Simpan acara", icon = Ic.Plus, enabled = title.isNotBlank()) {
                Agenda.add(
                    ctx,
                    Event(System.currentTimeMillis(), title.trim(), kind, sel, LocalTime.of(minuteOfDay / 60, minuteOfDay % 60), repeat),
                )
                title = ""
                focus.clearFocus()
            }
        }
    }

    if (picking) {
        TimeDialog(minuteOfDay, onDismiss = { picking = false }) { minuteOfDay = it; picking = false }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, sel: LocalDate, today: LocalDate, events: List<Event>, onPick: (LocalDate) -> Unit) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth()) {
        WEEK.forEach { Text(it, style = T.label, color = Ink.Faint, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
    }
    Spacer(Modifier.height(8.dp))
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value - 1 // Monday = 0
    val cells = lead + month.lengthOfMonth()
    val rows = (cells + 6) / 7
    for (r in 0 until rows) {
        Row(Modifier.fillMaxWidth()) {
            for (c in 0 until 7) {
                val n = r * 7 + c - lead + 1
                Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                    if (n in 1..month.lengthOfMonth()) {
                        val d = month.atDay(n)
                        val isSel = d == sel
                        val isToday = d == today
                        val kinds = events.filter { it.occursOn(d) }.map { it.kind }.distinct().take(3)
                        Column(
                            Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) accent else Color.Transparent)
                                .border(1.dp, if (isToday && !isSel) accent.copy(alpha = 0.6f) else Color.Transparent, RoundedCornerShape(14.dp))
                                .press { onPick(d) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text("$n", style = T.num.copy(fontSize = 14.sp), color = if (isSel) Ink.OnAccent else Ink.Text)
                            Spacer(Modifier.height(3.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(5.dp)) {
                                kinds.forEach { k ->
                                    Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(if (isSel) Ink.OnAccent else k.color))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRow(e: Event, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink.Surface)
            .border(1.dp, Ink.Line, RoundedCornerShape(18.dp)).padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(34.dp).clip(RoundedCornerShape(50)).background(e.kind.color))
        Spacer(Modifier.width(12.dp))
        Text("%02d.%02d".format(e.time.hour, e.time.minute), style = T.num.copy(fontSize = 15.sp), color = Ink.Text)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, style = T.h3.copy(fontSize = 15.sp), color = Ink.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                e.kind.label + if (e.repeat != Repeat.None) " · ${e.repeat.label.lowercase()}" else "",
                style = T.small.copy(fontSize = 12.5.sp), color = Ink.Muted,
            )
        }
        RoundButton(Ic.Trash, size = 40.dp, onClick = onDelete)
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, dot: Color?, modifier: Modifier, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Row(
        modifier.height(42.dp).clip(RoundedCornerShape(14.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Ink.Surface2)
            .border(1.dp, if (selected) accent else Ink.Line, RoundedCornerShape(14.dp))
            .press(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(dot))
            Spacer(Modifier.width(5.dp))
        }
        Text(text, style = T.small.copy(fontSize = 12.5.sp), color = if (selected) Ink.Text else Ink.Muted, maxLines = 1)
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String) {
    val accent = LocalAccent.current
    val focus = LocalFocusManager.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = T.body.copy(color = Ink.Text, fontSize = 16.sp),
        cursorBrush = SolidColor(accent),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus() }),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(16.dp)).background(Ink.Surface2)
                    .border(1.dp, Ink.Line, RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) Text(placeholder, style = T.body.copy(fontSize = 16.sp), color = Ink.Faint)
                inner()
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val accent = LocalAccent.current
    val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = true)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(30.dp)).background(Ink.Surface).border(1.dp, Ink.Line, RoundedCornerShape(30.dp)).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Jam berapa?", style = T.h3, color = Ink.Text, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = Ink.Surface2,
                    selectorColor = accent,
                    clockDialSelectedContentColor = Ink.OnAccent,
                    clockDialUnselectedContentColor = Ink.Text,
                    timeSelectorSelectedContainerColor = accent.copy(alpha = 0.2f),
                    timeSelectorUnselectedContainerColor = Ink.Surface2,
                    timeSelectorSelectedContentColor = accent,
                    timeSelectorUnselectedContentColor = Ink.Text,
                ),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Batal", modifier = Modifier.weight(1f), onClick = onDismiss)
                Box(Modifier.weight(1f)) { PrimaryButton("Pakai") { onPick(state.hour * 60 + state.minute) } }
            }
        }
    }
}

