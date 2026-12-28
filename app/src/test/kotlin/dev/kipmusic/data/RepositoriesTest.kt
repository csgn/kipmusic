package dev.kipmusic.data

import dev.kipmusic.device.reasonOf
import dev.kipmusic.memoryDatabase
import dev.kipmusic.song
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositoriesTest {
    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var db: KipDatabase

    private fun test(block: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher()) {
        db = memoryDatabase(coroutineContext)
        try { block() } finally { db.close() }
    }

    private suspend fun run(start: Long = 1_798_000_000) =
        db.runs().insert(Run(startUtc = start, zoneId = "Europe/Istanbul", state = RunState.Finished, distanceM = 5000.0))

    @Test
    fun `cekim secilmeden aniya girmez ve silme geri alinir`() = test {
        val repo = MediaRepository(db.media(), folder.root, backgroundScope, 6_000, coroutineContext)
        repo.dir.mkdirs()
        File(repo.dir, "a.jpg").writeText("x")
        val id = repo.add(Media(runId = run(), type = MediaType.Photo, file = "a.jpg", takenUtc = 1, zoneId = "UTC", inMemory = true))
        assertFalse(repo.all.first().single().inMemory)
        repo.setInMemory(id, true)
        assertTrue(repo.all.first().single().inMemory)

        repo.delete(id)
        assertEquals(emptyList(), repo.all.first())
        delay(5_900)
        repo.undoDelete(id)
        delay(1_000)
        assertEquals(id, repo.all.first().single().id)

        repo.delete(id)
        delay(6_100)
        assertFalse(File(repo.dir, "a.jpg").exists())
    }

    @Test
    fun `kosu silinince fotograf galeride kalir`() = test {
        val runs = RunRepository(db.runs(), backgroundScope)
        val id = run()
        db.media().insert(Media(runId = id, type = MediaType.Photo, file = "a.jpg", takenUtc = 1, zoneId = "UTC"))
        runs.delete(id)
        assertEquals(emptyList(), runs.runs.first())
        delay(6_100)
        assertEquals(null, db.media().all().first().single().runId)
    }

    @Test
    fun `yarim podcast kaydi kurtarilir`() = test {
        val repo = PodcastRepository(db.podcasts(), folder.root, backgroundScope, 6_000, coroutineContext)
        repo.dir.mkdirs()
        File(repo.dir, "dolu.aac").writeText("ses")
        val show = repo.addShow(" Yarış günlüğü ", 0xFF7A59)
        val half = Episode(showId = show, runId = null, title = "a", voiceFile = "dolu.aac", durationSec = 35, recordedUtc = 1, zoneId = "UTC")
        db.podcasts().insert(half)
        db.podcasts().insert(half.copy(voiceFile = "yok.aac"))
        assertEquals(emptyList(), repo.episodes.first())
        repo.rescue()
        assertEquals(listOf("dolu.aac"), repo.episodes.first().map { it.voiceFile })
        assertEquals("Yarış günlüğü", repo.shows.first().single().name)
    }

    @Test
    fun `su kendi gunune yazilir`() = test {
        val repo = WaterRepository(db.water())
        repo.add(200, 1_798_497_000, "Europe/Istanbul") // 29 Aralık 01:30
        repo.add(300, 1_798_497_000, "UTC") // 28 Aralık 22:30
        assertEquals(200, repo.all.first().total(LocalDate.of(2026, 12, 29)))
        assertEquals(300, repo.all.first().total(LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `en cok dinlenenler`() = test {
        val id = run()
        for (title in listOf("a", "b", "a", "c", "a", "b")) {
            db.runs().insert(Play(runId = id, songId = null, title = title, artist = "", startUtc = 100))
        }
        db.runs().insert(Play(runId = id, songId = null, title = "c", artist = "", startUtc = 900))
        assertEquals(listOf("a" to 3, "b" to 2), RunRepository(db.runs(), backgroundScope).favorites(0, 200, 2).map { it.first.title to it.second })
    }

    private fun TestScope.queue(downloader: AudioDownloader) = DownloadQueue(db.downloads(), downloader, folder.root, backgroundScope) { got, url ->
        db.songs().insert(song(got.file.name + url, got.title))
    }

    @Test
    fun `link sirayla iner ve sarki olur`() = test {
        val order = mutableListOf<String>()
        val queue = queue { url, dir, progress ->
            order += url
            progress(62, "Ad")
            delay(100)
            Fetched(File(dir, "ses.m4a").apply { writeText("x") }, "Ad", "", null)
        }
        queue.add("bir")
        queue.add("iki")
        assertEquals(DownloadState.Running to 62, queue.items.first().last().let { it.status to it.progress })
        delay(300)
        assertEquals(listOf("bir", "iki"), order)
        assertTrue(queue.items.first().all { it.status == DownloadState.Done && it.songId != null })
        assertEquals(emptyList(), folder.root.listFiles()!!.toList())
    }

    @Test
    fun `hata nedeniyle yazilir ve yeniden denenir`() = test {
        var broken = true
        val queue = queue { _, dir, _ ->
            if (broken) throw DownloadFailed(DownloadError.Connection)
            Fetched(File(dir, "ses.m4a").apply { writeText("x") }, "Ad", "", null)
        }
        queue.add("bir")
        val failed = queue.items.first().single()
        assertEquals(DownloadState.Failed to "Connection", failed.status to failed.error)
        broken = false
        queue.retry(failed.id)
        assertEquals(DownloadState.Done, queue.items.first().single().status)
    }

    @Test
    fun `yarim indirme acilista yeniden iner`() = test {
        db.downloads().insert(Download(url = "bir", status = DownloadState.Running, progress = 40))
        queue { _, dir, _ -> Fetched(File(dir, "ses.m4a").apply { writeText("x") }, "Ad", "", null) }.resume()
        assertEquals(DownloadState.Done, db.downloads().all().first().single().status)
    }

    @Test
    fun `indirici hatalari ayrilir`() {
        assertEquals(DownloadError.Connection, reasonOf("ERROR: [youtube] x: Unable to download API page: Failed to resolve 'www.youtube.com'"))
        assertEquals(DownloadError.Gone, reasonOf("ERROR: [youtube] x: Video unavailable. This video has been removed"))
        assertEquals(DownloadError.BadLink, reasonOf("ERROR: 'abc' is not a valid URL"))
        assertEquals(DownloadError.NoSpace, reasonOf("OSError: [Errno 28] No space left on device"))
        assertEquals(DownloadError.Outdated, reasonOf("ERROR: [youtube] x: Signature extraction failed"))
    }

    private fun data(name: String) = File(folder.root, name).apply {
        File(this, "databases").mkdirs()
        File(this, "files/music").mkdirs()
        File(this, "databases/$DB_NAME").writeText(name)
        File(this, "files/music/$name").writeText(name)
    }

    @Test
    fun `yedek bos telefona geri yuklenir`() = test {
        val zip = File(folder.root, "yedek.zip")
        Backup(data("eski")).write(zip.outputStream())
        val phone = File(folder.root, "yeni").apply { mkdirs() }
        Backup(phone).prepareRestore(zip.inputStream())
        assertFalse(File(phone, "files").exists())
        assertTrue(Backup(phone).applyRestore())
        assertEquals("eski", File(phone, "databases/$DB_NAME").readText())
        assertEquals("eski", File(phone, "files/music/eski").readText())
        assertFalse(Backup(phone).applyRestore())
    }

    @Test
    fun `bozuk yedek var olan veriye dokunmaz`() = test {
        val phone = data("telefon")
        val zip = File(folder.root, "yedek.zip")
        Backup(data("eski")).write(zip.outputStream())
        val half = zip.readBytes().let { it.copyOf(it.size / 4) }
        for (bytes in listOf(half, "zip değil".toByteArray(), ByteArray(0))) {
            assertFailsWith<IOException> { Backup(phone).prepareRestore(bytes.inputStream()) }
            assertFalse(Backup(phone).applyRestore())
        }
        assertEquals("telefon", File(phone, "databases/$DB_NAME").readText())
    }
}
