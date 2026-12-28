package dev.kipmusic.data

import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import dev.kipmusic.core.ListRef
import dev.kipmusic.testContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationTest {
    /** Telefondaki ilk sürüm kaydı, dosyadaki şemadan kurulur. */
    @Test
    fun `ilk surumun sarkilari yeni surumde durur`() {
        val file = testContext.getDatabasePath("eski.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/dev.kipmusic.data.KipDatabase/1.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val table = schema.getJSONArray("entities").getJSONObject(0)
            db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", "song"))
            val index = table.getJSONArray("indices").getJSONObject(0)
            db.execSQL(index.getString("createSql").replace("\${TABLE_NAME}", "song"))
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO song (file, title, artist, durationSec, source, favorite, addedAt) VALUES ('a', 'Sabah Ayazı', '', 217, 'file', 1, 5)")
            db.version = 1
        }
        val db = Room.databaseBuilder<KipDatabase>(testContext, "eski.db")
            .setDriver(AndroidSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val songs = SongRepository(db.songs(), db.lists(), testContext.filesDir, MainScope())
        runBlocking {
            val old = songs.list(ListRef.Favorites).single()
            assertEquals("Sabah Ayazı", old.title)
            val album = songs.addAlbum("Kış", 0)
            songs.setInAlbum(old.id, album, true)
            assertEquals(listOf(old), songs.list(ListRef.Album(album)))
            assertEquals(1, songs.music.first().lists.albums.size)
        }
        db.close()
    }
}
