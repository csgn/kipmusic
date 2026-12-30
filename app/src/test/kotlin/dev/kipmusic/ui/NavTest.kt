package dev.kipmusic.ui

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavTest {
    @Test
    fun `the page below is the one the back key leads to`() {
        val stack = BackStack()
        assertEquals(null, stack.below)
        stack.open(Screen.Calendar)
        assertEquals(Route(Screen.Home), stack.below)
        stack.open(Screen.Player)
        assertEquals(Route(Screen.Calendar), stack.below)
        stack.openOnly(Screen.Run)
        stack.open(Screen.Player)
        // The run screen is not on the phone.
        assertEquals(null, stack.below)
    }

    @Test
    fun `an open screen belongs to the menu it was opened from`() {
        val stack = BackStack()
        assertEquals(Tab.Home, stack.tab)
        stack.openOnly(Screen.Library)
        stack.open(Screen.Player)
        stack.open(Screen.Headset)
        assertEquals(Tab.Music, stack.tab)
        stack.openOnly(Screen.Run)
        stack.open(Screen.Library)
        assertEquals(Tab.Run, stack.tab)
        stack.openOnly(Screen.More)
        stack.open(Screen.Settings)
        assertEquals(Tab.More, stack.tab)
        stack.drop(Screen.More)
        assertTrue(stack.back())
        assertEquals(Screen.Home, stack.current.screen)
        for (screen in Screen.entries) BackStack(listOf(Route(screen, 1))).tab
    }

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
