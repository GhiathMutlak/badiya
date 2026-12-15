package com.perfecta.badiya.android.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Line icons drawn for this app (24 px grid, 1.8 stroke), matching the design canvas. */
object Icon24 {
    private fun c(cx: Float, cy: Float, r: Float) = "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0"

    private fun stroke(name: String, vararg paths: String, width: Float = 1.8f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(PathParser().parsePathString(d).toNodes(), stroke = SolidColor(Color.White), strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
        }.build()

    private fun fill(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d -> addPath(PathParser().parsePathString(d).toNodes(), fill = SolidColor(Color.White)) }
        }.build()

    val Map = stroke("map", "M9 4L3 6v14l6-2 6 2 6-2V4l-6 2-6-2z", "M9 4v14M15 6v14")
    val Places = stroke("places", "M12 21s7-7 7-12a7 7 0 0 0-14 0c0 5 7 12 7 12z", c(12f, 9f, 2.5f))
    val Compass = stroke("compass", c(12f, 12f, 9f), "M12 6l2.5 6L12 18l-2.5-6z")
    val Rain = stroke("rain", "M7 15a4 4 0 0 1 0-8 5 5 0 0 1 9.6-1.5A3.5 3.5 0 0 1 17 15z", "M8 18l-1 2M12 18l-1 2M16 18l-1 2")
    val Moon = stroke("moon", "M15 4a8 8 0 1 0 5 13A7 7 0 0 1 15 4z")
    val Search = stroke("search", c(11f, 11f, 7f), "M20 20l-4-4", width = 2f)
    val Layers = stroke("layers", "M12 3l9 5-9 5-9-5 9-5z", "M3 13l9 5 9-5")
    val Plus = stroke("plus", "M12 5v14M5 12h14", width = 2f)
    val Minus = stroke("minus", "M5 12h14", width = 2f)
    val Locate = stroke("locate", c(12f, 12f, 4f), "M12 2v3M12 19v3M2 12h3M19 12h3", width = 2f)
    val Heart = stroke("heart", "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z")
    val HeartFilled = fill("heart-filled", "M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z")
    val Share = stroke("share", c(18f, 5f, 2.5f), c(6f, 12f, 2.5f), c(18f, 19f, 2.5f), "M8.2 10.8l7.6-4.4M8.2 13.2l7.6 4.4")
    val Copy = stroke("copy", "M10 8h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z",
        "M16 8V5a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1v10a1 1 0 0 0 1 1h3")
    /** Points to the reading direction's start; auto-mirrored where used. */
    val Back = stroke("back", "M15 5l-7 7 7 7", width = 2f)
    val Forward = stroke("forward", "M9 5l7 7-7 7", width = 2f)
    val Car = stroke("car", "M4 16h16v-4l-2.5-5h-11L4 12v4z", c(8f, 17f, 1.5f), c(16f, 17f, 1.5f))
    val SavePin = stroke("save-pin", "M12 21s7-7 7-12a7 7 0 0 0-14 0c0 5 7 12 7 12z", "M9.5 9h5M12 6.5v5", width = 2f)
    val Sky = stroke("sky", "M12 3l1.8 4.6L18.5 8l-3.6 3 1.1 4.8L12 13.3 8 15.8l1.1-4.8L5.5 8l4.7-.4z")
    val Settings = stroke("settings", c(12f, 12f, 3f),
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z")
    val Download = stroke("download", "M12 4v11M7 10l5 5 5-5M5 20h14", width = 2f)
    val Trash = stroke("trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val Pause = fill("pause", "M7 5h3.5v14H7zM13.5 5H17v14h-3.5z")
    val Play = fill("play", "M8 5l11 7-11 7z")
    val Record = stroke("record", c(12f, 12f, 7f), width = 2f)
    val Flag = stroke("flag", "M6 21V4M6 4h11l-2 4 2 4H6")
    val Trackback = stroke("trackback", "M9 14L4 9l5-5", "M4 9h10a6 6 0 0 1 0 12h-3", width = 2f)
    val Close = stroke("close", "M6 6l12 12M18 6L6 18", width = 2f)
    val Edit = stroke("edit", "M4 20h4L19 9l-4-4L4 16v4z", "M13.5 6.5l4 4")
    val Check = stroke("check", "M5 12.5l4.5 4.5L19 7.5", width = 2f)
    val Tracks = stroke("tracks", "M5 19c3-1 3-5 6-6s5 1 7-4", c(5f, 19f, 2f), c(18f, 9f, 2f))
    val Upload = stroke("upload", "M12 20V9M7 14l5-5 5 5M5 4h14", width = 2f)
    val Info = stroke("info", c(12f, 12f, 9f), "M12 11v6M12 7.5v.5", width = 2f)
    val Navigation = fill("navigation", "M12 2l7 19-7-4-7 4z")
    val ArrowUp = stroke("arrow-up", "M12 20V4M6 10l6-6 6 6", width = 2.4f)
    val Qibla = stroke("qibla", "M6 9h12v11H6z", "M6 12h12")
    val Dot = fill("dot", c(12f, 12f, 4f))
}
