package dev.kipmusic.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavTest {
    private val stack = BackStack()
    private val now get() = stack.current.screen

    @Test
    fun `geri tusu ana ekrana kadar doner`() {
        stack.open(Screen.Library)
        stack.open(Screen.Player)
        assertTrue(stack.back())
        assertEquals(Screen.Library, now)
        assertTrue(stack.back())
        assertEquals(Screen.Home, now)
        assertFalse(stack.back())
    }

    @Test
    fun `acik ekran yeniden acilinca yigin buyumez`() {
        stack.open(Screen.Library)
        stack.open(Screen.Player)
        stack.open(Screen.Library)
        stack.back()
        assertEquals(Screen.Home, now)
    }

    @Test
    fun `kosudan kameraya gidip donunce kosu acik kalir`() {
        stack.openOnly(Screen.Run)
        assertEquals(Screen.Home, stack.framed.screen)
        stack.open(Screen.Camera)
        assertEquals(Screen.Camera, stack.framed.screen)
        stack.back()
        assertEquals(Screen.Run, now)
    }

    @Test
    fun `ayni ekran baska kayitla ustte acilir`() {
        stack.open(Screen.Photo, 1)
        stack.open(Screen.Memory, 7)
        stack.open(Screen.Photo, 2)
        stack.back()
        assertEquals(Route(Screen.Memory, 7), stack.current)
    }
}
