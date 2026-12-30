package dev.kipmusic.device

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val REDIRECTS = 10

/** Hosts of podcasts count listeners by sending every request through several addresses, some of them not secure. */
private fun open(url: String): HttpURLConnection {
    var at = URL(url)
    repeat(REDIRECTS) {
        val connection = at.openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("User-Agent", "kipmusic")
        val next = if (connection.responseCode in 300..399) connection.getHeaderField("Location") else null
        if (next == null) return connection
        connection.disconnect()
        at = URL(at, next).let { if (it.protocol == "http") URL("https" + it.toString().removePrefix("http")) else it }
    }
    throw IOException("Too many redirects")
}

/** Reads at most [limit] bytes, a page that never ends does not fill the memory. */
internal suspend fun readWeb(url: String, limit: Int): ByteArray = withContext(Dispatchers.IO) {
    val connection = open(url)
    try {
        connection.inputStream.use { input ->
            val all = java.io.ByteArrayOutputStream()
            val part = ByteArray(1 shl 16)
            while (true) {
                ensureActive()
                val read = input.read(part)
                if (read < 0) break
                all.write(part, 0, read)
                if (all.size() > limit) throw IOException("Too large")
            }
            all.toByteArray()
        }
    } finally {
        connection.disconnect()
    }
}

/** [onPercent] is not called when the length is unknown. */
internal suspend fun saveWeb(url: String, to: File, onPercent: (Int) -> Unit) = withContext(Dispatchers.IO) {
    val connection = open(url)
    try {
        val length = connection.contentLengthLong
        connection.inputStream.use { input ->
            to.outputStream().use { output ->
                val part = ByteArray(1 shl 16)
                var all = 0L
                var told = 0
                while (true) {
                    ensureActive()
                    val read = input.read(part)
                    if (read < 0) break
                    output.write(part, 0, read)
                    all += read
                    val percent = if (length > 0) (all * 100 / length).toInt() else 0
                    if (percent != told) { told = percent; onPercent(percent) }
                }
                if (length > 0 && all < length) throw IOException("Cut short")
            }
        }
    } finally {
        connection.disconnect()
    }
}
