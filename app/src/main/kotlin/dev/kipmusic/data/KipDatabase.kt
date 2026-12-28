package dev.kipmusic.data

import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Database(entities = [Song::class], version = 1)
abstract class KipDatabase : RoomDatabase() {
    abstract fun songs(): SongDao
}

@Dao
interface SongDao {
    @Query("SELECT * FROM song")
    fun all(): Flow<List<Song>>

    @Query("SELECT * FROM song WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<Song>

    @Query("SELECT * FROM song WHERE file = :file")
    suspend fun byFile(file: String): Song?

    @Insert
    suspend fun insert(song: Song): Long

    @Query("UPDATE song SET favorite = :on WHERE id = :id")
    suspend fun setFavorite(id: Long, on: Boolean)

    @Query("DELETE FROM song WHERE id = :id")
    suspend fun delete(id: Long)
}
