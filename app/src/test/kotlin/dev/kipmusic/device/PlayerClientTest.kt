package dev.kipmusic.device

import dev.kipmusic.core.ListRef.Album
import dev.kipmusic.core.ListRef.All
import dev.kipmusic.core.ListRef.Favorites
import dev.kipmusic.core.Repeat
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.Song
import dev.kipmusic.graph
import dev.kipmusic.pump
import dev.kipmusic.pumpUntil
import dev.kipmusic.song
import dev.kipmusic.testContext
import dev.kipmusic.wav
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerClientTest {
    private val graph = testContext.graph
    private val running = Robolectric.buildService(PlaybackService::class.java)
    private val service get() = running.get()
    private lateinit var client: PlayerClient
    private lateinit var songs: List<Song>
    private val asked = mutableListOf<String>()
    private val ui get() = client.ui.value

    @Before
    fun open() {
        songs = pump {
            graph.songs.musicDir.mkdirs()
            val ids = listOf("a", "b", "c").map { wav(graph.songs.musicDir, it, 600); graph.songs.add(song(it, durationSec = 600)) }
            graph.songs.byIds(ids).values.sortedBy { it.id }
        }
        running.create()
        pumpUntil("restore") { service.restored.isCompleted }
        client = PlayerClient(testContext, graph.songs, graph.scope, { asked += it.title }) { service.session.token }
    }

    @After
    fun close() {
        client.release()
        running.destroy()
    }

    private fun play(song: Song) {
        client.play(All, song.id)
        pumpUntil("playback") { ui.song?.id == song.id && ui.playing }
        // The interface shows the result in advance, the service catches up.
        pumpUntil("service") { service.player.currentMediaItem?.mediaId == "${song.id}" && service.player.playWhenReady }
    }

    @Test
    fun `empty state before playing`() {
        client.connect()
        assertNull(ui.song)
        assertFalse(ui.playing)
    }

    @Test
    fun `a song that is not here is fetched and what plays goes on`() {
        client.connect()
        val list = pump { graph.songs.addList(FoundList("https://list", "Long runs", entries = emptyList()), listOf(Found("https://youtu.be/aaaaaaaaaaa", "far")), 0) }
        pump { graph.songs.setInAlbum(songs[1].id, list, true) }
        val all = pump { graph.songs.list(Album(list)) }
        play(songs[0])
        client.play(Album(list), all[0].id)
        pumpUntil("asking") { asked == listOf("far") }
        assertEquals(songs[0].id, ui.song?.id)
        // The rest of the list plays without it.
        client.play(Album(list), songs[1].id)
        pumpUntil("the other one") { ui.song?.id == songs[1].id && ui.playing }
        pumpUntil("a queue without it") { service.player.mediaItemCount == 1 }
    }

    @Test
    fun `a run keeps the music in reach when the screen lets go`() {
        client.connect()
        client.connect("run")
        play(songs[0])
        client.release()
        client.toggle()
        pumpUntil("pause") { !service.player.playWhenReady && !ui.playing }
        client.next()
        pumpUntil("next song") { service.player.currentMediaItem?.mediaId == "${songs[1].id}" && ui.song?.id == songs[1].id }
        client.release("run")
    }

    @Test
    fun `choosing a song from a list queues the whole list`() {
        client.connect()
        play(songs[1])
        assertEquals(3, service.player.mediaItemCount)
        assertEquals(1, service.player.currentMediaItemIndex)
        assertEquals(600_000, ui.durationMs)
        assertEquals(All, ui.list)
    }

    @Test
    fun `a command given before connecting is not lost`() {
        client.play(All, songs[0].id)
        client.connect()
        pumpUntil("playback") { ui.playing }
        assertEquals("a", ui.song?.title)
    }

    @Test
    fun `choosing the playing song again does not restart it`() {
        client.connect()
        play(songs[1])
        client.seekTo(90_000)
        client.toggle()
        pumpUntil("stopping") { !ui.playing && ui.positionMs >= 90_000 }
        play(songs[1])
        assertTrue(ui.positionMs >= 90_000)
    }

    @Test
    fun `choosing the same song from another list changes the list`() {
        pump { graph.songs.setFavorite(songs[1].id, true) }
        client.connect()
        play(songs[1])
        client.play(Favorites, songs[1].id)
        pumpUntil("list") { ui.list == Favorites && service.player.mediaItemCount == 1 }
    }

    @Test
    fun `favourite shuffle and repeat reach the screen`() {
        client.connect()
        play(songs[0])
        client.toggleFavorite()
        client.setShuffle(true)
        client.setRepeat(Repeat.One)
        pumpUntil("state") { ui.song!!.favorite && ui.shuffle && ui.repeat == Repeat.One }
    }

    @Test
    fun `the song before plays even late in a song, before the first one it starts over`() {
        client.connect()
        play(songs[1])
        client.seekTo(60_000)
        pumpUntil("later") { service.player.currentPosition >= 60_000 }
        client.previousSong()
        pumpUntil("the one before") { service.player.currentMediaItemIndex == 0 }
        client.seekTo(60_000)
        pumpUntil("later again") { service.player.currentPosition >= 60_000 }
        client.previousSong()
        pumpUntil("from the start") { service.player.currentMediaItemIndex == 0 && service.player.currentPosition < 30_000 }
    }

    @Test
    fun `the position moves while playing and freezes when stopped`() {
        client.connect()
        play(songs[0])
        val start = ui.positionMs
        try {
            pumpUntil("progress") { ui.positionMs > start }
        } catch (e: IllegalStateException) {
            throw AssertionError("state ${service.player.playbackState}, at ${service.player.currentPosition}, shown $ui", service.player.playerError ?: e)
        }
        client.release()
        val frozen = ui
        var steps = 300
        pumpUntil("waiting") { steps-- == 0 }
        assertEquals(frozen, ui)
        assertTrue(service.player.playWhenReady)
    }
}
