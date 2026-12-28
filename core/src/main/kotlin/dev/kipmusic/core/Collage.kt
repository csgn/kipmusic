package dev.kipmusic.core

import kotlin.math.cos

/** Outline of a shared picture in pixels. */
public enum class CollageShape(public val width: Int, public val height: Int) { Story(1080, 1920), Post(1080, 1350), Square(1080, 1080) }

/** [Even] gives every photo the same height, [Lead] gives the first one more room. */
public enum class CollageStyle { Even, Lead }

/** A part of an area, all values between 0 and 1. */
public data class Cell(val x: Float, val y: Float, val w: Float, val h: Float)

public const val COLLAGE_PHOTOS: Int = 6

/** Places of [count] photos. Together they fill the whole area. */
public fun collageCells(count: Int, style: CollageStyle): List<Cell> {
    if (count <= 0) return emptyList()
    val rows = when {
        count == 1 -> listOf(1)
        style == CollageStyle.Lead -> listOf(1) + if (count <= 4) listOf(count - 1) else listOf((count - 1) / 2, count - 1 - (count - 1) / 2)
        count == 2 -> listOf(1, 1)
        count == 3 -> listOf(1, 2)
        else -> List((count + 1) / 2) { if (count % 2 == 1 && it == 0) 1 else 2 }
    }
    val lead = if (style == CollageStyle.Lead && rows.size > 1) .6f else 1f / rows.size
    val rest = if (rows.size > 1) (1 - lead) / (rows.size - 1) else 0f
    return rows.flatMapIndexed { row, n -> List(n) { Cell(it / n.toFloat(), if (row == 0) 0f else lead + (row - 1) * rest, 1f / n, if (row == 0) lead else rest) } }
}

/** The part of a [width] x [height] photo that fills a cell with the proportions [ratio]. [panX] and [panY] move it, -1 and 1 are the edges. */
public fun cropOf(width: Int, height: Int, ratio: Float, panX: Float, panY: Float): Cell {
    val wide = width > height * ratio
    val w = if (wide) height * ratio / width else 1f
    val h = if (wide) 1f else width / ratio / height
    return Cell((1 - w) * (1 + panX.coerceIn(-1f, 1f)) / 2, (1 - h) * (1 + panY.coerceIn(-1f, 1f)) / 2, w, h)
}

/** The line of a run fitted into a unit square, north up. Empty when there is no line to draw. */
public fun routeLine(points: List<Pair<Double, Double>>): List<Pair<Float, Float>> {
    if (points.size < 2) return emptyList()
    val narrow = cos(Math.toRadians(points[0].first))
    val xs = points.map { it.second * narrow }
    val ys = points.map { -it.first }
    val left = xs.min()
    val top = ys.min()
    val wide = xs.max() - left
    val tall = ys.max() - top
    val most = maxOf(wide, tall)
    // About ten metres. Less is only the noise of standing still.
    if (most < 1e-4) return emptyList()
    return xs.indices.map { ((xs[it] - left + (most - wide) / 2) / most).toFloat() to ((ys[it] - top + (most - tall) / 2) / most).toFloat() }
}
