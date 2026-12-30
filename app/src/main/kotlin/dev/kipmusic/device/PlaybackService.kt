package dev.kipmusic.device

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.core.content.IntentCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.ListenableFuture
import dev.kipmusic.Graph
import dev.kipmusic.MainActivity
import dev.kipmusic.R
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.data.KipStore
import dev.kipmusic.data.Song
import dev.kipmusic.data.online
import dev.kipmusic.graph
import dev.kipmusic.localized
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch

/** The music lives here. It plays on when the interface closes, and keeps the queue and the position. */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val scope = MainScope()
    private val ready = CompletableDeferred<Unit>()

    /** Completed once the saved queue is loaded. */
    val restored: Deferred<Unit> get() = ready

    lateinit var player: ExoPlayer
        private set
    lateinit var session: MediaSession
        private set

    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_run) })
        player = buildPlayer(ExoPlayer.Builder(this).setMediaSourceFactory(graph.streams.factory()).setLoadControl(graph.streams.loadControl()))
        player.addListener(SkipBroken(player) { why -> player.currentMediaItem?.mediaId?.toLongOrNull()?.let { graph.trouble.value = Trouble(it, why) } })
        player.addListener(Saver())
        player.addListener(Listening())
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, player).setCallback(SessionCallback()).setSessionActivity(open).build()
        scope.launch {
            try {
                restore()
            } finally {
                ready.complete(Unit)
            }
        }
        scope.launch { dropDeleted() }
        // Once it is allowed the note about mobile data is out of date.
        scope.launch {
            graph.store.settings.collect { settings -> if (settings.mobileData) graph.trouble.update { it?.takeIf { it.why != Offline.Mobile } } }
        }
        scope.launch { graph.store.headset.collect { headsetMap = it } }
        // The music is turned down while a podcast is recorded and up again afterwards.
        scope.launch {
            combine(graph.podcast.now, graph.store.settings) { now, settings -> if (now == null) 1f else settings.duck / 100f }
                .distinctUntilChanged().collect { player.volume = it }
        }
    }

    private var headsetMap = HeadsetMap()
    private val headset by lazy { HeadsetKeys(Handler(Looper.getMainLooper()), { headsetMap }, ::perform) }

    /** The service was started by a headset key and has not played yet. */
    private var mustPlay = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.isHeadsetKey() == true && !player.playWhenReady) mustPlay = true
        return super.onStartCommand(intent, flags, startId)
    }

    /** Keys in the notification can also arrive as key events. They carry an address and are left to Media3. */
    private fun Intent.isHeadsetKey() = action == Intent.ACTION_MEDIA_BUTTON && data == null

    fun onHeadsetKey(intent: Intent): Boolean {
        if (!intent.isHeadsetKey()) return false
        if (graph.other.cameBack()) {
            mustPlay = false
            return true
        }
        val event = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) ?: return false
        if (mustPlay && event.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY) {
            if (event.action == KeyEvent.ACTION_DOWN) perform(HeadsetAction.PlayPause)
            return true
        }
        return headset.onKey(event)
    }

    fun perform(action: HeadsetAction): Job = scope.launch {
        // The key may have been pressed before settings and queue were loaded.
        restored.await()
        HeadsetActions(player, graph.songs).perform(action)
        if (mustPlay) {
            mustPlay = false
            Util.handlePlayButtonAction(player)
        }
    }

    override fun onGetSession(controllerInfo: ControllerInfo): MediaSession = session

    override fun onDestroy() {
        save()
        graph.nowPlaying.value = NowPlaying()
        graph.run.song(null)
        scope.cancel()
        session.release()
        player.release()
        super.onDestroy()
    }

    private suspend fun restore() {
        val saved = graph.usableSnapshot() ?: return
        val items = itemsOf(saved)
        if (player.mediaItemCount > 0) return
        player.setMediaItems(items, saved.index, saved.positionMs)
        player.restoreModes(saved)
        // A song from the internet is only asked for when it is played.
        if (graph.songs.byIds(listOf(saved.queue[saved.index])).values.none { it.online }) player.prepare()
    }

    private suspend fun itemsOf(saved: PlaybackSnapshot): List<MediaItem> {
        val songs = graph.songs.byIds(saved.queue)
        return saved.queue.map { graph.songs.playable(songs.getValue(it), saved.list) }
    }

    private suspend fun dropDeleted() {
        var before = emptySet<Long>()
        graph.songs.songs.collect { songs ->
            val now = songs.mapTo(HashSet()) { it.id }
            val gone = before - now
            before = now
            if (gone.isNotEmpty()) {
                for (i in player.mediaItemCount - 1 downTo 0) {
                    if (player.getMediaItemAt(i).mediaId.toLong() in gone) player.removeMediaItem(i)
                }
            }
            library = songs.associateBy { it.id }
            moveItems()
        }
    }

    private var library = emptyMap<Long, Song>()

    /** A song that got its file meanwhile, or lost it, is opened from its new place. The current one plays on until it is left. */
    private fun moveItems() {
        for (i in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(i)
            val song = library[item.mediaId.toLongOrNull() ?: continue] ?: continue
            if (i != player.currentMediaItemIndex && item.localConfiguration?.uri != graph.songs.uriOf(song)) player.replaceMediaItem(i, graph.songs.playable(song, item.listRef))
        }
    }

    private fun save() {
        if (!ready.isCompleted) return
        val snapshot = player.takeSnapshot(player.currentMediaItem?.listRef ?: return clearSaved())
        store { setSnapshot(snapshot) }
        listened(player.currentMediaItem, player.currentPosition)
    }

    private fun clearSaved() = store { setSnapshot(null) }

    /** Written in the app's scope so it finishes even while the service closes. */
    private fun store(write: suspend KipStore.() -> Unit) {
        val graph: Graph = graph
        graph.scope.launch { graph.store.write() }
    }

    private inner class Saver : Player.Listener {
        private var ticking: Job? = null

        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_POSITION_DISCONTINUITY,
                    Player.EVENT_PLAY_WHEN_READY_CHANGED,
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                )
            ) save()
            tell()
        }

        /** The run and the podcast recording learn from here what is playing. */
        private fun tell() {
            val id = player.currentMediaItem?.mediaId?.toLongOrNull()
            val next = NowPlaying(id, player.currentPosition.coerceAtLeast(0), player.isPlaying)
            val before = graph.nowPlaying.value
            graph.nowPlaying.value = next
            if (next.playing && (next.songId != before.songId || !before.playing)) {
                scope.launch { graph.run.song(id?.let { graph.songs.byIds(listOf(it))[it] }) }
            } else if (!next.playing && before.playing) graph.run.song(null)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) graph.trouble.value = null
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            ticking?.cancel()
            if (isPlaying) ticking = scope.launch {
                while (true) {
                    delay(SAVE_EVERY_MS)
                    save()
                }
            }
        }
    }

    /** Remembers where an episode was left. The last seconds count as its end. */
    private fun listened(item: MediaItem?, ms: Long) {
        if (item?.listRef !is ListRef.Feed) return
        val id = item.mediaId.toLongOrNull() ?: return
        val length = if (item.mediaId == player.currentMediaItem?.mediaId) player.duration else C.TIME_UNSET
        // Opened but not begun yet.
        if (ms <= 0 && player.playbackState != Player.STATE_ENDED) return
        val graph: Graph = graph
        graph.scope.launch { graph.songs.heard(id, ms, length != C.TIME_UNSET && ms > length - END_MS) }
    }

    /** Goes on with an episode where it was left, and says why a song was skipped. */
    private inner class Listening : Player.Listener {
        private var toldAt = 0L

        override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
            if (old.mediaItem == null || old.mediaItem?.mediaId == new.mediaItem?.mediaId) return
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                val item = old.mediaItem ?: return
                if (item.listRef is ListRef.Feed) graph.also { graph -> graph.scope.launch { graph.songs.heard(item.mediaId.toLong(), 0, true) } }
            } else listened(old.mediaItem, old.positionMs)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            scope.launch { moveItems() }
            if (mediaItem?.listRef !is ListRef.Feed || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT || player.currentPosition > 0) return
            val id = mediaItem.mediaId
            scope.launch {
                val at = graph.songs.stoppedAt(id.toLong())
                if (at > 0 && player.currentMediaItem?.mediaId == id && player.currentPosition < END_MS) player.seekTo(player.currentMediaItemIndex, at)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val why = error.offline ?: return
            if (!player.playWhenReady) return
            val now = SystemClock.elapsedRealtime()
            if (toldAt != 0L && now - toldAt < TELL_EVERY_MS) return
            toldAt = now
            scope.launch {
                val words = localized(graph.store.settings.first().language)
                val text = when (why) { Offline.NoNetwork -> R.string.stream_offline; Offline.Mobile -> R.string.stream_mobile; Offline.Refused -> R.string.stream_refused }
                Toast.makeText(this@PlaybackService, words.getString(text), Toast.LENGTH_LONG).show()
            }
        }
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onMediaButtonEvent(session: MediaSession, controllerInfo: ControllerInfo, intent: Intent): Boolean =
            onHeadsetKey(intent)

        override fun onPlaybackResumption(
            mediaSession: MediaSession, controller: ControllerInfo, isForPlayback: Boolean,
        ): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
            // restore() sets the queue, shuffle and repeat. Here only what it has set is handed over.
            restored.await()
            val items = List(player.mediaItemCount, player::getMediaItemAt)
            if (items.isEmpty()) throw UnsupportedOperationException("No saved queue")
            MediaItemsWithStartPosition(items, player.currentMediaItemIndex, player.currentPosition)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: ControllerInfo, mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = scope.future { resolve(mediaItems).filterNotNull() }

        override fun onSetMediaItems(
            mediaSession: MediaSession, controller: ControllerInfo, mediaItems: List<MediaItem>,
            startIndex: Int, startPositionMs: Long,
        ): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
            val found = resolve(mediaItems)
            // Skipping items that were not found shifts the start index.
            val index = if (startIndex == C.INDEX_UNSET) startIndex else found.take(startIndex).count { it != null }
            val items = found.filterNotNull()
            MediaItemsWithStartPosition(items, if (index < items.size) index else 0, startPositionMs)
        }

        /** An item with an unknown id becomes `null`. */
        private suspend fun resolve(items: List<MediaItem>): List<MediaItem?> {
            val songs = graph.songs.byIds(items.mapNotNull { it.mediaId.toLongOrNull() })
            return items.map { item ->
                item.mediaId.toLongOrNull()?.let(songs::get)?.let { graph.songs.playable(it, item.listRef) }
            }
        }
    }

    private companion object {
        const val SAVE_EVERY_MS = 5_000L
        const val END_MS = 15_000L
        const val TELL_EVERY_MS = 60_000L
    }
}
