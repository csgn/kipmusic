package dev.kipmusic.device

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongRepository
import java.io.File

const val EXTRA_LIST = "kip.list"

/** Arayüzden servise giden öğe: yalnızca kimlik ve liste. Dosyayı servis bulur. */
fun songId(id: Long, list: ListRef): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setMediaMetadata(MediaMetadata.Builder().setExtras(listExtras(list)).build())
    .build()

/** Çalınabilir öğe. Ad, sanatçı ve kapak bildirimde ve kilit ekranında görünür. */
fun SongRepository.playable(song: Song, list: ListRef): MediaItem = MediaItem.Builder()
    .setMediaId(song.id.toString())
    .setUri(fileOf(song).toUri())
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist.ifEmpty { null })
            .setArtworkUri(song.coverFile?.let { File(coversDir, it).toUri() })
            .setIsPlayable(true)
            .setExtras(listExtras(list))
            .build(),
    )
    .build()

val MediaItem.listRef: ListRef
    get() = mediaMetadata.extras?.getString(EXTRA_LIST).let { name -> ListRef.entries.find { it.name == name } } ?: ListRef.All

private fun listExtras(list: ListRef) = Bundle().apply { putString(EXTRA_LIST, list.name) }
