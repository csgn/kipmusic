package dev.kipmusic.core

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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

    private val a = 41.0 to 29.0
    private val b = 41.01 to 29.0
    private val c = 41.01 to 29.01
    private val bend = 41.005 to 29.002

    @Test
    fun `a route follows the streets between its stops`() {
        val two = Trail() + a + b
        // Until the streets are known the way is a straight line.
        assertEquals(a to b, two.waiting)
        assertEquals(listOf(a, b), two.line)
        val along = two.led(a to b, listOf(a, bend, b))
        assertNull(along.waiting)
        assertEquals(listOf(a, bend, b), along.line)
        assertTrue(along.meters > two.meters)
        assertFalse(along.straight)

        // One straight street is a street too.
        assertFalse(two.led(a to b, listOf(a, b)).straight)
        assertEquals(two.meters, two.led(a to b, listOf(a, b)).meters, .5)

        val three = along + c
        assertEquals(b to c, three.waiting)
        assertEquals(listOf(a, bend, b, c), three.line)
        // No street was found: the line stays straight and that is known.
        val torn = three.led(b to c, null)
        assertNull(torn.waiting)
        assertTrue(torn.straight)
        assertEquals(b to c, torn.again().waiting)
        assertEquals(listOf(a, bend, b), torn.back().line)
        assertEquals(listOf(a), torn.back().back().stops)
        // An answer that comes after its stop was taken back changes nothing.
        assertEquals(along, along.led(b to c, listOf(b, c)))
    }

    @Test
    fun `a route with streets is written and read again`() {
        val trail = (Trail() + a + b + c).led(a to b, listOf(a, bend, b)).led(b to c, null)
        assertEquals(trail, Trail.of(trail.text()))
        assertEquals(Trail() + a + b, Trail.of((Trail() + a + b).text()))
        assertEquals(Trail(), Trail.of(""))
        // Routes were once only their stops joined by straight lines. They stay as they were.
        val old = Trail.of("41.00000,29.00000;41.01000,29.00000")
        assertEquals(listOf(a, b), old.line)
        assertNull(old.waiting)
        for (broken in listOf("x", "41,29;95,10", "41,29;42,29|41,29|1,2;3,4")) assertEquals(Trail(), Trail.of(broken), broken)
    }

    @Test
    fun `a route has an end`() {
        var trail = Trail()
        repeat(TRAIL_POINTS + 5) { trail += a }
        assertEquals(TRAIL_POINTS, trail.stops.size)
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
