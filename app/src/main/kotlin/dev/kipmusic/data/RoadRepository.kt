package dev.kipmusic.data

import dev.kipmusic.core.Pace
import dev.kipmusic.core.Road
import dev.kipmusic.core.Task
import dev.kipmusic.core.TaskKind
import dev.kipmusic.core.couponsOf
import dev.kipmusic.core.possibleTasks
import dev.kipmusic.core.roadsFrom
import dev.kipmusic.core.usualPace
import dev.kipmusic.core.usualRun
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.random.Random

/** A road with all that belongs to it. [runs] are the ids of the runs on it. */
data class Walked(val entry: RoadEntry, val road: Road, val runs: List<Long>, val coupons: List<Coupon>) {
    val id: Long get() = entry.id
    val taken: Boolean get() = entry.chosenUtc != null
    val finished: Boolean get() = entry.finishedUtc != null
    val opened: Boolean get() = entry.openedUtc != null
}

/** [ahead] are the three roads to the next target, [past] the finished ones, newest first. */
data class Roads(val ahead: List<Walked> = emptyList(), val past: List<Walked> = emptyList(), val since: Long = Long.MAX_VALUE) {
    val taken: Walked? get() = ahead.find { it.taken }

    /** A record nobody has opened yet. */
    val waiting: Walked? get() = past.find { !it.opened }

    /** What the opened records held. New ones are on top, used ones below. */
    val coupons: List<Coupon> get() = past.filter { it.opened }.flatMap { it.coupons }.sortedWith(compareBy({ it.usedUtc != null }, { -it.wonUtc }, { it.id }))
}

internal fun List<Task>.entries(road: Long) = mapIndexed { i, it -> RoadTask(road, i, it.kind, it.count, it.done) }

/** The way from record to record. */
class RoadRepository(
    private val dao: RoadDao, private val runs: RunDao, private val songs: SongDao,
    private val today: () -> LocalDate = LocalDate::now, private val utc: () -> Long = ::utcNow, private val random: Random = Random,
) {
    private val changing = Mutex()

    val all: Flow<Roads> = combine(dao.all(), dao.tasks(), dao.runs(), dao.coupons()) { entries, tasks, on, coupons ->
        val tasksOf = tasks.groupBy { it.roadId }
        val runsOf = on.groupBy { it.roadId }
        val couponsOf = coupons.groupBy { it.roadId }
        val walked = entries.map { entry ->
            val mine = runsOf[entry.id].orEmpty()
            val meters = if (entry.finishedUtc != null) entry.length else mine.sumOf { it.meters }.coerceAtMost(entry.length)
            Walked(entry, Road(entry.kind, entry.length, tasksOf[entry.id].orEmpty().map { Task(it.kind, it.count, it.done) }, meters), mine.map { it.runId }, couponsOf[entry.id].orEmpty())
        }
        val target = entries.maxOfOrNull { it.target }
        Roads(walked.filter { it.entry.target == target && !it.finished }, walked.filter { it.finished }.sortedByDescending { it.entry.target }, entries.minOfOrNull { it.offeredUtc } ?: Long.MAX_VALUE)
    }

    private suspend fun facts() = runs.finished().first().map { it.facts }
    suspend fun pace(): Pace? = usualPace(facts(), today())

    private suspend fun possible(): Set<TaskKind> {
        val mine = songs.all().first().filter { it.source != SOURCE_PODCAST && !it.missing }
        val known = runs.knownSongs().toSet()
        return possibleTasks(mine.isNotEmpty(), mine.any { it.id !in known }, mine.any { it.favorite }, pace() != null)
    }

    private suspend fun next() = roadsFrom(usualRun(facts(), today()), possible(), random)

    /** Makes the first three roads. Those nobody has taken yet get the tasks that have become possible meanwhile. */
    suspend fun offer() = changing.withLock {
        val now = all.first()
        if (now.ahead.isEmpty()) return@withLock dao.offer(next(), 1, utc())
        if (now.taken != null) return@withLock
        val possible = possible()
        for (one in now.ahead) {
            val road = one.road.offered(possible, random)
            if (road != one.road) dao.setTasks(one.id, road.tasks.entries(one.id))
        }
    }

    suspend fun choose(id: Long) = changing.withLock {
        val now = all.first()
        val one = now.ahead.find { it.id == id }
        if (one != null && now.taken == null) dao.update(one.entry.copy(chosenUtc = utc()))
    }

    suspend fun giveUp(id: Long) = changing.withLock {
        val one = all.first().ahead.find { it.id == id } ?: return@withLock
        dao.giveUp(one.entry, one.road.givenUp().tasks.entries(id))
    }

    suspend fun ranOn(id: Long, run: Long): Double = dao.metersOf(id, run) ?: 0.0

    /** Keeps how far the [road] has come and that [meters] of it were run in this [run]. */
    suspend fun save(id: Long, run: Long, road: Road, meters: Double) = changing.withLock {
        val entry = dao.byId(id)
        if (entry?.chosenUtc == null || entry.finishedUtc != null) return@withLock
        dao.put(road.tasks.entries(id))
        if (meters > 0) dao.put(RoadRun(id, run, meters))
    }

    /** Decides what the record holds, long before it is opened. */
    suspend fun finish(id: Long, road: Road) = changing.withLock {
        val entry = dao.byId(id)?.takeIf { it.finishedUtc == null } ?: return@withLock
        val now = utc()
        dao.finish(entry, couponsOf(road, random).map { Coupon(roadId = id, sample = it, wonUtc = now) }, next(), now)
    }

    suspend fun open(id: Long) { dao.byId(id)?.let { if (it.openedUtc == null) dao.update(it.copy(openedUtc = utc())) } }
    suspend fun use(coupon: Long, on: Boolean) = dao.setUsed(coupon, if (on) utc() else null)
}

/** The runs from before the first road: the first one, the longest and those with [photos], newest first. */
fun beginning(runs: List<Run>, photos: Set<Long>, before: Long): List<Run> {
    val old = runs.filter { it.counts && it.startUtc < before }
    val marks = setOf(old.minByOrNull { it.startUtc }?.id, old.maxByOrNull { it.distanceM }?.id)
    return old.filter { it.id in marks || it.id in photos }.sortedByDescending { it.startUtc }
}
