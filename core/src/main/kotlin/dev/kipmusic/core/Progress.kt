package dev.kipmusic.core

import java.time.LocalDate

/** How far back the progress looks, in finished weeks or months. */
public enum class Reach(public val steps: Int, public val months: Boolean = false) {
    Weeks4(4), Weeks12(12), Year(12, true);

    /** So many at the beginning are compared with so many at the end. */
    public val part: Int get() = maxOf(2, steps / 3)
}

/** The distance and time a pace is made of. */
public data class Pace(val meters: Double, val seconds: Long) {
    val perKm: Double get() = seconds / (meters / 1000)
}

/** The runs of one week or month. An [open] one is not over yet. */
public data class Hill(val start: LocalDate, val runs: List<RunFacts>, val open: Boolean) {
    val meters: Double get() = runs.sumOf { it.meters }
    val pace: Pace? get() = paceOf(runs)
}

public data class Progress(val reach: Reach, val hills: List<Hill>) {
    private val runs get() = hills.flatMap { it.runs }
    val meters: Double get() = hills.sumOf { it.meters }
    val count: Int get() = runs.size
    val longest: Double get() = runs.maxOfOrNull { it.meters } ?: 0.0

    private val first get() = hills.filter { !it.open }.take(reach.part)
    private val last get() = hills.filter { !it.open }.takeLast(reach.part)

    /** Metres a week or month at the end are more than those at the beginning, or `null` if nothing was run then. */
    val more: Double? get() = first.sumOf { it.meters }.takeIf { it > 0 }?.let { (last.sumOf { hill -> hill.meters } - it) / reach.part }

    /** The pace at the beginning and at the end. */
    val paces: Pair<Pace, Pace>?
        get() {
            val before = paceOf(first.flatMap { it.runs }) ?: return null
            return paceOf(last.flatMap { it.runs })?.let { before to it }
        }
}

internal fun paceOf(runs: List<RunFacts>): Pace? =
    runs.filter { it.meters >= PACE_M && it.activeSec > 0 }.takeIf { it.isNotEmpty() }?.let { long -> Pace(long.sumOf { it.meters }, long.sumOf { it.activeSec }) }

public fun progressOf(all: List<RunFacts>, today: LocalDate, reach: Reach, mondayFirst: Boolean = true): Progress {
    fun start(day: LocalDate) = if (reach.months) day.withDayOfMonth(1) else weekStart(day, mondayFirst)
    val by = all.filter { it.counts }.groupBy { start(it.day) }
    val now = start(today)
    return Progress(reach, (reach.steps downTo 0).map { ago ->
        val at = if (reach.months) now.minusMonths(ago.toLong()) else now.minusWeeks(ago.toLong())
        Hill(at, by[at].orEmpty(), ago == 0)
    })
}

/** A smooth line over the [heights], one step apart. Between two of them it is never higher or lower than both. */
public class Ridge(private val heights: List<Double>) {
    private val slopes = heights.indices.map { i ->
        if (i == 0 || i == heights.lastIndex) return@map 0.0
        val (up, on) = heights[i] - heights[i - 1] to heights[i + 1] - heights[i]
        if (up * on <= 0) 0.0 else 2 * up * on / (up + on)
    }

    public fun at(x: Double): Double {
        val i = x.toInt().coerceIn(0, maxOf(0, heights.lastIndex - 1))
        val t = (x - i).coerceIn(0.0, 1.0)
        val (a, b) = heights[i] to heights.getOrElse(i + 1) { heights[i] }
        val (up, on) = slopes[i] to slopes.getOrElse(i + 1) { 0.0 }
        val (t2, t3) = t * t to t * t * t
        return a * (2 * t3 - 3 * t2 + 1) + up * (t3 - 2 * t2 + t) + b * (3 * t2 - 2 * t3) + on * (t3 - t2)
    }
}
