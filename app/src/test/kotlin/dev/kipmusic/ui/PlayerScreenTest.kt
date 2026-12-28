package dev.kipmusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.data.Song
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.shot
import org.junit.Test
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerScreenTest : ScreenTestBase() {
    private val commands = SaidCommands()
    private val events = mutableListOf<String>()
    private var empty = false
    private var ui by mutableStateOf(PlayerUi())

    private fun ui(song: Song) = PlayerUi(song, ListRef.All, true, 84_000, song.durationSec * 1000)

    private fun show(first: PlayerUi = ui(a)) {
        ui = first
        design { PlayerScreen(ui, "All songs", commands, { events += "library" }, { events += "headset" }, empty) { events += "add" } }
    }

    private fun key(label: String) = rule.onNodeWithContentDescription(label)

    @Test
    fun `the player looks like the design`() {
        show()
        rule.onNodeWithText("1:24").assertIsDisplayed()
        rule.onNodeWithText("3:37").assertIsDisplayed()
        rule.shot("Player")
    }

    @Test
    fun `a very long title does not move the keys`() {
        show()
        val before = key("Pause music").getUnclippedBoundsInRoot().top
        ui = ui(a.copy(title = "After the Bridge ".repeat(20), artist = ""))
        rule.waitForIdle()
        assertEquals(before, key("Pause music").getUnclippedBoundsInRoot().top)
        rule.shot("PlayerLong")
    }

    @Test
    fun `a recording over an hour is readable`() {
        show(ui(a.copy(durationSec = 3661)))
        rule.onNodeWithText("1:01:01").assertIsDisplayed()
    }

    @Test
    fun `dragging sends once on release`() {
        show()
        key("Song position").performTouchInput { swipeRight() }
        assertEquals(1, commands.said.size)
        assertTrue(commands.said.single().removePrefix("seek ").toLong() > 200_000)
    }

    @Test
    fun `the position can be changed with a screen reader`() {
        show()
        key("Song position").performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        assertEquals(listOf("seek 108500"), commands.said)
    }

    @Test
    fun `repeat announces three states`() {
        show()
        for ((now, name, next) in listOf(
            Triple(Repeat.Off, "Off", Repeat.All), Triple(Repeat.All, "List", Repeat.One), Triple(Repeat.One, "Song", Repeat.Off),
        )) {
            ui = ui.copy(repeat = now)
            key("Repeat").assert(hasStateDescription(name)).performClick()
            assertEquals("repeat $next", commands.said.last())
        }
        ui = ui.copy(shuffle = true, repeat = Repeat.One)
        rule.shot("PlayerRepeat")
    }

    @Test
    fun `the keys send their commands`() {
        show()
        listOf("Pause music", "Next song", "Previous song", "Shuffle", "Add to favourites").forEach { key(it).performClick() }
        assertEquals(listOf("toggle", "next", "previous", "shuffle true", "favorite"), commands.said)
        key("Open library, playing from: All songs").performClick()
        click("Headphone buttons")
        assertEquals(listOf("library", "headset"), events)
    }

    @Test
    fun `there is a way out without a playing song`() {
        show(PlayerUi())
        key("Open library, playing from: All songs").performClick()
        assertEquals(listOf("library"), events)
    }

    @Test
    fun `without any music the only way is adding some`() {
        empty = true
        show(PlayerUi())
        rule.shot("PlayerEmpty")
        key("Play music").assertDoesNotExist()
        click("Add music")
        assertEquals(listOf("add"), events)
    }

    @Test
    @Config(qualifiers = "en-rUS-w844dp-h390dp-land-xhdpi")
    fun `the lowest key is reachable in landscape`() {
        show()
        rule.onNodeWithText("Headphone buttons").performScrollTo().assertIsDisplayed()
    }
}
