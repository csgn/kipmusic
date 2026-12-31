package dev.kipmusic.device

import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.RoadKind
import dev.kipmusic.core.TaskKind
import dev.kipmusic.core.TaskState
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.RoadEntry
import dev.kipmusic.data.RoadRepository
import dev.kipmusic.data.RoadTask
import dev.kipmusic.data.Run
import dev.kipmusic.data.RunState
import dev.kipmusic.data.SOURCE_PODCAST
import dev.kipmusic.data.Song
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
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoadWalkerTest {
    private var ms = 5_000_000L
    private lateinit var db: KipDatabase
    private lateinit var roads: RoadRepository
    private var lat = 41.0

    private fun TestScope.recorder() = RunRecorder(db.runs(), backgroundScope, { ms }, { 1_798_000_000 + ms / 1000 }, RoadWalker(roads, db.runs())) { 70.0 }

    private fun test(block: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        db = memoryDatabase(coroutineContext)
        roads = RoadRepository(db.roads(), db.runs(), db.songs(), utc = { 1_798_000_000 + ms / 1000 }, random = Random(3))
        try { block() } finally { db.close() }
    }

    /** One road with these tasks, already taken. */
    private suspend fun road(kind: RoadKind, length: Double, vararg tasks: TaskKind, taken: Boolean = true): Long {
        val id = db.roads().insert(RoadEntry(target = 1, kind = kind, length = length, offeredUtc = 0))
        db.roads().put(tasks.mapIndexed { i, it -> RoadTask(id, i, it, 0, false) })
        if (taken) roads.choose(id)
        return id
    }

    private suspend fun kept(name: String, seconds: Long = 60, favorite: Boolean = false, source: String = "file"): Song =
        song(name, durationSec = seconds, favorite = favorite).copy(source = source).let { it.copy(id = db.songs().insert(it)) }

    private suspend fun RunRecorder.begin() {
        start(Goal(GoalType.Free, null), "beach", "clear", 18.0, "UTC")
        fix(lat, 29.0, 5f)
    }

    private fun RunRecorder.run(seconds: Int, speed: Double = 3.0) = repeat(seconds) {
        ms += 1000
        lat += speed / 111_195.0
        fix(lat, 29.0, 5f)
    }

    private val RunRecorder.road get() = now.value!!.road

    @Test
    fun `a run without a road is recorded as before`() = test {
        road(RoadKind.Single, 1_000.0, taken = false)
        val r = recorder()
        r.begin()
        r.run(100)
        assertNull(r.road)
        r.finish()
        assertTrue(roads.all.first().ahead.all { it.runs.isEmpty() })
    }

    @Test
    fun `runs move on along the road until it is finished`() = test {
        val id = road(RoadKind.Single, 1_000.0)
        val r = recorder()
        r.begin()
        r.run(200)
        assertEquals(600.0, r.road!!.road.meters, 8.0)
        val a = r.finish()!!
        assertEquals(600.0, roads.all.first().taken!!.road.meters, 8.0)
        r.begin()
        assertEquals(600.0, r.road!!.road.meters, 8.0)
        r.run(120)
        assertFalse(r.road!!.road.finished)
        r.run(60)
        assertTrue(r.road!!.road.finished)
        r.run(60)
        assertEquals(1_000.0, r.road!!.road.meters)
        val b = r.finish()!!
        val all = roads.all.first()
        assertEquals(listOf(a, b), all.past.single { it.id == id }.runs)
        assertEquals(400.0, roads.ranOn(id, b), 8.0)
        assertEquals(1, all.waiting!!.coupons.size)
        // What was run beyond the end is not carried over.
        assertEquals(3, all.ahead.size)
        assertTrue(all.ahead.none { it.taken || it.road.meters > 0 })
        assertEquals(720.0, db.runs().byId(b)!!.distanceM, 12.0)
    }

    @Test
    fun `only what is run after choosing counts`() = test {
        val id = road(RoadKind.Single, 1_000.0, taken = false)
        val r = recorder()
        r.begin()
        r.run(100)
        roads.choose(id)
        r.rejoin()
        r.run(100)
        assertEquals(300.0, r.road!!.road.meters, 8.0)
        roads.giveUp(id)
        r.rejoin()
        assertNull(r.road)
        r.run(50)
        r.finish()
        assertEquals(0.0, roads.all.first().ahead[0].road.meters)
    }

    @Test
    fun `three songs without a break are no stop`() = test {
        road(RoadKind.Single, 5_000.0, TaskKind.NoStop)
        val (a, b, c) = listOf(kept("a"), kept("b"), kept("c"))
        val r = recorder()
        r.song(a)
        r.begin()
        r.run(60)
        assertEquals(1, r.road!!.road.active!!.count)
        r.song(b)
        r.run(20)
        r.pause()
        ms += 5_000
        r.tick()
        r.resume()
        assertEquals(0, r.road!!.road.active!!.count)
        r.run(40)
        assertEquals(0, r.road!!.road.active!!.count)
        for (one in listOf(a, b)) { r.song(one); r.run(60) }
        // A song that is skipped neither counts nor breaks the row.
        r.song(a)
        r.run(10)
        assertNull(r.road!!.told)
        r.song(c)
        r.run(60)
        assertEquals(TaskState.Done, r.road!!.road.states.single())
        assertEquals(TaskKind.NoStop, r.road!!.told)
        r.run(20)
        assertNull(r.road!!.told)
        r.finish()
        assertEquals(1, roads.all.first().taken!!.road.done)
    }

    @Test
    fun `pausing the music does not end a song`() = test {
        road(RoadKind.Single, 5_000.0, TaskKind.Favorite)
        val a = kept("a", favorite = true)
        val r = recorder()
        r.begin()
        r.song(a)
        r.run(30)
        r.song(null)
        r.run(100)
        assertEquals(0, r.road!!.road.done)
        r.song(a)
        r.run(30)
        assertEquals(1, r.road!!.road.done)
    }

    @Test
    fun `a new sound was never played in a run before`() = test {
        road(RoadKind.Single, 5_000.0, TaskKind.NewSound)
        val (a, b) = kept("a") to kept("b")
        val r = recorder()
        val old = db.runs().insert(Run(startUtc = 1, zoneId = "UTC", state = RunState.Finished))
        db.runs().insert(dev.kipmusic.data.Play(runId = old, songId = a.id, title = "a", artist = "", startUtc = 1))
        r.begin()
        r.song(a)
        r.run(60)
        assertEquals(0, r.road!!.road.done)
        r.song(b)
        r.run(60)
        assertEquals(1, r.road!!.road.done)
    }

    @Test
    fun `an episode is not a song`() = test {
        road(RoadKind.Single, 5_000.0, TaskKind.NewSound)
        val r = recorder()
        r.begin()
        r.song(kept("talk", source = SOURCE_PODCAST))
        r.run(80)
        assertEquals(0, r.road!!.road.done)
    }

    private suspend fun usual() = db.runs().insert(
        Run(startUtc = System.currentTimeMillis() / 1000 - 90_000, zoneId = "UTC", distanceM = 3_000.0, activeSec = 1_000, state = RunState.Finished),
    )

    @Test
    fun `the first song run slowly is a warm-up`() = test {
        usual()
        road(RoadKind.Single, 5_000.0, TaskKind.WarmUp)
        val (a, b) = kept("a", 200) to kept("b", 200)
        val r = recorder()
        r.begin()
        r.song(a)
        r.run(20, 2.0)
        assertFalse(r.road!!.late)
        r.song(b)
        r.run(200, 2.0)
        // It has to be the first one.
        assertEquals(0, r.road!!.road.done)
        assertTrue(r.road!!.late)
        r.finish()
        r.begin()
        assertFalse(r.road!!.late)
        r.run(200, 2.0)
        assertEquals(1, r.road!!.road.done)
    }

    @Test
    fun `one whole fast song is a lift`() = test {
        usual()
        road(RoadKind.Single, 5_000.0, TaskKind.Lift)
        val a = kept("a", 200)
        val r = recorder()
        r.begin()
        r.song(a)
        r.run(200, 3.0)
        assertEquals(0, r.road!!.road.done)
        r.song(kept("b", 200))
        r.run(200, 3.5)
        assertEquals(1, r.road!!.road.done)
    }

    @Test
    fun `a resumed run goes on with its road and its task`() = test {
        val id = road(RoadKind.Single, 5_000.0, TaskKind.NoStop)
        val old = recorder()
        old.begin()
        for (name in listOf("a", "b")) { old.song(kept(name)); old.run(60) }
        old.run(5)
        val before = roads.all.first().taken!!.road.meters
        ms += 900_000
        val r = recorder()
        r.carryOn(assertNotNull(r.unfinished()))
        r.fix(lat, 29.0, 5f)
        assertEquals(before, r.road!!.road.meters, 1.0)
        r.song(kept("c"))
        r.run(60)
        assertEquals(TaskState.Done, r.road!!.road.states.single())
        val run = r.finish()!!
        assertEquals(before + 180, roads.ranOn(id, run), 12.0)
        assertEquals(1, roads.all.first().taken!!.runs.size)
    }
}
