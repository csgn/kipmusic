package dev.kipmusic.ui

import dev.kipmusic.ui.scene.SceneState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadState
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AddScreenTest : ScreenTestBase() {
    private val events = mutableListOf<String>()
    private var downloads = emptyList<Download>()
    private var shared = ""
    private fun show(vararg items: ImportItem) = rule.setContent {
        CompositionLocalProvider(LocalScene provides SceneState()) {
            AddScreen(items.toList(), downloads, shared, { events += "download $it" }, { events += "retry $it" }, { events += "remove $it" }, { events += "pick" }, { events += "back" })
        }
    }

    @Test
    fun `an invalid link does not download and says why`() {
        show()
        rule.onNodeWithContentDescription("YouTube link").performTextInput("https://example.com/a")
        click("Download")
        rule.onNodeWithText("This is not a YouTube video link.").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun `a shared link is already in the field`() {
        shared = "Look at this https://youtu.be/dQw4w9WgXcQ?si=abc"
        show()
        click("Download")
        assertEquals(1, events.size)
        assertTrue("dQw4w9WgXcQ" in events.single())
    }

    @Test
    fun `downloads show their state and a failed one is retried`() {
        downloads = listOf(
            Download(1, "https://youtu.be/a", DownloadState.Running, 62, "Night Shift"), Download(2, "https://youtu.be/b"),
            Download(3, "https://youtu.be/c", DownloadState.Failed, title = "Long Road", error = "Connection"),
        )
        show()
        listOf("Downloading, 62%", "Waiting", "Not downloaded. The connection was lost.").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.shot("AddDownload")
        click("Try again")
        rule.onNodeWithContentDescription("Remove from list: Long Road").performClick()
        assertEquals(listOf("retry 3", "remove 3"), events)
    }

    @Test
    fun `the result of adding shows its reason`() {
        show(
            ImportItem.Working("Night Shift.mp3"), ImportItem.Failed("b.mp3", Reason.NotAudio), ImportItem.Added("a.wav", 1),
            ImportItem.Exists("c.mp3", 3), ImportItem.Failed("d.mp3", Reason.Unreadable), ImportItem.Failed("e.mp3", Reason.NoSpace),
        )
        listOf(
            "Adding", "Not added. This is not an audio file.", "Ready", "Already in the library",
            "Not added. The file could not be read.", "Not added. The phone is out of space.",
        ).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText("Keep the app open until this finishes.").assertIsDisplayed()
        rule.shot("Add")
    }

    @Test
    fun `picking files and going back work`() {
        show()
        rule.onNodeWithText("Added").assertDoesNotExist()
        click("Pick files from phone")
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("pick", "back"), events)
    }
}
