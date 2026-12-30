package dev.kipmusic.device

import android.util.Xml
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadFailed
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import org.json.JSONException
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.FileNotFoundException
import java.io.IOException
import java.time.DateTimeException
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** The newest episodes of a podcast, some have thousands. */
private const val EPISODE_LIMIT = 500
private const val FEED_BYTES = 40_000_000
private val Apple = Regex("""(?:podcasts|itunes)\.apple\.com/\S*?/id(\d+)""")

/** Reads the podcast at an address. A page of Apple Podcasts leads to the address of its podcast. Throws [DownloadFailed]. */
suspend fun podcastAt(url: String, read: suspend (String, Int) -> ByteArray = ::readWeb): FoundList = try {
    val apple = Apple.find(url)?.groupValues?.get(1)
    val feed = if (apple == null) url else {
        val found = JSONObject(read("https://itunes.apple.com/lookup?id=$apple", 1_000_000).decodeToString()).getJSONArray("results").optJSONObject(0)
        found?.optString("feedUrl")?.takeIf { it.isNotEmpty() }?.let(::secure) ?: throw DownloadFailed(DownloadError.Gone)
    }
    parsePodcast(read(feed, FEED_BYTES), feed)
} catch (e: FileNotFoundException) {
    throw DownloadFailed(DownloadError.Gone, e)
} catch (e: JSONException) {
    throw DownloadFailed(DownloadError.BadLink, e)
} catch (e: IOException) {
    throw DownloadFailed(DownloadError.Connection, e)
}

private fun secure(url: String) = if (url.startsWith("http://")) "https" + url.removePrefix("http") else url

/** Reads the RSS file of a podcast. Entries without sound are left out. */
fun parsePodcast(bytes: ByteArray, url: String): FoundList {
    var title = ""
    var author = ""
    var cover: String? = null
    val entries = mutableListOf<Found>()
    // Of the entry being read.
    var inside = false
    var name = ""
    var sound: String? = null
    var seconds = 0L
    var date: Long? = null
    try {
        val xml = Xml.newPullParser()
        xml.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        xml.setInput(bytes.inputStream(), null)
        // The names above the current one, so the title of the picture is not the title of the podcast.
        val path = ArrayDeque<String>()
        while (xml.next() != XmlPullParser.END_DOCUMENT) when (xml.eventType) {
            XmlPullParser.START_TAG -> {
                path.addLast(xml.name)
                when (xml.name) {
                    "item" -> { inside = true; name = ""; sound = null; seconds = 0; date = null }
                    "enclosure" -> if (inside && sound == null) {
                        val at = xml.getAttributeValue(null, "url")?.trim()
                        if (at != null && at.startsWith("http") && xml.getAttributeValue(null, "type").orEmpty().let { it.isEmpty() || it.startsWith("audio") }) sound = secure(at)
                    }
                    "itunes:image" -> if (!inside) cover = xml.getAttributeValue(null, "href")?.trim()?.let(::secure) ?: cover
                }
            }
            XmlPullParser.TEXT -> {
                val text = xml.text.trim()
                val parent = path.getOrNull(path.size - 2)
                if (text.isNotEmpty()) when (path.lastOrNull()) {
                    "title" -> if (parent == "item") name += text else if (parent == "channel") title += text
                    "itunes:author" -> if (parent == "channel") author += text
                    "url" -> if (parent == "image" && !inside && cover == null) cover = secure(text)
                    "itunes:duration" -> if (inside) seconds = secondsOf(text)
                    "pubDate" -> if (inside) date = dateOf(text)
                }
            }
            XmlPullParser.END_TAG -> {
                path.removeLastOrNull()
                if (xml.name == "item") {
                    inside = false
                    sound?.let { entries += Found(it, name.ifEmpty { it.substringAfterLast('/') }, title, seconds, date) }
                }
            }
        }
    } catch (e: XmlPullParserException) {
        throw DownloadFailed(DownloadError.BadLink, e)
    }
    if (entries.isEmpty()) throw DownloadFailed(DownloadError.BadLink)
    // An entry can come before the name of the podcast.
    val newest = entries.sortedByDescending { it.published ?: 0 }.take(EPISODE_LIMIT).map { it.copy(artist = title) }
    return FoundList(url, title.ifEmpty { url.removePrefix("https://").substringBefore('/') }, author, cover, newest)
}

/** `1:02:03`, `62:03` or `3723`. */
private fun secondsOf(text: String): Long = text.split(':').fold(0L) { all, part -> all * 60 + (part.trim().toDoubleOrNull()?.toLong() ?: return 0) }.coerceIn(0, 360_000)

/** Dates are written by hand too often to trust them. */
private fun dateOf(text: String): Long? {
    val zones = mapOf("EDT" to "-0400", "EST" to "-0500", "CDT" to "-0500", "CST" to "-0600", "MDT" to "-0600", "MST" to "-0700", "PDT" to "-0700", "PST" to "-0800", "UTC" to "GMT")
    val zone = text.substringAfterLast(' ')
    val plain = text.removeSuffix(zone) + (zones[zone] ?: zone)
    return try {
        ZonedDateTime.parse(plain, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond()
    } catch (_: DateTimeException) {
        try { OffsetDateTime.parse(text).toEpochSecond() } catch (_: DateTimeException) { null }
    }
}
