package dev.kipmusic.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.sp
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Settings
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.Release
import dev.kipmusic.device.UpdateNow
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.shot
import dev.kipmusic.song
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class PlayStripTest : ScreenTestBase() {
    private val said = mutableListOf<String>()
    private val commands = SaidCommands()
    private val playing = PlayerUi(song("a", "Morning Frost"), playing = true, positionMs = 60_000, durationMs = 180_000)
    private val loading = UpdateNow(UpdateStage.Loading, Release("0.13.0", "f", 40_000_000, null, "p"), 10_000_000)
    private val start = PlayOffer("Start music", "24 songs, shuffled") { said += "start" }

    private fun show(player: PlayerUi, offer: PlayOffer? = null, update: UpdateNow? = null) = design(Settings(style = AppStyle.Classic)) {
        PhoneFrame(null, tab = Tab.Calendar, above = { AboveMenus(player, offer, update, commands, { said += "open" }) { said += "update" } }) { KipText("page", 16.sp) }
    }

    @Test
    fun `the song playing is controlled right above the menus`() {
        show(playing)
        rule.shot("PlayStrip")
        val song = rule.onNodeWithContentDescription("Open player: Morning Frost").assertIsDisplayed()
        assertTrue(song.getUnclippedBoundsInRoot().bottom < rule.onNodeWithText("Calendar").getUnclippedBoundsInRoot().top)
        song.performClick()
        rule.onNodeWithContentDescription("Pause music").performClick()
        rule.onNodeWithContentDescription("Next song").performClick()
        assertEquals(listOf("open"), said)
        assertEquals(listOf("toggle", "next"), commands.said)
    }

    @Test
    fun `swiped to the side another song plays`() {
        show(playing)
        fun drag(x: Float) {
            rule.onNodeWithContentDescription("Open player: Morning Frost").performTouchInput { down(center); repeat(10) { moveBy(Offset(x / 10, 0f), 40) }; advanceEventTime(300); up() }
            rule.waitForIdle()
        }
        drag(-300f)
        drag(300f)
        assertEquals(listOf("next", "previous song"), commands.said)
        assertEquals(emptyList(), said)
    }

    @Test
    fun `the step of an update shares the card with the song`() {
        show(playing, update = loading)
        rule.shot("PlayStripUpdate")
        val step = rule.onNodeWithText("Version 0.13.0 is downloading").assertIsDisplayed()
        rule.onNodeWithText("25%").assertIsDisplayed()
        assertTrue(step.getUnclippedBoundsInRoot().bottom < rule.onNodeWithContentDescription("Open player: Morning Frost").getUnclippedBoundsInRoot().bottom)
        step.performClick()
        assertEquals(listOf("update"), said)
    }

    @Test
    fun `before the first song the music can be started`() {
        show(PlayerUi(), start)
        rule.onNodeWithContentDescription("Next song").assertDoesNotExist()
        rule.onNodeWithContentDescription("Start music, 24 songs, shuffled").performClick()
        assertEquals(listOf("start"), said)
    }

    @Test
    fun `without music only the update is shown`() {
        show(PlayerUi(), update = loading)
        rule.onNodeWithText("Version 0.13.0 is downloading").assertIsDisplayed()
        assertEquals(0, rule.onAllNodesWithText("Start music").fetchSemanticsNodes().size)
    }

    @Test
    fun `the card on home starts the music when nothing was played`() {
        design(Settings(style = AppStyle.Classic)) { PhoneFrame(null, tab = Tab.Home) { NowCard(PlayerUi(), { said += "open" }, {}, offer = start) } }
        rule.shot("NowStart")
        rule.onNodeWithText("Add music").assertDoesNotExist()
        rule.onNodeWithContentDescription("Start music, 24 songs, shuffled").performClick()
        assertEquals(listOf("start"), said)
    }
}
