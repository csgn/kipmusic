package dev.kipmusic.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorldTest {
    private val now = Instant.parse("2026-12-28T13:10:00Z")
    private val istanbul = ZoneId.of("Europe/Istanbul")

    @Test
    fun `without a chosen city the zone of the phone is used`() {
        val world = worldOf(null, Dst.Auto, istanbul, null, now)
        assertEquals("Istanbul", world.name)
        assertEquals("2026-12-28T16:10", world.time(now).toString())
        assertEquals(30.0, worldOf(null, Dst.Auto, istanbul, 36.9 to 30.0, now).lon)
    }

    @Test
    fun `a city brings its own time and sun`() {
        val world = worldOf(City.Berlin, Dst.Auto, istanbul, 41.0 to 29.0, now)
        assertEquals("2026-12-28T14:10", world.time(now).toString())
        assertEquals("+1", world.offsetText(now))
        assertEquals(15.8, world.sun(now).set, .25)
    }

    @Test
    fun `daylight saving is switched by hand`() {
        assertEquals("2026-12-28T15:10", worldOf(City.Berlin, Dst.On, istanbul, null, now).time(now).toString())
        val summer = Instant.parse("2026-07-01T12:00:00Z")
        assertEquals("2026-07-01T13:00", worldOf(City.Berlin, Dst.Off, istanbul, null, summer).time(summer).toString())
        // Where there is no daylight saving the choice changes nothing.
        assertEquals("2026-12-28T22:10", worldOf(City.Tokyo, Dst.On, istanbul, null, now).time(now).toString())
    }

    @Test
    fun `the next clock change`() {
        assertEquals(LocalDate.of(2027, 3, 28) to true, nextShift(ZoneId.of("Europe/Berlin"), now))
        assertEquals(LocalDate.of(2027, 4, 4) to false, nextShift(ZoneId.of("Australia/Sydney"), now))
        assertNull(nextShift(istanbul, now))
    }

    @Test
    fun `time format`() {
        assertEquals("14:05", clockText(14.0833, false))
        assertEquals("2:05 PM", clockText(14.0833, true))
        assertEquals("12:00 AM", clockText(0.0, true))
    }

    @Test
    fun `review of the week`() {
        fun run(day: Int, km: Double) = RunFacts(LocalDate.of(2026, 12, day), 9, km * 1000, (km * 360).toLong(), 100, "clear")
        val week = weekOf(listOf(run(20, 9.0), run(22, 3.2), run(25, 7.2), run(25, 1.0), run(28, 6.4)), LocalDate.of(2026, 12, 21))
        assertEquals(3, week.count)
        assertEquals(11_400.0, week.meters, .01)
        assertEquals(listOf(0.0, 3200.0, 0.0, 0.0, 8200.0, 0.0, 0.0), week.days)
        assertEquals(4, week.best)
        assertNull(weekOf(emptyList(), LocalDate.of(2026, 12, 21)).best)
        assertTrue(week.kcal == 300)
    }
}
