package dev.kipmusic.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** The three ways to the next record. A road is [times] as long as the usual run and has room for so many [tasks]. */
public enum class RoadKind(public val times: Double, public val tasks: Int) { Single(1.0, 1), Ep(2.2, 2), Album(3.6, 3) }

/** What is done with music on the way, [songs] is how many of them it takes. */
public enum class TaskKind(public val songs: Int = 1) { WarmUp, NoStop(3), NewSound, Lift, Favorite }

public data class Task(val kind: TaskKind, val count: Int = 0, val done: Boolean = false)

public enum class TaskState { Ahead, Active, Done, Missed }

/** A song that was heard to the end during a run, and what was run meanwhile. */
public data class Heard(
    /** It was the first song of the run. */
    val first: Boolean,
    /** It had never been played in a run before. */
    val fresh: Boolean,
    val favorite: Boolean,
    val meters: Double,
    /** Without the breaks. */
    val seconds: Long,
    /** The run was paused meanwhile. */
    val paused: Boolean,
) {
    /** The time for a kilometre, or `null` for someone who hardly moved. */
    internal val perKm: Double? get() = if (seconds > 0 && meters / seconds >= SLOWEST) seconds / (meters / 1_000) else null
}

/** A way to a record. It has as many equal parts as its kind has room for tasks, and each task belongs to one of them. */
public data class Road(val kind: RoadKind, val length: Double, val tasks: List<Task>, val meters: Double = 0.0) {
    val finished: Boolean get() = meters >= length
    val percent: Int get() = floor(meters / length * 100 + 1e-9).toInt().coerceIn(0, 100)
    val done: Int get() = tasks.count { it.done }

    /** The part the runner is in. At the end it is the last one. */
    val part: Int get() = (meters / length * kind.tasks + 1e-9).toInt().coerceIn(0, kind.tasks - 1)

    /** How much of each part is run, from 0 to 1. */
    val parts: List<Float> get() = List(kind.tasks) { (meters / length * kind.tasks - it).coerceIn(0.0, 1.0).toFloat() }

    val states: List<TaskState>
        get() = tasks.mapIndexed { i, it ->
            when {
                it.done -> TaskState.Done
                finished || i < part -> TaskState.Missed
                i == part -> TaskState.Active
                else -> TaskState.Ahead
            }
        }

    /** The task of the current part, as long as it is open. */
    val active: Task? get() = tasks.getOrNull(part)?.takeIf { !it.done && !finished }

    /** What is run beyond the end is not carried over. */
    public fun run(more: Double): Road = copy(meters = (meters + more).coerceIn(0.0, length))

    public fun pause(): Road = change { if (it.kind == TaskKind.NoStop) it.copy(count = 0) else it }

    /** [pace] is the usual one. */
    public fun heard(song: Heard, pace: Pace?): Road = change {
        if (!it.kind.fits(song, pace)) it else (it.count + 1).let { count -> it.copy(count = count, done = count >= it.kind.songs) }
    }

    public fun givenUp(): Road = copy(tasks = tasks.map { Task(it.kind) }, meters = 0.0)

    /** The same road with the tasks that are possible now. Those that still are stay. */
    public fun offered(possible: Set<TaskKind>, random: Random): Road {
        val kept = tasks.map { it.kind }.filter { it in possible }
        if (kept.size == minOf(kind.tasks, possible.size)) return if (kept.size == tasks.size) this else copy(tasks = kept.map { Task(it) })
        val more = (possible - kept.toSet()).shuffled(random).take(kind.tasks - kept.size)
        return copy(tasks = inOrder(kept + more))
    }

    private fun change(to: (Task) -> Task): Road {
        val now = active ?: return this
        return copy(tasks = tasks.map { if (it === now) to(it) else it })
    }
}

/** A warm-up needs the first song of a run, which hardly ever falls into a later part. */
private fun inOrder(kinds: List<TaskKind>) = kinds.sortedBy { it != TaskKind.WarmUp }.map { Task(it) }

