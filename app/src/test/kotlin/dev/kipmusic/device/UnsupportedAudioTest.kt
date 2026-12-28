package dev.kipmusic.device

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import dev.kipmusic.graph
import dev.kipmusic.mp3
import dev.kipmusic.pump
import dev.kipmusic.pumpUntil
import dev.kipmusic.testContext
import dev.kipmusic.wav
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A kind of sound the phone has no decoder for. ExoPlayer plays it silently without an error. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UnsupportedAudioTest {
    @get:Rule
    val folder = TemporaryFolder()

    @get:Rule
    val codecs = ShadowMediaCodecConfig.withNoDefaultSupportedCodecs()

    @Test
    fun `an unplayable type is refused with its reason`() {
        val importer = testContext.graph.importer
        pump { importer.import(listOf(Uri.fromFile(mp3(folder.root, "a.mp3", "a", null, null)))).join() }
        assertEquals(listOf<ImportItem>(ImportItem.Failed("a.mp3", Reason.Unsupported)), importer.items.value)
    }

    @Test
    fun `an undecodable type is not played silently but skipped`() {
        val player = buildPlayer(ExoPlayer.Builder(testContext).setClock(FakeClock(true)))
        val reasons = mutableListOf<Int>()
        player.addListener(SkipBroken(player))
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { reasons += reason }
        })
        val dir = folder.root
        val files = listOf(mp3(dir, "a", null, null, null), mp3(dir, "b", null, null, null), wav(dir, "c", 60))
        player.setMediaItems(files.map { MediaItem.fromUri(Uri.fromFile(it)) })
        player.prepare()
        player.play()
        pumpUntil("a playable song") { player.currentMediaItemIndex == 2 }
        val skip = Player.MEDIA_ITEM_TRANSITION_REASON_SEEK
        assertEquals(listOf(Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED, skip, skip), reasons)
        assertTrue(player.playWhenReady)

        player.setMediaItems(files.take(2).map { MediaItem.fromUri(Uri.fromFile(it)) })
        player.repeatMode = Player.REPEAT_MODE_ALL
        pumpUntil("stopping") { !player.playWhenReady }
        player.release()
    }
}
