package dev.kipmusic.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import dev.kipmusic.core.Reach
import dev.kipmusic.core.RunFacts
import dev.kipmusic.core.progressOf
import dev.kipmusic.core.weekOf
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Settings
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.shot
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals

class ProgressScreenTest : ScreenTestBase() {
    /** Kilometres of thirteen weeks, the last one is the open week of the 28th of December. */
    private val km = listOf(6.2, 8.1, 7.4, 11.0, 12.6, 0.0, 9.8, 13.5, 14.2, 12.9, 16.8, 18.4, 7.2)
    private val runs = km.mapIndexedNotNull { i, it -> if (it == 0.0) null else RunFacts(LocalDate.of(2026, 10, 5).plusWeeks(i.toLong()), 8, it * 1000, (it * (412 - i * 5)).toLong(), 300, "clear") }
    private val classic = Settings(style = AppStyle.Classic)
    private val said = mutableListOf<String>()

    private fun show(runs: List<RunFacts> = this.runs, settings: Settings = classic) = design(settings) {
        PhoneFrame(null, tab = Tab.Home) { ProgressScreen(runs) { said += "back" } }
    }

    private fun see(text: String) = rule.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    @Test
    fun `the page tells how much more is run and shows the last whole week`() {
        show()
        rule.onNodeWithText("7.4 km more per week").assertIsDisplayed()
        rule.onNodeWithText("December 21 - December 27").assertIsDisplayed()
        rule.onNodeWithText("1 run. Highest hill").assertIsDisplayed()
        rule.shot("Progress")
        see("40 sec faster")
        see("Per km. Higher points are faster.")
        see("138.1 km")
        rule.shot("ProgressEnd")
        rule.onNodeWithContentDescription("Back").performScrollTo().performClick()
        assertEquals(listOf("back"), said)
    }

    @Test
    fun `a touched hill and the keys choose a week`() {
        show()
        rule.onNodeWithTag("hills").performTouchInput { click(percentOffset(.06f, .8f)) }
        rule.onNodeWithText("October 5 - October 11").assertIsDisplayed()
        rule.shot("ProgressFirst")
        rule.onNodeWithContentDescription("Next").performClick()
        rule.onNodeWithText("October 12 - October 18").assertIsDisplayed()
        rule.onNodeWithTag("hills").performTouchInput { swipe(percentOffset(.1f, .8f), percentOffset(.94f, .8f)) }
        rule.onNodeWithText("This week").assertIsDisplayed()
        rule.onNodeWithTag("hills").performTouchInput { click(percentOffset(.45f, .8f)) }
        rule.onAllNodesWithText("No runs").assertCountEquals(2)
    }

    @Test
    fun `a year is shown in months`() {
        show()
        click("4 weeks")
        rule.onNodeWithText("December 21 - December 27").assertIsDisplayed()
        click("1 year")
        rule.onNodeWithText("November 2026").assertIsDisplayed()
        // Nothing was run in the first months.
        rule.onNodeWithText("12 runs, 138.1 km").assertIsDisplayed()
        rule.shot("ProgressYear")
    }

    @Test
    fun `the first run stands on a hill of this week`() {
        show(runs.takeLast(1))
        rule.onNodeWithText("This week").assertIsDisplayed()
        rule.onNodeWithText("1 run, 7.2 km").assertIsDisplayed()
        rule.shot("ProgressNew")
    }

    @Test
    fun `without runs the page says what comes here`() {
        show(emptyList())
        rule.onNodeWithText("Every run makes a hill here.", substring = true).assertIsDisplayed()
        rule.onNodeWithTag("hills").assertDoesNotExist()
    }

    @Test
    fun `speed in miles is compared too`() {
        show(settings = classic.copy(mile = true, speed = true))
        see("0.6 mph faster")
    }

    @Test
    fun `the first page leads to the progress`() {
        val progress = progressOf(runs, LocalDate.of(2026, 12, 28), Reach.Weeks12)
        design(classic) {
            PhoneFrame(null, tab = Tab.Home, front = true) { ClassicHome(5, null, HERE, null, null, PlayerUi(), weekOf(runs, LocalDate.of(2026, 12, 28)), { said += it.name }, {}, progress = progress) }
        }
        see("7.4 km more per week")
        rule.shot("ProgressHome")
        click("Progress")
        assertEquals(listOf("Progress"), said)
    }
}