private fun TaskKind.fits(song: Heard, pace: Pace?): Boolean = when (this) {
    TaskKind.NoStop -> !song.paused
    TaskKind.NewSound -> song.fresh
    TaskKind.Favorite -> song.favorite
    TaskKind.WarmUp -> song.first && compared(song, pace) { own, usual -> own >= usual * 1.1 - EVEN }
    TaskKind.Lift -> !song.paused && compared(song, pace) { own, usual -> own <= usual * .95 + EVEN }
}

private fun compared(song: Heard, pace: Pace?, test: (Double, Double) -> Boolean): Boolean = song.perKm?.let { own -> pace?.let { test(own, it.perKm) } } ?: false

/** Seconds that are lost in counting. */
private const val EVEN = 1e-6

/** Metres per second. Slower than this is standing. */
private const val SLOWEST = .8

/** What can be done with the music there is. Without a known [pace] nothing is slower or faster than usual. */
public fun possibleTasks(songs: Boolean, fresh: Boolean, favorites: Boolean, pace: Boolean): Set<TaskKind> = buildSet {
    if (!songs) return@buildSet
    if (pace) add(TaskKind.WarmUp)
    add(TaskKind.NoStop)
    if (fresh) add(TaskKind.NewSound)
    if (pace) add(TaskKind.Lift)
    if (favorites) add(TaskKind.Favorite)
}

/** Days that make up what is usual. */
private const val USUAL_DAYS = 28

private fun List<RunFacts>.lately(today: LocalDate) = filter { it.counts && ChronoUnit.DAYS.between(it.day, today) in 0 until USUAL_DAYS }

/** Metres of a usual run. */
public fun usualRun(runs: List<RunFacts>, today: LocalDate): Double =
    runs.lately(today).takeIf { it.isNotEmpty() }?.let { late -> late.sumOf { it.meters } / late.size }?.coerceAtLeast(2_000.0) ?: 3_000.0

/** After a long break the pace of all runs is taken. */
public fun usualPace(runs: List<RunFacts>, today: LocalDate): Pace? = paceOf(runs.lately(today)) ?: paceOf(runs)

/** The three roads to the next target. */
public fun roadsFrom(usual: Double, possible: Set<TaskKind>, random: Random): List<Road> =
    RoadKind.entries.map { Road(it, (usual * it.times / 500).roundToInt() * 500.0, inOrder(possible.shuffled(random).take(it.tasks))) }

/** The coupons there are, all of them made up. Each lies only in the records of one kind of [road], the longer the more valuable. */
public enum class Sample(public val road: RoadKind) {
    Coffee(RoadKind.Single), SportsDrink(RoadKind.Single), Banana(RoadKind.Single), Bar(RoadKind.Single),
    Meal(RoadKind.Ep), Breakfast(RoadKind.Ep), Socks(RoadKind.Ep), Bottle(RoadKind.Ep), Cap(RoadKind.Ep),
    Shoes(RoadKind.Album), Headphones(RoadKind.Album), Shirt(RoadKind.Album), Massage(RoadKind.Album), Race(RoadKind.Album),
}

/** What the record at the end of the [road] holds: one coupon and one more for each task done. */
public fun couponsOf(road: Road, random: Random): List<Sample> = Sample.entries.filter { it.road == road.kind }.shuffled(random).take(1 + road.done)

/** What sets a record apart from others. */
public enum class Special { Longest, Fastest, LongestTime, Snow, Rain }

/** The most special thing about the runs of a record. [before] are the runs up to it. Without any, there was nothing to break. */
public fun specialOf(mine: List<RunFacts>, before: List<RunFacts>): Special? {
    val best = if (before.none { it.counts }) emptyMap() else records(before + mine)
    fun holds(record: Record) = best[record]?.let { top -> mine.any { it === top } } == true
    return when {
        holds(Record.Longest) -> Special.Longest
        holds(Record.Fastest) -> Special.Fastest
        holds(Record.LongestTime) -> Special.LongestTime
        mine.any { it.weather == "snow" } -> Special.Snow
        mine.any { it.weather == "rain" || it.weather == "storm" } -> Special.Rain
        else -> null
    }
}
