package dev.kipmusic.data

import androidx.room3.useWriterConnection
import androidx.room3.AutoMigration
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.RenameColumn
import androidx.room3.RenameTable
import androidx.room3.RoomDatabase
import androidx.room3.Update
import androidx.room3.migration.AutoMigrationSpec
import kotlinx.coroutines.flow.Flow

/** Moods had another name in the first two versions. */
@RenameTable(fromTableName = "kip", toTableName = "mood")
@RenameTable(fromTableName = "kip_tag", toTableName = "mood_tag")
@RenameColumn(tableName = "kip_tag", fromColumnName = "kipId", toColumnName = "moodId")
class MoodNames : AutoMigrationSpec

@Database(
    entities = [
        Song::class, Tag::class, SongTag::class, Album::class, AlbumSong::class, Mood::class, MoodTag::class,
        Download::class, Run::class, RunPoint::class, Breather::class, Play::class, Media::class,
        Show::class, Episode::class, EpisodeMusic::class, Water::class, Feed::class, FeedItem::class,
    ],
    version = 4,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3, spec = MoodNames::class), AutoMigration(from = 3, to = 4)],
)
abstract class KipDatabase : RoomDatabase() {
    abstract fun songs(): SongDao
    abstract fun lists(): ListDao
    abstract fun runs(): RunDao
    abstract fun media(): MediaDao
    abstract fun podcasts(): PodcastDao
    abstract fun water(): WaterDao
    abstract fun downloads(): DownloadDao
    abstract fun feeds(): FeedDao

    /** Moves pending writes into the main file. */
    suspend fun checkpoint() {
        useWriterConnection { it.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { row -> row.step() } }
    }
}

@Dao
interface SongDao {
    @Query("SELECT * FROM song")
    fun all(): Flow<List<Song>>

