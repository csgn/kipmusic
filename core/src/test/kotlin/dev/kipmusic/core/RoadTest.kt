package dev.kipmusic.core

import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoadTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val every = TaskKind.entries.toSet()

    private fun run(ago: Long, km: Double, sec: Long = (km * 360).toLong(), weather: String = "clear") = RunFacts(today.minusDays(ago), 18, km * 1000, sec, 0, weather)

    private fun road(kind: RoadKind, length: Double, vararg tasks: TaskKind) = Road(kind, length, tasks.map { Task(it) })

    private val whole = Heard(first = false, fresh = false, favorite = false, meters = 500.0, seconds = 180, paused = false)

    @Test
    fun `the usual run is the mean of the last four weeks`() {
        assertEquals(5_000.0, usualRun(listOf(run(1, 4.0), run(27, 6.0), run(28, 40.0)), today))
        // What was no real run does not pull it down.
        assertEquals(4_000.0, usualRun(listOf(run(1, 4.0), run(2, .05, 20)), today))
    }

    @Test
    fun `the usual run is at least two kilometres and three without any`() {
        assertEquals(2_000.0, usualRun(listOf(run(1, 1.0)), today))
        assertEquals(3_000.0, usualRun(emptyList(), today))
        assertEquals(3_000.0, usualRun(listOf(run(60, 12.0)), today))
    }

    @Test
    fun `the three roads grow with the usual run in half kilometres`() {
        fun lengths(usual: Double) = roadsFrom(usual, every, Random(1)).map { it.kind to it.length }
        assertEquals(listOf(RoadKind.Single to 5_000.0, RoadKind.Ep to 11_000.0, RoadKind.Album to 18_000.0), lengths(5_000.0))
        assertEquals(listOf(2_000.0, 4_500.0, 7_000.0), lengths(2_000.0).map { it.second })
        assertEquals(listOf(3_500.0, 7_500.0, 12_000.0), lengths(3_400.0).map { it.second })
    }

    @Test
    fun `a road has one, two or three different tasks`() {
        repeat(50) { seed ->
            val all = roadsFrom(5_000.0, every, Random(seed)).map { road -> road.tasks.map { it.kind } }
            assertEquals(listOf(1, 2, 3), all.map { it.size })
            all.forEach { assertEquals(it.size, it.toSet().size) }
        }
    }

    @Test
    fun `what cannot be done is not offered`() {
        val few = setOf(TaskKind.NoStop, TaskKind.NewSound)
        val roads = roadsFrom(5_000.0, few, Random(3))
        assertTrue(roads.all { road -> road.tasks.all { it.kind in few } })
        assertEquals(listOf(1, 2, 2), roads.map { it.tasks.size })
        assertTrue(roadsFrom(5_000.0, emptySet(), Random(3)).all { it.tasks.isEmpty() })
    }

    @Test
    fun `a warm-up can only be the first task`() {
        // The first song of a run may never fall into a later part.
        repeat(50) { seed -> roadsFrom(5_000.0, every, Random(seed)).forEach { road -> assertTrue(road.tasks.drop(1).none { it.kind == TaskKind.WarmUp }) } }
    }

    @Test
    fun `a road not taken yet follows what has become possible`() {
        val bare = road(RoadKind.Album, 9_000.0, TaskKind.NoStop, TaskKind.Favorite)
        val fresh = bare.offered(setOf(TaskKind.NoStop, TaskKind.NewSound, TaskKind.Lift), Random(1))
        assertEquals(setOf(TaskKind.NoStop, TaskKind.NewSound, TaskKind.Lift), fresh.tasks.map { it.kind }.toSet())
        assertEquals(9_000.0, fresh.length)
        assertEquals(fresh, fresh.offered(setOf(TaskKind.NoStop, TaskKind.NewSound, TaskKind.Lift, TaskKind.Favorite), Random(9)))
    }

    @Test
    fun `tasks need music, favourites and a known pace`() {
        assertEquals(emptySet(), possibleTasks(songs = false, fresh = false, favorites = false, pace = true))
        assertEquals(setOf(TaskKind.NoStop), possibleTasks(songs = true, fresh = false, favorites = false, pace = false))
        assertEquals(every, possibleTasks(songs = true, fresh = true, favorites = true, pace = true))
    }

    @Test
    fun `the usual pace comes from the last weeks and else from all runs`() {
        assertEquals(300.0, usualPace(listOf(run(1, 2.0, 600), run(40, 2.0, 1_200)), today)!!.perKm)
        assertEquals(600.0, usualPace(listOf(run(40, 2.0, 1_200)), today)!!.perKm)
        assertNull(usualPace(listOf(run(1, .5, 200)), today))
    }

    @Test
    fun `the whole distance has to be run and nothing is left over`() {
        val half = road(RoadKind.Single, 5_000.0).run(4_999.0)
        assertFalse(half.finished)
        assertEquals(99, half.percent)
        val done = half.run(300.0)
        assertTrue(done.finished)
        assertEquals(5_000.0, done.meters)
        assertEquals(100, done.percent)
    }

    @Test
    fun `the task of the current part is active and missed after it`() {
        val start = road(RoadKind.Album, 9_000.0, TaskKind.NoStop, TaskKind.Lift, TaskKind.Favorite)
        assertEquals(TaskKind.NoStop, start.active?.kind)
        val second = start.run(3_000.0)
        assertEquals(1, second.part)
        assertEquals(TaskKind.Lift, second.active?.kind)
        assertEquals(listOf(TaskState.Missed, TaskState.Active, TaskState.Ahead), second.states)
        assertEquals(listOf(TaskState.Missed, TaskState.Missed, TaskState.Missed), start.run(9_000.0).states)
        assertNull(start.run(9_000.0).active)
        assertEquals(listOf(1f, .5f, 0f), start.run(4_500.0).parts)
    }

    @Test
    fun `a road with fewer tasks than parts goes on without one`() {
        val road = road(RoadKind.Album, 9_000.0, TaskKind.NoStop).run(4_000.0)
        assertNull(road.active)
        assertEquals(3, road.parts.size)
    }

    @Test
    fun `no stop needs three whole songs in a row`() {
        var road = road(RoadKind.Single, 5_000.0, TaskKind.NoStop)
        road = road.heard(whole, null).heard(whole, null)
        assertEquals(2, road.active?.count)
        assertEquals(TaskState.Active, road.states.single())
        road = road.pause().heard(whole.copy(paused = true), null)
        assertEquals(0, road.active?.count)
        road = road.heard(whole, null).heard(whole, null).heard(whole, null)
        assertEquals(TaskState.Done, road.states.single())
        // What is done stays done.
        assertEquals(TaskState.Done, road.pause().states.single())
        assertNull(road.active)
    }

    private fun done(kind: TaskKind, song: Heard, pace: Double? = 360.0) =
        road(RoadKind.Single, 5_000.0, kind).heard(song, pace?.let { Pace(1_000.0, it.toLong()) }).states.single() == TaskState.Done

    @Test
    fun `a warm-up is the first song at least a tenth slower`() {
        // 500 metres at the usual pace take 180 seconds.
        assertTrue(done(TaskKind.WarmUp, whole.copy(first = true, seconds = 198)))
        assertFalse(done(TaskKind.WarmUp, whole.copy(first = true, seconds = 197)))
        assertFalse(done(TaskKind.WarmUp, whole.copy(first = false, seconds = 220)))
        // Standing is no running.
        assertFalse(done(TaskKind.WarmUp, whole.copy(first = true, meters = 20.0)))
        assertFalse(done(TaskKind.WarmUp, whole.copy(first = true, seconds = 220), null))
    }

    @Test
    fun `a lift is a whole song at least a twentieth faster`() {
        assertTrue(done(TaskKind.Lift, whole.copy(seconds = 171)))
        assertFalse(done(TaskKind.Lift, whole.copy(seconds = 172)))
        assertFalse(done(TaskKind.Lift, whole.copy(seconds = 171, paused = true)))
        assertFalse(done(TaskKind.Lift, whole.copy(seconds = 171), null))
    }

    @Test
    fun `new and favourite songs count when they were heard to the end`() {
        assertTrue(done(TaskKind.NewSound, whole.copy(fresh = true, paused = true)))
        assertFalse(done(TaskKind.NewSound, whole.copy(favorite = true)))
        assertTrue(done(TaskKind.Favorite, whole.copy(favorite = true, paused = true)))
        assertFalse(done(TaskKind.Favorite, whole.copy(fresh = true)))
    }

    @Test
    fun `giving up sets the distance and the tasks to zero`() {
        val road = road(RoadKind.Ep, 8_000.0, TaskKind.NoStop, TaskKind.Lift).heard(whole, null).heard(whole, null).heard(whole, null).run(5_000.0)
        assertEquals(1, road.done)
        assertEquals(road(RoadKind.Ep, 8_000.0, TaskKind.NoStop, TaskKind.Lift), road.givenUp())
    }

    @Test
    fun `a record holds one coupon and one more for each task`() {
        val tasks = listOf(TaskKind.NoStop, TaskKind.Lift, TaskKind.Favorite)
        for (kind in RoadKind.entries) for (done in 0..kind.tasks) repeat(20) { seed ->
            val road = Road(kind, 1_000.0, tasks.take(kind.tasks).mapIndexed { i, it -> Task(it, done = i < done) }, 1_000.0)
            val coupons = couponsOf(road, Random(seed))
            assertEquals(1 + done, coupons.toSet().size)
            assertEquals(1 + done, coupons.size)
            assertTrue(coupons.all { it.road == kind })
        }
        assertTrue(couponsOf(road(RoadKind.Album, 9.0), Random(1)) != couponsOf(road(RoadKind.Album, 9.0), Random(2)) || couponsOf(road(RoadKind.Album, 9.0), Random(1)) != couponsOf(road(RoadKind.Album, 9.0), Random(3)))
    }

    @Test
    fun `a record is named after the most special of its runs`() {
        val before = listOf(run(9, 5.0), run(8, 6.0))
        assertEquals(Special.Longest, specialOf(listOf(run(3, 7.0, weather = "rain")), before))
        assertEquals(Special.Fastest, specialOf(listOf(run(3, 4.0, 1_000, "snow")), before))
        assertEquals(Special.LongestTime, specialOf(listOf(run(3, 4.0, 9_000)), before))
        assertEquals(Special.Snow, specialOf(listOf(run(3, 4.0, weather = "rain"), run(2, 4.0, weather = "snow")), before))
        assertEquals(Special.Rain, specialOf(listOf(run(3, 4.0, weather = "storm")), before))
        assertNull(specialOf(listOf(run(3, 4.0)), before))
        // Without anything before it there is no record to break.
        assertNull(specialOf(listOf(run(3, 7.0)), emptyList()))
    }
}
