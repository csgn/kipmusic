package dev.kipmusic.data

import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** [file] içeriğin SHA-256 özetidir, bu yüzden aynı dosya ikinci kez eklenemez. */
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
    /** UTC, saniye. */
    val addedAt: Long,
)

const val SOURCE_FILE = "file"
const val SOURCE_YOUTUBE = "youtube"
