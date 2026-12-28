package dev.kipmusic.device

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetAction.Forward15
import dev.kipmusic.core.HeadsetAction.Next
import dev.kipmusic.core.HeadsetAction.PlayPause
import dev.kipmusic.core.HeadsetAction.Previous
import dev.kipmusic.core.HeadsetMap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HeadsetKeysTest {
    private var map = HeadsetMap()
    private val done = mutableListOf<HeadsetAction>()
    private val keys = HeadsetKeys(Handler(Looper.getMainLooper()), { map }, { done += it })

    private fun tap(code: Int) {
        assertTrue(keys.onKey(KeyEvent(KeyEvent.ACTION_DOWN, code)))
        assertTrue(keys.onKey(KeyEvent(KeyEvent.ACTION_UP, code)))
    }

    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS)

    @Test
    fun `triple press on a wired headset plays the previous song`() {
        repeat(3) { tap(KeyEvent.KEYCODE_HEADSETHOOK); idle(200) }
        idle(1000)
        assertEquals(listOf(Previous), done)
    }

    @Test
    fun `double press plays the next song`() {
        repeat(2) { tap(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); idle(200) }
        idle(1000)
        assertEquals(listOf(Next), done)
    }

    @Test
    fun `single press plays after a wait`() {
        tap(KeyEvent.KEYCODE_HEADSETHOOK)
        idle(300)
        assertEquals(emptyList(), done)
        idle(100)
        assertEquals(listOf(PlayPause), done)
    }

    @Test
    fun `bluetooth next and previous do the assigned action at once`() {
        map = HeadsetMap(double = Forward15)
        tap(KeyEvent.KEYCODE_MEDIA_NEXT)
        tap(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        assertEquals(listOf(Forward15, Previous), done)
    }

    @Test
    fun `long press and the play key are not consumed`() {
        assertFalse(keys.onKey(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_HEADSETHOOK, 1)))
        assertFalse(keys.onKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY)))
        assertFalse(keys.onKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)))
    }
}
