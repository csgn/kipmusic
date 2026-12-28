package dev.kipmusic.device

import dev.kipmusic.core.ListRef.All
import dev.kipmusic.core.ListRef.Favorites
import dev.kipmusic.core.Repeat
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
    private val ui get() = client.ui.value

    @Before
    fun open() {
        songs = pump {
            graph.songs.musicDir.mkdirs()
            val ids = listOf("a", "b", "c").map { wav(graph.songs.musicDir, it, 600); graph.songs.add(song(it, durationSec = 600)) }
            graph.songs.byIds(ids).values.sortedBy { it.id }
        }
        running.create()
        pumpUntil("geri yükleme") { service.restored.isCompleted }
        client = PlayerClient(testContext, graph.songs, graph.scope) { service.session.token }
    }

    @After
    fun close() {
        client.release()
        running.destroy()
    }

    private fun play(song: Song) {
        client.play(All, song.id)
        pumpUntil("çalma") { ui.song?.id == song.id && ui.playing }
        // Arayüz sonucu önceden gösterir, servis arkadan yetişir.
        pumpUntil("servis") { service.player.currentMediaItem?.mediaId == "${song.id}" && service.player.playWhenReady }
    }

    @Test
    fun `calmadan once bos durum`() {
        client.connect()
        assertNull(ui.song)
        assertFalse(ui.playing)
    }

    @Test
    fun `listeden sarki secilince butun liste siraya girer`() {
        client.connect()
        play(songs[1])
        assertEquals(3, service.player.mediaItemCount)
        assertEquals(1, service.player.currentMediaItemIndex)
        assertEquals(600_000, ui.durationMs)
        assertEquals(All, ui.list)
    }

    @Test
    fun `baglanmadan once verilen komut kaybolmaz`() {
        client.play(All, songs[0].id)
        client.connect()
        pumpUntil("çalma") { ui.playing }
        assertEquals("a", ui.song?.title)
    }

    @Test
    fun `calan sarki yeniden secilince bastan baslamaz`() {
        client.connect()
        play(songs[1])
        client.seekTo(90_000)
        client.toggle()
        pumpUntil("durma") { !ui.playing && ui.positionMs >= 90_000 }
        play(songs[1])
        assertTrue(ui.positionMs >= 90_000)
    }

    @Test
    fun `ayni sarki baska listeden secilince liste degisir`() {
        pump { graph.songs.setFavorite(songs[1].id, true) }
        client.connect()
        play(songs[1])
        client.play(Favorites, songs[1].id)
        pumpUntil("liste") { ui.list == Favorites && service.player.mediaItemCount == 1 }
    }

    @Test
    fun `favori karistirma ve tekrar ekrana yansir`() {
        client.connect()
        play(songs[0])
        client.toggleFavorite()
        client.setShuffle(true)
        client.setRepeat(Repeat.One)
        pumpUntil("durum") { ui.song!!.favorite && ui.shuffle && ui.repeat == Repeat.One }
    }

    @Test
    fun `calarken konum ilerler birakinca donar`() {
        client.connect()
        play(songs[0])
        val start = ui.positionMs
        pumpUntil("ilerleme") { ui.positionMs > start }
        client.release()
        val frozen = ui
        var steps = 300
        pumpUntil("bekleme") { steps-- == 0 }
        assertEquals(frozen, ui)
        assertTrue(service.player.playWhenReady)
    }
}
