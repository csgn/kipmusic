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
import dev.kipmusic.data.online
import dev.kipmusic.device.Offline
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.Release
import dev.kipmusic.device.UpdateNow
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.shot
import dev.kipmusic.song
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
    fun `a song that cannot play says so on every page`() {
        show(playing.copy(playing = false, trouble = Offline.Mobile))
        rule.onNodeWithContentDescription("Open player: Morning Frost").assertIsDisplayed()
        rule.shot("PlayStripMobile")
    }

    @Test
    fun `pulled up it opens the player, a short pull lets it back`() {
        show(playing)
        val song = rule.onNodeWithContentDescription("Open player: Morning Frost")
        val before = song.getUnclippedBoundsInRoot().top
        song.performTouchInput { down(center); repeat(6) { moveBy(Offset(0f, -6f), 40) }; advanceEventTime(300); up() }
        rule.waitForIdle()
        assertEquals(emptyList(), said)
        assertEquals(before, song.getUnclippedBoundsInRoot().top)
        song.performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, -30f), 40) }; advanceEventTime(300); up() }
        rule.waitForIdle()
        assertEquals(listOf("open"), said)
        // It can begin on a key as well, which is not pressed by it.
        rule.onNodeWithContentDescription("Pause music").performTouchInput { down(center); repeat(5) { moveBy(Offset(0f, -25f), 8) }; up() }
        rule.waitForIdle()
        assertEquals(listOf("open", "open"), said)
        song.performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, 30f), 20) }; up() }
        rule.waitForIdle()
        assertEquals(listOf("open", "open"), said)
        assertEquals(emptyList(), commands.said)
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
    fun `the first song prefers what is on the phone`() {
        val songs = listOf(song("a", "A").copy(id = 1, file = "online:a"), song("b", "B").copy(id = 2), song("c", "C").copy(id = 3, file = "online:c"))
        assertEquals(setOf(2L), (1..20).mapNotNull { firstSong(songs) }.toSet())
        assertEquals(setOf(1L, 3L), (1..60).mapNotNull { firstSong(songs.filter { it.online }) }.toSet())
        assertNull(firstSong(emptyList()))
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
