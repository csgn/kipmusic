package dev.kipmusic.core

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The expected numbers were computed from the formulas of the design. */
class MotionTest {
    @Test
    fun `the step matches the design`() {
        fun check(kmh: Double, phase: Double, vararg expected: Double) {
            val pose = Stride(kmh)
            val leg = pose.leg(phase)
            val got = listOf(leg.thigh, leg.knee, leg.ankle, pose.hip(phase))
            got.zip(expected.toList()).forEach { (g, e) -> assertEquals(e, g, 0.002, "$kmh $phase $got") }
        }
        check(0.0, 0.3, -10.015, 20.563, -10.548, 86.300)
        check(4.8, 0.1, -30.528, 39.004, -14.325, 81.707)
        check(4.8, 0.8, -33.720, 60.389, 10.203, 84.288)
        check(10.6, 0.05, -30.273, 56.099, -26.015, 77.773)
        check(10.6, 0.6, -54.561, 109.753, 37.628, 76.273)
        check(16.0, 0.9, -43.813, 37.182, 10.105, 80.460)
    }

    @Test
    fun `speed follows softly`() {
        val m = Motion()
        m.snap(0.0)
        repeat(60) { m.step(1 / 60.0, 10.6) }
        assertTrue(m.kmh in 2.0..9.0, "${m.kmh}")
        repeat(240) { m.step(1 / 60.0, 10.6) }
        assertEquals(10.6, m.kmh, 0.2)
        assertTrue(m.distance > 0)
    }

    @Test
    fun `the light matches the design`() {
        val sun = Sun(8.0, 17.0)
        val morning = sun.lightAt(9.0)
        assertEquals(58.9, morning.x, 0.05)
        assertEquals(126.2, morning.y, 0.05)
        assertEquals(-1.15, morning.shadowX, 0.001)
        assertEquals(-0.163, morning.shadowY, 0.001)
        assertEquals(0.300, morning.shadow, 0.001)
        val night = sun.lightAt(23.0)
        assertTrue(!night.sunUp)
        assertEquals(160.0, night.x, 0.05)
        assertEquals(0.170, night.shadow, 0.001)
        assertEquals(Triple(DayPart.Dawn, DayPart.Day, 0.0909), sun.phase(9.0).let { it.copy(third = Math.round(it.third * 10000) / 10000.0) })
        assertEquals(DayPart.Day, sun.phase(12.5).first)
        assertEquals(DayPart.Dusk, sun.phase(16.5).first)
        assertEquals(DayPart.Night, sun.phase(23.0).first)
    }

    @Test
    fun `sunrise in istanbul`() {
        val sun = sunOf(LocalDate.of(2026, 12, 28), ZoneId.of("Europe/Istanbul"), 41.0, 29.0)
        assertEquals(8.47, sun.rise, 0.15)
        assertEquals(17.67, sun.set, 0.2)
    }

    @Test
    fun `a polar day is limited`() {
        val sun = sunOf(LocalDate.of(2026, 6, 21), ZoneId.of("Europe/Oslo"), 78.0, 15.0)
        assertTrue(sun.set - sun.rise < 24 && sun.set > sun.rise)
        assertTrue(abs(sun.lightAt(12.0).x) < 400)
    }
}
