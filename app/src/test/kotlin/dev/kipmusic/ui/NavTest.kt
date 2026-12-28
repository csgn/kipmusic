package dev.kipmusic.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavTest {
    private val stack = BackStack()
    private val now get() = stack.current.screen

    @Test
    fun `the back key returns all the way to home`() {
        stack.open(Screen.Library)
        stack.open(Screen.Player)
        assertTrue(stack.back())
        assertEquals(Screen.Library, now)
        assertTrue(stack.back())
        assertEquals(Screen.Home, now)
        assertFalse(stack.back())
    }

    @Test
    fun `reopening the open screen does not grow the stack`() {
        stack.open(Screen.Library)
        stack.open(Screen.Player)
        stack.open(Screen.Library)
        stack.back()
        assertEquals(Screen.Home, now)
    }

    @Test
    fun `the run stays open after a trip to the camera`() {
        stack.openOnly(Screen.Run)
        assertEquals(Screen.Home, stack.framed.screen)
        stack.open(Screen.Camera)
        assertEquals(Screen.Camera, stack.framed.screen)
        stack.back()
        assertEquals(Screen.Run, now)
    }

    @Test
    fun `the same screen opens on top with another record`() {
        stack.open(Screen.Photo, 1)
        stack.open(Screen.Memory, 7)
        stack.open(Screen.Photo, 2)
        stack.back()
        assertEquals(Route(Screen.Memory, 7), stack.current)
    }
}
