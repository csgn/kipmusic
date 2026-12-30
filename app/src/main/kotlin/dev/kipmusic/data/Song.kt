package dev.kipmusic.data

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** [file] is the SHA-256 digest of the content, so the same file cannot be added twice. */
@Entity(tableName = "song", indices = [Index("file", unique = true)])
data class Song(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val file: String,
    val title: String,
    val artist: String,
    val durationSec: Long,
    val coverFile: String? = null,
    val source: String = SOURCE_FILE,
    val sourceUrl: String? = null,
    val favorite: Boolean = false,
    /** UTC, seconds. */
    val addedAt: Long,
)

const val SOURCE_FILE = "file"
const val SOURCE_YOUTUBE = "youtube"
const val SOURCE_PODCAST = "podcast"

/** Stands before the address where a song without a file has its digest. */
const val ONLINE = "online:"

/** Nothing was downloaded yet, it plays over the internet. */
val Song.online: Boolean get() = file.startsWith(ONLINE)

/** One entry of a playlist or a podcast on the internet. [published] is UTC, seconds. */
data class Found(val url: String, val title: String, val artist: String = "", val durationSec: Long = 0, val published: Long? = null)

/** A playlist or a podcast on the internet. [cover] is an address. */
data class FoundList(val url: String, val title: String, val author: String = "", val cover: String? = null, val entries: List<Found> = emptyList())
