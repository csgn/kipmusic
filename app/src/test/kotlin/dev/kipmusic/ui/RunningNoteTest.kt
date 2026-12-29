package dev.kipmusic.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The steps of the note on the start screen. It runs to the left. */
class RunningNoteTest {
    private val round = List(100) { stride(it / 100f, 1f) }

    @Test
    fun `no foot goes under the road`() {
        for (effort in listOf(0f, .3f, .7f, 1f)) for (i in 0 until 100) for (leg in stride(i / 100f, effort)) assertTrue(leg.low <= GROUND + .01f, "$effort $i ${leg.low}")
    }

    @Test
    fun `one foot carries the runner and both are in the air between the steps`() {
        val onRoad = round.map { legs -> legs.count { it.low > GROUND - .3f } }
        assertTrue(onRoad.none { it == 2 })
        val carried = onRoad.count { it == 1 }
        assertTrue(carried in 35..75, "$carried of 100")
    }

    @Test
    fun `a foot on the road goes back with it`() {
        for (side in 0..1) for (i in 0 until 100) {
            val (now, next) = round[i][side] to round[(i + 1) % 100][side]
            if (now.low > GROUND - .1f && next.low > GROUND - .1f) assertTrue(next.ankle.x > now.ankle.x, "$side $i")
        }
    }

    @Test
    fun `at rest it is the app icon`() {
        val (rear, front) = stride(.4f, 0f)
        assertEquals(44.43f, rear.ankle.y, .01f)
        assertEquals(36.86f, front.ankle.y, .01f)
    }
}
