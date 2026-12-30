package dev.kipmusic.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Album
import dev.kipmusic.data.AlbumSong
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadState
import dev.kipmusic.data.Feed
import dev.kipmusic.data.FeedItem
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.Lists
import dev.kipmusic.data.Music
import dev.kipmusic.device.Finding
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.song
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals

class OnlineScreensTest : ScreenTestBase() {
    private val said = mutableListOf<String>()
    private val commands = SaidCommands()
    private val songs = listOf("Night Shift", "Slow Hill", "Long Road").mapIndexed { i, name -> song("online:$name", name).copy(id = i + 1L, sourceUrl = "https://youtu.be/$i") }
    private val list = FoundList("https://www.youtube.com/playlist?list=PL0123456789abc", "Long runs", "Sea Collective", entries = songs.map { Found(it.sourceUrl!!, it.title, "Sea", 200) })
    private val does = LibraryActions(
        download = { all -> said += "download ${all.map { it.title }}" }, stopDownloads = { said += "stop" }, dropFile = { said += "drop $it" }, refresh = { said += "refresh ${it.name}" },
        deleteList = { said += "delete ${it.name}" },
    )

    private fun found(now: Finding) = phone {
        FoundScreen(now, { said += "again" }, { _, chosen, download -> said += "${if (download) "download" else "add"} ${chosen.map { it.title }}" }, { said += "follow ${it.title}" }, { said += "back" })
    }

    @Test
    fun `the songs wanted of a playlist are chosen`() {
        found(Finding.Ready(list))
        rule.onNodeWithText("Slow Hill").performClick()
        rule.onNodeWithText("Download 2 songs").assertIsDisplayed()
        rule.shot("Found")
        click("Download 2 songs")
        click("Select all")
        click("Add without downloading")
        click("Select none")
        rule.onNodeWithText("Download 0 songs").performClick()
        assertEquals(listOf("download [Night Shift, Long Road]", "add [Night Shift, Slow Hill, Long Road]"), said)
    }

    @Test
    fun `a playlist can be a podcast, a feed always is`() {
        found(Finding.Ready(list))
        click("Podcast")
        click("Add podcast")
        assertEquals(listOf("follow Long runs"), said)
    }

    @Test
    fun `a list that does not open can be tried again`() {
        found(Finding.Failed("u", DownloadError.Connection))
        rule.onNodeWithText("There is no connection to the internet.").assertIsDisplayed()
        click("Try again")
        assertEquals(listOf("again"), said)
    }

    @Test
    fun `an album from a playlist is refreshed and downloaded`() {
        val album = Lists(albums = listOf(Album(1, "Long runs", 0xFF7A59, list.url)), albumSongs = songs.mapIndexed { i, it -> AlbumSong(1, it.id, i) })
        val shown = androidx.compose.runtime.mutableStateOf(emptyList<Download>())
        phone {
            CompositionLocalProvider(LocalLoading provides shown.value.bySong()) {
                ListScreen(ListRef.Album(1), Music(songs, album), PlayerUi(), commands, does) {}
            }
        }
        rule.onNodeWithContentDescription("Look for new ones").performClick()
        click("Download 3 songs")
        shown.value = songs.mapIndexed { i, it -> Download(it.id, it.sourceUrl!!, if (i == 0) DownloadState.Running else DownloadState.Queued, 40, songId = it.id) }
        rule.onNodeWithText("40%").assertIsDisplayed()
        rule.onNodeWithText("Downloading, 3 left").assertIsDisplayed()
        rule.shot("ListLoading")
        click("Stop")
        assertEquals(listOf("refresh Album:1", "download [Night Shift, Slow Hill, Long Road]", "stop"), said)
    }

    @Test
    fun `episodes are played, downloaded and dropped`() {
        val all = listOf(songs[0], songs[1].copy(file = "here"))
        val music = Music(episodes = all, lists = Lists(feeds = listOf(Feed(5, "u", "Run talk", "Sea")), feedItems = listOf(FeedItem(1, 5, 0, 1_000, 60_000), FeedItem(2, 5, 1, 900, heard = true))))
        phone {
            FeedScreen(5, music, PlayerUi(), commands, false, does) { said += "back" }
        }
        rule.shot("Feed")
        rule.onNodeWithText("Night Shift").performClick()
        assertEquals(listOf("play Feed(id=5) 1"), commands.said)
        rule.onNodeWithContentDescription("Download: Night Shift").performClick()
        rule.onNodeWithContentDescription("Delete the download: Slow Hill").performClick()
        rule.onNodeWithContentDescription("Look for new ones").performClick()
        rule.onNodeWithContentDescription("Delete podcast").performClick()
        click("Press again to delete")
        assertEquals(listOf("download [Night Shift]", "drop 2", "refresh Feed:5", "delete Feed:5", "back"), said)
    }

    @Test
    fun `a podcast is added by its link`() {
        phone {
            PodcastScreen(emptyList(), emptyList(), emptyList(), { _, _ -> }, onFind = { said += it }) {}
        }
        click("Listening")
        click("Add podcast")
        rule.onNodeWithContentDescription("Podcast link").performTextInput("https://youtu.be/dQw4w9WgXcQ")
        click("Open")
        rule.onNodeWithText("This is not a link of a podcast or a playlist.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Podcast link").performTextInput(" https://example.com/feed ")
        click("Open")
        assertEquals(listOf("https://example.com/feed"), said)
    }
}
