package dev.kipmusic.core

import org.junit.Test
import kotlin.test.assertEquals

class TrailTest {
    @Test
    fun `the length of a drawn route is the sum of its lines`() {
        // One thousandth of a degree north is 111.2 metres everywhere.
        val points = listOf(41.0 to 29.0, 41.001 to 29.0, 41.0 to 29.0)
        assertEquals(222.4, trailMeters(points), .1)
        // The same step east is shorter away from the equator.
        assertEquals(83.9, trailMeters(listOf(41.0 to 29.0, 41.0 to 29.001)), .1)
        assertEquals(0.0, trailMeters(points.take(1)))
        assertEquals(0.0, trailMeters(emptyList()))
    }

    @Test
    fun `a drawn route is written and read again`() {
        val points = listOf(41.0123456 to 29.5, -33.25 to -70.000004)
        assertEquals(listOf(41.01235 to 29.5, -33.25 to -70.0), trailOf(trailText(points)))
        assertEquals(emptyList(), trailOf(""))
        // One broken point makes the whole line wrong.
        for (broken in listOf("41,29;x", "41,29;95,10", "41,29;10,181", "41;29", "NaN,1;2,3")) assertEquals(emptyList(), trailOf(broken), broken)
    }
}
