package dev.kipmusic.device

import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.view.KeyEvent
import dev.kipmusic.graph
import dev.kipmusic.testContext
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OtherPlayerTest {
    private var own = false
    private val player = OtherPlayer(testContext, testContext.graph.scope) { own }
    private val audio = shadowOf(testContext.getSystemService(AudioManager::class.java))
    private val now get() = player.now.value

    private fun sound(on: Boolean) = audio.setIsMusicActive(on)
    private fun later(ms: Long) = ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS)

    /** The keys sent since the last look, each of them pressed and let go. */
    private fun sent(): List<Int> {
        val all = audio.dispatchedMediaKeyEvents.toList()
        audio.clearDispatchedMediaKeyEvents()
        assertEquals(all.indices.map { it % 2 }, all.map { it.action })
        return all.filter { it.action == KeyEvent.ACTION_DOWN }.map { it.keyCode }
    }

    @After
    fun close() = player.release()

    /** With one of these Play Protect blocks an APK that is opened from the phone's files. */
    @Test
    fun `the app declares nothing that blocks its installation`() {
        val info = testContext.packageManager.getPackageInfo(testContext.packageName, PackageManager.GET_SERVICES or PackageManager.GET_PERMISSIONS)
        val declared = info.requestedPermissions.orEmpty().toList() + info.services.orEmpty().mapNotNull { it.permission }
        assertTrue(declared.size > 5, "$declared")
        assertEquals(emptyList(), declared.filter { name -> listOf("READ_SMS", "RECEIVE_SMS", "NOTIFICATION_LISTENER", "ACCESSIBILITY").any { it in name } })
    }

    @Test
    fun `the music of another app is noticed and its keys stay in a break`() {
        player.connect()
        assertNull(now.ui.song)
        player.opened("com.spotify.music", "Spotify")
        sound(true)
        later(1_100)
        assertEquals("Spotify", assertNotNull(now.ui.song).title)
        assertTrue(now.ui.playing)
        sound(false)
        later(1_100)
        assertNotNull(now.ui.song)
        assertFalse(now.ui.playing)
    }

    @Test
    fun `the own music is not taken for that of another app`() {
        own = true
        sound(true)
        player.connect()
        assertNull(now.ui.song)
    }

    @Test
    fun `the keys act like those of a headset`() {
        sound(true)
        player.connect()
        player.toggle()
        // The key answers at once, though the sound still fades out.
        later(1_100)
        assertFalse(now.ui.playing)
        player.toggle()
        assertTrue(now.ui.playing)
        player.next()
        player.previous()
        assertEquals(listOf(KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_MEDIA_PREVIOUS), sent())
        // Nothing answered the key: the screen tells the truth again.
        sound(false)
        later(4_000)
        assertFalse(now.ui.playing)
    }

    @Test
    fun `a key that comes back does not start the own music`() {
        val other = testContext.graph.other
        val running = Robolectric.buildService(PlaybackService::class.java).create()
        val service = running.get()
        fun key() = service.onHeadsetKey(Intent(Intent.ACTION_MEDIA_BUTTON).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)))
        assertFalse(other.cameBack())
        other.play()
        assertTrue(key())
        later(100)
        assertFalse(service.player.playWhenReady)
        assertNull(other.now.value.ui.song)
        later(1_000)
        assertFalse(other.cameBack())
        // A session left open breaks the next test in the same process.
        running.destroy()
    }
}
