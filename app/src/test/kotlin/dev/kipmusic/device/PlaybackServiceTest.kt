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
import dev.kipmusic.data.Song
import dev.kipmusic.graph
import dev.kipmusic.pump
import dev.kipmusic.pumpUntil
import dev.kipmusic.song
import dev.kipmusic.testContext
import dev.kipmusic.wav
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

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
        pumpUntil("geri yükleme") { controller.get().restored.isCompleted }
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
    fun `kapanip acilinca sira ayni`() {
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
        pumpUntil("saklama") { stored() == expected }
        assertEquals(expected, start().get().player.takeSnapshot(ListRef.Favorites))
    }

    @Test
    fun `silinmis sarki acilista siraya girmez`() {
        val a = add("a").id
        store(PlaybackSnapshot(ListRef.All, listOf(99, a), 0, 9_000, null, Repeat.Off))
        val player = start().get().player
        assertEquals(1, player.mediaItemCount)
        assertEquals("$a", player.currentMediaItem?.mediaId)
    }

    @Test
    fun `calarken silinen sarki siradan cikar`() {
        val (a, b) = listOf("a", "b").map { add(it).id }
        store(PlaybackSnapshot(ListRef.All, listOf(a, b), 0, 0, null, Repeat.Off))
        val player = start().get().player
        graph.songs.delete(a)
        pumpUntil("çıkarma") { player.mediaItemCount == 1 }
        assertEquals("$b", player.currentMediaItem?.mediaId)
    }

    @Test
    fun `controller yalniz kimlik gonderir servis dosyayi bulur`() {
        val songs = listOf("a", "b").map { add(it) }
        val service = start().get()
        val pending = MediaController.Builder(testContext, service.session.token).buildAsync()
        pumpUntil("bağlantı") { pending.isDone }
        val controller = pending.get()
        controller.setMediaItems(
            listOf(songId(77, ListRef.All), songId(songs[0].id, ListRef.All), songId(songs[1].id, ListRef.All)), 2, C.TIME_UNSET,
        )
        pumpUntil("sıra") { service.player.mediaItemCount == 2 }
        val item: MediaItem = service.player.currentMediaItem!!
        assertEquals("b", item.mediaMetadata.title)
        assertEquals(graph.songs.fileOf(songs[1]).toUri(), item.localConfiguration!!.uri)
        assertEquals(ListRef.All, item.listRef)
        controller.release()
    }

    @Test
    fun `bos kutuphanede sira saklanmaz`() {
        store(null)
        start().stop()
        assertNull(stored())
    }

    @Test
    fun `sira bitince saklanan yer sifirlanir`() {
        val ids = listOf("a", "b", "c").map { add(it).id }
        store(PlaybackSnapshot(ListRef.All, ids, 0, 0, listOf(1, 2, 0), Repeat.Off))
        val service = start()
        val player = service.get().player
        pumpUntil("hazır") { player.playbackState == Player.STATE_READY }
        player.seekTo(player.duration)
        player.play()
        pumpUntil("son") { player.playbackState == Player.STATE_ENDED }
        service.stop()
        pumpUntil("saklama", 3_000) { stored().let { it?.index == 1 && it.positionMs == 0L } }
    }
}
