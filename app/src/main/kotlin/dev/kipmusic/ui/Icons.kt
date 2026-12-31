package dev.kipmusic.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The paths were taken from the SVGs of the pages in `design/`. */
object KipIcons {
    val Play = icon("M7 4.5v15l12.5-7.5z", filled = true)
    val Pause = icon("M6 4h4.4v16H6zM13.6 4H18v16h-4.4z", filled = true)
    val Next = icon("M4 5v14l10-7zM16 5h3.6v14H16z", filled = true)
    val Previous = icon("M20 5v14l-10-7zM4.4 5H8v14H4.4z", filled = true)
    val Shuffle = icon(
        "M3 7h4l9 10h5M3 17h4l2.5-2.8M13 9.8L16 7h5M18.5 4.5L21 7l-2.5 2.5M18.5 14.5L21 17l-2.5 2.5",
    )
    val Repeat = icon(
        "M4 11V9a2 2 0 0 1 2-2h13M16.5 4.5L19 7l-2.5 2.5M20 13v2a2 2 0 0 1-2 2H5M7.5 14.5L5 17l2.5 2.5",
    )
    val Heart = icon(HEART)
    val HeartFull = icon(HEART, filled = true, stroked = true)
    val Tag = icon("M4 4.5h7.5L20 13l-7 7-8.5-8.5zM8 8.5h.01")
    val Hills = icon("M2.5 19l6-10 4.5 7 3-4.5 5.5 7.5z")
    val Plus = icon("M12 5v14M5 12h14")
    val Save = icon("M12 3.5v12M7 11l5 5 5-5M5 20h14")
    val Cloud = icon("M7 18.5a4.3 4.3 0 0 1-.6-8.6 5.8 5.8 0 0 1 11.2 1.2 3.8 3.8 0 0 1-.3 7.4z")
    val File = icon("M6 3h8l4 4v14H6zM14 3v4h4")
    val Back = icon("M15 5l-7 7 7 7")
    val More = icon("M5 12h.01M12 12h.01M19 12h.01")
    val List = icon("M4 6h16M4 12h16M4 18h10")
    val Playlist = icon("M4 6h12M4 11h9M4 16h6M16.5 17.5V8l4 1.5M16.5 17.5a2.2 2.2 0 1 1-2.2-2.2h2.2z")
    val Copy = icon("M8 5H6.5A1.5 1.5 0 0 0 5 6.5v13A1.5 1.5 0 0 0 6.5 21h11a1.5 1.5 0 0 0 1.5-1.5v-13A1.5 1.5 0 0 0 17.5 5H16M9 3h6v4H9z")
    val Forward = icon("M9 5l7 7-7 7")
    val Down = icon("M5 9l7 7 7-7")
    val Minus = icon("M5 12h14")
    val Close = icon("M6 6l12 12M18 6L6 18")
    val Check = icon("M5 12.5l4.5 4.5L19 7.5")
    val Camera = icon("M4 8h3.5L9 5.5h6L16.5 8H20a1.5 1.5 0 0 1 1.5 1.5v8A1.5 1.5 0 0 1 20 19H4a1.5 1.5 0 0 1-1.5-1.5v-8A1.5 1.5 0 0 1 4 8zM12 10a3.2 3.2 0 1 0 0 6.4A3.2 3.2 0 0 0 12 10z")
    val Share = icon("M12 15V3.5M7.5 8L12 3.5 16.5 8M5 12v7.5h14V12")
    val Trash = icon("M5 7h14M9.5 7V4.5h5V7M7 7l1 13h8l1-13")
    val Note = icon("M9 18V5l10-2v13M9 18a2.5 2.5 0 1 1-2.5-2.5H9zM19 16a2.5 2.5 0 1 1-2.5-2.5H19z")
    val Distance = icon("M12 21.5s-6.5-6-6.5-11.3a6.5 6.5 0 0 1 13 0c0 5.3-6.5 11.3-6.5 11.3zM12 7.9a2.3 2.3 0 1 0 0 4.6 2.3 2.3 0 0 0 0-4.6z")
    val Time = icon("M12 5.5a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM12 9.5v4l2.5 2M9.5 2.5h5")
    val Pace = icon("M5 19a9 9 0 1 1 14 0M12 13.5l4-4.5M12 12a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z")
    val Flame = icon("M12 3c.5 3.5 5.5 5.5 5.5 11a5.5 5.5 0 0 1-11 0c0-2 1-3.5 2-4.5.3 1.5 1 2.3 2 2.5C10.5 9 10.5 6 12 3z")
    val Voice = icon("M4 10v4M8 7v10M12 4v16M16 8v8M20 10.5v3")
    val Shoe = icon("M3 17.5h18v-2.5l-6-2.5-3.5-5.5L8 8.5 3 7z")
    val Bolt = icon("M13 2.5L5 13.5h6L10 21.5 19 10h-6z", filled = true)
    val Snow = icon("M12 3v18M4.2 7.5l15.6 9M19.8 7.5l-15.6 9")
    val Moon = icon("M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z")
    val Rain = icon("M7 14.5a4 4 0 0 1 .3-8A5.5 5.5 0 0 1 17.8 8a3.3 3.3 0 0 1-.3 6.5zM8.5 17.5l-1 3M12.5 17.5l-1 3M16.5 17.5l-1 3")
    val Pencil = icon("M4 20l1-4.5L16 4.5l3.5 3.5L8.5 19z")
    val Bell = icon("M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15zM10 21h4")
    val Undo = icon("M8 5L4 9l4 4M4 9h9.5a5.5 5.5 0 0 1 0 11H9")
    val Glass = icon("M6 4h12l-1.5 16h-9zM6.7 11h10.6")
    val Mug = icon("M5 5h11v11a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4zM16 8h2a2.5 2.5 0 0 1 0 6h-2")
    val Bottle = icon("M10 3h4v3l2 3v10a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V9l2-3zM8 13h8")
    val Turn = icon("M12 6.5c5 0 9 1.9 9 4.7 0 2.4-3 4.3-7 4.7M12 6.5c-5 0-9 1.9-9 4.7 0 1.9 1.8 3.4 4.5 4.2M16.5 13l-3 3 3 3")
    val Flip = icon("M4 11a8 8 0 0 1 14-4.5M20 13a8 8 0 0 1-14 4.5M18.5 2.5v4.5H14M5.5 21.5V17H10")
    val Medal = icon("M8.5 3l3.5 6 3.5-6M12 9a6 6 0 1 0 0 12 6 6 0 0 0 0-12zM12 13v4")
    val Person = icon("M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5c.8-4 3.8-5.5 7.5-5.5s6.7 1.5 7.5 5.5")
    val Full = icon("M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5")
    val NotFull = icon("M9 4v5H4M20 9h-5V4M15 20v-5h5M4 15h5v5")
    val Mic = icon("M12 3a3 3 0 0 0-3 3v5.5a3 3 0 0 0 6 0V6a3 3 0 0 0-3-3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3.2M8.5 21.2h7")
    // Keys of the run look nothing like the music keys, so the two are not mixed up.
    val Runner = icon("M14.5 4.2a1 1 0 1 0 .01 0zM4 17l5 1 .8-1.6M15 21v-4l-4-3 1-6M7 12V9l5-1 3 3 3 1")
    val Hand = icon(
        "M8 13V5.5a1.5 1.5 0 0 1 3 0V12M11 5.5v-2a1.5 1.5 0 0 1 3 0V12M14 5.5a1.5 1.5 0 0 1 3 0V12M17 7.5a1.5 1.5 0 0 1 3 0V16a6 6 0 0 1-6 6h-2" +
            "a6 6 0 0 1-5-2.7C6.6 18.8 5.4 16.9 3.5 13.5a1.5 1.5 0 0 1 .5-2a1.9 1.9 0 0 1 2.3 .3L8 13.5",
    )
    val Target = icon("M12 6a6 6 0 1 0 0 12 6 6 0 0 0 0-12zM12 2.5V6M12 18v3.5M2.5 12H6M18 12h3.5")
    val Map = icon("M3.5 6l5.5-2.5 6 2.5 5.5-2.5v14.5l-5.5 2.5-6-2.5-5.5 2.5zM9 3.5v14.5M15 6v14.5")
    val Flag = icon(FLAG)
    val Menu = icon(
        "M4 6a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM13 6a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2z" +
            "M4 15a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2zM13 15a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2z",
        filled = true,
    )
    val Lock = icon("M6 11h12v9H6zM8.5 11V7.5a3.5 3.5 0 0 1 7 0V11")
    val Shirt = icon("M9 4L3.5 7l2 4.5L8 10.5V20h8v-9.5l2.5 1 2-4.5L15 4a3 3 0 0 1-6 0z")
    val House = icon("M4 11l8-7 8 7v9h-5.5v-5.5h-5V20H4z")
    val Calendar = icon("M5 6h14v14H5zM5 10.5h14M9 3.5v4M15 3.5v4")
    val Headset = icon("M4 15.5V12a8 8 0 0 1 16 0v3.5M4 14h3.5v6.5H6a2 2 0 0 1-2-2zM20 14h-3.5v6.5H18a2 2 0 0 0 2-2z")
    val Mixer = icon("M6 4v5M6 14v6M12 4v9M12 18v2M18 4v2M18 11v9M4 11.5h4M10 15.5h4M16 8.5h4")
    val Sliders = icon("M4 7.5h9M17 7.5h3M15 5.5v4M4 16.5h3M11 16.5h9M9 14.5v4")
    val Info = icon("M12 3.5a8.5 8.5 0 1 0 0 17 8.5 8.5 0 0 0 0-17zM12 11v5M12 8h.01")
    val Disc = icon("M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 9.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4z")
    val Ticket = icon("M3.5 6h17v4a2 2 0 0 0 0 4v4h-17v-4a2 2 0 0 0 0-4zM14.5 8.8v.2M14.5 12v.2M14.5 15.2v.2")
    val Can = icon("M7 6l1.5-2.5h7L17 6v12l-1.5 2.5h-7L7 18zM7 6h10M12.8 9.5l-2.3 3h3l-2.3 3")
    val Banana = icon("M6.5 3.5C6 11 11 16.5 20 16.5c-2 3.5-6.5 4.7-10.5 2.5C5 16.5 3 10 6.5 3.500z")
    val Bar = icon("M3 14L14 3l7 7L10 21zM7 10l7 7M11 6l7 7")
    val Bowl = icon("M3 11.5h18a9 8.5 0 0 1-18 0zM9 8.500c-1.2-1.5 1.2-2.5 0-4.500M14.5 8.500c-1.2-1.5 1.2-2.5 0-4.5")
    val Egg = icon("M11.5 4c3 0 4 2.5 6 4s3.8 3.5 2.8 6.5-4 2.5-6.3 4-5 2-7.5 0-4-4-3.5-7.5 4.5-7 8.5-7zM11.5 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z")
    val Sock = icon("M9 3h7.500v9.500l-6 7.300a3.4 3.4 0 0 1-5.3-4.300L9 11.500zM9 7h7.5")
    val Cap = icon("M3 16a8 8 0 0 1 14.5-4.600M3 16h12c1.8-1.6 4.6-1.9 6.5-.8v2H3z")
    val Wind = icon("M3 9h11a3 3 0 1 0-3-3M3 13.5h15a3 3 0 1 1-3 3M3 18h7")
}

internal const val FLAG = "M5.5 21.5V3.5M5.5 4.5H19l-3 4.5 3 4.5H5.5"
private const val HEART = "M12 20S4 15 4 9.2A4.2 4.2 0 0 1 12 7a4.2 4.2 0 0 1 8 2.2C20 15 12 20 12 20z"

private fun icon(path: String, filled: Boolean = false, stroked: Boolean = !filled): ImageVector {
    val white = SolidColor(Color.White)
    return ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = if (filled) white else null,
            stroke = if (stroked) white else null,
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
        .build()
}
