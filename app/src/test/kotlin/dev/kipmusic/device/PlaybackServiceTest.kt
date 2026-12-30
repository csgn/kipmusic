package dev.kipmusic.device

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.core.Repeat
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.Preset
import dev.kipmusic.data.Song
import dev.kipmusic.graph
import dev.kipmusic.pump
import dev.kipmusic.pumpUntil
import dev.kipmusic.song
import dev.kipmusic.testContext
import dev.kipmusic.wav
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackServiceTest {
    private val graph = testContext.graph

    private fun add(name: String): Song = pump {
        graph.songs.musicDir.mkdirs()
        wav(graph.songs.musicDir, name, 120)
        graph.songs.byIds(listOf(graph.songs.add(song(name)))).values.single()
    }

    private fun start(): ServiceController<PlaybackService> {
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        running = controller
        pumpUntil("restore") { controller.get().restored.isCompleted }
        return controller
    }

    private var running: ServiceController<PlaybackService>? = null

    private fun ServiceController<PlaybackService>.stop() {
        destroy()
        running = null
    }

    @After
    fun stopService() {
        running?.stop()
    }

    private fun stored() = pump { graph.store.snapshot.first() }
    private fun store(value: PlaybackSnapshot?) = pump { graph.store.setSnapshot(value) }

    @Test
    fun `the music notification shows the note of the app`() {
        store(PlaybackSnapshot(ListRef.All, listOf(add("a").id), 0, 0, null, Repeat.Off))
        val service = start().get()
        val seen = testContext.getSystemService(android.app.NotificationManager::class.java)
        service.addSession(service.session)
        service.player.play()
        // The service puts itself in front with the notification, or shows it like any other.
        fun shown() = org.robolectric.Shadows.shadowOf(service).lastForegroundNotification ?: org.robolectric.Shadows.shadowOf(seen).allNotifications.firstOrNull()
        pumpUntil("notification") { shown() != null }
        assertEquals(dev.kipmusic.R.drawable.ic_run, shown()!!.smallIcon.resId)
    }

    @Test
    fun `the queue is the same after a restart`() {
        val ids = listOf("a", "b", "c").map { add(it).id }
        val saved = PlaybackSnapshot(ListRef.Favorites, ids, 1, 84_000, listOf(1, 2, 0), Repeat.All)
        store(saved)
        val service = start()
        val player = service.get().player
        assertEquals(saved, player.takeSnapshot(ListRef.Favorites))
        assertFalse(player.playWhenReady)

        player.seekTo(2, 5_000)
        player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
        service.stop()
        val expected = saved.copy(index = 2, positionMs = 5_000, repeat = Repeat.One)
        pumpUntil("saving") { stored() == expected }
        assertEquals(expected, start().get().player.takeSnapshot(ListRef.Favorites))
    }

    @Test
    fun `a deleted song does not enter the queue at launch`() {
        val a = add("a").id
        store(PlaybackSnapshot(ListRef.All, listOf(99, a), 0, 9_000, null, Repeat.Off))
        val player = start().get().player
        assertEquals(1, player.mediaItemCount)
        assertEquals("$a", player.currentMediaItem?.mediaId)
    }

    @Test
    fun `a song deleted while playing leaves the queue`() {
        val (a, b) = listOf("a", "b").map { add(it).id }
        store(PlaybackSnapshot(ListRef.All, listOf(a, b), 0, 0, null, Repeat.Off))
        val player = start().get().player
        graph.songs.delete(a)
        pumpUntil("removal") { player.mediaItemCount == 1 }
        assertEquals("$b", player.currentMediaItem?.mediaId)
    }

    @Test
    fun `the controller sends only the id and the service finds the file`() {
        val songs = listOf("a", "b").map { add(it) }
        val service = start().get()
        val pending = MediaController.Builder(testContext, service.session.token).buildAsync()
        pumpUntil("connection") { pending.isDone }
        val controller = pending.get()
        controller.setMediaItems(
            listOf(songId(77, ListRef.All), songId(songs[0].id, ListRef.All), songId(songs[1].id, ListRef.All)), 2, C.TIME_UNSET,
        )
        pumpUntil("queue") { service.player.mediaItemCount == 2 }
        val item: MediaItem = service.player.currentMediaItem!!
        assertEquals("b", item.mediaMetadata.title)
        assertEquals(graph.songs.fileOf(songs[1]).toUri(), item.localConfiguration!!.uri)
        assertEquals(ListRef.All, item.listRef)
        controller.release()
    }

    @Test
    fun `with an empty library no queue is kept`() {
        store(null)
        start().stop()
        assertNull(stored())
    }

    @Test
    fun `the saved position resets when the queue ends`() {
        val ids = listOf("a", "b", "c").map { add(it).id }
        store(PlaybackSnapshot(ListRef.All, ids, 0, 0, listOf(1, 2, 0), Repeat.Off))
        val service = start()
        val player = service.get().player
        pumpUntil("ready") { player.playbackState == Player.STATE_READY }
        player.seekTo(player.duration)
        player.play()
        pumpUntil("last") { player.playbackState == Player.STATE_ENDED }
        service.stop()
        pumpUntil("saving", 3_000) { stored().let { it?.index == 1 && it.positionMs == 0L } }
    }

    private fun episodes(): Pair<Long, List<Song>> = pump {
        val feed = graph.songs.follow(FoundList("https://example.com/feed", "Run talk", entries = listOf("a", "b").map { Found("https://example.com/$it.mp3", it, durationSec = 120) }), 0)
        graph.songs.musicDir.mkdirs()
        graph.songs.list(ListRef.Feed(feed)).forEach { wav(graph.songs.musicDir, "file-${it.title}", 120); graph.songs.fill(it, "file-${it.title}", 120, null) }
        feed to graph.songs.list(ListRef.Feed(feed))
    }

    @Test
    fun `a song without its file is not in the queue`() {
        val feed = pump { graph.songs.follow(FoundList("https://example.com/feed", "Run talk", entries = listOf(Found("https://example.com/a.mp3", "a", durationSec = 120))), 0) }
        val missing = pump { graph.songs.list(ListRef.Feed(feed)).single() }
        val here = add("b")
        // It was saved while songs still played over the internet.
        store(PlaybackSnapshot(ListRef.All, listOf(missing.id, here.id), 0, 0, null, Repeat.Off))
        val player = start().get().player
        assertEquals(1, player.mediaItemCount)
        assertEquals("b", player.currentMediaItem!!.mediaMetadata.title)
    }

    @Test
    fun `an episode whose file is deleted leaves the queue`() {
        val (feed, all) = episodes()
        store(PlaybackSnapshot(ListRef.Feed(feed), all.map { it.id }, 0, 0, null, Repeat.Off))
        val player = start().get().player
        pump { graph.songs.dropFile(all[0].id) }
        pumpUntil("only the other one") { player.mediaItemCount == 1 }
        assertEquals(all[1].id.toString(), player.currentMediaItem!!.mediaId)
    }

    @Test
    fun `an episode goes on where it was left`() {
        val (feed, all) = episodes()
        val list = ListRef.Feed(feed)
        pump { graph.songs.heard(all[1].id, 40_000, false) }
        store(PlaybackSnapshot(list, all.map { it.id }, 0, 0, null, Repeat.Off))
        val player = start().get().player
        player.seekTo(0, 30_000)
        player.seekToNextMediaItem()
        pumpUntil("the place of the second") { player.currentMediaItemIndex == 1 && player.currentPosition >= 40_000 }
        pumpUntil("the place of the first") { pump { graph.songs.stoppedAt(all[0].id) } == 30_000L }
    }

    @Test
    fun `the music goes through the mix of its tag, otherwise the general one`() {
        val songs = listOf(add("a"), add("b"))
        val tag = pump { graph.songs.addTag("hills").also { graph.songs.setTag(songs[1].id, it, true) } }
        pump { graph.store.changeSound { it.copy(chosen = Preset.Treble.name).forTag(tag, Preset.Bass.name) } }
        store(PlaybackSnapshot(ListRef.All, songs.map { it.id }, 0, 0, null, Repeat.Off))
        val service = start().get()
        pumpUntil("the general one") { service.sound.gains == Preset.Treble.gains }
        service.player.seekToNextMediaItem()
        pumpUntil("the one of the tag") { service.sound.gains == Preset.Bass.gains }
        service.player.play()
        pumpUntil("it plays through the mixer") { service.player.currentPosition > 200 && service.sound.isActive }
        pump { graph.store.changeSound { it.forTag(tag, null) } }
        pumpUntil("the general one again") { service.sound.gains == Preset.Treble.gains }
    }

    @Test
    fun `a song that arrives joins the list that plays, at its place`() {
        val album = pump { graph.songs.addList(FoundList("l", "Long runs"), listOf("a", "b", "c").map { Found("https://example.com/$it.mp3", it) }, 0) }
        val list = ListRef.Album(album)
        val all = pump { graph.songs.list(list) }
        fun arrive(song: Song) = pump { graph.songs.musicDir.mkdirs(); wav(graph.songs.musicDir, "file-${song.title}", 120); graph.songs.fill(song, "file-${song.title}", 120, null) }
        arrive(all[0])
        arrive(all[2])
        store(PlaybackSnapshot(list, listOf(all[0].id, all[2].id), 1, 0, null, Repeat.Off))
        val player = start().get().player
        arrive(all[1])
        pumpUntil("the new one") { player.mediaItemCount == 3 }
        assertEquals(all.map { "${it.id}" }, List(3) { player.getMediaItemAt(it).mediaId })
        assertEquals("${all[2].id}", player.currentMediaItem!!.mediaId)
    }
}
