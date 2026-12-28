package dev.kipmusic.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RunTest {
    @Test
    fun `speed becomes motion`() {
        assertEquals(Gait.Stand, gaitOf(0.9))
        assertEquals(Gait.Walk, gaitOf(1.0))
        assertEquals(Gait.Walk, gaitOf(6.4))
        assertEquals(Gait.Run, gaitOf(6.5))
        assertEquals(Gait.Run, gaitOf(14.0))
        assertEquals(Gait.Sprint, gaitOf(14.1))
    }

    @Test
    fun `pace is written in the chosen unit`() {
        assertEquals("5:42", paceText(6400.0, 2189, DistanceUnit.Km))
        assertEquals("9:10", paceText(6400.0, 2189, DistanceUnit.Mile))
        assertEquals("--:--", paceText(5.0, 10, DistanceUnit.Km))
        assertEquals("--:--", paceText(0.0, 0, DistanceUnit.Km))
    }

    @Test
    fun `calories`() {
        assertEquals(464, kcal(6400.0, 70.0))
        assertEquals(0, kcal(0.0, 70.0))
    }

    @Test
    fun `a break is taken out of time and distance`() {
        val t = RunTracker()
        t.fix(0, 41.0, 29.0, 5f)
        t.tick(600)
        t.fix(600, 41.01, 29.0, 5f) // 1112 m, 10 minutes
        val before = t.meters
        t.pause(600)
        t.fix(660, 41.02, 29.0, 5f)
        t.tick(720)
        t.resume(720)
        t.fix(720, 41.03, 29.0, 5f)
        t.tick(1800)
        assertEquals(28 * 60L, t.activeSec)
        assertEquals(listOf(Pause(600, 120)), t.pauses)
        assertEquals(before, t.meters)
        t.fix(1800, 41.04, 29.0, 5f)
        assertEquals(before + 1111.9, t.meters, 1.0)
    }

    @Test
    fun `poor and jumping locations do not count`() {
        val t = RunTracker()
        assertTrue(t.fix(0, 41.0, 29.0, 5f))
        assertFalse(t.fix(1, 41.001, 29.0, 31f))
        assertFalse(t.fix(2, 41.01, 29.0, 5f)) // 1 km in 2 seconds
        assertEquals(0.0, t.meters)
        assertTrue(t.fix(10, 41.0002, 29.0, 5f)) // 22 m, 8 km/h
        assertEquals(22.2, t.meters, 0.1)
    }

    @Test
    fun `distance does not grow while standing`() {
        val t = RunTracker()
        t.fix(0, 41.0, 29.0, 5f)
        repeat(60) { t.fix(10L + it * 10, 41.0 + (it % 2) * 0.00001, 29.0, 5f) }
        assertEquals(0.0, t.meters)
    }

    @Test
    fun `a very slow walk is not lost`() {
        val t = RunTracker()
        t.fix(0, 41.0, 29.0, 5f)
        // 3 km/h, one location per second: every step is 0.83 m
        for (i in 1..600) t.fix(i.toLong(), 41.0 + i * 0.0000075, 29.0, 5f)
        assertEquals(500.0, t.meters, 15.0)
    }

    @Test
    fun `after a tunnel time runs on and distance follows a straight line`() {
        val t = RunTracker()
        t.fix(0, 41.0, 29.0, 5f)
        t.tick(300)
        assertNull(t.speedKmh(300))
        assertTrue(t.fix(300, 41.008, 29.0, 5f)) // 890 m, 10.7 km/h
        assertEquals(300, t.activeSec)
        assertEquals(889.6, t.meters, 1.0)
    }

    @Test
    fun `a lasting jump continues from the new place`() {
        val t = RunTracker()
        t.fix(0, 41.0, 29.0, 5f)
        for (i in 1..12) t.fix(i.toLong(), 41.05 + i * 0.00003, 29.0, 5f)
        assertTrue(t.meters in 1.0..60.0, "${t.meters}")
    }

    @Test
    fun `current speed comes from the last seconds`() {
        val t = RunTracker()
        for (i in 0..20) t.fix(i.toLong(), 41.0 + i * 0.000027, 29.0, 5f) // 3 m/s
        assertEquals(10.8, t.speedKmh(20)!!, 0.4)
    }

    @Test
    fun `an unfinished run goes on where it stopped`() {
        val t = RunTracker(meters = 5200.0, activeSec = 1758, pauses = listOf(Pause(60, 30)), at = 1788)
        t.fix(1788, 41.0, 29.0, 5f)
        t.tick(1798)
        assertEquals(1768, t.activeSec)
        assertEquals(5200.0, t.meters)
    }

    @Test
    fun `goal percentage`() {
        assertEquals(86, Goal(GoalType.Distance, 6000.0).percent(5200.0, 0))
        assertEquals(50, Goal(GoalType.Time, 1800.0).percent(0.0, 900))
        assertEquals(100, Goal(GoalType.Distance, 6000.0).percent(9000.0, 0))
        assertNull(Goal(GoalType.Free, null).percent(9000.0, 100))
    }
}
