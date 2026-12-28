package dev.kipmusic.data

import dev.kipmusic.core.ListRef
import dev.kipmusic.memoryDatabase
import dev.kipmusic.song
import dev.kipmusic.testContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SongRepositoryTest {
    private val scope = TestScope(StandardTestDispatcher())
    private val io = StandardTestDispatcher(scope.testScheduler)
    private val db = memoryDatabase(io)
    private val repo = SongRepository(db.songs(), db.lists(), testContext.filesDir, scope.backgroundScope, io = io)

    @After
    fun close() = db.close()

    private suspend fun titles() = repo.songs.first().map { it.title }
    private fun audio(name: String) = File(testContext.filesDir, "music/$name").apply { parentFile!!.mkdirs() }

    @Test
    fun `turkce siralanir`() = scope.runTest {
        listOf("Deniz", "Çınar", "İz", "Can", "Işık").forEach { repo.add(song("$it.mp3")) }
        assertEquals(listOf("Can", "Çınar", "Deniz", "Işık", "İz"), titles())
    }

    @Test
    fun `ayni dosya iki kez eklenemez`() = scope.runTest {
        repo.add(song("a.mp3"))
        assertFails { repo.add(song("a.mp3")) }
        assertEquals(1, titles().size)
    }

    @Test
    fun `favoriler ayri listedir`() = scope.runTest {
        val id = repo.add(song("a.mp3"))
        repo.add(song("b.mp3"))
        assertEquals(0, repo.list(ListRef.Favorites).size)
        repo.setFavorite(id, true)
        assertEquals(listOf(id), repo.list(ListRef.Favorites).map { it.id })
        assertEquals(2, repo.list(ListRef.All).size)
    }

    @Test
    fun `kimlikle bulunur olmayan atlanir`() = scope.runTest {
        val id = repo.add(song("a.mp3"))
        assertEquals(setOf(id), repo.byIds(listOf(id, 99)).keys)
    }

    @Test
    fun `cok sayida kimlik sorulabilir`() = scope.runTest {
        val id = repo.add(song("a.mp3"))
        assertEquals(setOf(id), repo.byIds((1L..40_000L).toList()).keys)
    }

    @Test
    fun `silme geri alinir`() = scope.runTest {
        val file = audio("a.mp3").apply { writeText("ses") }
        val id = repo.add(song("a.mp3"))
        repo.delete(id)
        assertEquals(0, titles().size)
        assertEquals(0, repo.list(ListRef.All).size)
        advanceTimeBy(5_900)
        repo.undoDelete(id)
        advanceTimeBy(9_000)
        assertEquals(1, titles().size)
        assertTrue(file.exists())
    }

    @Test
    fun `sure dolunca dosya ve kapak da silinir`() = scope.runTest {
        val file = audio("a.mp3").apply { writeText("ses") }
        val cover = File(testContext.filesDir, "covers/a").apply { parentFile!!.mkdirs(); writeText("kapak") }
        val id = repo.add(song("a.mp3").copy(coverFile = "a"))
        repo.delete(id)
        advanceTimeBy(6_100)
        assertNull(repo.byFile("a.mp3"))
        assertFalse(file.exists())
        assertFalse(cover.exists())
    }

    @Test
    fun `geri alinabilen silme sure boyunca bilinir`() = scope.runTest {
        val (a, b) = listOf("a", "b").map { repo.add(song(it)) }
        repo.delete(a)
        assertEquals(a, repo.undoable.value)
        advanceTimeBy(3_000)
        repo.delete(b)
        assertEquals(b, repo.undoable.value)
        advanceTimeBy(3_100)
        assertEquals(b, repo.undoable.value)
        repo.undoDelete(b)
        assertNull(repo.undoable.value)
        repo.delete(b)
        advanceTimeBy(6_100)
        assertNull(repo.undoable.value)
    }

    @Test
    fun `sarki iki albumde durur birinden cikinca digerinde kalir`() = scope.runTest {
        val a = repo.add(song("a.mp3"))
        val b = repo.add(song("b.mp3"))
        val x = repo.addAlbum("Kış", 0)
        val y = repo.addAlbum("Yaz", 0)
        repo.setInAlbum(b, x, true)
        repo.setInAlbum(a, x, true)
        repo.setInAlbum(a, y, true)
        assertEquals(listOf(b, a), repo.list(ListRef.Album(x)).map { it.id })
        repo.setInAlbum(a, x, false)
        assertEquals(listOf(b), repo.list(ListRef.Album(x)).map { it.id })
        assertEquals(listOf(a), repo.list(ListRef.Album(y)).map { it.id })
    }

    @Test
    fun `kip etiketlerden birini tasiyan sarkilari alir`() = scope.runTest {
        val a = repo.add(song("a.mp3"))
        val b = repo.add(song("b.mp3"))
        val tempo = repo.addTag("Tempo")
        val night = repo.addTag("Gece")
        assertEquals(tempo, repo.addTag(" Tempo "))
        val kip = repo.addKip("Gece temposu", 0, setOf(tempo, night))
        repo.setTag(a, tempo, true)
        repo.setTag(a, night, true)
        assertEquals(listOf(a), repo.list(ListRef.Kip(kip)).map { it.id })
        repo.setTag(b, night, true)
        assertEquals(listOf(a, b), repo.list(ListRef.Kip(kip)).map { it.id })
        assertFails { repo.addKip("Boş", 0, emptySet()) }
        assertEquals(listOf("All", "Favorites", "Kip:$kip"), repo.allLists().map { it.name })
    }

    @Test
    fun `silinen sarki albumden ve etiketten duser`() = scope.runTest {
        val a = repo.add(song("a.mp3"))
        val x = repo.addAlbum("Kış", 0)
        repo.setInAlbum(a, x, true)
        repo.setTag(a, repo.addTag("Tempo"), true)
        repo.delete(a)
        advanceTimeBy(6_001)
        val lists = repo.music.first().lists
        assertEquals(0, lists.albumSongs.size + lists.songTags.size)
    }
}
