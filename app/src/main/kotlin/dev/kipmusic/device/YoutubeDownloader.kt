package dev.kipmusic.device

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import dev.kipmusic.data.AudioDownloader
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.DownloadFailed
import dev.kipmusic.data.Fetched
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONException
import org.json.JSONObject
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.core.youtubeLink
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Runs yt-dlp. On an unclear error it updates the downloader first, then tries once more. */
class Ytdlp(private val context: Context) {
    private var ready = false
    private var updatedAt = 0L

    /** [clean] removes what the first try left behind. Blocks, an interrupted thread stops it. */
    fun <T> run(clean: () -> Unit = {}, work: (YoutubeDL) -> T): T = try {
        start()
        try {
            guarded(work)
        } catch (e: DownloadFailed) {
            if (e.reason != DownloadError.Outdated || !update()) throw e
            clean()
            guarded(work)
        }
    } catch (e: DownloadFailed) {
        throw e
    } catch (e: InterruptedException) {
        throw e
    } catch (e: Exception) {
        throw DownloadFailed(reasonOf(e.message.orEmpty()), e)
    }

    private fun <T> guarded(work: (YoutubeDL) -> T): T = try {
        work(YoutubeDL.getInstance())
    } catch (e: DownloadFailed) {
        throw e
    } catch (e: InterruptedException) {
        throw e
    } catch (e: Exception) {
        throw DownloadFailed(reasonOf(e.message.orEmpty()), e)
    }

    @Synchronized
    private fun start() {
        if (!ready) YoutubeDL.getInstance().init(context)
        ready = true
    }

    /** A list of broken songs does not ask for a new downloader each time. */
    @Synchronized
    private fun update(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (updatedAt != 0L && now - updatedAt < UPDATE_EVERY_MS) return false
        YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        updatedAt = now
        return true
    }

    private companion object {
        const val UPDATE_EVERY_MS = 10 * 60_000L
    }
}

/** Stopping the coroutine interrupts the thread. */
private suspend fun <T> stoppable(work: () -> T): T = runInterruptible(Dispatchers.IO) {
    try {
        work()
    } catch (e: InterruptedException) {
        throw CancellationException("Download stopped", e)
    }
}

/** Songs per playlist, YouTube itself allows 5000. */
private const val LIST_LIMIT = 1_000

/** The entries of a playlist without opening each video. */
suspend fun Ytdlp.playlist(url: String): FoundList {
    val said = stoppable {
        run {
            it.execute(YoutubeDLRequest(url).addOption("--flat-playlist").addOption("-J").addOption("--no-warnings").addOption("--playlist-end", LIST_LIMIT).addOption("--socket-timeout", "20")).out
        }
    }
    return playlistOf(said, url)
}

/** Reads yt-dlp's answer. Private and deleted videos have no length and no channel, they are left out. */
fun playlistOf(json: String, url: String): FoundList = try {
    val said = JSONObject(json.substring(json.indexOf('{').coerceAtLeast(0)))
    val all = said.getJSONArray("entries")
    val entries = (0 until all.length()).mapNotNull(all::optJSONObject).mapNotNull { one ->
        val id = one.text("id")?.takeIf { it.length == 11 } ?: return@mapNotNull null
        val title = one.text("title") ?: return@mapNotNull null
        val length = one.optDouble("duration", 0.0).takeIf { it > 0 } ?: 0.0
        val by = (one.text("channel") ?: one.text("uploader")).orEmpty().removeSuffix(" - Topic")
        if (title.startsWith("[") && title.endsWith("]") && by.isEmpty() && length == 0.0) null else Found("https://youtu.be/$id", title, by, length.toLong())
    }
    if (entries.isEmpty()) throw DownloadFailed(DownloadError.Gone)
    val cover = "https://i.ytimg.com/vi/${entries[0].url.substringAfterLast('/')}/mqdefault.jpg"
    FoundList(url, said.text("title")?.removePrefix("Album - ") ?: entries[0].title, (said.text("channel") ?: said.text("uploader")).orEmpty().removeSuffix(" - Topic"), cover, entries)
} catch (e: JSONException) {
    throw DownloadFailed(DownloadError.Outdated, e)
}

/** An address the sound can be played from. It works until [until], milliseconds. */
data class SoundUrl(val url: String, val headers: Map<String, String>, val until: Long)

