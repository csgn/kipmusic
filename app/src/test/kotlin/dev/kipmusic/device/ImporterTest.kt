package dev.kipmusic.device

import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import dev.kipmusic.data.SongRepository
import dev.kipmusic.junk
import dev.kipmusic.memoryDatabase
import dev.kipmusic.mp3
import dev.kipmusic.pump
import dev.kipmusic.testContext
import dev.kipmusic.wav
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
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImporterTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val dir get() = folder.root
    private val scope = CoroutineScope(Dispatchers.Default)
    private val db = memoryDatabase(Dispatchers.IO)
    private val repo = SongRepository(db.songs(), testContext.filesDir, scope)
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
    fun `etiketsiz dosya adiyla gorunur`() {
        import(wav(dir, "Kıyı Boyu.wav", 3))
        val song = songs().single()
        assertEquals("Kıyı Boyu", song.title)
        assertEquals("", song.artist)
        assertIs<ImportItem.Added>(importer.items.value.single())
    }

    @Test
    fun `etiket ve kapak kaydedilir`() {
        import(mp3(dir, "01 track.mp3", "Uzun Yol", "Deniz Kolektif", byteArrayOf(1, 2, 3)))
        val song = songs().single()
        assertEquals("Uzun Yol" to "Deniz Kolektif", song.title to song.artist)
        assertEquals(3, File(repo.coversDir, song.coverFile!!).length())
    }

    @Test
    fun `asil dosya silinse de kopya durur`() {
        val file = wav(dir, "a.wav", 3)
        import(file)
        file.delete()
        assertTrue(repo.fileOf(songs().single()).exists())
    }

    @Test
    fun `ayni icerik baska adla eklenmez`() {
        val file = wav(dir, "a.wav", 3)
        import(file)
        import(file.copyTo(File(dir, "b.mp3")))
        assertIs<ImportItem.Exists>(importer.items.value.first())
        assertEquals(1, songs().size)
        assertEquals(1, stored())
    }

    @Test
    fun `silinmeyi bekleyen sarki yeniden eklenince kalir`() {
        val file = wav(dir, "a.wav", 3)
        import(file)
        repo.delete(songs().single().id)
        import(file)
        assertEquals(1, songs().size)
    }

    @Test
    fun `bozuk dosya digerlerini durdurmaz`() {
        import(junk(dir, "b.mp3"), wav(dir, "a.wav", 3))
        assertEquals(1, songs().size)
        assertEquals(Reason.NotAudio, reasonOf("b.mp3"))
        assertEquals(1, stored())
    }

    @Test
    fun `yer bitince yarim dosya kalmaz`() {
        importFailing(IOException("write failed", ErrnoException("write", OsConstants.ENOSPC)))
        assertEquals(Reason.NoSpace, reasonOf("a.wav"))
        assertEquals(0, stored())
        assertEquals(0, songs().size)
    }

    @Test
    fun `okunamayan dosya nedeniyle yazilir`() {
        importFailing(IOException("koptu"))
        assertEquals(Reason.Unreadable, reasonOf("a.wav"))
        import(File(dir, "yok.mp3"))
        assertEquals(Reason.Unreadable, reasonOf("yok.mp3"))
        assertEquals(0, stored())
    }

    @Test
    fun `onceki acilistan kalan gecici dosya temizlenir`() {
        import(wav(dir, "a.wav", 3))
        File(repo.musicDir, "x.tmp").writeText("y")
        pump { importer.cleanLeftovers() }
        assertEquals(1, stored())
    }

    private fun importFailing(error: IOException) {
        val uri = Uri.parse("content://dosyalar/a.wav")
        shadowOf(testContext.contentResolver).registerInputStreamSupplier(uri) {
            object : InputStream() {
                private var left = 100
                override fun read(): Int = if (left-- > 0) 1 else throw error
            }
        }
        pump { importer.import(listOf(uri)).join() }
    }
}
