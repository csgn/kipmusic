package dev.kipmusic.ui

import dev.kipmusic.device.PlayerUi
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Settings

import dev.kipmusic.shot
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class GuideTest : ScreenTestBase() {
    private var ready by mutableStateOf(true)
    private var popup by mutableStateOf(false)
    private val said = mutableListOf<String>()

    private fun open() = rule.setContent {
        Dressed(Settings()) {
            val guide = remember { Guide() }
            CompositionLocalProvider(LocalGuide provides guide) {
                Box(Modifier.fillMaxSize()) {
                    PhoneFrame(null, tab = Tab.Run) {
                        SetupScreen(Settings().goal, "14", dev.kipmusic.data.Music(listOf(a), dev.kipmusic.data.Lists()), ListRef.All, KeyTheme(), { said += "goal" }, {}, {}) { said += "run" }
                        Popup(popup) { Sheet("A sheet", {}) {} }
                    }
                    GuideLayer(guide, Screen.Setup, ready) { all -> said += if (all) "off" else "seen"; ready = false }
                }
            }
        }
    }

    private val steps = Tip.entries.filter { it.screen == Screen.Setup }
    private fun title(tip: Tip) = dev.kipmusic.testContext.getString(tip.title)
    private fun seeCard(tip: Tip) = rule.onNodeWithText(dev.kipmusic.testContext.getString(tip.text)).assertIsDisplayed()

    private fun settle() { rule.waitForIdle(); rule.mainClock.advanceTimeBy(1_000); rule.waitForIdle() }

    @Test
    fun `the guide goes from part to part and ends`() {
        open()
        settle()
        assertTrue(steps.size > 2)
        steps.forEachIndexed { i, tip ->
            seeCard(tip)
            rule.shot("Guide$i")
            click(if (i == steps.lastIndex) "Done" else "Next")
            settle()
        }
        assertEquals(listOf("seen"), said)
        rule.onNodeWithText("Next").assertDoesNotExist()
    }

    @Test
    fun `the screen below is not touched meanwhile`() {
        open()
        settle()
        rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(width * .85f, height * .2f)) }
        settle()
        assertEquals(emptyList(), said)
        seeCard(steps[0])
    }

    @Test
    fun `it can be closed here or for good`() {
        open()
        settle()
        rule.onNodeWithContentDescription("Close").performClick()
        settle()
        assertEquals(listOf("seen"), said)
        ready = true
        settle()
        click("Turn off all")
        assertEquals(listOf("seen", "off"), said)
    }

    @Test
    fun `an open sheet comes first`() {
        popup = true
        open()
        settle()
        rule.onNodeWithText("Next").assertDoesNotExist()
        popup = false
        settle()
        seeCard(steps[0])
    }

    @Test
    fun `the guide stands beside each part of the run screen`() {
        var size by mutableStateOf(dev.kipmusic.data.ScreenSize.Medium)
        rule.setContent {
            Dressed(Settings(size = size)) {
                val guide = remember { Guide() }
                CompositionLocalProvider(LocalGuide provides guide) {
                    RunScreen(dev.kipmusic.device.RunNow(1, Settings().goal, 3420.0, 1180, 1200, kmh = 10.4), RunMode.Normal, PlayerUi(a, ListRef.All, true, 84_000, 217_000), "All songs", SaidCommands(), "Moda", null, null, 20, RunActions(), false)
                    androidx.compose.runtime.key(size) { GuideLayer(guide, Screen.Run, true) {} }
                }
            }
        }
        for (one in dev.kipmusic.data.ScreenSize.entries) {
            rule.runOnUiThread { size = one }
            for (tip in Tip.entries.filter { it.screen == Screen.Run }) {
                settle()
                seeCard(tip)
                rule.shot("GuideRun$one${tip.name}")
                click(if (tip == Tip.RunPause) "Done" else "Next")
            }
        }
    }

    @Test
    fun `every guided screen has its parts`() {
        assertEquals(setOf(Screen.Home, Screen.Setup, Screen.Run, Screen.Library, Screen.Player, Screen.Calendar, Screen.More, Screen.Wardrobe, Screen.Water, Screen.Trail, Screen.Summary, Screen.Profile, Screen.Gallery, Screen.Podcast, Screen.Progress), Tip.entries.map { it.screen }.toSet())
    }
}
