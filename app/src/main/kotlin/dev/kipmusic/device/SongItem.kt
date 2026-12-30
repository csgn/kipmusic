package dev.kipmusic.device

import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongRepository
import dev.kipmusic.data.online
import java.io.File

const val EXTRA_LIST = "kip.list"

/** The item sent from the interface to the service: only the id and the list. The service finds the file. */
fun songId(id: Long, list: ListRef): MediaItem = MediaItem.Builder()
    .setMediaId(id.toString())
    .setMediaMetadata(MediaMetadata.Builder().setExtras(listExtras(list)).build())
    .build()

/** A playable item. Title, artist and cover show in the notification and on the lock screen. */
fun SongRepository.playable(song: Song, list: ListRef): MediaItem = MediaItem.Builder()
    .setMediaId(song.id.toString())
    .setUri(uriOf(song))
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

/** The file on the phone, or the address of a song without one. */
fun SongRepository.uriOf(song: Song): Uri = if (song.online) Uri.parse(song.sourceUrl) else fileOf(song).toUri()

val MediaItem.listRef: ListRef
    get() = ListRef.of(mediaMetadata.extras?.getString(EXTRA_LIST)) ?: ListRef.All

private fun listExtras(list: ListRef) = Bundle().apply { putString(EXTRA_LIST, list.name) }
