package dev.kipmusic.core

import dev.kipmusic.core.HeadsetAction.Favorite
import dev.kipmusic.core.HeadsetAction.Next
import dev.kipmusic.core.HeadsetAction.PlayPause
import dev.kipmusic.core.HeadsetAction.Previous
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HeadsetTest {
    @Test
    fun `single double and triple press`() {
        val taps = TapCounter()
        assertNull(taps.press(0))
        assertNull(taps.timeout(399))
        assertEquals(Press.Single, taps.timeout(400))
        assertNull(taps.timeout(900))

        taps.press(1000)
        taps.press(1300)
        assertEquals(Press.Double, taps.timeout(1700))

        taps.press(2000)
        taps.press(2300)
        assertEquals(Press.Triple, taps.press(2600))
        assertNull(taps.timeout(3000))
    }

    @Test
    fun `default actions`() {
        assertEquals(Next, HeadsetMap().actionFor(Press.Double))
        assertEquals(Previous, HeadsetMap().actionFor(Press.Triple))
        assertTrue(Next in HeadsetMap.DoubleOptions && Previous in HeadsetMap.TripleOptions)
    }

    @Test
    fun `a single press cannot be changed`() {
        assertEquals(PlayPause, HeadsetMap(Favorite, Favorite).actionFor(Press.Single))
    }
}
