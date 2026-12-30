package dev.kipmusic.device

import android.database.sqlite.SQLiteFullException
import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongDao
import dev.kipmusic.data.SongRepository
import dev.kipmusic.junk
import dev.kipmusic.memoryDatabase
import dev.kipmusic.mp3
import dev.kipmusic.pump
import dev.kipmusic.pumpUntil
import dev.kipmusic.testContext
import dev.kipmusic.wav
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImporterTest {
    @get:Rule
    val codecs = ShadowMediaCodecConfig.withAllDefaultSupportedCodecs()

    @get:Rule
    val folder = TemporaryFolder()
    private val dir get() = folder.root
    private val scope = CoroutineScope(Dispatchers.Default)
    private val db = memoryDatabase(Dispatchers.IO)
    private val repo = SongRepository(db.songs(), db.lists(), testContext.filesDir, scope, db.feeds())
    private val importer = Importer(testContext, repo, TagReader(testContext), scope)

    @After
    fun close() {
        scope.cancel()
        db.close()
    }

    private fun import(vararg files: File) = pump { importer.import(files.map(Uri::fromFile)).join() }
    private fun songs() = pump { repo.songs.first() }
    private fun stored() = repo.musicDir.listFiles().orEmpty().size
    private fun reasonOf(name: String) =
        assertIs<ImportItem.Failed>(importer.items.value.single { it.name == name }).reason

    @Test
    fun `an untagged file shows by its name`() {
        import(wav(dir, "Shoreline.wav", 3))
        val song = songs().single()
        assertEquals("Shoreline", song.title)
        assertEquals("", song.artist)
        assertIs<ImportItem.Added>(importer.items.value.single())
    }

    @Test
    fun `tag and cover are saved`() {
        import(mp3(dir, "01 track.mp3", "Long Road", "Sea Collective", byteArrayOf(1, 2, 3)))
        val song = songs().single()
        assertEquals("Long Road" to "Sea Collective", song.title to song.artist)
        assertEquals(3, File(repo.coversDir, song.coverFile!!).length())
    }

    @Test
    fun `the copy stays when the original is deleted`() {
        val file = wav(dir, "a.wav", 3)
        import(file)
        file.delete()
        assertTrue(repo.fileOf(songs().single()).exists())
    }

    @Test
    fun `the same content under another name is not added`() {
        val file = wav(dir, "a.wav", 3)
        import(file)
        import(file.copyTo(File(dir, "b.mp3")))
        assertIs<ImportItem.Exists>(importer.items.value.first())
        assertEquals(1, songs().size)
        assertEquals(1, stored())
    }

    @Test
    fun `adding a song that waits to be deleted keeps it`() {
        val file = wav(dir, "a.wav", 3)
        import(file)
        repo.delete(songs().single().id)
        import(file)
        assertEquals(1, songs().size)
    }

    @Test
    fun `a broken file does not stop the others`() {
        import(junk(dir, "b.mp3"), wav(dir, "a.wav", 3))
        assertEquals(1, songs().size)
        assertEquals(Reason.NotAudio, reasonOf("b.mp3"))
        assertEquals(1, stored())
    }

    @Test
    fun `a full disk leaves no half written file`() {
        importFailing(IOException("write failed", ErrnoException("write", OsConstants.ENOSPC)))
        assertEquals(Reason.NoSpace, reasonOf("a.wav"))
        assertEquals(0, stored())
        assertEquals(0, songs().size)
    }

    @Test
    fun `an unreadable file is written with its reason`() {
        importFailing(IOException("connection lost"))
        assertEquals(Reason.Unreadable, reasonOf("a.wav"))
        import(File(dir, "none.mp3"))
        assertEquals(Reason.Unreadable, reasonOf("none.mp3"))
        assertEquals(0, stored())
    }

    @Test
    fun `a temporary file from an earlier launch is cleaned`() {
        import(wav(dir, "a.wav", 3))
        File(repo.musicDir, "x.tmp").writeText("y")
        pump { importer.cleanLeftovers() }
        assertEquals(1, stored())
    }

    private fun importFailing(error: IOException) {
        val uri = Uri.parse("content://files/a.wav")
        shadowOf(testContext.contentResolver).registerInputStreamSupplier(uri) {
            object : InputStream() {
                private var left = 100
                override fun read(): Int = if (left-- > 0) 1 else throw error
            }
        }
        pump { importer.import(listOf(uri)).join() }
    }

    @Test
    fun `an unexpected error does not stop the others`() {
        val bad = Uri.parse("content://files/bad.mp3")
        shadowOf(testContext.contentResolver).registerInputStreamSupplier(bad) { throw IllegalStateException("the provider crashed") }
        pump { importer.import(listOf(bad, Uri.fromFile(wav(dir, "a.wav", 3)))).join() }
        assertEquals(Reason.Unreadable, reasonOf("bad.mp3"))
        assertEquals(1, songs().size)
    }

    @Test
    fun `if the record cannot be written no file or cover stays`() {
        val full = object : SongDao by db.songs() {
            override suspend fun insert(song: Song): Long = throw SQLiteFullException()
        }
        val importer = Importer(testContext, SongRepository(full, db.lists(), testContext.filesDir, scope, db.feeds()), TagReader(testContext), scope)
        pump { importer.import(listOf(Uri.fromFile(mp3(dir, "a.mp3", "a", null, byteArrayOf(1))))).join() }
        assertEquals(Reason.NoSpace, assertIs<ImportItem.Failed>(importer.items.value.single()).reason)
        assertEquals(0, stored())
        assertEquals(0, repo.coversDir.listFiles().orEmpty().size)
    }

    @Test
    fun `a second choice shows while the first goes on`() {
        val gate = CountDownLatch(1)
        val slow = Uri.parse("content://files/slow.mp3")
        shadowOf(testContext.contentResolver).registerInputStreamSupplier(slow) { gate.await(); throw IOException() }
        val first = importer.import(listOf(slow))
        pumpUntil("first") { importer.items.value.size == 1 }
        val second = importer.import(listOf(Uri.fromFile(wav(dir, "a.wav", 3))))
        try {
            pumpUntil("second", 3_000) { importer.items.value.map { it.name } == listOf("a.wav", "slow.mp3") }
        } finally {
            gate.countDown()
        }
        pump { first.join(); second.join() }
        assertIs<ImportItem.Added>(importer.items.value[0])
        assertIs<ImportItem.Failed>(importer.items.value[1])
    }

    @Test
    fun `a song of a playlist gets its file and keeps its name`() {
        val one = Found("https://youtu.be/aaaaaaaaaaa", "Slow Hill", "Sea Collective")
        val album = pump { repo.addList(FoundList("l", "Long runs"), listOf(one), 0) }
        val song = songs().single()
        val cover = File(dir, "cover.jpg").apply { writeText("picture") }
        assertIs<ImportItem.Added>(pump { importer.fill(song, wav(dir, "sound.wav", 3), cover) })
        val now = songs().single()
        assertEquals(listOf(song.id, "Slow Hill", "Sea Collective", 3L), listOf(now.id, now.title, now.artist, now.durationSec))
        assertTrue(repo.fileOf(now).exists())
        assertEquals("picture", File(repo.coversDir, now.coverFile!!).readText())
        assertEquals(listOf(now), pump { repo.list(ListRef.Album(album)) })
    }
}
