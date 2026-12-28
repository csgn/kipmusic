package dev.kipmusic.core

private val Video = Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?(?:[^#\s]*&)?v=|shorts/|live/|embed/))([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])""")

/** Short address of the first YouTube video in a text. Shared text may also hold the title. */
public fun youtubeLink(text: String): String? = Video.find(text)?.let { "https://youtu.be/${it.groupValues[1]}" }
