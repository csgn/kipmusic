package dev.kipmusic.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation

private const val WHITE = -1
internal const val TRAIL_LINE = 0xFF2F5BEA.toInt()

private fun fill(ink: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }

/** The finish: a pin with a flag in it. Its tip is the middle of the lower edge. */
internal fun flagPin(density: Float): Bitmap = createBitmap((46 * density).toInt(), (58 * density).toInt()).also { bitmap ->
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    fun drop(edge: Float) = Path().apply {
        addCircle(23f, 23f, 22f - edge, Path.Direction.CW)
        op(Path().apply { moveTo(6f + edge, 36f - edge); lineTo(23f, 57f - edge * 1.6f); lineTo(40f - edge, 36f - edge); close() }, Path.Op.UNION)
    }
    canvas.drawPath(drop(0f), fill(WHITE))
    canvas.drawPath(drop(3f), fill(TrailEnd.toArgb()))
    val flag = fill(WHITE)
    canvas.withTranslation(11.5f, 10.5f) {
        drawPath(PathParser.createPathFromPathData("M5.5 4.5H19l-3 4.5 3 4.5H5.5z"), flag)
        drawPath(PathParser.createPathFromPathData(FLAG), Paint(flag).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
    }
}

/** A checkpoint with its [number]. */
internal fun numberPin(number: String, density: Float): Bitmap = createBitmap((32 * density).toInt(), (32 * density).toInt()).also { bitmap ->
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    canvas.drawCircle(16f, 16f, 16f, fill(WHITE))
    canvas.drawCircle(16f, 16f, 13f, fill(TRAIL_LINE))
    val ink = fill(WHITE).apply { textSize = if (number.length > 2) 12f else 16f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    canvas.drawText(number, 16f, 16f - (ink.ascent() + ink.descent()) / 2, ink)
}

/** The point under a finger, the nearest one within [reach]. The points before [from] cannot be taken. */
internal fun grabbed(points: List<Pair<Float, Float>>, x: Float, y: Float, reach: Float, from: Int = 1): Int? {
    fun far(i: Int) = kotlin.math.hypot(points[i].first - x, points[i].second - y)
    return (from..points.lastIndex).minByOrNull(::far)?.takeIf { far(it) <= reach }
}
