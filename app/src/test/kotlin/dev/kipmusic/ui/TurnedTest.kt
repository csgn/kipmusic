package dev.kipmusic.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.sp
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Settings
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals

class TurnedTest : ScreenTestBase() {
    private val stack = BackStack(listOf(Route(Screen.Calendar), Route(Screen.Player)))
    private val events = mutableListOf<String>()
    private var shown by mutableStateOf(true)

    private fun show() = design(Settings(style = AppStyle.Classic)) {
        if (shown) Turned(stack.current, stack.below) { route, _ ->
            DisposableEffect(Unit) { events += "in ${route.screen}"; onDispose { events += "out ${route.screen}" } }
            if (route.screen == Screen.Player) Column(Modifier.fillMaxSize().pulledDown { stack.back() }.verticalScroll(rememberScrollState())) { repeat(40) { KipText("player $it", 20.sp) } }
            else KipText("the calendar", 40.sp)
        }
    }

    private fun pull(by: Float) = rule.onRoot().performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, by / 10), 40) }; advanceEventTime(300) }
    private fun up() { rule.onRoot().performTouchInput { up() }; rule.waitForIdle() }

    @Test
    fun `the page below is seen while the player is pulled down and goes when it comes back`() {
        show()
        rule.waitForIdle()
        assertEquals(listOf("in Player"), events)
        pull(120f)
        rule.waitForIdle()
        assertEquals(listOf("in Player", "in Calendar"), events)
        // It cannot be used yet.
        rule.onNodeWithText("the calendar").assertDoesNotExist()
        rule.shot("PulledDown")
        up()
        assertEquals(listOf("in Player", "in Calendar", "out Calendar"), events)
        assertEquals(Screen.Player, stack.current.screen)
    }

    @Test
    fun `the page below stays the same when the player is gone`() {
        show()
        pull(600f)
        up()
        assertEquals(Screen.Calendar, stack.current.screen)
        // It was not built a second time, so nothing flashes.
        assertEquals(listOf("in Player", "in Calendar", "out Player"), events)
        rule.onNodeWithText("the calendar").assertIsDisplayed()
    }
}
