package dev.kipmusic.device

import android.database.sqlite.SQLiteFullException
import android.net.Uri
import android.system.ErrnoException
import android.system.OsConstants
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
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
import java.util.concurrent.CountDownLatch
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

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
    private val repo = SongRepository(db.songs(), db.lists(), testContext.filesDir, scope)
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

    @Test
    fun `beklenmeyen hata digerlerini durdurmaz`() {
        val bad = Uri.parse("content://dosyalar/kotu.mp3")
        shadowOf(testContext.contentResolver).registerInputStreamSupplier(bad) { throw IllegalStateException("sağlayıcı çöktü") }
        pump { importer.import(listOf(bad, Uri.fromFile(wav(dir, "a.wav", 3)))).join() }
        assertEquals(Reason.Unreadable, reasonOf("kotu.mp3"))
        assertEquals(1, songs().size)
    }

    @Test
    fun `kayit yazilamazsa dosya ve kapak kalmaz`() {
        val full = object : SongDao by db.songs() {
            override suspend fun insert(song: Song): Long = throw SQLiteFullException()
        }
        val importer = Importer(testContext, SongRepository(full, db.lists(), testContext.filesDir, scope), TagReader(testContext), scope)
        pump { importer.import(listOf(Uri.fromFile(mp3(dir, "a.mp3", "a", null, byteArrayOf(1))))).join() }
        assertEquals(Reason.NoSpace, assertIs<ImportItem.Failed>(importer.items.value.single()).reason)
        assertEquals(0, stored())
        assertEquals(0, repo.coversDir.listFiles().orEmpty().size)
    }

    @Test
    fun `ikinci secim birincisi surerken gorunur`() {
        val gate = CountDownLatch(1)
        val slow = Uri.parse("content://dosyalar/yavas.mp3")
        shadowOf(testContext.contentResolver).registerInputStreamSupplier(slow) { gate.await(); throw IOException() }
        val first = importer.import(listOf(slow))
        pumpUntil("ilk") { importer.items.value.size == 1 }
        val second = importer.import(listOf(Uri.fromFile(wav(dir, "a.wav", 3))))
        try {
            pumpUntil("ikinci", 3_000) { importer.items.value.map { it.name } == listOf("a.wav", "yavas.mp3") }
        } finally {
            gate.countDown()
        }
        pump { first.join(); second.join() }
        assertIs<ImportItem.Added>(importer.items.value[0])
        assertIs<ImportItem.Failed>(importer.items.value[1])
    }
}
