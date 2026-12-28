package dev.kipmusic.device

import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.core.Press
import dev.kipmusic.core.TapCounter

/** Turns key events from the headset into the assigned action. */
class HeadsetKeys(
    private val handler: Handler,
    private val map: () -> HeadsetMap,
    private val perform: (HeadsetAction) -> Unit,
) {
    private val taps = TapCounter()
    private val timeout = Runnable { taps.timeout(SystemClock.uptimeMillis())?.let(::finish) }

    /** `true` if the event was handled here. The rest is left to Media3. */
    fun onKey(event: KeyEvent): Boolean {
        if (event.repeatCount > 0) return false
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (down) tap()
            // A Bluetooth headset counts the presses itself and sends the result as one command.
            KeyEvent.KEYCODE_MEDIA_NEXT -> if (down) finish(Press.Double)
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> if (down) finish(Press.Triple)
            else -> return false
        }
        return true
    }

    private fun tap() {
        handler.removeCallbacks(timeout)
        val press = taps.press(SystemClock.uptimeMillis())
        if (press != null) finish(press) else handler.postDelayed(timeout, taps.windowMs)
    }

    private fun finish(press: Press) = perform(map().actionFor(press))
}
