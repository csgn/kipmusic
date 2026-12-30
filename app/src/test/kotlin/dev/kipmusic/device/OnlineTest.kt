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
import dev.kipmusic.data.online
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

    @Test
    fun `the address of a sound works until shortly before it runs out`() {
        val sound = soundUrlOf("""{"url":"https://r1.googlevideo.com/videoplayback?expire=20000&id=1","http_headers":{"User-Agent":"x"}}""", now = 0)
        assertEquals(SoundUrl("https://r1.googlevideo.com/videoplayback?expire=20000&id=1", mapOf("User-Agent" to "x"), 20_000_000 - 3_600_000), sound)
        assertEquals(DownloadError.Outdated, assertFailsWith<DownloadFailed> { soundUrlOf("{}") }.reason)
    }

    private var net = Net.Free
    private var mobile = false
    private val asked = mutableListOf<String>()
    private val streams = Streams(testContext, { net }, { mobile }) { url ->
        asked += url
        if ("ccccccccccc" in url) throw DownloadFailed(DownloadError.Gone)
        SoundUrl("https://sound/${asked.size}", mapOf("a" to "b"), Long.MAX_VALUE)
    }

    private fun open(url: String) = streams.resolve(DataSpec(Uri.parse(url)))

    @Test
    fun `a video is asked for once, a podcast and a file not at all`() {
        assertEquals("https://sound/1", open("https://youtu.be/aaaaaaaaaaa").uri.toString())
        assertEquals("b", open("https://youtu.be/aaaaaaaaaaa").httpRequestHeaders["a"])
        assertEquals("https://example.com/1.mp3", open("https://example.com/1.mp3").uri.toString())
        net = Net.None
        assertEquals("file:///a", open("file:///a").uri.toString())
        assertEquals(1, asked.size)
    }

    @Test
    fun `without a connection or over mobile data nothing is loaded`() {
        fun why(url: String = "https://youtu.be/aaaaaaaaaaa") = assertFailsWith<NoStream> { open(url) }.why
        net = Net.None
        assertEquals(Offline.NoNetwork, why())
        net = Net.Metered
        assertEquals(Offline.Mobile, why("https://example.com/1.mp3"))
        mobile = true
        assertEquals("https://sound/1", open("https://youtu.be/aaaaaaaaaaa").uri.toString())
        assertEquals(Offline.Refused, why("https://youtu.be/ccccccccccc"))
        assertEquals(Offline.Refused, IOException(NoStream(Offline.Refused)).offline)
        assertNull(IOException().offline)
    }

    @Test
    fun `the server sees the app the address was made for`() {
        val seen = mutableListOf<String?>()
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { call ->
            seen += call.requestHeaders.getFirst("User-Agent")
            if (call.requestURI.path == "/no") call.sendResponseHeaders(403, -1) else call.sendResponseHeaders(200, 1)
            call.responseBody.use { if (call.requestURI.path != "/no") it.write(1) }
        }
        server.start()
        try {
            val at = "http://127.0.0.1:${server.address.port}"
            val own = Streams(testContext, { Net.Free }, { false }) { SoundUrl(if ("aaaaaaaaaaa" in it) "$at/yes" else "$at/no", mapOf("User-Agent" to "the asker"), Long.MAX_VALUE) }
            fun read(url: String) = own.source().createDataSource().run { try { open(DataSpec(Uri.parse(url))) } finally { close() } }
            read("https://youtu.be/aaaaaaaaaaa")
            read("$at/yes")
            assertEquals(listOf<String?>("the asker", "kipmusic"), seen)
            // An address the server turns down is told like a video that does not open.
            assertEquals(Offline.Refused, assertFailsWith<IOException> { read("https://youtu.be/bbbbbbbbbbb") }.offline)
        } finally {
            server.stop(0)
        }
        assertEquals(Offline.NoNetwork, assertFailsWith<IOException> { own(1) }.offline)
    }

    /** Nobody listens at this port any more. */
    private fun own(port: Int) = Streams(testContext, { Net.Free }, { false }) { error("") }.source().createDataSource().open(DataSpec(Uri.parse("http://127.0.0.1:$port/a")))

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
        val album = finder.addAlbum(ready, listOf(b), 7, download = true)
        assertEquals(listOf(b.url), fetched)
        // Looking again offers only what the album does not hold.
        given = given.copy(entries = listOf(a, b))
        finder.look("https://list", album)
        val more = assertIs<Finding.Ready>(finder.now.value)
        assertEquals(listOf(a), more.list.entries)
        assertEquals(album, finder.addAlbum(more, more.list.entries, 0, download = false))
        assertEquals(listOf("B", "A"), songs.list(ListRef.Album(album)).map { it.title })
        assertEquals(1, fetched.size)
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
        assertTrue(songs.list(ListRef.Feed(id)).all { it.online })
    }
}
