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
import org.json.JSONObject
import java.io.File

/** Downloads only the sound with yt-dlp. On an unclear error it updates the downloader first, then tries once more. */
class YoutubeDownloader(private val context: Context) : AudioDownloader {
    private var ready = false

    override suspend fun download(url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched = runInterruptible(Dispatchers.IO) {
        try {
            if (!ready) YoutubeDL.getInstance().init(context)
            ready = true
            try {
                fetch(url, dir, onProgress)
            } catch (e: DownloadFailed) {
                if (e.reason != DownloadError.Outdated) throw e
                YoutubeDL.getInstance().updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
                dir.listFiles().orEmpty().forEach { it.delete() }
                fetch(url, dir, onProgress)
            }
        } catch (e: DownloadFailed) {
            throw e
        } catch (e: InterruptedException) {
            throw CancellationException("Download stopped", e)
        } catch (e: Exception) {
            throw DownloadFailed(reasonOf(e.message.orEmpty()), e)
        }
    }

    private fun fetch(url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched {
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
        try {
            YoutubeDL.getInstance().execute(request, null) { percent, _, _ ->
                if (title == null && info.exists()) title = runCatching { JSONObject(info.readText()).getString("title") }.getOrNull()
                onProgress(percent.toInt(), title)
            }
        } catch (e: InterruptedException) {
            throw e
        } catch (e: Exception) {
            throw DownloadFailed(reasonOf(e.message.orEmpty()), e)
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

    private fun JSONObject.text(key: String) = if (isNull(key)) null else optString(key).trim().takeIf { it.isNotEmpty() }
}

/** The reason told to the user, taken from yt-dlp's error text. */
fun reasonOf(message: String): DownloadError {
    fun has(vararg words: String) = words.any { it in message.lowercase() }
    return when {
        has("no space left", "enospc") -> DownloadError.NoSpace
        has("not a valid url", "unsupported url", "incomplete youtube id") -> DownloadError.BadLink
        has("video unavailable", "private video", "has been removed", "not available", "account associated", "members-only") -> DownloadError.Gone
        has("failed to resolve", "getaddrinfo", "timed out", "network is unreachable", "connection re", "no address associated", "unable to connect") ->
            DownloadError.Connection
        else -> DownloadError.Outdated
    }
}