    @Query("SELECT * FROM song WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<Song>

    @Query("SELECT * FROM song WHERE file = :file")
    suspend fun byFile(file: String): Song?

    /** At most 500 addresses at once. */
    @Query("SELECT * FROM song WHERE sourceUrl IN (:urls)")
    suspend fun byUrls(urls: List<String>): List<Song>

    @Insert
    suspend fun insert(song: Song): Long

    @Insert
    suspend fun insertAll(songs: List<Song>): List<Long>

    @Update
    suspend fun update(song: Song)

    @Query("UPDATE song SET coverFile = :cover WHERE id = :id")
    suspend fun setCover(id: Long, cover: String)

    /** At most 500 songs at once. */
    @Query("UPDATE song SET favorite = :on WHERE id IN (:ids)")
    suspend fun setFavorite(ids: List<Long>, on: Boolean)

    @Query("DELETE FROM song WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ListDao {
    @Query("SELECT * FROM tag ORDER BY id")
    fun tags(): Flow<List<Tag>>

    @Query("SELECT * FROM song_tag")
    fun songTags(): Flow<List<SongTag>>

    @Query("SELECT * FROM album ORDER BY id")
    fun albums(): Flow<List<Album>>

    @Query("SELECT * FROM album_song ORDER BY position")
    fun albumSongs(): Flow<List<AlbumSong>>

    @Query("SELECT * FROM mood ORDER BY id")
    fun moods(): Flow<List<Mood>>

    @Query("SELECT * FROM mood_tag")
    fun moodTags(): Flow<List<MoodTag>>

    @Query("SELECT * FROM tag WHERE name = :name")
    suspend fun tagByName(name: String): Tag?

    @Insert
    suspend fun insert(tag: Tag): Long

    @Insert
    suspend fun insert(album: Album): Long

    @Insert
    suspend fun insert(mood: Mood): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(links: List<SongTag>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(links: List<AlbumSong>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(link: MoodTag)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM album_song WHERE albumId = :albumId")
    suspend fun nextPosition(albumId: Long): Int

    @Query("DELETE FROM song_tag WHERE songId IN (:songs) AND tagId = :tagId")
    suspend fun removeTag(songs: List<Long>, tagId: Long)

    @Query("DELETE FROM album_song WHERE albumId = :albumId AND songId IN (:songs)")
    suspend fun removeFromAlbum(albumId: Long, songs: List<Long>)

    @Query("DELETE FROM album_song WHERE albumId != :albumId AND songId IN (:songs)")
    suspend fun removeFromOthers(albumId: Long, songs: List<Long>)

    @Query("DELETE FROM album WHERE id = :id")
    suspend fun deleteAlbum(id: Long)

    @Query("DELETE FROM mood WHERE id = :id")
    suspend fun deleteMood(id: Long)
}

@Dao
interface RunDao {
    @Query("SELECT * FROM run WHERE state = 'Finished' ORDER BY startUtc DESC")
    fun finished(): Flow<List<Run>>

    @Query("SELECT * FROM run WHERE state != 'Finished' ORDER BY startUtc DESC LIMIT 1")
    suspend fun open(): Run?

    @Query("SELECT * FROM run WHERE id = :id")
    suspend fun byId(id: Long): Run?

    @Insert
    suspend fun insert(run: Run): Long

    @Update
    suspend fun update(run: Run)

    @Insert
    suspend fun insert(point: RunPoint)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(breather: Breather)

    @Insert
    suspend fun insert(play: Play)

    @Query("SELECT * FROM breather WHERE runId = :runId ORDER BY startSec")
    suspend fun breathers(runId: Long): List<Breather>

    @Query("SELECT * FROM run_point WHERE runId = :runId ORDER BY tSec")
    suspend fun points(runId: Long): List<RunPoint>

    @Query("SELECT * FROM play WHERE runId = :runId ORDER BY startUtc, id")
    fun plays(runId: Long): Flow<List<Play>>

    @Query("SELECT * FROM play WHERE startUtc >= :from AND startUtc < :to AND runId IS NOT NULL ORDER BY startUtc, id")
    suspend fun playsBetween(from: Long, to: Long): List<Play>

    @Query("UPDATE run SET note = :note WHERE id = :id")
    suspend fun setNote(id: Long, note: String)

    @Query("DELETE FROM run WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media ORDER BY takenUtc DESC, id DESC")
    fun all(): Flow<List<Media>>

    @Query("SELECT * FROM media WHERE id = :id")
    suspend fun byId(id: Long): Media?

    @Insert
    suspend fun insert(media: Media): Long

    @Query("UPDATE media SET inMemory = :on WHERE id = :id")
    suspend fun setInMemory(id: Long, on: Boolean)

    @Query("DELETE FROM media WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface PodcastDao {
    @Query("SELECT * FROM show ORDER BY id")
    fun shows(): Flow<List<Show>>

    @Query("SELECT * FROM episode ORDER BY recordedUtc DESC, id DESC")
    fun episodes(): Flow<List<Episode>>

    @Query("SELECT * FROM episode WHERE id = :id")
    suspend fun episode(id: Long): Episode?

    @Query("SELECT * FROM episode_music WHERE episodeId = :id ORDER BY offsetMs")
    suspend fun music(id: Long): List<EpisodeMusic>

    @Insert
    suspend fun insert(show: Show): Long

    @Insert
    suspend fun insert(episode: Episode): Long

    @Insert
    suspend fun insert(music: EpisodeMusic): Long

    @Update
    suspend fun update(episode: Episode)

    @Query("SELECT * FROM episode WHERE finished = 0")
    suspend fun unfinished(): List<Episode>

    @Query("UPDATE episode_music SET durationMs = :ms WHERE id = :id")
    suspend fun setMusicDuration(id: Long, ms: Long)

    @Query("DELETE FROM episode WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WaterDao {
    @Query("SELECT * FROM water ORDER BY utc DESC, id DESC")
    fun all(): Flow<List<Water>>

    @Insert
    suspend fun insert(water: Water): Long

    @Query("DELETE FROM water WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download ORDER BY id DESC")
    fun all(): Flow<List<Download>>

    @Query("SELECT * FROM download WHERE id = :id")
    suspend fun byId(id: Long): Download?

    @Query("SELECT * FROM download WHERE status = 'Queued' ORDER BY id LIMIT 1")
    suspend fun nextQueued(): Download?

    @Insert
    suspend fun insert(download: Download): Long

    @Update
    suspend fun update(download: Download)

    /** A download cut short by closing the app goes back into the queue. */
    @Query("UPDATE download SET status = 'Queued', progress = 0 WHERE status = 'Running'")
    suspend fun requeue()

    @Query("DELETE FROM download WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertAll(downloads: List<Download>)

    @Query("SELECT songId FROM download WHERE status IN ('Queued', 'Running') AND songId IS NOT NULL")
    suspend fun busySongs(): List<Long>

    /** At most 500 songs at once. */
    @Query("DELETE FROM download WHERE status IN ('Done', 'Failed') AND songId IN (:songs)")
    suspend fun forget(songs: List<Long>)

    @Query("DELETE FROM download WHERE status = 'Queued'")
    suspend fun deleteQueued()

    @Query("SELECT EXISTS(SELECT 1 FROM song WHERE id = :id)")
    suspend fun songExists(id: Long): Boolean
}

@Dao
interface FeedDao {
    @Query("SELECT * FROM feed ORDER BY id")
    fun feeds(): Flow<List<Feed>>

    @Query("SELECT * FROM feed_item ORDER BY position")
    fun items(): Flow<List<FeedItem>>

    @Query("SELECT * FROM feed WHERE url = :url")
    suspend fun byUrl(url: String): Feed?

    @Query("SELECT * FROM feed_item WHERE feedId = :id ORDER BY position")
    suspend fun itemsOf(id: Long): List<FeedItem>

    @Query("SELECT * FROM feed_item WHERE songId = :song")
    suspend fun item(song: Long): FeedItem?

    @Insert
    suspend fun insert(feed: Feed): Long

    @Update
    suspend fun update(feed: Feed)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(items: List<FeedItem>)

    @Query("UPDATE feed_item SET stoppedMs = :ms, heard = :heard WHERE songId = :song")
    suspend fun setHeard(song: Long, ms: Long, heard: Boolean)

    @Query("UPDATE song SET coverFile = :cover WHERE coverFile IS NULL AND id IN (SELECT songId FROM feed_item WHERE feedId = :id)")
    suspend fun coverEpisodes(id: Long, cover: String)

    @Query("DELETE FROM feed WHERE id = :id")
    suspend fun delete(id: Long)
}
