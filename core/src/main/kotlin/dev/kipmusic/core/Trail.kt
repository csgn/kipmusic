package dev.kipmusic.core

import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_M = 6_371_000.0

/** Most points a runner touches for one route. */
public const val TRAIL_POINTS: Int = 200

/** How a run comes back: not at all, the same way, or a round by the way the streets lead home. */
public enum class Return { None, Same, Round }

/** A stop of a route as the runner meets it, [meters] after the start. */
public data class Checkpoint(val number: Int, val at: Pair<Double, Double>, val meters: Double, val note: String = "", val finish: Boolean = false)

/** The phone is never exact. A start this near to the runner stays where it is. */
private const val SAME_M = 30.0

/** A route farther away than this belongs to another place. */
private const val AWAY_M = 20_000.0

/**
 * A route for a run. [stops] were touched on the map, the run starts at the first one. [ways] lead from each stop to the next one,
 * and in a round from the last one to the first: along the streets, straight when a way has only its two ends, or empty while the
 * streets are not known yet. [notes] tell what the runner wants to do at a stop.
 */
public data class Trail(
    val stops: List<Pair<Double, Double>> = emptyList(), val ways: List<List<Pair<Double, Double>>> = emptyList(),
    val home: Return = Return.None, val notes: Map<Int, String> = emptyMap(),
) {
    private val legs = legsOf(stops, home)

    /** From the first stop to the last one. */
    private val out = joined(ways.take((stops.size - 1).coerceAtLeast(0)))

    /** Everything the run passes, in order. */
    val line: List<Pair<Double, Double>> = when {
        stops.size < 2 -> stops
        home == Return.Same -> out + out.asReversed().drop(1)
        else -> joined(ways)
    }
    val meters: Double = trailMeters(line)

    /** The first two stops whose streets are not known yet. */
    val waiting: Pair<Pair<Double, Double>, Pair<Double, Double>>? = legs.getOrNull(ways.indexOfFirst { it.isEmpty() })

    /** Some way is a straight line because no street was found. */
    val straight: Boolean = ways.any { it.size == 2 }

    /** Every stop after the start. The run finishes at the last one, or at the start when it comes back. */
    val checkpoints: List<Checkpoint> = if (stops.size < 2) emptyList() else buildList {
        for (i in 1..stops.lastIndex) {
            add(Checkpoint(i, stops[i], trailMeters(joined(ways.take(i))), noteOf(i), home == Return.None && i == stops.lastIndex))
        }
        if (home != Return.None) add(Checkpoint(stops.size, stops[0], meters, "", true))
    }

    private fun joined(ways: List<List<Pair<Double, Double>>>): List<Pair<Double, Double>> = buildList {
        for ((i, way) in ways.withIndex()) for (point in way.ifEmpty { legs[i].toList() }) if (lastOrNull() != point) add(point)
    }

    /** The ways that are still walked stay as they are. */
    private fun with(stops: List<Pair<Double, Double>> = this.stops, home: Return = this.home, notes: Map<Int, String> = this.notes): Trail {
        val known = legs.zip(ways).toMap()
        return Trail(stops, legsOf(stops, home).map { known[it].orEmpty() }, home, notes)
    }

    public operator fun plus(stop: Pair<Double, Double>): Trail = if (stops.size >= TRAIL_POINTS) this else with(stops + stop)

    /** Without the last stop. */
    public fun back(): Trail = if (stops.isEmpty()) this else without(stops.lastIndex)

    public fun without(index: Int): Trail = if (index !in stops.indices) this else with(
        stops.filterIndexed { i, _ -> i != index }, notes = notes.filterKeys { it != index }.mapKeys { (i, _) -> if (i > index) i - 1 else i },
    )

    public fun moved(index: Int, to: Pair<Double, Double>): Trail =
        if (index !in stops.indices) this else with(stops.mapIndexed { i, old -> if (i == index) to else old })

    public fun by(home: Return): Trail = with(home = home)

    public fun noteOf(index: Int): String = notes[index].orEmpty()

    public fun noted(index: Int, note: String): Trail = when {
        index !in stops.indices -> this
        note.isBlank() -> copy(notes = notes - index)
        else -> copy(notes = notes + (index to note.trim()))
    }

    /** The same route from where the runner is. */
    public fun from(here: Pair<Double, Double>): Trail {
        val away = stops.firstOrNull()?.let { trailMeters(listOf(it, here)) }
        return when {
            away == null || away > AWAY_M -> Trail(listOf(here), home = home)
            away > SAME_M -> moved(0, here)
            else -> this
        }
    }

    /** The answer for two waiting stops, `null` when no street joins them. */
    public fun led(ends: Pair<Pair<Double, Double>, Pair<Double, Double>>, streets: List<Pair<Double, Double>>?): Trail {
        val way = when {
            streets == null || streets.size < 2 -> ends.toList()
            // One straight street gets a point in its middle, two points alone mean that there is none.
            streets.size == 2 -> streets.let { (a, b) -> listOf(a, (a.first + b.first) / 2 to (a.second + b.second) / 2, b) }
            else -> streets
        }
        return copy(ways = ways.mapIndexed { i, old -> if (old.isEmpty() && legs[i] == ends) way else old })
    }

    /** Asks once more for the straight lines. */
    public fun again(): Trail = copy(ways = ways.map { if (it.size == 2) emptyList() else it })

    /** The stops, then every way after a bar. The way home and the notes follow only when there are some. */
    public fun text(): String {
        val drawn = (listOf(stops) + ways).joinToString("|", transform = ::trailText)
        if (home == Return.None && notes.isEmpty()) return drawn
        return "$drawn#$home#" + notes.entries.joinToString(";") { (i, note) -> "$i=${URLEncoder.encode(note, "UTF-8")}" }
    }

    public companion object {
        private fun legsOf(stops: List<Pair<Double, Double>>, home: Return) =
            stops.zipWithNext() + if (home == Return.Round && stops.size > 1) listOf(stops.last() to stops.first()) else emptyList()

        /** Empty when the text is not a route. */
        public fun of(text: String): Trail {
            val (drawn, back, said) = (text.split('#') + listOf("", "")).take(3)
            val home = Return.entries.find { it.name == back } ?: if (back.isEmpty()) Return.None else return Trail()
            val parts = drawn.split('|')
            val lists = parts.map(::trailOf)
            // A part that is not empty but cannot be read is broken.
            if (parts.indices.any { parts[it].isNotEmpty() && lists[it].isEmpty() }) return Trail()
            val stops = lists[0].take(TRAIL_POINTS)
            val ways = if (lists.size == 1) legsOf(stops, home).map { it.toList() } else lists.drop(1)
            if (ways.size != legsOf(stops, home).size || ways.any { it.size == 1 }) return Trail()
            val notes = said.split(';').mapNotNull { one ->
                val index = one.substringBefore('=', "").toIntOrNull()?.takeIf { it in stops.indices } ?: return@mapNotNull null
                runCatching { index to URLDecoder.decode(one.substringAfter('='), "UTF-8") }.getOrNull()
            }
            return Trail(stops, ways, home, notes.toMap())
        }
    }
}

