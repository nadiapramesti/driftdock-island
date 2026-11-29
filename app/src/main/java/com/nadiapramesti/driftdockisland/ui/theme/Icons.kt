package com.nadiapramesti.driftdockisland.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Hand-drawn 24px icon set, so the app doesn't ship the huge Material icon pack. */
object Ic {
    private fun stroke(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private fun fill(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.White)) }
        }.build()

    val Island = stroke("island", "M7 7h10a3.5 3.5 0 0 1 0 7H7a3.5 3.5 0 0 1 0-7z", "M15.5 10.5h.01")
    val Layers = stroke("layers", "M12 3l9 5-9 5-9-5 9-5z", "M3 13l9 5 9-5")
    val Bell = stroke("bell", "M6 9a6 6 0 0 1 12 0c0 6 2.5 8 2.5 8h-17S6 15 6 9z", "M10.3 20.5a2 2 0 0 0 3.4 0")
    val Music = stroke("music", "M9 18V5.5l11-2V16", "M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0z", "M20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    val Battery = stroke("battery", "M4 8h13a1.5 1.5 0 0 1 1.5 1.5v5A1.5 1.5 0 0 1 17 16H4a1.5 1.5 0 0 1-1.5-1.5v-5A1.5 1.5 0 0 1 4 8z", "M21.5 11v2")
    val Bolt = fill("bolt", "M13.2 2.5L4.8 13.4c-.4.5 0 1.1.6 1.1h5.3l-1 6.6c-.1.7.8 1 1.2.5l8.3-10.9c.4-.5 0-1.1-.6-1.1h-5.3l1-6.6c.1-.7-.8-1-1.1-.5z")
    val Shield = stroke("shield", "M12 3l7.5 3v5.5c0 4.8-3.2 8-7.5 9.5-4.3-1.5-7.5-4.7-7.5-9.5V6L12 3z", "M8.8 12l2.2 2.2 4.2-4.4")
    val Check = stroke("check", "M5 12.5l4.5 4.5L19 7.5")
    val Arrow = stroke("arrow", "M5 12h14", "M13 6l6 6-6 6")
    val Back = stroke("back", "M19 12H5", "M11 6l-6 6 6 6")
    val Open = stroke("open", "M14 4h6v6", "M20 4l-9 9", "M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5")
    val Target = stroke("target", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "M12 1.5v3", "M12 19.5v3", "M1.5 12h3", "M19.5 12h3")
    val Sliders = stroke("sliders", "M4 6h9", "M17 6h3", "M15 4v4", "M4 12h3", "M11 12h9", "M9 10v4", "M4 18h11", "M19 18h1", "M17 16v4")
    val Up = stroke("up", "M6 15l6-6 6 6")
    val Down = stroke("down", "M6 9l6 6 6-6")
    val Left = stroke("left", "M15 6l-6 6 6 6")
    val Right = stroke("right", "M9 6l6 6-6 6")
    val Reset = stroke("reset", "M3.5 12a8.5 8.5 0 1 0 2.5-6", "M3 3.5V8h4.5")
    val Sparkle = fill("sparkle", "M12 2.5c.4 3.9 1.9 6.1 5.8 7.2.5.1.5.8 0 1-3.9 1.1-5.4 3.3-5.8 7.2-.1.6-.9.6-1 0-.4-3.9-1.9-6.1-5.8-7.2-.5-.1-.5-.8 0-1 3.9-1.1 5.4-3.3 5.8-7.2.1-.6.9-.6 1 0z")
    val Power = stroke("power", "M12 3v8", "M6.3 7a8 8 0 1 0 11.4 0")
    val Lock = stroke("lock", "M6 11h12a1 1 0 0 1 1 1v8a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1v-8a1 1 0 0 1 1-1z", "M8 11V8a4 4 0 0 1 8 0v3")
    val Play = fill("play", "M8 5.6v12.8c0 .8.9 1.3 1.6.9l10-6.4c.6-.4.6-1.4 0-1.8l-10-6.4C8.9 4.3 8 4.8 8 5.6z")
    val Pause = fill("pause", "M7.5 5h2a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z", "M14.5 5h2a1 1 0 0 1 1 1v12a1 1 0 0 1-1 1h-2a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z")
    val Prev = fill("prev", "M6 5h2v14H6z", "M19 5.8v12.4c0 .7-.8 1.1-1.3.7L9.5 13a1.2 1.2 0 0 1 0-2l8.2-5.9c.5-.4 1.3 0 1.3.7z")
    val Next = fill("next", "M16 5h2v14h-2z", "M5 5.8v12.4c0 .7.8 1.1 1.3.7l8.2-5.9a1.2 1.2 0 0 0 0-2L6.3 5.1C5.8 4.7 5 5.1 5 5.8z")
    val Stop = fill("stop", "M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z")
    val Timer = stroke("timer", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M12 9v4l2.5 2", "M10 2.5h4")
    val Focus = stroke("focus", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z")
    val Coffee = stroke("coffee", "M4 9h12v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5V9z", "M16 10h1.5a2.5 2.5 0 0 1 0 5H16", "M8 3.5v2", "M12 3.5v2")
    val Calendar = stroke("calendar", "M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", "M3 10h18", "M8 3v4", "M16 3v4")
    val Wifi = stroke("wifi", "M2.5 9a14 14 0 0 1 19 0", "M5.5 12.5a9.5 9.5 0 0 1 13 0", "M8.8 16a4.6 4.6 0 0 1 6.4 0", "M12 19.5h.01")
    val WifiOff = stroke("wifioff", "M3 3l18 18", "M8.8 16a4.6 4.6 0 0 1 6.4 0", "M12 19.5h.01", "M5.5 12.5a9.5 9.5 0 0 1 4-2.2", "M2.5 9a14 14 0 0 1 4.2-2.6", "M14.6 10.4a9.5 9.5 0 0 1 3.9 2.1", "M10.5 5.1A14 14 0 0 1 21.5 9")
    val Volume = stroke("volume", "M11 5L6.5 9H3.5v6h3l4.5 4V5z", "M15.5 8.8a4.5 4.5 0 0 1 0 6.4", "M18.5 5.8a8.8 8.8 0 0 1 0 12.4")
    val Mute = stroke("mute", "M11 5L6.5 9H3.5v6h3l4.5 4V5z", "M21.5 9.5l-5 5", "M16.5 9.5l5 5")
    val Vibrate = stroke("vibrate", "M8.5 4h7a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z", "M3.5 9v6", "M20.5 9v6")
    val Plug = stroke("plug", "M9 2.5v5", "M15 2.5v5", "M6.5 7.5h11V11a5.5 5.5 0 0 1-11 0V7.5z", "M12 16.5v5")
    val Plus = stroke("plus", "M12 5v14", "M5 12h14")
    val Minus = stroke("minus", "M5 12h14")
    val Close = stroke("close", "M6 6l12 12", "M18 6L6 18")
    val Trash = stroke("trash", "M4 7h16", "M9 7V4.5h6V7", "M6.5 7l1 13h9l1-13")
    val Repeat = stroke("repeat", "M4 11V9a3 3 0 0 1 3-3h13", "M17 3l3 3-3 3", "M20 13v2a3 3 0 0 1-3 3H4", "M7 21l-3-3 3-3")
    val Torch = stroke("torch", "M8 3h8l-1.5 5h-5L8 3z", "M9.5 8h5v3.5l-1 9.5h-3l-1-9.5V8z", "M12 12.5v2.5")
    val Camera = stroke("camera", "M4 8h3l2-3h6l2 3h3a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z", "M12 17a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z")
    val Ring = stroke("ring", "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", "M12 3a9 9 0 0 1 9 9")
    val Download = stroke("download", "M12 4v11", "M7 10.5l5 5 5-5", "M5 20h14")
    val Chat = stroke("chat", "M5 5h14a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H10l-4.5 3.5V17H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z")
    val Swipe = stroke("swipe", "M4 12h16", "M8 8l-4 4 4 4", "M16 8l4 4-4 4")
    val Stopwatch = stroke("stopwatch", "M12 21a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M12 9.5V13", "M10 2.5h4", "M18.5 6l1.5-1.5")
    val Sun = stroke("sun", "M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8z", "M12 2.5v2", "M12 19.5v2", "M2.5 12h2", "M19.5 12h2", "M5.3 5.3l1.4 1.4", "M17.3 17.3l1.4 1.4", "M5.3 18.7l1.4-1.4", "M17.3 6.7l1.4-1.4")
    val Eye = stroke("eye", "M2.5 12s3.5-6.5 9.5-6.5 9.5 6.5 9.5 6.5-3.5 6.5-9.5 6.5S2.5 12 2.5 12z", "M12 14.5a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z")
    val Phone = fill("phone", "M6.6 3.5l2.6.6c.5.1.8.5.8 1l-.1 3c0 .4-.3.8-.7.9l-1.6.6a12 12 0 0 0 6.8 6.8l.6-1.6c.1-.4.5-.7.9-.7l3 -.1c.5 0 .9.3 1 .8l.6 2.6c.1.6-.2 1.1-.8 1.3-1 .3-2 .5-3.1.4C9.9 18.8 5.2 14.1 4.9 7.3c-.1-1.1.1-2.1.4-3.1.2-.6.7-.9 1.3-.7z")
    val Headphones = stroke("headphones", "M4 15v-3a8 8 0 0 1 16 0v3", "M4 15h3v5H5a1 1 0 0 1-1-1v-4z", "M20 15h-3v5h2a1 1 0 0 0 1-1v-4z")
    val Navigation = fill("nav", "M12 2.5l7.5 18-7.5-4-7.5 4 7.5-18z")
    val Send = fill("send", "M3.5 11.2L19.6 4.3c.7-.3 1.4.4 1.1 1.1l-6.9 16.1c-.3.8-1.4.7-1.6-.1l-1.6-6-6-1.6c-.8-.2-.9-1.3-.1-1.6z")
    val Gear = stroke("gear", "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z", "M19 12a7 7 0 0 0-.1-1.2l2-1.6-2-3.4-2.4 1a7 7 0 0 0-2-1.2L14 3h-4l-.5 2.6a7 7 0 0 0-2 1.2l-2.4-1-2 3.4 2 1.6A7 7 0 0 0 5 12c0 .4 0 .8.1 1.2l-2 1.6 2 3.4 2.4-1a7 7 0 0 0 2 1.2L10 21h4l.5-2.6a7 7 0 0 0 2-1.2l2.4 1 2-3.4-2-1.6c.1-.4.1-.8.1-1.2z")
}
