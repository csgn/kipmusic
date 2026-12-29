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

    private fun Trail.straightened(): Trail = generateSequence(this) { trail -> trail.waiting?.let { trail.led(it, null) } }.last()

    @Test
    fun `there and back doubles the way`() {
        val out = (Trail() + a + b).led(a to b, listOf(a, bend, b))
        val both = out.by(Return.Same)
        assertEquals(listOf(a, bend, b, bend, a), both.line)
        assertEquals(out.meters * 2, both.meters, .001)
        assertNull(both.waiting)
        assertEquals(out, both.by(Return.None))
    }

    @Test
    fun `a round leads from the last stop to the start`() {
        val out = (Trail() + a + b + c).straightened()
        val round = out.by(Return.Round)
        assertEquals(c to a, round.waiting)
        val whole = round.led(c to a, listOf(c, bend, a))
        assertEquals(listOf(a, b, c, bend, a), whole.line)
        // One more stop goes before the way home.
        val more = whole + (41.02 to 29.01)
        assertEquals(c to (41.02 to 29.01), more.waiting)
        assertEquals(a, more.line.last())
        assertEquals(out.stops, whole.back().stops + c)
        assertEquals(b to a, whole.back().waiting)
        assertEquals(out, whole.by(Return.None))
        // The start alone has no way home.
        assertNull((Trail(home = Return.Round) + a).waiting)
    }

    @Test
    fun `a moved stop asks for the ways beside it again`() {
        val trail = (Trail() + a + b + c).straightened()
        val d = 41.02 to 29.02
        val moved = trail.moved(1, d)
        assertEquals(listOf(a, d, c), moved.stops)
        assertEquals(listOf(true, true), moved.ways.map { it.isEmpty() })
        assertEquals(listOf(false, true), trail.moved(2, d).ways.map { it.isEmpty() })
        // The way home of a round starts at the last stop and ends at the first.
        val round = trail.by(Return.Round).straightened()
        assertEquals(listOf(true, false, true), round.moved(0, d).ways.map { it.isEmpty() })
        assertEquals(listOf(false, true, true), round.moved(2, d).ways.map { it.isEmpty() })
        assertEquals(trail, trail.moved(7, d))
    }

    @Test
    fun `a stop is taken out of the middle`() {
        val trail = (Trail() + a + b + c).noted(1, "Rest").noted(2, "Water").straightened()
        val less = trail.without(1)
        assertEquals(listOf(a, c), less.stops)
        assertEquals(a to c, less.waiting)
        assertEquals("Water", less.noteOf(1))
        assertEquals(listOf(a, b), trail.without(2).stops)
        assertNull(trail.without(2).waiting)
    }

    @Test
    fun `the route starts where the runner is`() {
        assertEquals(listOf(a), Trail().from(a).stops)
        val trail = (Trail() + a + b).noted(1, "Rest").straightened()
        // The phone is never exact, a few steps change nothing.
        assertEquals(trail, trail.from(41.0002 to 29.0))
        val near = trail.from(41.002 to 29.0)
        assertEquals(listOf(41.002 to 29.0, b), near.stops)
        assertEquals("Rest", near.noteOf(1))
        // A route of another city is not joined to this place.
        assertEquals(Trail(listOf(40.0 to 32.0), home = Return.Round), trail.by(Return.Round).from(40.0 to 32.0))
    }

    @Test
    fun `every stop is a checkpoint and the last one is the finish`() {
        val trail = (Trail() + a + b + c).noted(1, "Rest here").straightened()
        val one = trail.checkpoints
        assertEquals(listOf(b, c), one.map { it.at })
        assertEquals(listOf(1, 2), one.map { it.number })
        assertEquals(listOf(false, true), one.map { it.finish })
        assertEquals("Rest here", one[0].note)
        assertEquals(1111.9, one[0].meters, .5)
        assertEquals(trail.meters, one[1].meters, .001)
        // Whoever comes back finishes at the start.
        for (home in listOf(Return.Same, Return.Round)) {
            val back = trail.by(home).straightened()
            assertEquals(listOf(b, c, a), back.checkpoints.map { it.at }, home.name)
            assertEquals(listOf(false, false, true), back.checkpoints.map { it.finish })
            assertEquals(back.meters, back.checkpoints.last().meters, .001)
        }
        assertEquals(emptyList(), (Trail() + a).by(Return.Same).checkpoints)
    }

    @Test
    fun `the way home and the notes are written and read again`() {
        val trail = (Trail() + a + b + c).noted(1, "Dinlen; 5|dk #1 %").noted(2, "Çay").by(Return.Round).straightened()
        assertEquals(trail, Trail.of(trail.text()))
        assertEquals(trail.by(Return.Same), Trail.of(trail.by(Return.Same).text()))
        assertEquals(Trail(), Trail.of(trail.text().replace("Round", "Sideways")))
        // A route without them looks as it did before.
        assertFalse('#' in (Trail() + a + b).text())
    }

    /** Walks along a line in steps of about ten metres. */
    private fun TrailGuide.walk(vararg points: Pair<Double, Double>) = points.toList().zipWithNext { from, to ->
        val steps = (trailMeters(listOf(from, to)) / 10).toInt()
        for (i in 1..steps) fix(from.first + (to.first - from.first) * i / steps, from.second + (to.second - from.second) * i / steps)
    }

    @Test
    fun `the next checkpoint comes nearer and is reached`() {
        val guide = TrailGuide((Trail() + a + b + c).noted(1, "Rest").straightened())
        assertEquals(1, guide.next!!.number)
        guide.walk(a, 41.005 to 29.0)
        assertEquals(556.0, guide.left, 12.0)
        assertNull(guide.reached)
        guide.walk(41.005 to 29.0, b)
        assertEquals("Rest", guide.reached!!.note)
        assertEquals(2, guide.next!!.number)
        guide.walk(b, c)
        assertTrue(guide.reached!!.finish)
        assertNull(guide.next)
        assertEquals(0.0, guide.left)
    }

    @Test
    fun `the way back is not taken for the way there`() {
        val guide = TrailGuide((Trail() + a + b).by(Return.Same).straightened())
        guide.walk(a, 41.008 to 29.0)
        // A location that jumps back a little is not the way home.
        guide.fix(41.0078, 29.0)
        assertEquals(1, guide.next!!.number)
        assertEquals(245.0, guide.left, 15.0)
        guide.walk(41.008 to 29.0, b, 41.005 to 29.0)
        assertTrue(guide.next!!.finish)
        assertEquals(556.0, guide.left, 15.0)
    }

    @Test
    fun `a round does not end where it starts`() {
        val guide = TrailGuide((Trail() + a + b + c).by(Return.Round).straightened())
        guide.fix(a.first, a.second)
        assertEquals(1, guide.next!!.number)
        assertNull(guide.reached)
    }

    @Test
    fun `a shortcut leaves the skipped checkpoints behind`() {
        val d = 41.0 to 29.01
        val guide = TrailGuide((Trail() + a + b + c + d).straightened())
        guide.walk(a, 41.002 to 29.0, 41.002 to 29.01)
        assertTrue(guide.next!!.finish)
        assertEquals(222.0, guide.left, 15.0)
    }

    @Test
    fun `a run that goes on finds its place on the route`() {
        val trail = (Trail() + a + b).by(Return.Same).straightened()
        val guide = TrailGuide(trail, trail.meters * .75)
        assertTrue(guide.next!!.finish)
        guide.fix(41.005, 29.0)
        assertEquals(556.0, guide.left, 12.0)
    }
}
