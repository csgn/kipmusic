package dev.kipmusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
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
import dev.kipmusic.device.Offline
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
        design { PlayerScreen(ui, "All songs", commands, { events += "library" }, { events += "headset" }, empty, { events += "down" }, { events += "mobile" }) { events += "add" } }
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
    fun `pulled down it goes away, a short pull lets it back`() {
        show()
        val before = key("Pause music").getUnclippedBoundsInRoot().top
        val page = rule.onNodeWithText("Morning Frost")
        page.performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, 12f), 40) } }
        rule.waitForIdle()
        assertTrue(key("Pause music").getUnclippedBoundsInRoot().top > before, "it follows the finger")
        page.performTouchInput { advanceEventTime(300); up() }
        rule.waitForIdle()
        assertEquals(before, key("Pause music").getUnclippedBoundsInRoot().top)
        assertEquals(emptyList(), events)
        page.performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, 60f), 40) }; advanceEventTime(300); up() }
        rule.waitForIdle()
        assertEquals(listOf("down"), events)
        assertEquals(emptyList(), commands.said)
    }

    @Test
    fun `a quick swipe down is enough`() {
        show()
        rule.onNodeWithText("Morning Frost").performTouchInput { down(center); repeat(5) { moveBy(Offset(0f, 25f), 8) }; up() }
        rule.waitForIdle()
        assertEquals(listOf("down"), events)
    }

    @Test
    fun `it says why nothing plays and offers the way on`() {
        show(ui(a).copy(playing = false, positionMs = 0, trouble = Offline.Mobile))
        rule.shot("PlayerMobile")
        rule.onNodeWithText("Playing over mobile data is off").assertIsDisplayed()
        rule.onNodeWithText("Play over mobile data").performClick()
        assertEquals(listOf("mobile"), events)
        ui = ui.copy(trouble = Offline.Refused)
        rule.onNodeWithText("Try again").performClick()
        assertEquals(listOf("toggle"), commands.said)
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
