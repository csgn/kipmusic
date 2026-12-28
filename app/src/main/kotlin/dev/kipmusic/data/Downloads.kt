package dev.kipmusic.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

enum class DownloadError { Connection, BadLink, Gone, Outdated, NoSpace, NotAudio }

class DownloadFailed(val reason: DownloadError, cause: Throwable? = null) : Exception(cause)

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
    private val keep: suspend (Fetched, String) -> Long,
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

    fun retry(id: Long) = scope.launch {
        dao.byId(id)?.let { dao.update(it.copy(status = DownloadState.Queued, progress = 0, error = null)) }
        work()
    }

    fun remove(id: Long) = scope.launch { dao.delete(id) }

    private suspend fun work() = working.withLock {
        while (true) one(dao.nextQueued() ?: break)
    }

    private suspend fun one(start: Download) {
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
            item = item.copy(status = DownloadState.Done, progress = 100, title = done.title, songId = keep(done, item.url))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            item = item.copy(status = DownloadState.Failed, error = ((e as? DownloadFailed)?.reason ?: DownloadError.Outdated).name)
        } finally {
            dir.deleteRecursively()
        }
        dao.update(item)
    }
}
