package dev.kipmusic.core

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_M = 6_371_000.0

/** Most points a runner touches for one route. */
public const val TRAIL_POINTS: Int = 200

/**
 * A route for a run. [stops] were touched on the map. [ways] lead from each stop to the next one:
 * along the streets, straight when it has only its two ends, or empty while the streets are not known yet.
 */
public data class Trail(val stops: List<Pair<Double, Double>> = emptyList(), val ways: List<List<Pair<Double, Double>>> = emptyList()) {
    /** Everything the run passes, in order. */
    val line: List<Pair<Double, Double>> = if (stops.size < 2) stops else buildList {
        for ((i, way) in ways.withIndex()) for (point in way.ifEmpty { listOf(stops[i], stops[i + 1]) }) if (lastOrNull() != point) add(point)
    }
    val meters: Double = trailMeters(line)

    /** The first two stops whose streets are not known yet. */
    val waiting: Pair<Pair<Double, Double>, Pair<Double, Double>>? = ways.indexOfFirst { it.isEmpty() }.takeIf { it >= 0 }?.let { stops[it] to stops[it + 1] }

    /** Some way is a straight line because no street was found. */
    val straight: Boolean = ways.any { it.size == 2 }

    public operator fun plus(stop: Pair<Double, Double>): Trail =
        if (stops.size >= TRAIL_POINTS) this else Trail(stops + stop, if (stops.isEmpty()) ways else ways.plusElement(emptyList()))

    /** Without the last stop. */
    public fun back(): Trail = Trail(stops.dropLast(1), ways.dropLast(1))

    /** The answer for two waiting stops, `null` when no street joins them. */
    public fun led(ends: Pair<Pair<Double, Double>, Pair<Double, Double>>, streets: List<Pair<Double, Double>>?): Trail {
        val way = when {
            streets == null || streets.size < 2 -> ends.toList()
            // One straight street gets a point in its middle, two points alone mean that there is none.
            streets.size == 2 -> streets.let { (a, b) -> listOf(a, (a.first + b.first) / 2 to (a.second + b.second) / 2, b) }
            else -> streets
        }
        return copy(ways = ways.mapIndexed { i, old -> if (old.isEmpty() && stops[i] to stops[i + 1] == ends) way else old })
    }

    /** Asks once more for the straight lines. */
    public fun again(): Trail = copy(ways = ways.map { if (it.size == 2) emptyList() else it })

    /** The stops, then every way after a bar. */
    public fun text(): String = (listOf(stops) + ways).joinToString("|", transform = ::trailText)

    public companion object {
        /** Empty when the text is not a route. */
        public fun of(text: String): Trail {
            val parts = text.split('|')
            val lists = parts.map(::trailOf)
            // A part that is not empty but cannot be read is broken.
            if (parts.indices.any { parts[it].isNotEmpty() && lists[it].isEmpty() }) return Trail()
            val stops = lists[0].take(TRAIL_POINTS)
            val ways = if (lists.size == 1) stops.zipWithNext { a, b -> listOf(a, b) } else lists.drop(1)
            return if (ways.size == (stops.size - 1).coerceAtLeast(0) && ways.none { it.size == 1 }) Trail(stops, ways) else Trail()
        }
    }
}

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
    return text.split(';').map { point ->
        val parts = point.split(',').map { it.toDoubleOrNull() ?: return emptyList() }
        if (parts.size != 2 || parts[0] !in -90.0..90.0 || parts[1] !in -180.0..180.0) return emptyList()
        parts[0] to parts[1]
    }
}
