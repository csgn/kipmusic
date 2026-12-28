package dev.kipmusic.core

import kotlin.test.Test
import kotlin.test.assertEquals

class TextTest {
    @Test
    fun `time text`() {
        assertEquals("0:59", timeText(59))
        assertEquals("29:18", timeText(1758))
        assertEquals("1:01:01", timeText(3661))
        assertEquals("0:00", timeText(-4))
    }

    @Test
    fun `the text colour is readable`() {
        assertEquals(0x000000, textOn(0x6E97FF))
        assertEquals(0xFFFFFF, textOn(0x1D3B73))
        assertEquals(21.0, contrast(0, 0xFFFFFF), 0.01)
    }
}
