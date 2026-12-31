package dev.kipmusic.data

import dev.kipmusic.core.GoalType
import dev.kipmusic.core.RoadKind
import dev.kipmusic.core.Task
import dev.kipmusic.core.TaskKind
import dev.kipmusic.memoryDatabase
import dev.kipmusic.song
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoadRepositoryTest {
    private lateinit var db: KipDatabase
    private lateinit var roads: RoadRepository
    private val today = LocalDate.of(2026, 12, 31)
    private var utc = today.toEpochDay() * 86_400 + 43_200

    private fun test(block: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        db = memoryDatabase(coroutineContext)
        roads = RoadRepository(db.roads(), db.runs(), db.songs(), { today }, { utc }, Random(5))
        try { block() } finally { db.close() }
    }

    private suspend fun run(km: Double, ago: Long = 1): Long =
        db.runs().insert(Run(startUtc = utc - ago * 86_400, zoneId = "UTC", distanceM = km * 1_000, activeSec = (km * 360).toLong(), goalType = GoalType.Free, state = RunState.Finished))

    private suspend fun now() = roads.all.first()
    private suspend fun offered(): List<Walked> { roads.offer(); return now().ahead }

    @Test
    fun `three roads are offered once and keep their lengths`() = test {
        run(5.0)
        db.songs().insert(song("a", favorite = true))
        val first = offered()
        assertEquals(listOf(5_000.0, 11_000.0, 18_000.0), first.map { it.road.length })
        assertEquals(listOf(1, 2, 3), first.map { it.road.tasks.size })
        run(20.0)
        assertEquals(first, offered())
        assertNull(now().taken)
    }

    @Test
    fun `roads without tasks get some once there is music`() = test {
        assertTrue(offered().all { it.road.tasks.isEmpty() })
        db.songs().insert(song("a"))
        val fresh = offered()
        assertEquals(listOf(1, 2, 2), fresh.map { it.road.tasks.size })
        assertEquals(3, now().ahead.size)
        // What was played in a run is not new any more, but the road under way keeps its tasks.
        roads.choose(fresh[2].id)
        db.runs().insert(Play(runId = run(3.0), songId = 1, title = "", artist = "", startUtc = 0))
        assertEquals(fresh.map { it.road }, offered().map { it.road })
    }

    @Test
    fun `an episode is no song`() = test {
        db.songs().insert(song("a").copy(source = SOURCE_PODCAST))
        assertTrue(offered().all { it.road.tasks.isEmpty() })
    }

    @Test
    fun `only one road is under way`() = test {
        val (single, ep) = offered()
        roads.choose(single.id)
        roads.choose(ep.id)
        assertEquals(single.id, now().taken?.id)
    }

    @Test
    fun `what was run is kept for each run and goes with it`() = test {
        val road = offered()[1]
        roads.choose(road.id)
        val (a, b) = run(2.0) to run(1.0)
        roads.save(road.id, a, road.road.run(2_000.0), 2_000.0)
        roads.save(road.id, b, road.road.run(3_000.0), 1_000.0)
        assertEquals(3_000.0, now().taken!!.road.meters)
        assertEquals(1_000.0, roads.ranOn(road.id, b))
        db.runs().delete(a)
        assertEquals(1_000.0, now().taken!!.road.meters)
    }

    @Test
    fun `giving up starts from zero and leaves the runs alone`() = test {
        db.songs().insert(song("a"))
        val road = offered()[0]
        roads.choose(road.id)
        val run = run(2.0)
        roads.save(road.id, run, road.road.copy(tasks = road.road.tasks.map { it.copy(count = 1, done = true) }), 2_000.0)
        assertEquals(1, now().taken!!.road.done)
        roads.giveUp(road.id)
        assertNull(now().taken)
        assertEquals(road.road, now().ahead[0].road)
        assertNotNull(db.runs().byId(run))
        roads.choose(road.id)
        assertEquals(0.0, now().taken!!.road.meters)
    }

    @Test
    fun `a finished road holds its coupons and opens the next three`() = test {
        val road = offered()[0]
        roads.choose(road.id)
        val run = run(3.0)
        val done = road.road.copy(tasks = listOf(Task(TaskKind.Lift, 1, true)), meters = road.road.length)
        roads.save(road.id, run, done, 3_000.0)
        roads.finish(road.id, done)
        val all = now()
        assertNull(all.taken)
        assertEquals(3, all.ahead.size)
        assertTrue(all.ahead.none { it.id in listOf(road.id, road.id + 1, road.id + 2) })
        val past = all.past.single()
        assertEquals(road.id, past.id)
        assertEquals(listOf(run), past.runs)
        assertEquals(listOf(RoadKind.Single), past.coupons.map { it.sample.road }.distinct())
        assertEquals(2, past.coupons.size)
        assertEquals(past, all.waiting)
        // Nothing is given away before the record was opened.
        assertTrue(all.coupons.isEmpty())
        roads.open(road.id)
        assertEquals(2, now().coupons.size)
        assertNull(now().waiting)
        // A second end changes nothing.
        roads.finish(road.id, done)
        assertEquals(1, now().past.size)
        assertEquals(2, now().coupons.size)
    }

    @Test
    fun `a finished road stays finished when its run is deleted`() = test {
        val road = offered()[0]
        roads.choose(road.id)
        val run = run(3.0)
        roads.save(road.id, run, road.road.run(9_000.0), 3_000.0)
        roads.finish(road.id, road.road.run(9_000.0))
        db.runs().delete(run)
        val past = now().past.single()
        assertTrue(past.road.finished)
        assertTrue(past.runs.isEmpty())
        assertEquals(1, past.coupons.size)
    }

    @Test
    fun `used coupons lie below the new ones`() = test {
        repeat(2) {
            val road = offered()[1]
            roads.choose(road.id)
            roads.finish(road.id, road.road.copy(tasks = listOf(Task(TaskKind.Lift, 1, true)), meters = road.road.length))
            roads.open(road.id)
            utc += 100
        }
        val all = now().coupons
        assertEquals(4, all.size)
        assertTrue(all.first().wonUtc > all.last().wonUtc)
        roads.use(all.first().id, true)
        assertEquals(all.first().id, now().coupons.last().id)
        assertEquals(utc, now().coupons.last().usedUtc)
        roads.use(all.first().id, false)
        assertEquals(all, now().coupons)
    }

    @Test
    fun `the beginning is the first run, the longest and those with photos`() {
        fun at(id: Long, km: Double) = Run(id, startUtc = id * 1_000, zoneId = "UTC", distanceM = km * 1_000, activeSec = 1_000, state = RunState.Finished)
        val runs = listOf(at(9, 20.0), at(5, 3.0), at(4, 9.0), at(3, 4.0), at(2, 5.0), at(1, 2.0), at(0, 0.0).copy(activeSec = 1))
        assertEquals(listOf(4L, 3L, 1L), beginning(runs, setOf(3, 9), 6_000).map { it.id })
        assertEquals(emptyList(), beginning(runs, setOf(3, 9), 0))
    }
}
