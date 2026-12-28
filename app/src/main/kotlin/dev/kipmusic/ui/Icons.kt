package dev.kipmusic.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Yollar `design/prototip/` sayfalarındaki SVG'lerden alındı. */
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
    val Plus = icon("M12 5v14M5 12h14")
    val File = icon("M6 3h8l4 4v14H6zM14 3v4h4")
    val Back = icon("M15 5l-7 7 7 7")
    val More = icon("M5 12h.01M12 12h.01M19 12h.01")
    val List = icon("M4 6h16M4 12h16M4 18h10")
}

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
