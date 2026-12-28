package dev.kipmusic.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavTest {
    @Test
    fun `geri tusu calardan muzige doner`() {
        val stack = BackStack()
        stack.open(Screen.Player)
        assertTrue(stack.back())
        assertEquals(Screen.Library, stack.current)
        assertFalse(stack.back())
    }

    @Test
    fun `kulakliktan geri calara doner`() {
        val stack = BackStack()
        stack.open(Screen.Player)
        stack.open(Screen.Headset)
        stack.back()
        assertEquals(Screen.Player, stack.current)
    }

    @Test
    fun `acik ekran yeniden acilinca yigin buyumez`() {
        val stack = BackStack()
        stack.open(Screen.Player)
        stack.open(Screen.Library)
        assertEquals(Screen.Library, stack.current)
        assertFalse(stack.back())
    }
}
