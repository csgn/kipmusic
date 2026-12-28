package dev.kipmusic.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals

/** The start screen of the app, like a phone turning on. */
class BootTest : ScreenTestBase() {
    private var ready by mutableStateOf(false)
    private var taps = 0

    private fun boot(animated: Boolean = true) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().clickable { taps++ })
            Boot(ready, animated)
        }
    }

    private fun shown() = rule.onAllNodes(androidx.compose.ui.test.hasText("kipmusic")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `it stays until everything is loaded and takes the touches`() {
        boot()
        rule.mainClock.advanceTimeBy(5_000)
        rule.onNodeWithText("kipmusic").assertIsDisplayed()
        rule.shot("Boot")
        rule.onRoot().performTouchInput { click() }
        assertEquals(0, taps)
        rule.runOnUiThread { ready = true }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(false, shown())
        rule.onRoot().performTouchInput { click() }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(1, taps)
    }

    @Test
    fun `it does not flash by when loading is fast`() {
        ready = true
        boot()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(true, shown())
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(false, shown())
    }

    @Test
    fun `without animations it leaves as soon as loading ends`() {
        ready = true
        boot(animated = false)
        rule.mainClock.advanceTimeBy(100)
        assertEquals(false, shown())
    }
}
