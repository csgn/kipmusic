package dev.kipmusic.device

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.neighborList
import dev.kipmusic.data.SongRepository

/** What the headset actions do in the player. */
@OptIn(UnstableApi::class)
class HeadsetActions(private val player: Player, private val songs: SongRepository) {
    suspend fun perform(action: HeadsetAction) {
        when (action) {
            HeadsetAction.PlayPause -> Util.handlePlayPauseButtonAction(player)
            HeadsetAction.Next -> player.seekToNext()
            HeadsetAction.Previous -> player.seekToPrevious()
            HeadsetAction.Forward15 -> skip(SKIP_MS)
            HeadsetAction.Back15 -> skip(-SKIP_MS)
            HeadsetAction.NextList -> changeList(1)
            HeadsetAction.PreviousList -> changeList(-1)
            HeadsetAction.Favorite -> toggleFavorite()
        }
    }

    private fun skip(ms: Long) {
        val end = player.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        player.seekTo((player.currentPosition + ms).coerceIn(0, end))
    }

    private suspend fun toggleFavorite() {
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val song = songs.byIds(listOf(id))[id] ?: return
        songs.setFavorite(id, !song.favorite)
    }

    private suspend fun changeList(step: Int) {
        val current = player.currentMediaItem?.listRef ?: ListRef.All
        val filled = songs.allLists().associateWith { songs.playlist(it) }.filterValues { it.isNotEmpty() }
        val next = neighborList(current, filled.keys.toList(), step) ?: return
        player.setMediaItems(filled.getValue(next).map { songs.playable(it, next) }, /* resetPosition = */ true)
        player.prepare()
    }

    private companion object {
        const val SKIP_MS = 15_000L
    }
}
