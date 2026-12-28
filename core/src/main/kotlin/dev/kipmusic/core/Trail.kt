package dev.kipmusic.core

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_M = 6_371_000.0

/** Most points a drawn route has. */
public const val TRAIL_POINTS: Int = 200

internal fun metersBetween(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
    val dLat = Math.toRadians(bLat - aLat)
    val dLon = Math.toRadians(bLon - aLon)
    val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(aLat)) * cos(Math.toRadians(bLat)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_M * asin(sqrt(h))
}

/** Length of a drawn route: latitude and longitude of its points, joined by straight lines. */
public fun trailMeters(points: List<Pair<Double, Double>>): Double =
    points.zipWithNext { a, b -> metersBetween(a.first, a.second, b.first, b.second) }.sum()

/** `41.01235,29.50000;...`, about one metre exact. */
public fun trailText(points: List<Pair<Double, Double>>): String =
    points.joinToString(";") { "%.5f,%.5f".format(Locale.ROOT, it.first, it.second) }

/** Empty when the text is not a route. */
public fun trailOf(text: String): List<Pair<Double, Double>> {
    if (text.isEmpty()) return emptyList()
    val all = text.split(';').map { point ->
        val parts = point.split(',').map { it.toDoubleOrNull() ?: return emptyList() }
        if (parts.size != 2 || parts[0] !in -90.0..90.0 || parts[1] !in -180.0..180.0) return emptyList()
        parts[0] to parts[1]
    }
    return all.take(TRAIL_POINTS)
}
