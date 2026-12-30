package dev.kipmusic.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProgressTest {
    /** A Wednesday, so the week that started on Monday the 28th is not over. */
    private val today = LocalDate.of(2026, 12, 30)

    private fun run(day: LocalDate, km: Double, pace: Long = 360) = RunFacts(day, 8, km * 1000, (km * pace).toLong(), 100, "clear")

    /** A run in each of the last weeks, the last one in the week of [today]. */
    private fun weeks(vararg km: Double, pace: (Int) -> Long = { 360 }) =
        km.toList().mapIndexedNotNull { i, it -> if (it == 0.0) null else run(LocalDate.of(2026, 12, 28).minusWeeks(km.size - 1L - i), it, pace(i)) }

    @Test
    fun `the weeks before this one and this one are hills`() {
        val progress = progressOf(weeks(9.0, 4.0, 0.0, 6.0, 8.0, 3.0), today, Reach.Weeks4)
        assertEquals(listOf(4000.0, 0.0, 6000.0, 8000.0, 3000.0), progress.hills.map { it.meters })
        assertEquals(listOf(30, 7, 14, 21, 28), progress.hills.map { it.start.dayOfMonth })
        assertEquals(listOf(false, false, false, false, true), progress.hills.map { it.open })
        assertEquals(21_000.0, progress.meters)
        assertEquals(4, progress.count)
        assertEquals(8_000.0, progress.longest)
        assertEquals(13, progressOf(emptyList(), today, Reach.Weeks12).hills.size)
    }

    @Test
    fun `the last weeks are compared with the first ones without the open week`() {
        assertEquals(3000.0, progressOf(weeks(4.0, 5.0, 7.0, 8.0, 1.0), today, Reach.Weeks4).more)
        val twelve = progressOf(weeks(6.2, 8.1, 7.4, 11.0, 12.6, 0.0, 9.8, 13.5, 14.2, 12.9, 16.8, 18.4, 2.0), today, Reach.Weeks12)
        assertEquals(7400.0, twelve.more!!, 1e-6)
    }

    @Test
    fun `whoever has just begun has nothing to compare with`() {
        val progress = progressOf(weeks(0.0, 0.0, 7.0, 8.0, 1.0), today, Reach.Weeks4)
        assertNull(progress.more)
        assertNull(progress.paces)
        assertEquals(-4500.0, progressOf(weeks(4.0, 5.0, 0.0, 0.0, 1.0), today, Reach.Weeks4).more)
    }

    @Test
    fun `the pace of a part is that of its whole distance`() {
        val (before, after) = progressOf(weeks(2.0, 6.0, 5.0, 5.0, 9.0) { if (it == 0) 400 else if (it == 4) 200 else 360 - it * 10L }, today, Reach.Weeks4).paces!!
        assertEquals((2 * 400 + 6 * 350) / 8.0, before.perKm, .01)
        assertEquals(335.0, after.perKm, .01)
        // Too short to tell a pace.
        val short = progressOf(weeks(.5, 5.0, 5.0, 5.0, 5.0), today, Reach.Weeks4)
        assertNull(short.hills[0].pace)
        assertEquals(500.0, short.hills[0].meters)
        // A record without real running is no run.
        assertEquals(0, progressOf(listOf(RunFacts(today, 8, 20.0, 30, 1, "clear")), today, Reach.Weeks4).count)
    }

    @Test
    fun `a year is made of months`() {
        val progress = progressOf(listOf(run(LocalDate.of(2025, 11, 30), 9.0), run(LocalDate.of(2025, 12, 1), 3.0), run(LocalDate.of(2026, 11, 30), 4.0), run(today, 5.0)), today, Reach.Year)
        assertEquals(13, progress.hills.size)
        assertEquals(LocalDate.of(2025, 12, 1), progress.hills.first().start)
        assertEquals(listOf(3000.0, 4000.0, 5000.0), progress.hills.map { it.meters }.filter { it > 0 })
        assertTrue(progress.hills.last().open)
    }

    @Test
    fun `a week begins on the chosen day`() {
        assertEquals(LocalDate.of(2026, 12, 27), progressOf(emptyList(), today, Reach.Weeks4, mondayFirst = false).hills.last().start)
    }

    @Test
    fun `the ridge goes through every hill and never over it`() {
        val heights = listOf(6.0, 8.0, 7.0, 12.0, 0.0, 9.0, 9.0, 18.0)
        val ridge = Ridge(heights)
        heights.forEachIndexed { i, it -> assertEquals(it, ridge.at(i.toDouble()), 1e-9) }
        for (i in 0 until heights.lastIndex) for (k in 0..20) {
            val (a, b) = heights[i] to heights[i + 1]
            assertTrue(ridge.at(i + k / 20.0) in minOf(a, b) - 1e-9..maxOf(a, b) + 1e-9)
        }
        assertEquals(6.0, ridge.at(-1.0))
        assertEquals(18.0, ridge.at(99.0))
        assertEquals(4.0, Ridge(listOf(4.0)).at(.5))
    }
}
