package dev.kipmusic.device

import android.app.NotificationManager
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import dev.kipmusic.core.ListRef
import dev.kipmusic.graph
import dev.kipmusic.testContext
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OtherPlayerTest {
    private val said = mutableListOf<String>()
    private val player = OtherPlayer(testContext, testContext.graph.scope) { at ->
        object : Remote {
            override fun play() { said += "play ${at.packageName}" }
            override fun pause() { said += "pause ${at.packageName}" }
            override fun next() { said += "next ${at.packageName}" }
            override fun previous() { said += "previous ${at.packageName}" }
        }
    }
    private val sessions = shadowOf(testContext.getSystemService(MediaSessionManager::class.java))

    private fun allow(on: Boolean = true) = shadowOf(testContext.getSystemService(NotificationManager::class.java))
        .setNotificationListenerAccessGranted(ComponentName(testContext, MediaListener::class.java), on)

    private fun app(name: String, title: String?, playing: Boolean): MediaController {
        val controller = MediaController(testContext, MediaSession(testContext, name).sessionToken)
        shadowOf(controller).setPackageName(name)
        shadowOf(controller).setMetadata(title?.let { MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, it).putString(MediaMetadata.METADATA_KEY_ARTIST, "North Line").putLong(MediaMetadata.METADATA_KEY_DURATION, 200_000).build() })
        shadowOf(controller).setPlaybackState(state(playing))
        sessions.addController(controller)
        return controller
    }

    private fun state(playing: Boolean) = PlaybackState.Builder()
        .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 50_000, 1f, SystemClock.elapsedRealtime()).build()

    @After
    fun close() = player.release()

    @Test
    fun `without the access nothing is seen and nothing is sent`() {
        app("music.one", "Morning Frost", true)
        player.connect()
        assertFalse(player.allowed)
        assertNull(player.now.value.ui.song)
        player.next()
        assertEquals(emptyList(), said)
    }

    @Test
    fun `the song of the playing app shows and follows the commands`() {
        allow()
        app(testContext.packageName, "Own song", true)
        app("music.quiet", "Another", false)
        val one = app("music.one", "Morning Frost", true)
        player.connect()
        val now = player.now.value
        assertEquals("music.one", now.app)
        assertEquals("Morning Frost" to "North Line", now.ui.song?.let { it.title to it.artist })
        assertEquals(ListRef.Other, now.ui.list)
        assertEquals(200_000, now.ui.durationMs)
        assertTrue(now.ui.playing && now.ui.positionMs >= 50_000)
        player.toggle()
        player.next()
        player.previous()
        shadowOf(one).executeOnPlaybackStateChanged(state(false))
        shadowOf(one).setPlaybackState(state(false))
        ShadowLooper.idleMainLooper(1_100, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertFalse(player.now.value.ui.playing)
        player.toggle()
        assertEquals(listOf("pause", "next", "previous", "play").map { "$it music.one" }, said)
    }

    @Test
    fun `it moves on to the app that starts playing and forgets one that closes`() {
        allow()
        app("music.one", "Morning Frost", false)
        player.connect()
        assertEquals("music.one", player.now.value.app)
        app("music.two", "Harbour", true)
        ShadowLooper.idleMainLooper(1_100, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertEquals("music.two", player.now.value.app)
        sessions.clearControllers()
        ShadowLooper.idleMainLooper(1_100, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertNull(player.now.value.ui.song)
        // The last app is remembered, so it can be opened again.
        assertEquals("music.two", player.now.value.app)
    }
}
