package dev.kipmusic.data

import android.database.sqlite.SQLiteDatabase
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.localeOf
import dev.kipmusic.localized
import dev.kipmusic.settingsFile
import dev.kipmusic.ui.languageName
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
    /** The first version's record is built from the schema file. */
    @Test
    fun `songs of the first version stay in the new one`() {
        val file = testContext.getDatabasePath("old.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/dev.kipmusic.data.KipDatabase/1.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val table = schema.getJSONArray("entities").getJSONObject(0)
            db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", "song"))
            val index = table.getJSONArray("indices").getJSONObject(0)
            db.execSQL(index.getString("createSql").replace("\${TABLE_NAME}", "song"))
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO song (file, title, artist, durationSec, source, favorite, addedAt) VALUES ('a', 'Morning Frost', '', 217, 'file', 1, 5)")
            db.version = 1
        }
        val db = Room.databaseBuilder<KipDatabase>(testContext, "old.db")
            .setDriver(AndroidSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val songs = SongRepository(db.songs(), db.lists(), testContext.filesDir, MainScope(), db.feeds())
        runBlocking {
            val old = songs.list(ListRef.Favorites).single()
            assertEquals("Morning Frost", old.title)
            val album = songs.addAlbum("Winter", 0)
            songs.setInAlbum(old.id, album, true)
            assertEquals(listOf(old), songs.list(ListRef.Album(album)))
            assertEquals(1, songs.music.first().lists.albums.size)
        }
        db.close()
    }

    @Test
    fun `moods of the second version keep their name and tags`() {
        val file = testContext.getDatabasePath("second.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/dev.kipmusic.data.KipDatabase/2.json").readText()).getJSONObject("database")
        val tables = schema.getJSONArray("entities").let { all -> List(all.length()) { all.getJSONObject(it) } }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            tables.forEach { table ->
                val name = table.getString("tableName")
                db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
                val indices = table.optJSONArray("indices")
                for (i in 0 until (indices?.length() ?: 0)) db.execSQL(indices!!.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}", name))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            // The tables are found by their columns, only moods have a colour and no songs.
            val link = tables.first { it.getString("tableName").endsWith("_tag") && it.getString("tableName") != "song_tag" }
            val mood = link.getString("tableName").removeSuffix("_tag")
            val column = link.getJSONArray("fields").getJSONObject(0).getString("columnName")
            db.execSQL("INSERT INTO tag (id, name) VALUES (7, 'Uphill')")
            db.execSQL("INSERT INTO $mood (id, name, color) VALUES (3, 'Fast', 255)")
            db.execSQL("INSERT INTO ${mood}_tag ($column, tagId) VALUES (3, 7)")
            db.version = 2
        }
        val db = Room.databaseBuilder<KipDatabase>(testContext, "second.db")
            .setDriver(AndroidSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        runBlocking {
            assertEquals(listOf(Mood(3, "Fast", 255)), db.lists().moods().first())
            assertEquals(listOf(MoodTag(3, 7)), db.lists().moodTags().first())
        }
        db.close()
    }

    @Test
    fun `settings kept under the first name are taken over`() {
        val now = testContext.preferencesDataStoreFile("settings")
        val dir = now.parentFile!!.apply { deleteRecursively(); mkdirs() }
        File(dir, "first.preferences_pb").writeText("kept")
        assertEquals("kept", settingsFile(testContext).readText())
        assertEquals(listOf(now.name), dir.list()!!.toList())
        // Once taken over, nothing replaces it.
        File(dir, "other.preferences_pb").writeText("other")
        assertEquals("kept", settingsFile(testContext).readText())
    }

    @Test
    @Config(qualifiers = "fr-rFR")
    fun `a phone in an unsupported language gets english`() {
        assertEquals("en", localeOf("").language)
        assertEquals("Start run", testContext.localized("").getString(R.string.start_run))
        assertEquals(listOf("English", "T\u00fcrk\u00e7e", "Deutsch", "Espa\u00f1ol"), Settings.Languages.map(::languageName))
    }

    @Test
    fun `songs and albums of the third version stay in the new one`() {
        val file = testContext.getDatabasePath("third.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/dev.kipmusic.data.KipDatabase/3.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val tables = schema.getJSONArray("entities").let { all -> List(all.length()) { all.getJSONObject(it) } }
            tables.forEach { table ->
                val name = table.getString("tableName")
                db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
                val indices = table.optJSONArray("indices")
                for (i in 0 until (indices?.length() ?: 0)) db.execSQL(indices!!.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}", name))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO song (id, file, title, artist, durationSec, source, favorite, addedAt) VALUES (4, 'a', 'Morning Frost', '', 217, 'file', 1, 5)")
            db.execSQL("INSERT INTO album (id, name, color) VALUES (2, 'Winter', 7)")
            db.execSQL("INSERT INTO album_song (albumId, songId, position) VALUES (2, 4, 0)")
            db.version = 3
        }
        val db = Room.databaseBuilder<KipDatabase>(testContext, "third.db").setDriver(AndroidSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val songs = SongRepository(db.songs(), db.lists(), testContext.filesDir, MainScope(), db.feeds())
        runBlocking {
            assertEquals("Morning Frost", songs.list(ListRef.Album(2)).single().title)
            assertEquals(Album(2, "Winter", 7), songs.music.first().lists.albums.single())
            songs.follow(FoundList("f", "Run talk", entries = listOf(Found("u", "First"))), 0)
            assertEquals(1, songs.music.first().episodes.size)
        }
        db.close()
    }

    @Test
    fun `runs of the fourth version stay in the new one`() {
        val file = testContext.getDatabasePath("fourth.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/dev.kipmusic.data.KipDatabase/4.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val tables = schema.getJSONArray("entities").let { all -> List(all.length()) { all.getJSONObject(it) } }
            tables.forEach { table ->
                val name = table.getString("tableName")
                db.execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
                val indices = table.optJSONArray("indices")
                for (i in 0 until (indices?.length() ?: 0)) db.execSQL(indices!!.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}", name))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL(
                "INSERT INTO run (id, startUtc, zoneId, distanceM, activeSec, elapsedSec, kcal, place, weather, goalType, note, state) " +
                    "VALUES (6, 1798000000, 'UTC', 7200.5, 2433, 2500, 518, 'beach', 'rain', 'Free', 'Good one', 'Finished')",
            )
            db.version = 4
        }
        val db = Room.databaseBuilder<KipDatabase>(testContext, "fourth.db").setDriver(AndroidSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val roads = RoadRepository(db.roads(), db.runs(), db.songs())
        runBlocking {
            val run = db.runs().finished().first().single()
            assertEquals(listOf(6L, 7200.5, "Good one"), listOf(run.id, run.distanceM, run.note))
            roads.offer()
            assertEquals(3, roads.all.first().ahead.size)
        }
        db.close()
    }
}
