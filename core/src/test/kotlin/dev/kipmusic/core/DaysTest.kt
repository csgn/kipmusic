package dev.kipmusic.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DaysTest {
    private fun dec(vararg d: Int) = d.map { LocalDate.of(2026, 12, it) }
    private fun utc(text: String) = Instant.parse(text).epochSecond

    @Test
    fun `rest does not break the streak`() {
        assertEquals(4, streak(dec(1, 2, 4, 7), LocalDate.of(2026, 12, 9)))
        assertEquals(4, streak(dec(1, 2, 4, 7), LocalDate.of(2026, 12, 10)))
        assertEquals(0, streak(dec(1, 2, 4, 7), LocalDate.of(2026, 12, 11)))
        assertEquals(2, streak(dec(1, 5, 6), LocalDate.of(2026, 12, 6)))
        assertEquals(1, streak(dec(6, 6), LocalDate.of(2026, 12, 6)))
        assertEquals(0, streak(emptyList(), LocalDate.of(2026, 12, 6)))
        assertEquals(3, longestStreak(dec(1, 2, 3, 10, 11)))
        assertEquals(1, streak(dec(6, 8), LocalDate.of(2026, 12, 8), maxRest = 0))
    }

    @Test
    fun `the day comes from the time zone of the run`() {
        assertEquals(LocalDate.of(2026, 12, 29), dayOf(utc("2026-12-28T22:30:00Z"), "Europe/Istanbul"))
        assertEquals(LocalDate.of(2026, 12, 28), dayOf(utc("2026-12-28T22:30:00Z"), "No/Such"))
    }

    @Test
    fun `a clock change does not alter the time`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val a = LocalDateTime.of(2027, 3, 28, 1, 30).atZone(berlin).toEpochSecond()
        val b = LocalDateTime.of(2027, 3, 28, 3, 30).atZone(berlin).toEpochSecond()
        assertEquals(3600, b - a)
    }

    @Test
    fun `the week starts on its first day`() {
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(monday, weekStart(monday, mondayFirst = true))
        assertEquals(LocalDate.of(2026, 12, 27), weekStart(monday, mondayFirst = false))
    }

    @Test
    fun `water reminder times`() {
        val r = WaterReminder(on = true, everyHours = 2, startHour = 9, endHour = 22)
        assertEquals(listOf(9, 11, 13, 15, 17, 19, 21), r.hours())
        assertEquals(LocalDateTime.of(2026, 12, 28, 11, 0), r.next(LocalDateTime.of(2026, 12, 28, 9, 0), false))
        assertEquals(LocalDateTime.of(2026, 12, 29, 9, 0), r.next(LocalDateTime.of(2026, 12, 28, 21, 30), false))
        assertEquals(LocalDateTime.of(2026, 12, 29, 9, 0), r.next(LocalDateTime.of(2026, 12, 28, 10, 0), true))
        assertEquals(null, r.copy(on = false).next(LocalDateTime.of(2026, 12, 28, 10, 0), false))
    }

    @Test
    fun `units are converted only for display`() {
        val metric = Units()
        val us = Units(DistanceUnit.Mile, speed = true, fahrenheit = true, pound = true, ounce = true)
        assertEquals("6.40", metric.distance(6400.0))
        assertEquals("3.98", us.distance(6400.0))
        assertEquals("0.00", metric.distance(0.0))
        assertEquals("5:42", metric.rate(6400.0, 2189))
        assertEquals("6.5", us.rate(6400.0, 2189))
        assertEquals("18°", metric.temperature(18.0))
        assertEquals("64°", us.temperature(18.0))
        assertEquals("154 lb", us.weight(70.0))
        assertEquals("200 ml", metric.water(200))
        assertEquals("7 fl oz", us.water(200))
        assertEquals("km", metric.distanceName)
        assertEquals("mi", us.distanceName)
    }

    @Test
    fun `medals`() {
        fun run(km: Double, day: Int = 1, hour: Int = 9, weather: String = "clear") =
            RunFacts(LocalDate.of(2026, 12, day), hour, km * 1000, (km * 360).toLong(), (km * 72.5).toInt(), weather)
        assertTrue(medals(emptyList()).none { it.earned })
        val one = medals(listOf(run(10.0))).filter { it.earned }.map { it.medal }.toSet()
        assertEquals(setOf(Medal.FirstRun, Medal.Single10), one)
        val week = medals(List(4) { run(1.0, day = 21 + it) })
        assertTrue(week.first { it.medal == Medal.Week4 }.earned)
        assertFalse(medals(List(4) { run(1.0, day = 18 + it) }).first { it.medal == Medal.Week4 }.earned)
        val special = medals(listOf(run(1.0, hour = 19, weather = "rain"), run(1.0, hour = 18, weather = "snow")))
        assertEquals(
            setOf(Medal.FirstRun, Medal.Rain, Medal.Snow, Medal.Night),
            special.filter { it.earned }.map { it.medal }.toSet(),
        )
        assertEquals(12, Medal.entries.size)
        assertEquals(50, medals(listOf(run(50.0))).first { it.medal == Medal.Total100 }.percent)
    }

    @Test
    fun `records are the best of the runs that count`() {
        fun run(day: Int, meters: Double, sec: Long, kcal: Int = 100) = RunFacts(LocalDate.of(2026, 12, day), 9, meters, sec, kcal, "clear")
        assertEquals(emptyMap(), records(emptyList()))
        assertEquals(null, bestWeek(emptyList()))
        val long = run(1, 12_000.0, 4_800, 800)
        val fast = run(9, 5_000.0, 1_500)
        val slow = run(10, 6_000.0, 5_400)
        // A short dash is no pace to keep, and a record that never became a run is none at all.
        val dash = run(11, 400.0, 60)
        val none = run(12, 50.0, 5, 9_000)
        val all = listOf(slow, none, fast, dash, long)
        assertEquals(mapOf(Record.Longest to long, Record.Fastest to fast, Record.LongestTime to slow, Record.MostKcal to long), records(all))
        // The first to reach it keeps it.
        assertEquals(long, records(all + long.copy(day = LocalDate.of(2026, 12, 20)))[Record.Longest])
        assertEquals(LocalDate.of(2026, 11, 30) to 12_000.0, bestWeek(all)?.let { it.start to it.meters })
    }

    @Test
    fun `a new medal is the difference between before and after`() {
        val runs = List(10) { RunFacts(LocalDate.of(2026, 1, 1 + 7 * it.coerceAtMost(3)), 9, 9_900.0, 100, 700, "clear") }
        val last = RunFacts(LocalDate.of(2026, 6, 1), 9, 1_100.0, 100, 70, "clear")
        assertEquals(listOf(Medal.Total100), newMedals(runs, runs + last))
    }

    @Test
    fun `a record without running earns no streak day and no medal`() {
        fun run(meters: Double, sec: Long) = RunFacts(LocalDate.of(2026, 12, 28), 20, meters, sec, 0, "rain")
        assertFalse(run(0.0, 82).counts)
        assertTrue(medals(listOf(run(0.0, 82))).none { it.percent > 0 })
        // A long run without location counts, and so does a short measured one.
        assertTrue(run(0.0, 300).counts)
        assertTrue(run(100.0, 60).counts)
    }
}
