package dev.kipmusic.device

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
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

/** Android lets only an app with notification access see what other apps play. This service reads no notification. */
class MediaListener : NotificationListenerService()

/** The keys another app listens to. */
interface Remote {
    fun play()
    fun pause()
    fun next()
    fun previous()
}

private fun remoteOf(at: MediaController): Remote = object : Remote {
    private val keys = at.transportControls
    override fun play() = keys.play()
    override fun pause() = keys.pause()
    override fun next() = keys.skipToNext()
    override fun previous() = keys.skipToPrevious()
}

/** What another app plays. [app] is the package of the last one seen, [name] what it is called. */
data class OtherNow(val app: String = "", val name: String = "", val ui: PlayerUi = PlayerUi(list = ListRef.Other))

/** Shows and controls the music of whichever app plays on the phone. Connected while the screen is visible. */
class OtherPlayer(private val context: Context, private val scope: CoroutineScope, private val remote: (MediaController) -> Remote = ::remoteOf) : PlayerCommands {
    private val me = ComponentName(context, MediaListener::class.java)
    private val _now = MutableStateFlow(OtherNow())
    val now: StateFlow<OtherNow> = _now.asStateFlow()

    private var at: MediaController? = null
    private var watching: Job? = null

    val allowed: Boolean get() = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(me)

    /** The apps are asked again and again: not every one of them announces its changes. */
    fun connect() {
        look()
        watching?.cancel()
        watching = scope.launch {
            while (true) {
                delay(LOOK_MS)
                look()
            }
        }
    }

    fun release() {
        watching?.cancel()
        at = null
    }

    private fun look() {
        val all = try {
            if (allowed) context.getSystemService(MediaSessionManager::class.java).getActiveSessions(me) else emptyList()
        } catch (_: SecurityException) {
            // The access was taken away in between.
            emptyList()
        }.filter { it.packageName != context.packageName }
        // An app that plays comes first, then the one shown so far. The phone lists the rest by importance.
        at = all.firstOrNull { it.plays } ?: all.firstOrNull { it.packageName == _now.value.app && it.title != null } ?: all.firstOrNull { it.title != null }
        val shown = at
        _now.value = if (shown == null) _now.value.copy(ui = PlayerUi(list = ListRef.Other)) else read(shown)
    }

    private fun read(from: MediaController): OtherNow {
        val about = from.metadata
        val state = from.playbackState
        val length = about?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0) ?: 0
        val since = if (from.plays && state != null) ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong() else 0
        val position = ((state?.position ?: 0) + since).coerceAtLeast(0)
        val artist = about?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: about?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val name = if (from.packageName == _now.value.app) _now.value.name else nameOf(from.packageName)
        val song = Song(OTHER_ID, "", from.title ?: name, artist.orEmpty(), length / 1000, addedAt = 0)
        return OtherNow(from.packageName, name, PlayerUi(song, ListRef.Other, from.plays, if (length > 0) position.coerceAtMost(length) else position, length))
    }

    private fun nameOf(app: String): String = runCatching {
        context.packageManager.run { getApplicationLabel(getApplicationInfo(app, 0)).toString() }
    }.getOrDefault(app)

    private fun send(command: Remote.() -> Unit) {
        at?.let { remote(it).command() }
    }

    /** Goes on with the music that was paused in the other app. */
    fun play() = send { play() }
    override fun toggle() = at?.let { if (it.plays) send { pause() } else send { play() } } ?: Unit
    override fun next() = send { next() }
    override fun previous() = send { previous() }

    // The run screen offers nothing more for another app.
    override fun play(list: ListRef, songId: Long) = Unit
    override fun seekTo(ms: Long) = Unit
    override fun setShuffle(on: Boolean) = Unit
    override fun setRepeat(repeat: Repeat) = Unit
    override fun toggleFavorite() = Unit

    private companion object {
        const val LOOK_MS = 1_000L
        const val OTHER_ID = -1L
    }
}

private val MediaController.plays: Boolean
    get() = playbackState?.state.let { it == PlaybackState.STATE_PLAYING || it == PlaybackState.STATE_BUFFERING }

private val MediaController.title: String?
    get() = metadata?.run { getString(MediaMetadata.METADATA_KEY_TITLE) ?: getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) }