/** A checkpoint counts as reached this long before it. */
private const val REACH_M = 25.0

/** Whoever leaves the route by a metre may be this part of a metre farther along it. A crossing far ahead is not taken for the place of the runner. */
private const val AHEAD_COST = .05

/** Follows a runner along a [trail]. [along] is how much of it lies behind. */
public class TrailGuide(trail: Trail, private var along: Double = 0.0) {
    private val line = trail.line
    private val ends = line.zipWithNext { a, b -> metersBetween(a.first, a.second, b.first, b.second) }.runningFold(0.0, Double::plus)
    private val checkpoints = trail.checkpoints
    private var done = checkpoints.indexOfLast { it.meters <= along } + 1

    /** The last checkpoint the runner came to. */
    public var reached: Checkpoint? = null
        private set
    public val next: Checkpoint? get() = checkpoints.getOrNull(done)

    /** Metres to [next]. */
    public val left: Double get() = next?.let { (it.meters - along).coerceAtLeast(0.0) } ?: 0.0

    public fun fix(lat: Double, lon: Double) {
        if (next == null) return
        // Nobody is sent back behind a checkpoint. That also tells the way back from the way there.
        val floor = checkpoints.getOrNull(done - 1)?.meters ?: 0.0
        var best = Double.MAX_VALUE
        var place = along
        for (i in 0 until line.size - 1) {
            if (ends[i + 1] <= floor + .01) continue
            val (part, off) = nearest(line[i], line[i + 1], lat, lon)
            val at = ends[i] + part * (ends[i + 1] - ends[i])
            val cost = off + AHEAD_COST * abs(at - along)
            if (cost < best) { best = cost; place = at }
        }
        along = place
        while (done < checkpoints.size && checkpoints[done].meters - along <= REACH_M) {
            val one = checkpoints[done++]
            // One that was passed by a shortcut was not reached.
            if (metersBetween(one.at.first, one.at.second, lat, lon) <= 2 * REACH_M) reached = one
            along = maxOf(along, one.meters)
        }
    }
}

/** The part of the line from [a] to [b] that lies before its point nearest to the place, and how far away that point is. */
private fun nearest(a: Pair<Double, Double>, b: Pair<Double, Double>, lat: Double, lon: Double): Pair<Double, Double> {
    // Over a few kilometres the earth is flat.
    val wide = cos(Math.toRadians(lat))
    val x = (b.second - a.second) * wide
    val y = b.first - a.first
    val long = x * x + y * y
    val part = if (long == 0.0) 0.0 else (((lon - a.second) * wide * x + (lat - a.first) * y) / long).coerceIn(0.0, 1.0)
    return part to metersBetween(a.first + part * (b.first - a.first), a.second + part * (b.second - a.second), lat, lon)
}

/** The way from one place to another in a straight line. */
public fun metersBetween(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Double {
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

/** The length of a drawn route is the goal. Another goal leaves the route drawn but unused. */
public fun Goal.follows(line: List<Pair<Double, Double>>): Boolean =
    type == GoalType.Distance && line.size > 1 && abs((value ?: 0.0) - trailMeters(line)) < .01
