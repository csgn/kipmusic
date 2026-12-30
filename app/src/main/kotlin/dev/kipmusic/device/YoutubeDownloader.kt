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

/** Runs yt-dlp. On an error that may be its own it updates itself first, then tries once more. The one inside the app is as old as the library. */
class Ytdlp(private val context: Context) {
    private var ready = false
    private var updatedAt = 0L

    /** [clean] removes what the first try left behind. [work] is told whether the downloader is as new as it gets. Blocks, an interrupted thread stops it. */
    fun <T> run(clean: () -> Unit = {}, work: (YoutubeDL, Boolean) -> T): T = twice(::update, clean) {
        start()
        work(YoutubeDL.getInstance(), updatedAt != 0L)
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
        try {
            YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        } catch (e: InterruptedException) {
            throw e
        } catch (e: Exception) {
            // What went wrong with the song says more than this.
            android.util.Log.w("Ytdlp", "No new downloader", e)
            return false
        }
        updatedAt = now
        return true
    }

    private companion object {
        const val UPDATE_EVERY_MS = 10 * 60_000L
    }
}

/** Where the work fails for a reason that a new downloader may not have, it is done once more. A video is often said to be gone by an old one. */
internal fun <T> twice(update: () -> Boolean, clean: () -> Unit, work: () -> T): T {
    fun once() = try {
        work()
    } catch (e: DownloadFailed) {
        throw e
    } catch (e: InterruptedException) {
        throw e
    } catch (e: Exception) {
        throw DownloadFailed(reasonOf(e.message.orEmpty()), e)
    }
    return try {
        once()
    } catch (e: DownloadFailed) {
        if (e.reason !in setOf(DownloadError.Outdated, DownloadError.Gone) || !update()) throw e
        clean()
        once()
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
        run { youtube, _ ->
            youtube.execute(YoutubeDLRequest(url).addOption("--flat-playlist").addOption("-J").addOption("--no-warnings").addOption("--playlist-end", LIST_LIMIT).addOption("--socket-timeout", "20")).out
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

private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }

/** Downloads only the sound. */
class YoutubeDownloader(private val ytdlp: Ytdlp) : AudioDownloader {
    override suspend fun download(url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched =
        stoppable { ytdlp.run({ dir.listFiles().orEmpty().forEach { it.delete() } }) { youtube, fresh -> fetch(youtube, fresh, url, dir, onProgress) } }

    private fun fetch(youtube: YoutubeDL, fresh: Boolean, url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched {
        val request = YoutubeDLRequest(url)
            // Where there is no sound alone, a small video has it too. An old downloader sees only that, so it is updated first.
            .addOption("-f", "bestaudio[ext=m4a]/bestaudio" + if (fresh) "/best[height<=480]/best" else "")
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
        // The song is there, yt-dlp cannot read it.
        has("requested format is not available") -> DownloadError.Outdated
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
