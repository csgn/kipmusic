package dev.kipmusic.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadState
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason
import dev.kipmusic.shot
import dev.kipmusic.ui.scene.SceneState
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AddScreenTest : ScreenTestBase() {
    private val events = mutableListOf<String>()
    private var downloads = emptyList<Download>()
    private var copied: String? = null

    private fun show(vararg items: ImportItem) = rule.setContent {
        CompositionLocalProvider(LocalScene provides SceneState()) {
            AddScreen(items.toList(), downloads, { events += "retry $it" }, { events += "remove $it" }, { events += "pick" }, { events += "link $it" }, { events += "other" }, { events += "back" }, onStop = { events += "stop" })
        }
    }

    private fun link(kind: LinkKind, shared: String = "") = rule.setContent {
        CompositionLocalProvider(LocalScene provides SceneState()) {
            LinkScreen(kind, shared, { copied }, { events += "download $it" }, { events += "find $it" }) { events += "back" }
        }
    }

    private val field get() = rule.onNodeWithContentDescription("Link")

    @Test
    fun `every source of music has a row of its own`() {
        show()
        rule.shot("Add")
        for (name in listOf("Playlist", "One song", "Podcast", "Audio file", "Spotify, YT Music and more")) rule.onNodeWithText(name).performScrollTo().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(listOf("link List", "link Song", "link Podcast", "pick", "other", "back"), events)
        rule.onNodeWithText("Added").assertDoesNotExist()
    }

    @Test
    fun `an invalid link is not opened and says why`() {
        link(LinkKind.Song)
        field.performTextInput("my song")
        click("Download")
        rule.onNodeWithText("This is not a link of a song on YouTube.").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun `the copied link is pasted with one touch`() {
        link(LinkKind.List)
        click("Paste the copied link")
        rule.onNodeWithText("No link was copied.").assertIsDisplayed()
        copied = "https://music.youtube.com/playlist?list=PL0123456789abc&si=x"
        click("Paste the copied link")
        rule.shot("AddList")
        click("Open playlist")
        assertEquals(listOf("find https://www.youtube.com/playlist?list=PL0123456789abc"), events)
    }

    @Test
    fun `a song inside a playlist opens the playlist where one is asked for`() {
        link(LinkKind.List)
        field.performTextInput("https://youtu.be/dQw4w9WgXcQ")
        click("Open playlist")
        rule.onNodeWithText("This is not a link of a podcast or a playlist.").assertIsDisplayed()
        field.performTextReplacement("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL0123456789abc")
        click("Open playlist")
        assertEquals(listOf("find https://www.youtube.com/playlist?list=PL0123456789abc"), events)
    }

    @Test
    fun `a podcast is opened by its address`() {
        link(LinkKind.Podcast)
        field.performTextInput(" https://example.com/feed.xml ")
        click("Open podcast")
        assertEquals(listOf("find https://example.com/feed.xml"), events)
    }

    @Test
    fun `a shared song is in the field, its playlist can be opened too`() {
        link(LinkKind.Song, "Look at this https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL0123456789abc")
        rule.shot("AddWhole")
        click("Open the whole playlist")
        click("Download")
        assertEquals(listOf("find https://www.youtube.com/playlist?list=PL0123456789abc", "download https://youtu.be/dQw4w9WgXcQ"), events)
    }

    @Test
    fun `shared text without a link says so at once`() {
        link(LinkKind.Song, "a nice song")
        rule.onNodeWithText("This is not a link of a song on YouTube.").assertIsDisplayed()
    }

    @Test
    fun `the waiting downloads are called off together`() {
        downloads = listOf(Download(1, "https://youtu.be/a", DownloadState.Running, 62), Download(2, "https://youtu.be/b"), Download(3, "https://youtu.be/c"))
        show()
        click("Stop the waiting ones")
        assertEquals(listOf("stop"), events)
    }

    @Test
    fun `downloads stand on top with their state and a failed one is retried`() {
        downloads = listOf(
            Download(1, "https://youtu.be/a", DownloadState.Running, 62, "Night Shift"), Download(2, "https://youtu.be/b"),
            Download(3, "https://youtu.be/c", DownloadState.Failed, title = "Long Road", error = "Connection"),
        )
        show()
        listOf("Downloading, 62%", "Waiting", "Not downloaded. The connection was lost.").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        assertTrue(rule.onNodeWithText("Waiting").getUnclippedBoundsInRoot().bottom < rule.onNodeWithText("Playlist").getUnclippedBoundsInRoot().top)
        rule.shot("AddDownload")
        click("Try again")
        rule.onNodeWithContentDescription("Remove from list: Long Road").performClick()
        assertEquals(listOf("retry 3", "remove 3"), events)
    }

    @Test
    fun `a long playlist that is loading leaves the sources in sight`() {
        downloads = (1L..40L).map { Download(it, "https://youtu.be/$it", if (it == 1L) DownloadState.Running else DownloadState.Queued, title = "Song $it") }
        show()
        rule.onNodeWithText("Playlist").assertIsDisplayed()
        rule.onNodeWithText("Song 1").assertIsDisplayed()
    }

    @Test
    fun `the result of adding shows its reason`() {
        show(ImportItem.Working("Night Shift.mp3"), ImportItem.Failed("b.mp3", Reason.NotAudio), ImportItem.Failed("d.mp3", Reason.Unreadable))
        listOf("Adding", "Not added. This is not an audio file.", "Not added. The file could not be read.", "Keep the app open until this finishes.").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.shot("AddFiles")
    }

    @Test
    fun `what is added stands below the sources`() {
        show(ImportItem.Added("a.wav", 1), ImportItem.Exists("c.mp3", 3))
        rule.onNodeWithText("Already in the library").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Added").assertExists()
        rule.onNodeWithText("Ready").assertExists()
    }

    @Test
    fun `another app is chosen for the runs and opened`() {
        rule.setContent {
            CompositionLocalProvider(LocalScene provides SceneState()) {
                OtherAppScreen(false, OtherMusic(listOf("a.b" to "Spotify")) { events += "open $it" }, { events += "use $it" }) { events += "back" }
            }
        }
        rule.shot("AddOther")
        rule.onNodeWithContentDescription("Use another app in runs").performClick()
        click("Open Spotify")
        assertEquals(listOf("use true", "open a.b"), events)
    }
}
