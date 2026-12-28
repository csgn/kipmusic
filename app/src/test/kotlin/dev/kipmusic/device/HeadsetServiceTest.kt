package dev.kipmusic.device

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.view.KeyEvent
import androidx.media3.common.Player
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.core.Repeat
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Headset actions on the real service: while it runs and while the app is closed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeadsetServiceTest {
    private val graph = testContext.graph
    private var running: ServiceController<PlaybackService>? = null
    private val service get() = running!!.get()
    private val player get() = service.player

    @After
    fun stop() {
        running?.destroy()
    }

    private fun addSongs(vararg names: String): List<Long> = pump {
        graph.songs.musicDir.mkdirs()
        names.map { wav(graph.songs.musicDir, it, 120); graph.songs.add(song(it)) }
    }

    private fun store(ids: List<Long>, index: Int = 0, positionMs: Long = 0, order: List<Int>? = null) = pump {
        graph.store.setSnapshot(PlaybackSnapshot(ListRef.All, ids, index, positionMs, order, Repeat.Off))
    }

    private fun key(code: Int, data: Uri? = null) = Intent(Intent.ACTION_MEDIA_BUTTON)
        .setComponent(ComponentName(testContext, PlaybackService::class.java))
        .setData(data)
        .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, code))

    /** A key pressed while the service is closed: the system starts the service first, then delivers the key. */
    private fun coldPress(code: Int, times: Int = 1) {
        running = Robolectric.buildService(PlaybackService::class.java, key(code)).create()
        repeat(times) { running!!.startCommand(0, it + 1) }
    }

    private fun openRestored() {
        running = Robolectric.buildService(PlaybackService::class.java).create()
        pumpUntil("restore") { service.restored.isCompleted }
        pumpUntil("ready") { player.playbackState == Player.STATE_READY }
    }

    private fun perform(action: HeadsetAction) = service.perform(action).let { job -> pumpUntil("$action") { job.isCompleted } }

    @Test
    fun `single press while closed plays the last song`() {
        store(addSongs("a", "b", "c"), index = 1, positionMs = 84_000)
        coldPress(KeyEvent.KEYCODE_HEADSETHOOK)
        pumpUntil("playback") { player.playWhenReady }
        assertEquals(1, player.currentMediaItemIndex)
        assertTrue(player.currentPosition >= 84_000)
        pumpUntil("foreground notification") { shadowOf(service).lastForegroundNotification != null }
    }

    @Test
    fun `double press while closed plays the next one`() {
        store(addSongs("a", "b", "c"))
        coldPress(KeyEvent.KEYCODE_HEADSETHOOK, times = 2)
        pumpUntil("playback") { player.playWhenReady }
        assertEquals(1, player.currentMediaItemIndex)
    }

    @Test
    fun `the play key while closed keeps the shuffled order`() {
        store(addSongs("a", "b", "c"), index = 1, order = listOf(1, 2, 0))
        coldPress(KeyEvent.KEYCODE_MEDIA_PLAY)
        pumpUntil("playback") { player.playWhenReady }
        assertEquals(listOf(1, 2, 0), player.takeSnapshot(ListRef.All)?.shuffleOrder)
    }

    @Test
    fun `with nothing to play a press does not start the service`() {
        val receiver = KipButtonReceiver()
        assertFalse(receiver.canStart(testContext))
        store(listOf(99))
        assertFalse(receiver.canStart(testContext))
        store(addSongs("a"))
        assertTrue(receiver.canStart(testContext))
    }

    @Test
    fun `a saved action works from the headset`() {
        store(addSongs("a", "b"), positionMs = 20_000)
        pump { graph.store.setHeadset(HeadsetMap(triple = HeadsetAction.Back15)) }
        openRestored()
        running!!.withIntent(key(KeyEvent.KEYCODE_MEDIA_PREVIOUS)).startCommand(0, 1)
        pumpUntil("back") { player.currentPosition in 5_000..6_000 }
    }

    @Test
    fun `next in the notification is always the next song`() {
        store(addSongs("a", "b"))
        pump { graph.store.setHeadset(HeadsetMap(double = HeadsetAction.Favorite)) }
        openRestored()
        assertFalse(service.onHeadsetKey(key(KeyEvent.KEYCODE_MEDIA_NEXT, Uri.parse("androidx://media3.session/1"))))
        assertTrue(service.onHeadsetKey(key(KeyEvent.KEYCODE_MEDIA_NEXT)))
    }

    @Test
    fun `a 15 s jump stays inside the song`() {
        store(addSongs("a", "b"), positionMs = 4_000)
        openRestored()
        perform(HeadsetAction.Back15)
        assertEquals(0, player.currentPosition)
        perform(HeadsetAction.Forward15)
        assertEquals(15_000, player.currentPosition)
        player.seekTo(player.duration - 5_000)
        perform(HeadsetAction.Forward15)
        assertEquals(0, player.currentMediaItemIndex)
        assertTrue(player.currentPosition >= player.duration - 1)
    }

    @Test
    fun `favourite switches on and off`() {
        val ids = addSongs("a")
        store(ids)
        openRestored()
        perform(HeadsetAction.Favorite)
        assertTrue(pump { graph.songs.byIds(ids) }.getValue(ids[0]).favorite)
        perform(HeadsetAction.Favorite)
        assertFalse(pump { graph.songs.byIds(ids) }.getValue(ids[0]).favorite)
    }

    @Test
    fun `with one filled list the list does not change`() {
        store(addSongs("a", "b"), index = 1, positionMs = 9_000)
        openRestored()
        val before = player.takeSnapshot(ListRef.All)
        perform(HeadsetAction.NextList)
        assertEquals(before, player.takeSnapshot(ListRef.All))
    }

    @Test
    fun `next list plays the favourites`() {
        val ids = addSongs("a", "b", "c")
        pump { graph.songs.setFavorite(ids[2], true) }
        store(ids)
        openRestored()
        perform(HeadsetAction.NextList)
        assertEquals(1, player.mediaItemCount)
        assertEquals("${ids[2]}", assertNotNull(player.currentMediaItem).mediaId)
        assertEquals(ListRef.Favorites, player.currentMediaItem!!.listRef)
        assertFalse(player.playWhenReady)
        pumpUntil("saving") { pump { graph.store.snapshot.first() }?.list == ListRef.Favorites }
    }

    @Test
    fun `play before loading ends keeps shuffle and repeat`() {
        val ids = addSongs("a", "b", "c")
        pump { graph.store.setSnapshot(PlaybackSnapshot(ListRef.All, ids, 1, 0, listOf(1, 2, 0), Repeat.All)) }
        val button = key(KeyEvent.KEYCODE_MEDIA_PLAY, Uri.parse("androidx://media3.session/1"))
        running = Robolectric.buildService(PlaybackService::class.java, button).create().startCommand(0, 1)
        pumpUntil("playback") { player.playWhenReady && service.restored.isCompleted && player.mediaItemCount == 3 }
        val now = assertNotNull(player.takeSnapshot(ListRef.All))
        assertNotNull(now.shuffleOrder)
        assertEquals(Repeat.All to 1, now.repeat to now.index)
    }
}
