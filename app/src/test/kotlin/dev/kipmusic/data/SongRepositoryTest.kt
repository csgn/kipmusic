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
    private val repo = SongRepository(db.songs(), db.lists(), testContext.filesDir, scope.backgroundScope, db.feeds(), io = io)

    @After
    fun close() = db.close()

    private suspend fun titles() = repo.songs.first().map { it.title }
    private fun audio(name: String) = File(testContext.filesDir, "music/$name").apply { parentFile!!.mkdirs() }

    @Test
    fun `titles sort by the rules of the language`() = scope.runTest {
        listOf("Zoo", "\u00c9lan", "apple", "Echo").forEach { repo.add(song("$it.mp3")) }
        assertEquals(listOf("apple", "Echo", "\u00c9lan", "Zoo"), titles())
    }

    @Test
    fun `the same file cannot be added twice`() = scope.runTest {
        repo.add(song("a.mp3"))
        assertFails { repo.add(song("a.mp3")) }
        assertEquals(1, titles().size)
    }

    @Test
    fun `favourites are a list of their own`() = scope.runTest {
        val id = repo.add(song("a.mp3"))
        repo.add(song("b.mp3"))
        assertEquals(0, repo.list(ListRef.Favorites).size)
        repo.setFavorite(id, true)
        assertEquals(listOf(id), repo.list(ListRef.Favorites).map { it.id })
        assertEquals(2, repo.list(ListRef.All).size)
    }

    @Test
    fun `songs are found by id and missing ones skipped`() = scope.runTest {
        val id = repo.add(song("a.mp3"))
        assertEquals(setOf(id), repo.byIds(listOf(id, 99)).keys)
    }

    @Test
    fun `many ids can be asked for`() = scope.runTest {
        val id = repo.add(song("a.mp3"))
        assertEquals(setOf(id), repo.byIds((1L..40_000L).toList()).keys)
    }

    @Test
    fun `a delete can be undone`() = scope.runTest {
        val file = audio("a.mp3").apply { writeText("sound") }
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
    fun `file and cover are deleted when time runs out`() = scope.runTest {
        val file = audio("a.mp3").apply { writeText("sound") }
        val cover = File(testContext.filesDir, "covers/a").apply { parentFile!!.mkdirs(); writeText("cover") }
        val id = repo.add(song("a.mp3").copy(coverFile = "a"))
        repo.delete(id)
        advanceTimeBy(6_100)
        assertNull(repo.byFile("a.mp3"))
        assertFalse(file.exists())
        assertFalse(cover.exists())
    }

    @Test
    fun `a delete is known while it can be undone`() = scope.runTest {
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
    fun `a song in two albums stays in one when removed from the other`() = scope.runTest {
        val a = repo.add(song("a.mp3"))
        val b = repo.add(song("b.mp3"))
        val x = repo.addAlbum("Winter", 0)
        val y = repo.addAlbum("Summer", 0)
        repo.setInAlbum(b, x, true)
        repo.setInAlbum(a, x, true)
        repo.setInAlbum(a, y, true)
        assertEquals(listOf(b, a), repo.list(ListRef.Album(x)).map { it.id })
        repo.setInAlbum(a, x, false)
        assertEquals(listOf(b), repo.list(ListRef.Album(x)).map { it.id })
        assertEquals(listOf(a), repo.list(ListRef.Album(y)).map { it.id })
    }

    @Test
    fun `a mood takes songs with any of its tags`() = scope.runTest {
        val a = repo.add(song("a.mp3"))
        val b = repo.add(song("b.mp3"))
        val tempo = repo.addTag("Tempo")
        val night = repo.addTag("Night")
        assertEquals(tempo, repo.addTag(" Tempo "))
        val mood = repo.addMood("Night tempo", 0, setOf(tempo, night))
        repo.setTag(a, tempo, true)
        repo.setTag(a, night, true)
        assertEquals(listOf(a), repo.list(ListRef.Mood(mood)).map { it.id })
        repo.setTag(b, night, true)
        assertEquals(listOf(a, b), repo.list(ListRef.Mood(mood)).map { it.id })
        assertFails { repo.addMood("Empty", 0, emptySet()) }
        assertEquals(listOf("All", "Favorites", "Mood:$mood"), repo.allLists().map { it.name })
    }

    @Test
    fun `a deleted song leaves its album and tag`() = scope.runTest {
        val a = repo.add(song("a.mp3"))
        val x = repo.addAlbum("Winter", 0)
        repo.setInAlbum(a, x, true)
        repo.setTag(a, repo.addTag("Tempo"), true)
        repo.delete(a)
        advanceTimeBy(6_001)
        val lists = repo.music.first().lists
        assertEquals(0, lists.albumSongs.size + lists.songTags.size)
    }

    @Test
    fun `an album is deleted alone or with the songs that are in no other album`() = scope.runTest {
        val file = audio("a.mp3").apply { writeText("x") }
        val (a, b, c) = listOf("a.mp3", "b.mp3", "c.mp3").map { repo.add(song(it)) }
        val x = repo.addAlbum("Winter", 0)
        val y = repo.addAlbum("Spring", 0)
        listOf(a, b).forEach { repo.setInAlbum(it, x, true) }
        repo.setInAlbum(b, y, true)
        assertEquals(listOf(a), repo.music.first().onlyIn(x).map { it.id })
        repo.deleteAlbum(y)
        assertEquals(listOf(a, b, c), repo.songs.first().map { it.id })
        val z = repo.addAlbum("Summer", 0)
        repo.setInAlbum(b, z, true)
        repo.deleteAlbum(x, withSongs = true)
        assertEquals(listOf(b, c), repo.songs.first().map { it.id })
        assertFalse(file.exists())
        assertEquals(listOf(z), repo.music.first().lists.albums.map { it.id })
    }

    @Test
    fun `many songs are changed at once`() = scope.runTest {
        val (a, b, c) = listOf("a", "b", "c").map { repo.add(song(it)) }
        val tag = repo.addTag("Tempo")
        repo.setTag(listOf(a, c), tag, true)
        repo.setTag(listOf(c, b), tag, false)
        assertEquals(listOf(a), repo.music.first().lists.songTags.map { it.songId })
        repo.setFavorite(listOf(a, b), true)
        assertEquals(listOf(a, b), repo.list(ListRef.Favorites).map { it.id })
        val (x, y) = listOf("Winter", "Spring").map { repo.addAlbum(it, 0) }
        repo.setInAlbum(b, x, true)
        repo.setInAlbum(listOf(c, b, a), x, true)
        assertEquals(listOf(b, c, a), repo.list(ListRef.Album(x)).map { it.id })
        repo.setInAlbum(a, y, true)
        repo.moveTo(listOf(a, b), y)
        assertEquals(listOf(c) to listOf(a, b), repo.list(ListRef.Album(x)).map { it.id } to repo.list(ListRef.Album(y)).map { it.id })
    }

    @Test
    fun `songs deleted together come back together`() = scope.runTest {
        val (a, b, c) = listOf("a", "b", "c").map { repo.add(song(it)) }
        repo.delete(c)
        repo.delete(listOf(a, b))
        assertEquals(b to 2, repo.undoable.value to repo.undoCount)
        assertEquals(emptyList(), repo.songs.first())
        repo.undoDelete(b)
        assertEquals(listOf(a, b), repo.songs.first().map { it.id })
        repo.delete(a)
        assertEquals(1, repo.undoCount)
        advanceTimeBy(6_100)
        assertEquals(listOf(b), repo.songs.first().map { it.id })
    }

    private val tune = Found("https://youtu.be/dQw4w9WgXcQ", "Slow Hill", "Sea Collective", 200)
    private val talk = Found("https://example.com/1.mp3", "First steps", "Runner", 1_800, published = 1_000)

    @Test
    fun `a song of a playlist is there before it is downloaded`() = scope.runTest {
        val album = repo.addList(FoundList("https://list", "Long runs", entries = listOf(tune)), listOf(tune), 7)
        val song = repo.list(ListRef.Album(album)).single()
        assertTrue(song.missing)
        assertEquals("Slow Hill" to tune.url, song.title to song.sourceUrl)
        assertEquals("https://list", repo.music.first().lists.albums.single().sourceUrl)
        // The same list again only adds what is new.
        val more = tune.copy(url = "https://youtu.be/aaaaaaaaaaa", title = "New")
        repo.addTo(album, listOf(tune, more))
        assertEquals(listOf("Slow Hill", "New"), repo.list(ListRef.Album(album)).map { it.title })
    }

    @Test
    fun `a song already in the library is used for the playlist`() = scope.runTest {
        val id = repo.add(song("a.mp3").copy(sourceUrl = tune.url, source = SOURCE_YOUTUBE))
        val album = repo.addList(FoundList("l", "Long runs", entries = listOf(tune)), listOf(tune), 7)
        assertEquals(listOf(id), repo.list(ListRef.Album(album)).map { it.id })
        assertFalse(repo.list(ListRef.All).single().missing)
    }

    @Test
    fun `the file of a downloaded song can go and the song stays`() = scope.runTest {
        val file = audio("hash").apply { writeText("sound") }
        val id = repo.add(song("hash").copy(sourceUrl = tune.url, source = SOURCE_YOUTUBE))
        repo.dropFile(id)
        assertFalse(file.exists())
        assertTrue(repo.list(ListRef.All).single().missing)
        // A song without an address would be lost.
        val own = repo.add(song("own"))
        audio("own").writeText("sound")
        repo.dropFile(own)
        assertTrue(audio("own").exists())
    }

    @Test
    fun `episodes are a list of their own, the newest first`() = scope.runTest {
        repo.add(song("a.mp3"))
        val later = talk.copy(url = "https://example.com/2.mp3", title = "Second", published = 2_000)
        val feed = repo.follow(FoundList("https://example.com/feed", "Run talk", "Runner", entries = listOf(talk, later)), 7)
        assertEquals(listOf("Second", "First steps"), repo.list(ListRef.Feed(feed)).map { it.title })
        assertEquals(listOf("a"), repo.list(ListRef.All).map { it.title })
        assertEquals("Run talk", repo.music.first().nameOf(ListRef.Feed(feed)))
        // The headset goes through the music only.
        assertFalse(ListRef.Feed(feed) in repo.allLists())
        // Following it again brings the new ones and keeps where the listener stopped.
        val first = repo.list(ListRef.Feed(feed)).last().id
        repo.heard(first, 60_000, false)
        val third = talk.copy(url = "https://example.com/3.mp3", title = "Third", published = 3_000)
        assertEquals(feed, repo.follow(FoundList("https://example.com/feed", "Run talk", "Runner", entries = listOf(third, later, talk)), 7))
        assertEquals(listOf("Third", "Second", "First steps"), repo.list(ListRef.Feed(feed)).map { it.title })
        assertEquals(60_000, repo.stoppedAt(first))
        repo.heard(first, 0, true)
        assertEquals(0, repo.stoppedAt(first))
        assertTrue(repo.music.first().lists.feedItems.single { it.songId == first }.heard)
    }

    @Test
    fun `a playlist as a podcast keeps its own order`() = scope.runTest {
        val feed = repo.follow(FoundList("l", "Talks", entries = listOf(tune, tune.copy(url = "b", title = "B"), tune.copy(url = "c", title = "C"))), 7)
        assertEquals(listOf("Slow Hill", "B", "C"), repo.list(ListRef.Feed(feed)).map { it.title })
    }

    @Test
    fun `a podcast goes with its episodes and files`() = scope.runTest {
        val feed = repo.follow(FoundList("f", "Run talk", entries = listOf(talk)), 7)
        val one = repo.list(ListRef.Feed(feed)).single()
        repo.fill(one, "hash", 1_801, null)
        val file = audio("hash").apply { writeText("sound") }
        assertEquals(1_801, repo.list(ListRef.Feed(feed)).single().durationSec)
        repo.unfollow(feed)
        assertFalse(file.exists())
        assertEquals(0, repo.songs.first().size)
        assertEquals(0, repo.music.first().lists.feeds.size)
    }
}
