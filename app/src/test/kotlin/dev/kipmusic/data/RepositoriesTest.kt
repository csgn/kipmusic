package dev.kipmusic.data

import dev.kipmusic.device.reasonOf
import dev.kipmusic.device.twice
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
    fun `a capture enters no memory unasked and a delete can be undone`() = test {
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
    fun `a shared collage is kept once and stays out of the gallery`() = test {
        val repo = MediaRepository(db.media(), folder.root, backgroundScope, 6_000, coroutineContext)
        val id = run()
        repo.addCollage(id, byteArrayOf(1, 2), 5, "UTC")
        repo.addCollage(id, byteArrayOf(1, 2), 6, "UTC")
        val kept = repo.collages.first().single()
        assertEquals(id to MediaType.Collage, kept.runId to kept.type)
        assertEquals(listOf<Byte>(1, 2), repo.fileOf(kept).readBytes().toList())
        assertEquals(emptyList(), repo.all.first())
        // Cleaning up at the start does not take it for a leftover.
        File(repo.dir, "half.jpg").writeText("x")
        repo.cleanLeftovers(repo.files())
        assertEquals(listOf(kept.file), repo.dir.list()?.toList())
        // Shared again while it waits to be deleted, it stays.
        repo.delete(kept.id)
        repo.addCollage(id, byteArrayOf(1, 2), 7, "UTC")
        delay(6_100)
        assertEquals(kept.id, repo.collages.first().single().id)
        assertTrue(repo.fileOf(kept).exists())
    }

    @Test
    fun `deleting a run keeps its photo in the gallery`() = test {
        val runs = RunRepository(db.runs(), backgroundScope)
        val id = run()
        db.media().insert(Media(runId = id, type = MediaType.Photo, file = "a.jpg", takenUtc = 1, zoneId = "UTC"))
        runs.delete(id)
        assertEquals(emptyList(), runs.runs.first())
        delay(6_100)
        assertEquals(null, db.media().all().first().single().runId)
    }

    @Test
    fun `an unfinished podcast recording is rescued`() = test {
        val repo = PodcastRepository(db.podcasts(), folder.root, backgroundScope, 6_000, coroutineContext)
        repo.dir.mkdirs()
        File(repo.dir, "full.aac").writeText("sound")
        val show = repo.addShow(" Race diary ", 0xFF7A59)
        val half = Episode(showId = show, runId = null, title = "a", voiceFile = "full.aac", durationSec = 35, recordedUtc = 1, zoneId = "UTC")
        db.podcasts().insert(half)
        db.podcasts().insert(half.copy(voiceFile = "none.aac"))
        assertEquals(emptyList(), repo.episodes.first())
        repo.rescue()
        assertEquals(listOf("full.aac"), repo.episodes.first().map { it.voiceFile })
        assertEquals("Race diary", repo.shows.first().single().name)
    }

    @Test
    fun `water is written to its own day`() = test {
        val repo = WaterRepository(db.water())
        repo.add(200, 1_798_497_000, "Europe/Istanbul") // 29 December 01:30
        repo.add(300, 1_798_497_000, "UTC") // 28 December 22:30
        assertEquals(200, repo.all.first().total(LocalDate.of(2026, 12, 29)))
        assertEquals(300, repo.all.first().total(LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `most played songs`() = test {
        val id = run()
        for (title in listOf("a", "b", "a", "c", "a", "b")) {
            db.runs().insert(Play(runId = id, songId = null, title = title, artist = "", startUtc = 100))
        }
        db.runs().insert(Play(runId = id, songId = null, title = "c", artist = "", startUtc = 900))
        assertEquals(listOf("a" to 3, "b" to 2), RunRepository(db.runs(), backgroundScope).favorites(0, 200, 2).map { it.first.title to it.second })
    }

    private fun TestScope.queue(downloader: AudioDownloader) = DownloadQueue(db.downloads(), downloader, folder.root, backgroundScope) { got, item ->
        item.songId ?: db.songs().insert(song(got.file.name + item.url, got.title))
    }

    @Test
    fun `many songs download without leaving a row, one that fails stays`() = test {
        val ids = listOf("a", "b", "c").map { db.songs().insert(song("online:$it", it).copy(sourceUrl = it)) }
        val seen = mutableListOf<String>()
        val queue = queue { url, dir, _ ->
            seen += url
            if (url == "b") throw DownloadFailed(DownloadError.Gone)
            Fetched(File(dir, "sound.m4a").apply { writeText("x") }, "Ad", "", null)
        }
        val songs = db.songs().byIds(ids)
        queue.addAll(songs)
        queue.addAll(songs.filter { it.title == "b" })
        assertEquals(listOf("a", "b", "c"), seen.take(3))
        assertEquals(listOf("b" to DownloadState.Failed), queue.items.first().map { it.title to it.status })
    }

    @Test
    fun `waiting downloads can be called off, and a deleted song is not fetched`() = test {
        val ids = listOf("a", "b", "c").map { db.songs().insert(song("online:$it", it).copy(sourceUrl = it)) }
        val seen = mutableListOf<String>()
        val queue = queue { url, dir, _ ->
            seen += url
            delay(100)
            Fetched(File(dir, "sound.m4a").apply { writeText("x") }, "Ad", "", null)
        }
        queue.addAll(db.songs().byIds(ids))
        db.songs().delete(ids[1])
        delay(150)
        assertEquals(listOf("a", "c"), seen)
        queue.addAll(db.songs().byIds(ids.take(1)))
        queue.stopWaiting()
        delay(300)
        assertEquals(listOf("a", "c"), seen)
        assertEquals(emptyList(), queue.items.first())
    }

    @Test
    fun `links download in order and become songs`() = test {
        val order = mutableListOf<String>()
        val queue = queue { url, dir, progress ->
            order += url
            progress(62, "Ad")
            delay(100)
            Fetched(File(dir, "sound.m4a").apply { writeText("x") }, "Ad", "", null)
        }
        queue.add("one")
        queue.add("two")
        assertEquals(DownloadState.Running to 62, queue.items.first().last().let { it.status to it.progress })
        delay(300)
        assertEquals(listOf("one", "two"), order)
        assertTrue(queue.items.first().all { it.status == DownloadState.Done && it.songId != null })
        assertEquals(emptyList(), folder.root.listFiles()!!.toList())
    }

    @Test
    fun `an error is written with its reason and can be retried`() = test {
        var broken = true
        val queue = queue { _, dir, _ ->
            if (broken) throw DownloadFailed(DownloadError.Connection)
            Fetched(File(dir, "sound.m4a").apply { writeText("x") }, "Ad", "", null)
        }
        queue.add("one")
        val failed = queue.items.first().single()
        assertEquals(DownloadState.Failed to "Connection", failed.status to failed.error)
        broken = false
        queue.retry(failed.id)
        assertEquals(DownloadState.Done, queue.items.first().single().status)
    }

    @Test
    fun `an unfinished download starts again at launch`() = test {
        db.downloads().insert(Download(url = "one", status = DownloadState.Running, progress = 40))
        queue { _, dir, _ -> Fetched(File(dir, "sound.m4a").apply { writeText("x") }, "Ad", "", null) }.resume()
        assertEquals(DownloadState.Done, db.downloads().all().first().single().status)
    }

    @Test
    fun `downloader errors are told apart`() {
        assertEquals(DownloadError.Connection, reasonOf("ERROR: [youtube] x: Unable to download API page: Failed to resolve 'www.youtube.com'"))
        assertEquals(DownloadError.Gone, reasonOf("ERROR: [youtube] x: Video unavailable. This video has been removed"))
        assertEquals(DownloadError.BadLink, reasonOf("ERROR: 'abc' is not a valid URL"))
        assertEquals(DownloadError.NoSpace, reasonOf("OSError: [Errno 28] No space left on device"))
        assertEquals(DownloadError.Outdated, reasonOf("ERROR: [youtube] x: Signature extraction failed"))
        // The song is there, the downloader just cannot read it any more.
        assertEquals(DownloadError.Outdated, reasonOf("ERROR: [youtube] x: Requested format is not available. Use --list-formats for a list of available formats"))
    }

    @Test
    fun `a song said to be gone is tried again with a new downloader`() {
        val said = mutableListOf<String>()
        fun attempt(fails: Exception?, update: () -> Boolean) = runCatching {
            said.clear()
            twice({ update().also { said += "update" } }, { said += "clean" }) { "tried".also { said += it; if (said.size == 1 && fails != null) throw fails } }
        }
        assertEquals("tried", attempt(Exception("ERROR: [youtube] x: This video is not available")) { true }.getOrThrow())
        assertEquals(listOf("tried", "update", "clean", "tried"), said)
        // Without a new one the first answer stands.
        val gone = attempt(Exception("ERROR: [youtube] x: This video is not available")) { false }.exceptionOrNull() as DownloadFailed
        assertEquals(DownloadError.Gone to listOf("tried", "update"), gone.reason to said)
        assertEquals("ERROR: [youtube] x: This video is not available", gone.said)
        attempt(Exception("Failed to resolve 'www.youtube.com'")) { true }
        assertEquals(listOf("tried"), said)
    }

    @Test
    fun `the words of the downloader are kept with the reason`() {
        val said = DownloadFailed(DownloadError.Outdated, Exception("WARNING: old\nERROR: [youtube] x: Sign in\n")).said
        assertEquals("ERROR: [youtube] x: Sign in", said)
        val one = Download(url = "u", status = DownloadState.Failed, error = "Outdated\n$said")
        assertEquals(DownloadError.Outdated to said, one.why to one.said)
        assertEquals(DownloadError.Gone to null, one.copy(error = "Gone").let { it.why to it.said })
    }

    private fun data(name: String) = File(folder.root, name).apply {
        File(this, "databases").mkdirs()
        File(this, "files/music").mkdirs()
        File(this, "databases/$DB_NAME").writeText(name)
        File(this, "files/music/$name").writeText(name)
    }

    @Test
    fun `a backup is restored to an empty phone`() = test {
        val zip = File(folder.root, "backup.zip")
        Backup(data("old")).write(zip.outputStream())
        val phone = File(folder.root, "new").apply { mkdirs() }
        Backup(phone).prepareRestore(zip.inputStream())
        assertFalse(File(phone, "files").exists())
        assertTrue(Backup(phone).applyRestore())
        assertEquals("old", File(phone, "databases/$DB_NAME").readText())
        assertEquals("old", File(phone, "files/music/old").readText())
        assertFalse(Backup(phone).applyRestore())
    }

    @Test
    fun `asked to delete everything the next launch finds an empty phone`() = test {
        val phone = data("phone")
        val zip = File(folder.root, "backup.zip")
        Backup(data("old")).write(zip.outputStream())
        Backup(phone).prepareRestore(zip.inputStream())
        assertFalse(Backup(phone).applyWipe())
        File(phone, "lib").mkdirs()
        Backup(phone).askWipe()
        // Nothing goes while the files are still open.
        assertEquals("phone", File(phone, "databases/$DB_NAME").readText())
        assertTrue(Backup(phone).applyWipe())
        assertEquals(listOf("lib"), phone.list()!!.toList())
        assertFalse(Backup(phone).applyWipe() || Backup(phone).applyRestore())
    }

    @Test
    fun `a broken backup leaves existing data alone`() = test {
        val phone = data("phone")
        val zip = File(folder.root, "backup.zip")
        Backup(data("old")).write(zip.outputStream())
        val half = zip.readBytes().let { it.copyOf(it.size / 4) }
        for (bytes in listOf(half, "not a zip".toByteArray(), ByteArray(0))) {
            assertFailsWith<IOException> { Backup(phone).prepareRestore(bytes.inputStream()) }
            assertFalse(Backup(phone).applyRestore())
        }
        assertEquals("phone", File(phone, "databases/$DB_NAME").readText())
    }
}
