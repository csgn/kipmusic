package dev.kipmusic.device

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.playlistLink
import dev.kipmusic.core.youtubeLink
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadFailed
import dev.kipmusic.data.DownloadQueue
import dev.kipmusic.data.FEED_COVER
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.SOURCE_YOUTUBE
import dev.kipmusic.data.SongRepository
import dev.kipmusic.data.online
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

/** What was found at an address. For a playlist that is looked at again [album] is its album and [list] holds only what is new. */
sealed interface Finding {
    data object Nothing : Finding
    data class Looking(val url: String) : Finding
    data class Ready(val list: FoundList, val album: Long? = null) : Finding
    data class Failed(val url: String, val reason: DownloadError, val album: Long? = null) : Finding
}

/** Looks into playlists and podcasts on the internet and brings them into the library. */
class Finder(
    private val songs: SongRepository,
    private val downloads: DownloadQueue,
    private val scope: CoroutineScope,
    private val clockMs: () -> Long = SystemClock::elapsedRealtime,
    private val picture: suspend (String) -> ByteArray = { readWeb(it, PICTURE_BYTES) },
    private val source: suspend (String) -> FoundList,
) {
    private val state = MutableStateFlow<Finding>(Finding.Nothing)
    val now: StateFlow<Finding> = state
    private var looking: Job? = null

    private val fresh = MutableStateFlow<Set<Long>>(emptySet())

    /** The podcasts being looked at for new episodes. */
    val refreshing: StateFlow<Set<Long>> = fresh
    private val lookedAt = HashMap<Long, Long>()
    private val covering = Mutex()

    /** [album] was made of this playlist, only what it does not hold is offered. */
    fun look(url: String, album: Long? = null) {
        looking?.cancel()
        state.value = Finding.Looking(url)
        looking = scope.launch {
            state.value = try {
                val list = source(url)
                val had = if (album == null) emptySet() else songs.list(ListRef.Album(album)).mapTo(HashSet()) { it.sourceUrl }
                Finding.Ready(list.copy(entries = list.entries.filter { it.url !in had }), album)
            } catch (e: DownloadFailed) {
                Finding.Failed(url, e.reason, album)
            }
        }
    }

    fun forget() {
        looking?.cancel()
        state.value = Finding.Nothing
    }

    /** Returns the album. With [download] the files are fetched too. */
    suspend fun addAlbum(ready: Finding.Ready, chosen: List<Found>, color: Int, download: Boolean): Long {
        val album = ready.album?.also { songs.addTo(it, chosen) } ?: songs.addList(ready.list, chosen, color)
        val urls = chosen.mapTo(HashSet()) { it.url }
        if (download) downloads.addAll(songs.list(ListRef.Album(album)).filter { it.sourceUrl in urls })
        scope.launch { cover() }
        return album
    }

    /** Returns the podcast. */
    suspend fun follow(list: FoundList, color: Int): Long {
        val id = songs.follow(list, color)
        lookedAt[id] = clockMs()
        scope.launch { coverFeed(id, list.cover) }
        return id
    }

    /** Looks for new episodes. Unless [asked] by the user, not more often than every half hour. */
    fun refresh(id: Long, asked: Boolean) = scope.launch {
        if (id in fresh.value || !asked && lookedAt[id]?.let { clockMs() - it < REFRESH_MS } == true) return@launch
        val feed = songs.music.first().lists.feeds.find { it.id == id } ?: return@launch
        fresh.update { it + id }
        try {
            follow(source(feed.url), feed.color)
        } catch (_: DownloadFailed) {
            // The episodes that are here stay. The next look may succeed.
        } finally {
            fresh.update { it - id }
        }
    }

    /** Fetches the missing pictures of songs that came from a playlist. Without a connection it stops and goes on another time. */
    suspend fun cover() = covering.withLock {
        try {
            for (song in songs.songs.first()) {
                if (!song.online || song.coverFile != null || song.source != SOURCE_YOUTUBE) continue
                val video = song.sourceUrl?.substringAfterLast('/') ?: continue
                try {
                    save("yt-$video", picture("https://i.ytimg.com/vi/$video/mqdefault.jpg"))
                } catch (_: java.io.FileNotFoundException) {
                    continue
                }
                // It may have been downloaded meanwhile, with a better picture.
                if (songs.byIds(listOf(song.id))[song.id]?.coverFile == null) songs.setCover(song.id, "yt-$video")
            }
        } catch (_: IOException) {
        }
    }

    private suspend fun coverFeed(id: Long, url: String?) {
        val feed = songs.music.first().lists.feeds.find { it.id == id } ?: return
        val name = "$FEED_COVER$id"
        // New episodes get the picture that is here already.
        if (feed.coverFile != null) return songs.setFeedCover(id, feed.coverFile)
        try {
            save(name, withContext(Dispatchers.Default) { smaller(picture(url ?: return@withContext null)) } ?: return)
            songs.setFeedCover(id, name)
        } catch (_: IOException) {
        }
    }

    private suspend fun save(name: String, bytes: ByteArray) = withContext(Dispatchers.IO) {
        songs.coversDir.mkdirs()
        File(songs.coversDir, name).writeBytes(bytes)
    }

    private companion object {
        const val REFRESH_MS = 30 * 60_000L
        const val PICTURE_BYTES = 12_000_000
        const val PICTURE_SIDE = 600

        /** Pictures of podcasts are up to 3000 wide, it would be decoded for every row. `null` when it is no picture. */
        fun smaller(bytes: ByteArray): ByteArray? {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
            if (size.outWidth <= 0) return null
            val by = generateSequence(1) { it * 2 }.takeWhile { minOf(size.outWidth, size.outHeight) / it >= PICTURE_SIDE }.lastOrNull() ?: 1
            if (by == 1 && bytes.size < 300_000) return bytes
            val picture = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = by }) ?: return null
            return ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        }
    }
}

/** YouTube playlists are read by yt-dlp, everything else is a podcast. */
suspend fun listAt(url: String, ytdlp: Ytdlp): FoundList {
    val list = playlistLink(url)
    if (list == null && youtubeLink(url) != null) throw DownloadFailed(DownloadError.BadLink)
    return if (list != null) ytdlp.playlist(list) else podcastAt(url)
}
