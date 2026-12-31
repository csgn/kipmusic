package dev.kipmusic.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.RoadKind
import dev.kipmusic.core.RunFacts
import dev.kipmusic.core.Sample
import dev.kipmusic.core.TaskKind
import dev.kipmusic.core.localOf

// Times are UTC seconds, lengths metres, water ml, temperature °C.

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
data class Album(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val color: Int,
    /** The playlist it was made from. */
    val sourceUrl: String? = null,
)

@Entity(
    tableName = "album_song", primaryKeys = ["albumId", "songId"], indices = [Index("songId")],
    foreignKeys = [
        ForeignKey(Album::class, ["id"], ["albumId"], ForeignKey.CASCADE),
        ForeignKey(Song::class, ["id"], ["songId"], ForeignKey.CASCADE),
    ],
)
data class AlbumSong(val albumId: Long, val songId: Long, val position: Int)

/** A way of playing made of tags. */
@Entity(tableName = "mood")
data class Mood(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val color: Int)

@Entity(
    tableName = "mood_tag", primaryKeys = ["moodId", "tagId"], indices = [Index("tagId")],
    foreignKeys = [
        ForeignKey(Mood::class, ["id"], ["moodId"], ForeignKey.CASCADE),
        ForeignKey(Tag::class, ["id"], ["tagId"], ForeignKey.CASCADE),
    ],
)
data class MoodTag(val moodId: Long, val tagId: Long)

/** A podcast from the internet. Its episodes are songs with their own source. */
@Entity(tableName = "feed", indices = [Index("url", unique = true)])
data class Feed(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val url: String, val title: String, val author: String = "", val color: Int = 0,
    val coverFile: String? = null,
)

/** The place of an episode in its podcast and in the ear of the listener. */
@Entity(
    tableName = "feed_item", indices = [Index("feedId")],
    foreignKeys = [
        ForeignKey(Feed::class, ["id"], ["feedId"], ForeignKey.CASCADE),
        ForeignKey(Song::class, ["id"], ["songId"], ForeignKey.CASCADE),
    ],
)
data class FeedItem(
    @PrimaryKey val songId: Long, val feedId: Long, val position: Int,
    /** UTC, seconds. */
    val published: Long? = null,
    val stoppedMs: Long = 0,
    val heard: Boolean = false,
)

enum class DownloadState { Queued, Running, Done, Failed }

@Entity(tableName = "download")
data class Download(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val status: DownloadState = DownloadState.Queued,
    val progress: Int = 0,
    val title: String = "",
    val error: String? = null,
    /** The song it became. A download that starts with one gives a song of a list its file. */
    val songId: Long? = null,
)

enum class RunState { Active, Paused, Finished }

/** [elapsedSec] is the time since the start, breaks included. An unfinished run goes on from here. */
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

/** A song that was listened to. The title is a copy, readable even after the song is deleted. */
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

enum class MediaType { Photo, Video, Collage }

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
    /** Becomes `true` only when the user chooses "Add to memory". */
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
    /** `false` while recording. If the app closes, the piece is rescued at launch. */
    val finished: Boolean = false,
)

/** Music that played during the recording. The voice is kept apart, so the music volume can change later. */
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

/** One of the three roads to a record. The three with the same [target] lead to the same place. */
@Entity(tableName = "road", indices = [Index("target")])
data class RoadEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val target: Int,
    val kind: RoadKind,
    val length: Double,
    val offeredUtc: Long,
    val chosenUtc: Long? = null,
    val finishedUtc: Long? = null,
    /** The record was taken out of its sleeve. */
    val openedUtc: Long? = null,
)

@Entity(
    tableName = "road_task", primaryKeys = ["roadId", "position"],
    foreignKeys = [ForeignKey(RoadEntry::class, ["id"], ["roadId"], ForeignKey.CASCADE)],
)
data class RoadTask(val roadId: Long, val position: Int, val kind: TaskKind, val count: Int, val done: Boolean)

/** What was run on a road in one run. */
@Entity(
    tableName = "road_run", primaryKeys = ["roadId", "runId"], indices = [Index("runId")],
    foreignKeys = [
        ForeignKey(RoadEntry::class, ["id"], ["roadId"], ForeignKey.CASCADE),
        ForeignKey(Run::class, ["id"], ["runId"], ForeignKey.CASCADE),
    ],
)
data class RoadRun(val roadId: Long, val runId: Long, val meters: Double)

@Entity(
    tableName = "coupon", indices = [Index("roadId")],
    foreignKeys = [ForeignKey(RoadEntry::class, ["id"], ["roadId"], ForeignKey.CASCADE)],
)
data class Coupon(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roadId: Long,
    val sample: Sample,
    val wonUtc: Long,
    val usedUtc: Long? = null,
)
