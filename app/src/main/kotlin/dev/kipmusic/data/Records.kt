package dev.kipmusic.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.RunFacts
import dev.kipmusic.core.localOf

// Zamanlar UTC saniye, uzunluk metre, su ml, sıcaklık °C.

@Entity(tableName = "tag", indices = [Index("name", unique = true)])
data class Tag(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    tableName = "song_tag", primaryKeys = ["songId", "tagId"], indices = [Index("tagId")],
    foreignKeys = [
        ForeignKey(Song::class, ["id"], ["songId"], ForeignKey.CASCADE),
        ForeignKey(Tag::class, ["id"], ["tagId"], ForeignKey.CASCADE),
    ],
)
data class SongTag(val songId: Long, val tagId: Long)

@Entity(tableName = "album")
data class Album(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val color: Int)

@Entity(
    tableName = "album_song", primaryKeys = ["albumId", "songId"], indices = [Index("songId")],
    foreignKeys = [
        ForeignKey(Album::class, ["id"], ["albumId"], ForeignKey.CASCADE),
        ForeignKey(Song::class, ["id"], ["songId"], ForeignKey.CASCADE),
    ],
)
data class AlbumSong(val albumId: Long, val songId: Long, val position: Int)

/** Etiketlerden oluşan çalma biçimi. */
@Entity(tableName = "kip")
data class Kip(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val color: Int)

@Entity(
    tableName = "kip_tag", primaryKeys = ["kipId", "tagId"], indices = [Index("tagId")],
    foreignKeys = [
        ForeignKey(Kip::class, ["id"], ["kipId"], ForeignKey.CASCADE),
        ForeignKey(Tag::class, ["id"], ["tagId"], ForeignKey.CASCADE),
    ],
)
data class KipTag(val kipId: Long, val tagId: Long)

enum class DownloadState { Queued, Running, Done, Failed }

@Entity(tableName = "download")
data class Download(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val status: DownloadState = DownloadState.Queued,
    val progress: Int = 0,
    val title: String = "",
    val error: String? = null,
    val songId: Long? = null,
)

enum class RunState { Active, Paused, Finished }

/** [elapsedSec] başlangıçtan beri geçen süredir, molalar dahil. Yarım kalan koşu buradan sürer. */
@Entity(tableName = "run", indices = [Index("startUtc")])
data class Run(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startUtc: Long,
    val endUtc: Long? = null,
    val zoneId: String,
    val distanceM: Double = 0.0,
    val activeSec: Long = 0,
    val elapsedSec: Long = 0,
    val kcal: Int = 0,
    val place: String = "beach",
    val weather: String = "clear",
    val tempC: Double? = null,
    val goalType: GoalType = GoalType.Free,
    val goalValue: Double? = null,
    val note: String = "",
    val state: RunState = RunState.Active,
) {
    val goal: Goal get() = Goal(goalType, goalValue)
    val local get() = localOf(startUtc, zoneId)
    val day get() = local.toLocalDate()
    val counts: Boolean get() = facts.counts
    val facts: RunFacts get() = RunFacts(day, local.hour, distanceM, activeSec, kcal, weather)
}

@Entity(
    tableName = "run_point", indices = [Index("runId")],
    foreignKeys = [ForeignKey(Run::class, ["id"], ["runId"], ForeignKey.CASCADE)],
)
data class RunPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: Long,
    val tSec: Long,
    val lat: Double,
    val lon: Double,
    val speedMps: Float,
    val accuracyM: Float,
)

@Entity(
    tableName = "breather", primaryKeys = ["runId", "startSec"],
    foreignKeys = [ForeignKey(Run::class, ["id"], ["runId"], ForeignKey.CASCADE)],
)
data class Breather(val runId: Long, val startSec: Long, val durationSec: Long)

/** Dinlenen şarkı. Ad kopyadır, şarkı silinse de okunur. */
@Entity(
    tableName = "play", indices = [Index("runId"), Index("songId")],
    foreignKeys = [
        ForeignKey(Run::class, ["id"], ["runId"], ForeignKey.CASCADE),
        ForeignKey(Song::class, ["id"], ["songId"], ForeignKey.SET_NULL),
    ],
)
data class Play(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: Long?,
    val songId: Long?,
    val title: String,
    val artist: String,
    val startUtc: Long,
)

enum class MediaType { Photo, Video }

@Entity(
    tableName = "media", indices = [Index("runId"), Index("file", unique = true)],
    foreignKeys = [ForeignKey(Run::class, ["id"], ["runId"], ForeignKey.SET_NULL)],
)
data class Media(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: Long?,
    val type: MediaType,
    val file: String,
    val takenUtc: Long,
    val zoneId: String,
    val durationSec: Long? = null,
    /** Yalnızca kullanıcı "Anıya ekle" derse `true` olur. */
    val inMemory: Boolean = false,
)

@Entity(tableName = "show")
data class Show(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val color: Int)

@Entity(
    tableName = "episode", indices = [Index("showId"), Index("runId")],
    foreignKeys = [
        ForeignKey(Show::class, ["id"], ["showId"], ForeignKey.CASCADE),
        ForeignKey(Run::class, ["id"], ["runId"], ForeignKey.SET_NULL),
    ],
)
data class Episode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val showId: Long,
    val runId: Long?,
    val title: String,
    val voiceFile: String,
    val durationSec: Long = 0,
    /** 0-100. */
    val musicVolume: Int = 25,
    val recordedUtc: Long,
    val zoneId: String,
    /** Kayıt sürerken `false`. Uygulama kapanırsa parça açılışta kurtarılır. */
    val finished: Boolean = false,
)

/** Kayıt sırasında çalan müzik. Ses ayrı tutulur, müzik sesi sonradan değişebilir. */
@Entity(
    tableName = "episode_music", indices = [Index("episodeId"), Index("songId")],
    foreignKeys = [
        ForeignKey(Episode::class, ["id"], ["episodeId"], ForeignKey.CASCADE),
        ForeignKey(Song::class, ["id"], ["songId"], ForeignKey.SET_NULL),
    ],
)
data class EpisodeMusic(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val episodeId: Long,
    val songId: Long?,
    val offsetMs: Long,
    val songPositionMs: Long,
    val durationMs: Long,
)

@Entity(tableName = "water", indices = [Index("utc")])
data class Water(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val utc: Long,
    val zoneId: String,
    val ml: Int,
)
