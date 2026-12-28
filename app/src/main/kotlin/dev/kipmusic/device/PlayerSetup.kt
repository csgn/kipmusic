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

/** Arama ve navigasyon sesine uyan, kulaklık çıkınca duran, ekran kapalıyken çalan ExoPlayer. */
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
    })
    return player
}

/** Açılamayan veya telefonun çözemediği şarkıyı atlar. Arka arkaya bütün sıra bozuksa durur. */
class SkipBroken(private val player: Player) : Player.Listener {
    private var inARow = 0

    /** Kendi atlaması dışındaki her geçişte sayım baştan başlar. */
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) inARow = 0
    }

    override fun onPlayerError(error: PlaybackException) {
        if (player.currentPosition > PLAYED_MS) inARow = 0
        skip()
    }

    /** Aynı türde iki şarkı arka arkaya gelince onTracksChanged çağrılmaz, bu yüzden her durumda bakılır. */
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
        /** Bu kadar çalmış şarkı baştan bozuk sayılmaz. */
        const val PLAYED_MS = 3_000L
    }
}

/** Sıra boşsa `null`. Sonuna kadar çalınmış sıra, sonraki açılışta baştan başlar. */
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

/** Karıştırma, tekrar ve dizilişi geri kurar. Şarkılar önceden sıraya konmuş olmalıdır. */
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

/** Yeni sıra kurulunca seçilen şarkıyı başa koyar. Yoksa öncesindeki şarkılar hiç çalmazdı. */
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
