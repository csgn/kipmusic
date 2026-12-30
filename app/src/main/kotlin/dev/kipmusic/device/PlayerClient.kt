package dev.kipmusic.device

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongRepository
import dev.kipmusic.data.missing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The playback state the screens draw. */
data class PlayerUi(
    val song: Song? = null,
    val list: ListRef = ListRef.All,
    val playing: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: Repeat = Repeat.Off,
)

interface PlayerCommands {
    fun play(list: ListRef, songId: Long)
    fun toggle()
    fun next()
    fun previous()

    /** Unlike [previous] it does not start the song over first, unless there is none before it. */
    fun previousSong()
    fun seekTo(ms: Long)
    fun setShuffle(on: Boolean)
    fun setRepeat(repeat: Repeat)
    fun toggleFavorite()
}

const val SCREEN = "screen"

/** Those who need a connection. It closes with the last one. */
class Users {
    private val all = mutableSetOf<String>()
    fun add(user: String) { all += user }

    /** True if nobody is left. */
    fun drop(user: String): Boolean {
        all -= user
        return all.isEmpty()
    }
}

/** The only link of the interface to the playback service. Connected while the screen is visible or a run goes on. */
@OptIn(UnstableApi::class)
class PlayerClient(
    private val context: Context,
    private val songs: SongRepository,
    private val scope: CoroutineScope,
    /** Called for a song that was asked for but has no file yet. */
    private val fetch: (Song) -> Unit = {},
    private val token: () -> SessionToken = {
        SessionToken(context, ComponentName(context, PlaybackService::class.java))
    },
) : PlayerCommands {
    private data class Now(val id: Long?, val ui: PlayerUi)

    private val now = MutableStateFlow(Now(null, PlayerUi()))

    val ui: StateFlow<PlayerUi> = combine(now, songs.songs) { now, all ->
        val song = all.find { it.id == now.id }
        now.ui.copy(
            song = song,
            durationMs = if (now.ui.durationMs > 0) now.ui.durationMs else (song?.durationSec ?: 0) * 1000,
        )
    }.stateIn(scope, SharingStarted.Eagerly, PlayerUi())

    private var pending: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var ticking: Job? = null

    /** Commands given before the connection is made. */
    private val waiting = mutableListOf<(MediaController) -> Unit>()

    private val users = Users()

    /** The screen and a run each hold the connection as [user]. */
    fun connect(user: String = SCREEN) {
        users.add(user)
        if (pending != null) return
        val future = MediaController.Builder(context, token()).buildAsync()
        pending = future
        future.addListener({
            if (pending !== future || future.isCancelled) return@addListener
            val connected = runCatching { future.get() }.getOrElse {
                pending = null
                return@addListener
            }
            controller = connected
            connected.addListener(listener)
            read(connected)
            tick(connected.isPlaying)
            waiting.toList().also { waiting.clear() }.forEach { it(connected) }
        }, ContextCompat.getMainExecutor(context))
    }

    fun release(user: String = SCREEN) {
        if (!users.drop(user)) return
        ticking?.cancel()
        controller?.removeListener(listener)
        controller = null
        pending?.let(MediaController::releaseFuture)
        pending = null
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = read(player)
        override fun onIsPlayingChanged(isPlaying: Boolean) = tick(isPlaying)
    }

    private fun tick(on: Boolean) {
        ticking?.cancel()
        if (on) ticking = scope.launch {
            while (true) {
                delay(TICK_MS)
                controller?.let(::read)
            }
        }
    }

    private fun read(player: Player) {
        val item = player.currentMediaItem
        now.value = Now(
            id = item?.mediaId?.toLongOrNull(),
            ui = PlayerUi(
                list = item?.listRef ?: ListRef.All,
                playing = !Util.shouldShowPlayButton(player),
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = player.duration.takeIf { it != C.TIME_UNSET } ?: 0,
                shuffle = player.shuffleModeEnabled,
                repeat = player.repeat,
            ),
        )
    }

    private fun send(command: (MediaController) -> Unit) {
        controller?.let(command) ?: waiting.add(command)
    }

    override fun play(list: ListRef, songId: Long) = send { player ->
        val current = player.currentMediaItem
        if (current?.mediaId == songId.toString() && current.listRef == list) {
            Util.handlePlayButtonAction(player)
        } else scope.launch {
            songs.byIds(listOf(songId))[songId]?.takeIf { it.missing }?.let { return@launch fetch(it) }
            val ids = songs.playlist(list).map { it.id }
            val index = ids.indexOf(songId)
            if (index < 0) return@launch
            if (list is ListRef.Feed) player.shuffleModeEnabled = false
            player.setMediaItems(ids.map { songId(it, list) }, index, C.TIME_UNSET)
            player.prepare()
            player.play()
        }
    }

    override fun toggle() = send { Util.handlePlayPauseButtonAction(it) }
    override fun next() = send { it.seekToNext() }
    override fun previous() = send { it.seekToPrevious() }
    override fun previousSong() = send { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() else it.seekTo(it.currentMediaItemIndex, 0) }

    /** Media3 silently ignores a seek by position alone until the file is open. */
    override fun seekTo(ms: Long) = send { it.seekTo(it.currentMediaItemIndex, ms) }

    override fun setShuffle(on: Boolean) = send { it.shuffleModeEnabled = on }
    override fun setRepeat(repeat: Repeat) = send { it.repeat = repeat }

    override fun toggleFavorite() {
        val song = ui.value.song ?: return
        scope.launch { songs.setFavorite(song.id, !song.favorite) }
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
