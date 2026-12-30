package dev.kipmusic.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

enum class DownloadError { Connection, BadLink, Gone, Outdated, NoSpace, NotAudio }

class DownloadFailed(val reason: DownloadError, cause: Throwable? = null) : Exception(cause) {
    /** The downloader's own words, the last error it named. */
    val said: String? get() = cause?.message?.lines()?.map { it.trim() }?.run { lastOrNull { it.startsWith("ERROR:") } ?: lastOrNull { it.isNotEmpty() } }?.take(200)
}

/** [Download.error] holds the reason and below it the words of the downloader. */
val Download.why: DownloadError? get() = DownloadError.entries.find { it.name == error?.substringBefore('\n') }
val Download.said: String? get() = error?.substringAfter('\n', "")?.ifEmpty { null }

class Fetched(val file: File, val title: String, val artist: String, val cover: File?)

/** When the downloader breaks, only the implementation of this interface changes. */
fun interface AudioDownloader {
    /** [onProgress] gives the percentage and the video title once known. Throws [DownloadFailed] on failure. */
    suspend fun download(url: String, dir: File, onProgress: (Int, String?) -> Unit): Fetched
}

/** Links download one after another. One cut short by closing the app starts again at the next launch. */
class DownloadQueue(
    private val dao: DownloadDao,
    private val downloader: AudioDownloader,
    private val temp: File,
    private val scope: CoroutineScope,
    /** Puts what was fetched into the library and returns the song. */
    private val keep: suspend (Fetched, Download) -> Long,
) {
    private val working = Mutex()
    val items: Flow<List<Download>> = dao.all()

    fun resume() = scope.launch {
        working.withLock { dao.requeue() }
        work()
    }

    fun add(url: String) = scope.launch {
        dao.insert(Download(url = url))
        work()
    }

    /** Fetches the files of songs that have none. What waits already is not added again. */
    fun addAll(songs: List<Song>) = scope.launch {
        val busy = dao.busySongs().toSet()
        val wanted = songs.filter { it.missing && it.sourceUrl != null && it.id !in busy }
        wanted.map { it.id }.chunked(500).forEach { dao.forget(it) }
        dao.insertAll(wanted.map { Download(url = it.sourceUrl!!, title = it.title, songId = it.id) })
        work()
    }

    /** The one that is downloading goes on. */
    fun stopWaiting() = scope.launch { dao.deleteQueued() }

    fun retry(id: Long) = scope.launch {
        dao.byId(id)?.let { dao.update(it.copy(status = DownloadState.Queued, progress = 0, error = null)) }
        work()
    }

    fun remove(id: Long) = scope.launch { dao.delete(id) }

    private suspend fun work() = working.withLock {
        while (true) one(dao.nextQueued() ?: break)
    }

    private suspend fun one(start: Download) {
        val known = start.songId
        if (known != null && !dao.songExists(known)) return dao.delete(start.id)
        var item = start.copy(status = DownloadState.Running)
        dao.update(item)
        val dir = File(temp, "download-${item.id}")
        try {
            dir.deleteRecursively()
            dir.mkdirs()
            val done = downloader.download(item.url, dir) { percent, title ->
                val next = item.copy(progress = percent.coerceIn(0, 100), title = title ?: item.title)
                if (next != item) {
                    item = next
                    scope.launch { if (dao.byId(next.id)?.status == DownloadState.Running) dao.update(next) }
                }
            }
            item = item.copy(status = DownloadState.Done, progress = 100, title = done.title.ifEmpty { item.title }, songId = keep(done, item))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failed = e as? DownloadFailed ?: DownloadFailed(DownloadError.Outdated, e)
            item = item.copy(status = DownloadState.Failed, error = listOfNotNull(failed.reason.name, failed.said).joinToString("\n"))
        } finally {
            dir.deleteRecursively()
        }
        // A long list would bury the others. The song itself shows that it is here.
        if (known != null && item.status == DownloadState.Done) dao.delete(item.id) else dao.update(item)
    }
}
