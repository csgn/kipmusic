package dev.kipmusic.device

import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.TestExoPlayerBuilder
import dev.kipmusic.core.ListRef
import dev.kipmusic.junk
import dev.kipmusic.pumpUntil
import dev.kipmusic.testContext
import dev.kipmusic.wav
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlayerSetupTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val dir get() = folder.root
    private var errors = 0
    private lateinit var player: ExoPlayer

    @After
    fun release() = player.release()

    private fun open(builder: () -> ExoPlayer) {
        player = builder()
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { errors++ }
        })
    }

    private fun play(vararg files: File, repeat: Int = Player.REPEAT_MODE_OFF) {
        open { TestExoPlayerBuilder(testContext).build() }
        player.addListener(SkipBroken(player))
        player.repeatMode = repeat
        player.setMediaItems(files.mapIndexed { i, f -> MediaItem.Builder().setMediaId("${i + 1}").setUri(Uri.fromFile(f)).build() })
        player.prepare()
        player.play()
    }

    private fun idle(times: Int = 30) {
        var left = times
        pumpUntil("waiting") { Thread.sleep(4); left-- <= 0 }
    }

    @Test
    fun `a broken file is skipped`() {
        play(wav(dir, "1", 2), junk(dir, "b"), wav(dir, "2", 2))
        pumpUntil("last") { player.playbackState == Player.STATE_ENDED }
        assertEquals(2, player.currentMediaItemIndex)
        assertEquals(1, errors)
    }

    private var net = Net.Metered

    /** Songs from the internet and files of the phone in one queue. */
    private fun stream(vararg places: String) {
        val streams = Streams(testContext, { net }, { false }) { throw dev.kipmusic.data.DownloadFailed(dev.kipmusic.data.DownloadError.Gone) }
        open { TestExoPlayerBuilder(testContext).setMediaSourceFactory(streams.factory()).build() }
        player.addListener(SkipBroken(player))
        player.setMediaItems(places.map { MediaItem.fromUri(it) })
        player.prepare()
        player.play()
    }

    private val online = "https://youtu.be/aaaaaaaaaaa"

    @Test
    fun `over mobile data the pressed song stays, nothing else could play either`() {
        stream(online, online, online)
        pumpUntil("stopping") { !player.playWhenReady }
        assertEquals(0, player.currentMediaItemIndex)
        assertEquals(1, errors)
    }

    @Test
    fun `without a connection the next song of the phone plays`() {
        net = Net.None
        stream(online, online, Uri.fromFile(wav(dir, "1", 2)).toString(), online)
        pumpUntil("the file") { player.currentMediaItemIndex == 2 && player.playbackState == Player.STATE_READY }
        assertEquals(1, errors)
        pumpUntil("stopping") { !player.playWhenReady }
        assertEquals(3, player.currentMediaItemIndex)
    }

    @Test
    fun `after three refused songs the first one is shown again`() {
        net = Net.Free
        stream(*Array(6) { online })
        pumpUntil("stopping") { !player.playWhenReady }
        idle()
        assertEquals(3, errors)
        assertEquals(0, player.currentMediaItemIndex)
    }

    @Test
    fun `a deleted file is skipped too`() {
        play(File(dir, "none"), wav(dir, "2", 2))
        pumpUntil("last") { player.playbackState == Player.STATE_ENDED }
        assertEquals(1, player.currentMediaItemIndex)
    }

    @Test
    fun `a broken file at the end wraps around on repeat`() {
        play(wav(dir, "1", 2), junk(dir, "b"), repeat = Player.REPEAT_MODE_ALL)
        pumpUntil("two rounds") { errors == 2 && player.currentMediaItemIndex == 0 && player.isPlaying }
        assertTrue(player.playWhenReady)
    }

    @Test
    fun `playback stops when everything is broken`() {
        play(junk(dir, "a"), junk(dir, "b"), junk(dir, "c"), repeat = Player.REPEAT_MODE_ALL)
        pumpUntil("stopping") { !player.playWhenReady }
        idle()
        assertEquals(3, errors)
    }

    private lateinit var focus: AudioManager.OnAudioFocusChangeListener

    private fun playReal() {
        open { buildPlayer(ExoPlayer.Builder(testContext).setClock(FakeClock(true))) }
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(wav(dir, "1", 60))))
        // The test clock runs ahead of a busy main thread. A song played once could be over before the first look.
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.prepare()
        player.play()
        val audio = shadowOf(testContext.getSystemService(AudioManager::class.java))
        pumpUntil("audio focus") { audio.lastAudioFocusRequest?.listener != null }
        focus = audio.lastAudioFocusRequest.listener
        pumpUntil("ready") { player.playbackState == Player.STATE_READY }
    }

    private fun focus(change: Int) {
        focus.onAudioFocusChange(change)
        idle()
    }

    @Test
    fun `a call silences it and it goes on afterwards`() {
        playReal()
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS, player.playbackSuppressionReason)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(Player.PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason)
        assertTrue(player.playWhenReady)
    }

    @Test
    fun `navigation turns it down without stopping`() {
        playReal()
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertTrue(player.playWhenReady)
        assertEquals(Player.PLAYBACK_SUPPRESSION_REASON_NONE, player.playbackSuppressionReason)
    }

    @Test
    fun `unplugging the headset stops it and it does not start by itself`() {
        playReal()
        testContext.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        idle()
        assertFalse(player.playWhenReady)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(player.playWhenReady)
    }

    @Test
    fun `shuffle starts with the playing song and covers all`() {
        open { buildPlayer(ExoPlayer.Builder(testContext)) }
        player.setMediaItems(List(20) { MediaItem.Builder().setMediaId("${it + 1}").setUri("file:///none").build() }, 7, 0)
        player.shuffleModeEnabled = true
        val first = assertNotNull(player.takeSnapshot(ListRef.All)?.shuffleOrder)
        assertEquals(7, first.first())
        assertEquals((0..19).toList(), first.sorted())

        player.setMediaItems(List(5) { MediaItem.Builder().setMediaId("${it + 1}").setUri("file:///none").build() }, 3, 0)
        assertEquals(3, player.takeSnapshot(ListRef.All)?.shuffleOrder?.first())
        player.shuffleModeEnabled = false
        assertNull(player.takeSnapshot(ListRef.All)?.shuffleOrder)
    }

    @Test
    fun `an empty player has no queue`() {
        open { buildPlayer(ExoPlayer.Builder(testContext)) }
        assertNull(player.takeSnapshot(ListRef.All))
    }
}
