package dev.kipmusic.device

import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.core.Repeat
import kotlin.random.Random

/** An ExoPlayer that yields to calls and navigation, stops when the headset is unplugged and plays with the screen off. */
@OptIn(UnstableApi::class)
fun buildPlayer(builder: ExoPlayer.Builder): ExoPlayer {
    val music = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()
    val player = builder
        .setAudioAttributes(music, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()
    player.setShuffleOrder(CurrentFirst(DefaultShuffleOrder(0)))
    player.addListener(object : Player.Listener {
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (shuffleModeEnabled && player.mediaItemCount > 0) {
                player.setShuffleOrder(CurrentFirst(currentFirst(player.mediaItemCount, player.currentMediaItemIndex)))
            }
        }

        /** The Wi-Fi is only kept awake for a song that comes over it. */
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) =
            player.setWakeMode(if (mediaItem?.localConfiguration?.uri?.scheme?.startsWith("http") == true) C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL)
    })
    return player
}

/**
 * Skips a song that cannot be opened or decoded. Stops when the whole queue in a row is broken.
 * Without the internet only songs of the phone are worth a try. [onStuck] hears why the music stopped for want of it.
 */
class SkipBroken(private val player: Player, private val onStuck: (Offline) -> Unit = {}) : Player.Listener {
    private var inARow = 0

    /** The song the skipping began at. */
    private var first = 0

    /** Counting starts over at every change except its own skip. */
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) inARow = 0
    }

    override fun onPlayerError(error: PlaybackException) {
        // Nobody wants to hear it now. The next press on play tries again.
        val offline = error.offline
        if (offline != null && !player.playWhenReady) return
        if (player.currentPosition > PLAYED_MS) inARow = 0
        when (offline) {
            null -> skip()
            Offline.Refused -> {
                if (inARow == 0) first = player.currentMediaItemIndex
                // Each try takes seconds, a long list would keep the runner waiting.
                if (inARow + 1 < REFUSED_IN_A_ROW && player.hasNextMediaItem()) skip() else {
                    if (inARow > 0) player.seekTo(first, C.TIME_UNSET)
                    stuck(offline)
                }
            }
            else -> nextOnPhone()?.let { player.seekTo(it, C.TIME_UNSET); player.prepare() } ?: stuck(offline)
        }
    }

    private fun stuck(why: Offline) {
        inARow = 0
        player.pause()
        onStuck(why)
    }

    private fun nextOnPhone(): Int? = generateSequence(next(player.currentMediaItemIndex), ::next)
        .firstOrNull { player.getMediaItemAt(it).localConfiguration?.uri?.scheme?.startsWith("http") != true }

    private fun next(index: Int): Int? =
        player.currentTimeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled).takeIf { it != C.INDEX_UNSET }

    /** onTracksChanged is not called for two songs of the same type in a row, so every state is checked. */
    override fun onEvents(player: Player, events: Player.Events) {
        val changed = events.containsAny(
            Player.EVENT_TRACKS_CHANGED,
            Player.EVENT_MEDIA_ITEM_TRANSITION,
            Player.EVENT_PLAYBACK_STATE_CHANGED,
            Player.EVENT_PLAY_WHEN_READY_CHANGED,
        )
        if (!changed || !player.playWhenReady || player.playbackState != Player.STATE_READY) return
        val tracks = player.currentTracks
        if (tracks.containsType(C.TRACK_TYPE_AUDIO) && !tracks.isTypeSupported(C.TRACK_TYPE_AUDIO, true)) skip()
    }

    private fun skip() {
        inARow++
        if (inARow < player.mediaItemCount && player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.prepare()
        } else {
            inARow = 0
            player.pause()
        }
    }

    private companion object {
        /** A song that has played this long is not considered broken from the start. */
        const val PLAYED_MS = 3_000L
        const val REFUSED_IN_A_ROW = 3
    }
}

/** `null` when the queue is empty. A queue played to its end starts from the top at the next launch. */
fun Player.takeSnapshot(list: ListRef): PlaybackSnapshot? {
    if (mediaItemCount == 0) return null
    val order = if (!shuffleModeEnabled) null else {
        generateSequence(currentTimeline.getFirstWindowIndex(true)) {
            currentTimeline.getNextWindowIndex(it, Player.REPEAT_MODE_OFF, true)
        }.takeWhile { it != C.INDEX_UNSET }.toList()
    }
    val ended = playbackState == Player.STATE_ENDED
    return PlaybackSnapshot(
        list = list,
        queue = List(mediaItemCount) { getMediaItemAt(it).mediaId.toLong() },
        index = if (ended) order?.first() ?: 0 else currentMediaItemIndex,
        positionMs = if (ended) 0 else currentPosition.coerceAtLeast(0),
        shuffleOrder = order,
        repeat = repeat,
    )
}

/** Restores shuffle, repeat and the order. The songs must be in the queue already. */
@OptIn(UnstableApi::class)
fun ExoPlayer.restoreModes(snapshot: PlaybackSnapshot) {
    repeat = snapshot.repeat
    val order = snapshot.shuffleOrder
    shuffleModeEnabled = order != null
    if (order != null) setShuffleOrder(CurrentFirst(DefaultShuffleOrder(order.toIntArray(), Random.nextLong())))
}

var Player.repeat: Repeat
    get() = when (repeatMode) {
        Player.REPEAT_MODE_ALL -> Repeat.All
        Player.REPEAT_MODE_ONE -> Repeat.One
        else -> Repeat.Off
    }
    set(value) {
        repeatMode = when (value) {
            Repeat.Off -> Player.REPEAT_MODE_OFF
            Repeat.All -> Player.REPEAT_MODE_ALL
            Repeat.One -> Player.REPEAT_MODE_ONE
        }
    }

@OptIn(UnstableApi::class)
private fun currentFirst(count: Int, first: Int): DefaultShuffleOrder {
    val rest = (0 until count).filter { it != first }.shuffled()
    val order = if (first in 0 until count) listOf(first) + rest else rest
    return DefaultShuffleOrder(order.toIntArray(), Random.nextLong())
}

/** Puts the chosen song first in a new queue. Otherwise the songs before it would never play. */
@OptIn(UnstableApi::class)
private class CurrentFirst(private val order: ShuffleOrder) : ShuffleOrder by order {
    override fun cloneAndSet(insertionCount: Int, startIndex: Int): ShuffleOrder =
        CurrentFirst(currentFirst(insertionCount, startIndex))

    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): ShuffleOrder =
        CurrentFirst(order.cloneAndInsert(insertionIndex, insertionCount))

    override fun cloneAndRemove(indexFrom: Int, indexToExclusive: Int): ShuffleOrder =
        CurrentFirst(order.cloneAndRemove(indexFrom, indexToExclusive))

    override fun cloneAndClear(): ShuffleOrder = CurrentFirst(order.cloneAndClear())
}
