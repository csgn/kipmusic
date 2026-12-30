package dev.kipmusic.device

import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.Trail
import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.RunState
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
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RunRecorderTest {
    private var ms = 5_000_000L
    private lateinit var db: KipDatabase
    private var lat = 41.0

    private fun TestScope.recorder() = RunRecorder(db.runs(), backgroundScope, { ms }, { 1_798_000_000 + ms / 1000 }) { 70.0 }

    private fun test(block: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        db = memoryDatabase(coroutineContext)
        try { block() } finally { db.close() }
    }

    private suspend fun RunRecorder.begin() = start(Goal(GoalType.Distance, 1000.0), "beach", "rain", 18.0, "Europe/Istanbul")

    /** Runs 3 metres per second. */
    private fun RunRecorder.run(seconds: Int) = repeat(seconds) {
        ms += 1000
        lat += 3 / 111_195.0
        fix(lat, 29.0, 5f)
    }

    @Test
    fun `a run is recorded`() = test {
        val r = recorder()
        r.begin()
        r.fix(lat, 29.0, 5f)
        r.run(400)
        assertEquals(1200.0, r.now.value!!.meters, 8.0)
        assertEquals(400, r.now.value!!.activeSec)
        assertEquals(10.8, r.now.value!!.kmh!!, .3)
        val run = db.runs().byId(r.finish()!!)!!
        assertNull(r.now.value)
        assertEquals(RunState.Finished, run.state)
        assertEquals(400, run.activeSec)
        assertEquals(87, run.kcal)
        assertEquals("rain", run.weather)
        assertEquals(run.startUtc + 400, run.endUtc)
        assertEquals(401, db.runs().points(run.id).size)
    }

    @Test
    fun `the run is remembered in the place where it was longest`() = test {
        val r = recorder()
        r.begin()
        r.run(20)
        r.place("city")
        r.run(100)
        r.place("forest")
        r.run(150)
        r.place("city")
        r.run(60)
        assertEquals("city", db.runs().byId(r.finish()!!)!!.place)
        r.begin()
        r.run(30)
        assertEquals("beach", db.runs().byId(r.finish()!!)!!.place)
    }

    @Test
    fun `time and distance stop during a break`() = test {
        val r = recorder()
        r.begin()
        r.fix(lat, 29.0, 5f)
        r.run(60)
        val before = r.now.value!!
        r.pause()
        r.run(30)
        assertEquals(before.meters, r.now.value!!.meters)
        assertEquals(60, r.now.value!!.activeSec)
        assertEquals(30, r.now.value!!.breakSec)
        r.resume()
        ms += 10_000
        r.tick()
        assertEquals(70, r.now.value!!.activeSec)
        assertEquals(30, db.runs().breathers(before.id).single().durationSec)
    }

    @Test
    fun `a reopened app finds the unfinished run and resumes it`() = test {
        val old = recorder()
        old.begin()
        old.fix(lat, 29.0, 5f)
        old.run(100)
        old.pause()
        ms += 20_000
        old.tick()
        old.resume()
        old.run(100)

        ms += 900_000
        val r = recorder()
        val half = assertNotNull(r.unfinished())
        r.carryOn(half)
        r.fix(lat, 29.0, 5f)
        r.run(50)
        val now = r.now.value!!
        assertEquals(half.id, now.id)
        assertEquals(250.0, now.activeSec.toDouble(), 6.0)
        assertEquals(750.0, now.meters, 25.0)
        assertEquals(20, db.runs().breathers(now.id).single().durationSec)
        val done = r.finish()!!
        assertNull(r.unfinished())
        assertEquals(1, db.runs().finished().first().count { it.id == done })
    }

    @Test
    fun `an unfinished run is saved without resuming`() = test {
        val old = recorder()
        old.begin()
        old.fix(lat, 29.0, 5f)
        old.run(100)
        val r = recorder()
        r.save(r.unfinished()!!)
        val run = db.runs().finished().first().single()
        assertEquals(100.0, run.activeSec.toDouble(), 6.0)
        assertEquals(run.startUtc + run.elapsedSec, run.endUtc)
    }

    @Test
    fun `played songs are written to the run`() = test {
        val a = song("a", id = db.songs().insert(song("a")))
        val b = song("b", id = db.songs().insert(song("b")))
        val r = recorder()
        r.song(a)
        r.begin()
        r.run(10)
        r.song(null)
        r.song(a)
        r.song(b)
        val id = r.finish()!!
        r.song(a)
        assertEquals(listOf("a", "b"), db.runs().plays(id).first().map { it.title })
    }

    private val there = (Trail() + (41.0 to 29.0) + (41.002 to 29.0) + (41.004 to 29.0)).noted(1, "Rest here")

    @Test
    fun `the next checkpoint of the route is told`() = test {
        val r = recorder()
        r.start(Goal(GoalType.Distance, there.meters), "beach", "rain", 18.0, "Europe/Istanbul", there)
        r.fix(lat, 29.0, 5f)
        assertEquals(1, r.now.value!!.next!!.number)
        assertEquals(222.0, r.now.value!!.nextMeters, 3.0)
        assertNull(r.now.value!!.reached)
        r.run(68)
        // What was planned for this place is told for a while.
        assertEquals("Rest here", r.now.value!!.reached!!.note)
        assertEquals(2, r.now.value!!.next!!.number)
        r.run(40)
        assertNull(r.now.value!!.reached)
        r.finish()
        r.begin()
        r.fix(lat, 29.0, 5f)
        assertNull(r.now.value!!.next)
    }

    @Test
    fun `the map of the run has a rough place before an exact one`() = test {
        val r = recorder()
        r.begin()
        r.fix(41.5, 29.0, 300f)
        assertEquals(41.5 to 29.0, r.now.value!!.at)
        r.fix(lat, 29.0, 5f)
        r.fix(41.5, 29.0, 300f)
        assertEquals(lat to 29.0, r.now.value!!.at)
    }

    @Test
    fun `a run that is carried on keeps its route`() = test {
        val r = recorder()
        r.start(Goal(GoalType.Distance, there.meters), "beach", "rain", 18.0, "Europe/Istanbul", there)
        r.fix(lat, 29.0, 5f)
        r.run(100)
        r.pause()
        val again = recorder()
        again.carryOn(db.runs().open()!!, there)
        assertEquals(2, again.now.value!!.next!!.number)
        assertEquals(145.0, again.now.value!!.nextMeters, 12.0)
    }
}
