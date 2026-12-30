package dev.kipmusic.core

private val Video = Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?(?:[^#\s]*&)?v=|shorts/|live/|embed/))([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])""")

/** Short address of the first YouTube video in a text. Shared text may also hold the title. */
public fun youtubeLink(text: String): String? = Video.find(text)?.let { "https://youtu.be/${it.groupValues[1]}" }

private val Playlist = Regex("""youtu(?:\.be|be\.com)/[^#\s]*[?&]list=([A-Za-z0-9_-]{13,})""")
private val Browse = Regex("""music\.youtube\.com/browse/(?:VL([A-Za-z0-9_-]{13,})|(MPRE[A-Za-z0-9_-]+))""")

/** Address of the first YouTube playlist or album in a text. The endless mixes made around one song are left out. */
public fun playlistLink(text: String): String? {
    Browse.find(text)?.let { found -> return found.groupValues[2].takeIf { it.isNotEmpty() }?.let { "https://music.youtube.com/browse/$it" } ?: listUrl(found.groupValues[1]) }
    return Playlist.find(text)?.let { listUrl(it.groupValues[1]) }
}

private fun listUrl(id: String): String? = "https://www.youtube.com/playlist?list=$id".takeIf { !id.startsWith("RD") || id.startsWith("RDCLAK") }

private val Web = Regex("""(?:https?|feed)://([^/\s]+)(\S*)""")

/** The first address in a text that is not of YouTube. It is always asked for over a secure connection. */
public fun webLink(text: String): String? = Web.findAll(text).firstOrNull { "youtu" !in it.groupValues[1] }?.let { "https://${it.groupValues[1]}${it.groupValues[2]}" }
