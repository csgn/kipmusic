package dev.kipmusic.device

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What another app plays. [app] is the package of the one opened last from here, [name] what it is called. */
data class OtherNow(val app: String = "", val name: String = "", val ui: PlayerUi = PlayerUi(list = ListRef.Other))

/** Another app is heard if the runs use one, unless the own player was started since. */
fun otherHeard(otherApp: Boolean, own: PlayerUi) = otherApp && !own.playing

/**
 * Controls the music of whichever app played last, with the same key events as a headset. The song itself stays unknown:
 * seeing it needs notification access, and Play Protect blocks the installation of an APK that can ask for it.
 * Connected while the screen is visible or a run goes on. [own] tells whether the music of this app is what sounds.
 */
class OtherPlayer(context: Context, private val scope: CoroutineScope, private val own: () -> Boolean) : PlayerCommands {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val _now = MutableStateFlow(OtherNow())
    val now: StateFlow<OtherNow> = _now.asStateFlow()

    private var watching: Job? = null

    /** Until then a command that was just given counts, the sound follows a little later. */
    private var trustUntil = 0L
    private var sentAt = -BOUNCE_MS

    private val users = Users()

    fun connect(user: String = SCREEN) {
        users.add(user)
        look()
        watching?.cancel()
        watching = scope.launch {
            while (true) {
                delay(LOOK_MS)
                look()
            }
        }
    }

    fun release(user: String = SCREEN) {
        if (users.drop(user)) watching?.cancel()
    }

    /** [app] was opened from here, so it is most likely the one that plays. */
    fun opened(app: String, name: String) {
        _now.value = _now.value.run { copy(app = app, name = name, ui = ui.copy(song = ui.song?.copy(title = name))) }
    }

    private fun look() {
        if (SystemClock.elapsedRealtime() < trustUntil) return
        show(audio.isMusicActive && !own())
    }

    /** Once music was heard its keys stay, also while it is paused. */
    private fun show(playing: Boolean) {
        val at = _now.value
        val song = at.ui.song ?: if (playing) Song(OTHER_ID, "", at.name, "", 0, addedAt = 0) else null
        _now.value = at.copy(ui = at.ui.copy(song = song, playing = playing))
    }

    private fun send(key: Int) {
        val at = SystemClock.elapsedRealtime()
        sentAt = at
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) audio.dispatchMediaKeyEvent(KeyEvent(at, at, action, key, 0))
    }

    private fun set(playing: Boolean) {
        send(if (playing) KeyEvent.KEYCODE_MEDIA_PLAY else KeyEvent.KEYCODE_MEDIA_PAUSE)
        trustUntil = SystemClock.elapsedRealtime() + TRUST_MS
        if (_now.value.ui.song != null) show(playing)
    }

    /**
     * The phone hands a key to the app that played last. If that is this app, the key comes back and must not start its own music.
     * True if the key that has just arrived is such a one. Then no other app is there to be controlled.
     */
    fun cameBack(): Boolean {
        if (SystemClock.elapsedRealtime() - sentAt >= BOUNCE_MS) return false
        trustUntil = 0
        _now.value = _now.value.copy(ui = PlayerUi(list = ListRef.Other))
        return true
    }

    /** Goes on with the music that was paused in the other app. */
    fun play() = set(true)
    override fun toggle() = set(!_now.value.ui.playing)
    override fun next() = send(KeyEvent.KEYCODE_MEDIA_NEXT)
    override fun previous() = send(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    override fun previousSong() = previous()

    // The run screen offers nothing more for another app.
    override fun play(list: ListRef, songId: Long) = Unit
    override fun seekTo(ms: Long) = Unit
    override fun setShuffle(on: Boolean) = Unit
    override fun setRepeat(repeat: Repeat) = Unit
    override fun toggleFavorite() = Unit

    private companion object {
        const val LOOK_MS = 1_000L
        const val TRUST_MS = 2_500L
        const val BOUNCE_MS = 700L
        const val OTHER_ID = -1L
    }
}
