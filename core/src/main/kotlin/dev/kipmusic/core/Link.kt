package dev.kipmusic.core

private val Video = Regex("""(?:youtu\.be/|youtube\.com/(?:watch\?(?:[^#\s]*&)?v=|shorts/|live/|embed/))([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])""")

/** Yazıdaki ilk YouTube videosunun kısa adresi. Paylaşılan yazıda video adı da bulunabilir. */
public fun youtubeLink(text: String): String? = Video.find(text)?.let { "https://youtu.be/${it.groupValues[1]}" }