/** Asks for the address of the sound of a video. Blocks for a few seconds. */
fun Ytdlp.soundUrl(url: String): SoundUrl = soundUrlOf(
    run {
        it.execute(
            YoutubeDLRequest(url).addOption("-J").addOption("--no-playlist").addOption("--no-warnings").addOption("--socket-timeout", "15")
                // The player reads one plain file, not a list of pieces.
                .addOption("-f", "bestaudio[ext=m4a][protocol=https]/bestaudio[protocol=https]/best[protocol=https]"),
        ).out
    },
)

private const val HOUR_MS = 3_600_000L

fun soundUrlOf(json: String, now: Long = System.currentTimeMillis()): SoundUrl = try {
    val said = JSONObject(json.substring(json.indexOf('{').coerceAtLeast(0)))
    val url = said.getString("url")
    val headers = said.optJSONObject("http_headers")
    val ends = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)
    // A song begun shortly before the end is still read to its own end.
    SoundUrl(url, headers?.keys()?.asSequence()?.associateWith(headers::getString).orEmpty(), (ends ?: (now + 2 * HOUR_MS)) - HOUR_MS)
} catch (e: JSONException) {
    throw DownloadFailed(DownloadError.Outdated, e)
}

private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }

/** Downloads only the sound. */
class YoutubeDownloader(private val ytdlp: Ytdlp) : AudioDownloader {
    override suspend fun download(url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched =
        stoppable { ytdlp.run({ dir.listFiles().orEmpty().forEach { it.delete() } }) { fetch(it, url, dir, onProgress) } }

    private fun fetch(youtube: YoutubeDL, url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched {
        val request = YoutubeDLRequest(url)
            .addOption("-f", "bestaudio[ext=m4a]/bestaudio")
            .addOption("-o", File(dir, "sound.%(ext)s").path)
            .addOption("--no-playlist")
            .addOption("--no-mtime")
            .addOption("--write-info-json")
            .addOption("--write-thumbnail")
            .addOption("--fixup", "never")
            .addOption("--socket-timeout", "20")
        val info = File(dir, "sound.info.json")
        var title: String? = null
        youtube.execute(request, null) { percent, _, _ ->
            if (title == null && info.exists()) title = runCatching { JSONObject(info.readText()).getString("title") }.getOrNull()
            onProgress(percent.toInt(), title)
        }
        val json = runCatching { JSONObject(info.readText()) }.getOrElse { JSONObject() }
        val files = dir.listFiles().orEmpty().filter { it.name.startsWith("sound.") && it != info }
        val pictures = setOf("jpg", "jpeg", "png", "webp")
        val sound = files.filter { it.extension !in pictures }.maxByOrNull { it.length() } ?: throw DownloadFailed(DownloadError.NotAudio)
        return Fetched(
            sound,
            json.text("track") ?: json.text("title") ?: url,
            json.text("artist") ?: json.text("uploader")?.removeSuffix(" - Topic").orEmpty(),
            files.firstOrNull { it.extension in pictures },
        )
    }
}

/** The reason told to the user, taken from yt-dlp's error text. */
fun reasonOf(message: String): DownloadError {
    fun has(vararg words: String) = words.any { it in message.lowercase() }
    return when {
        has("no space left", "enospc") -> DownloadError.NoSpace
        has("not a valid url", "unsupported url", "incomplete youtube id") -> DownloadError.BadLink
        has("video unavailable", "private video", "has been removed", "not available", "account associated", "members-only", "does not exist", "unviewable", "playlist is private") -> DownloadError.Gone
        has("failed to resolve", "getaddrinfo", "timed out", "network is unreachable", "connection re", "no address associated", "unable to connect") ->
            DownloadError.Connection
        else -> DownloadError.Outdated
    }
}

/** YouTube goes through yt-dlp, the file of a podcast is at its own address. */
class AnyDownloader(private val youtube: AudioDownloader) : AudioDownloader {
    override suspend fun download(url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched {
        if (youtubeLink(url) != null) return youtube.download(url, dir, onProgress)
        val file = File(dir, "sound")
        try {
            saveWeb(url, file) { onProgress(it, null) }
        } catch (e: FileNotFoundException) {
            throw DownloadFailed(DownloadError.Gone, e)
        } catch (e: IOException) {
            throw DownloadFailed(if (reasonOf(e.message.orEmpty()) == DownloadError.NoSpace) DownloadError.NoSpace else DownloadError.Connection, e)
        }
        return Fetched(file, "", "", null)
    }
}
