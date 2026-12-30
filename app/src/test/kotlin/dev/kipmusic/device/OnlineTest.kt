package dev.kipmusic.device

import androidx.media3.datasource.DataSpec
import android.net.Uri
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadFailed
import dev.kipmusic.data.DownloadQueue
import dev.kipmusic.data.Fetched
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.SongRepository
import dev.kipmusic.data.missing
import dev.kipmusic.memoryDatabase
import dev.kipmusic.testContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Playlists, podcasts and songs that play over the internet. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OnlineTest {
    private val io = UnconfinedTestDispatcher()
    private val scope = TestScope(io)
    private val db = memoryDatabase(io)
    private val songs = SongRepository(db.songs(), db.lists(), testContext.filesDir, scope.backgroundScope, db.feeds(), io = io)
    private val fetched = mutableListOf<String>()
    private val downloads = DownloadQueue(db.downloads(), { url, dir, _ -> fetched += url; Fetched(File(dir, "a").apply { writeText("x") }, "", "", null) }, testContext.cacheDir, scope.backgroundScope) { _, item -> item.songId!! }

    @After
    fun tearDown() = db.close()

    private val feed = """<?xml version="1.0" encoding="UTF-8"?>
        <rss xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" version="2.0"><channel>
        <title>Run &amp; talk</title><itunes:author>Sea Club</itunes:author><itunes:image href="http://example.com/a.jpg"/>
        <image><url>https://example.com/b.jpg</url><title>Picture</title></image>
        <item><title><![CDATA[First & slow]]></title><itunes:title>Other</itunes:title><itunes:duration>1:02:03</itunes:duration>
          <pubDate>Mon, 05 Jan 2026 06:00:00 +0000</pubDate><enclosure url="http://example.com/1.mp3?a=1&amp;b=2" type="audio/mpeg" length="1"/></item>
        <item><title>Second</title><itunes:duration>900</itunes:duration><pubDate>Tue, 06 Jan 2026 02:00:00 EST</pubDate><enclosure url="https://example.com/2.m4a" type="audio/x-m4a"/></item>
        <item><title>A film</title><enclosure url="https://example.com/3.mp4" type="video/mp4"/></item>
        <item><title>Only text</title></item>
        </channel></rss>"""

    @Test
    fun `a podcast is read from its feed, the newest episode first`() {
        val list = parsePodcast(feed.toByteArray(), "https://example.com/feed")
        assertEquals(listOf("Run & talk", "Sea Club", "https://example.com/a.jpg"), listOf(list.title, list.author, list.cover))
        assertEquals(
            listOf(
                Found("https://example.com/2.m4a", "Second", "Run & talk", 900, 1_767_682_800),
                Found("https://example.com/1.mp3?a=1&b=2", "First & slow", "Run & talk", 3_723, 1_767_592_800),
            ),
            list.entries,
        )
    }

    @Test
    fun `a page that is no podcast is refused`() {
        for (page in listOf("<html><body><p>Hello</body></html>", "hello", "<rss><channel><title>a</title></channel></rss>"))
            assertEquals(DownloadError.BadLink, assertFailsWith<DownloadFailed> { parsePodcast(page.toByteArray(), "u") }.reason)
    }

    @Test
    fun `a link of Apple leads to the feed`() = scope.runTest {
        val asked = mutableListOf<String>()
        val list = podcastAt("https://podcasts.apple.com/us/podcast/run-talk/id123456?i=9") { url, _ ->
            asked += url
            (if ("lookup" in url) """{"resultCount":1,"results":[{"feedUrl":"http://example.com/feed"}]}""" else feed).toByteArray()
        }
        assertEquals(listOf("https://itunes.apple.com/lookup?id=123456", "https://example.com/feed"), asked)
        assertEquals("https://example.com/feed", list.url)
        assertEquals(DownloadError.Connection, assertFailsWith<DownloadFailed> { podcastAt("https://example.com") { _, _ -> throw IOException() } }.reason)
    }

    @Test
    fun `a playlist is read without private and deleted videos`() {
        val list = playlistOf(
            """{"title":"Album - Long runs","channel":"Sea - Topic","entries":[
            {"id":"aaaaaaaaaaa","title":"Slow Hill","duration":200.0,"channel":"Sea Collective - Topic"},
            {"id":"bbbbbbbbbbb","title":"[Private video]","duration":null,"channel":null},
            {"id":"ccccccccccc","title":"No length","duration":null,"channel":null,"uploader":null}, null]}""", "https://list",
        )
        assertEquals("Long runs" to "Sea", list.title to list.author)
        assertEquals(listOf(Found("https://youtu.be/aaaaaaaaaaa", "Slow Hill", "Sea Collective", 200), Found("https://youtu.be/ccccccccccc", "No length")), list.entries)
        assertEquals(DownloadError.Gone, assertFailsWith<DownloadFailed> { playlistOf("""{"title":"a","entries":[]}""", "u") }.reason)
        assertEquals(DownloadError.Outdated, assertFailsWith<DownloadFailed> { playlistOf("null", "u") }.reason)
    }

    private val a = Found("https://youtu.be/aaaaaaaaaaa", "A")
    private val b = Found("https://youtu.be/bbbbbbbbbbb", "B")
    private var given = FoundList("https://list", "Long runs", entries = listOf(a, b))
    private var clock = 0L
    private var looks = 0
    private val finder = Finder(songs, downloads, scope.backgroundScope, { clock }, { throw IOException() }) {
        looks++
        if (given.entries.isEmpty()) throw DownloadFailed(DownloadError.Gone)
        given
    }

    @Test
    fun `a playlist becomes an album and only what is chosen is downloaded`() = scope.runTest {
        finder.look("https://list")
        val ready = assertIs<Finding.Ready>(finder.now.value)
        val album = finder.addAlbum(ready, listOf(b), 7)
        assertEquals(listOf(b.url), fetched)
        // Looking again offers only what the album does not hold.
        given = given.copy(entries = listOf(a, b))
        finder.look("https://list", album)
        val more = assertIs<Finding.Ready>(finder.now.value)
        assertEquals(listOf(a), more.list.entries)
        assertEquals(album, finder.addAlbum(more, more.list.entries, 0))
        assertEquals(listOf("B", "A"), songs.list(ListRef.Album(album)).map { it.title })
        assertEquals(listOf(b.url, a.url), fetched)
        finder.forget()
        assertEquals(Finding.Nothing, finder.now.value)
    }

    @Test
    fun `a list that does not open says why`() = scope.runTest {
        given = given.copy(entries = emptyList())
        finder.look("https://list")
        assertEquals(Finding.Failed("https://list", DownloadError.Gone), finder.now.value)
    }

    @Test
    fun `a podcast is not asked for again within half an hour`() = scope.runTest {
        val id = finder.follow(given, 7)
        finder.refresh(id, asked = false)
        assertEquals(0, looks)
        finder.refresh(id, asked = true)
        clock += 31 * 60_000
        given = given.copy(entries = listOf(a, b, Found("https://youtu.be/ccccccccccc", "C")))
        finder.refresh(id, asked = false)
        runCurrent()
        assertEquals(2, looks)
        assertEquals(3, songs.list(ListRef.Feed(id)).size)
        // A podcast that cannot be reached keeps what it has.
        given = given.copy(entries = emptyList())
        finder.refresh(id, asked = true)
        assertEquals(3, songs.list(ListRef.Feed(id)).size)
        assertEquals(emptySet(), finder.refreshing.first())
        assertTrue(songs.list(ListRef.Feed(id)).all { it.missing })
    }
}
