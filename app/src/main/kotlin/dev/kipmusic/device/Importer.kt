package dev.kipmusic.device

import android.content.Context
import android.database.sqlite.SQLiteFullException
import android.net.Uri
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import dev.kipmusic.data.SOURCE_PODCAST
import dev.kipmusic.data.SOURCE_YOUTUBE
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

sealed interface ImportItem {
    val name: String

    data class Working(override val name: String) : ImportItem
    data class Added(override val name: String, val songId: Long) : ImportItem
    data class Exists(override val name: String, val songId: Long) : ImportItem
    data class Failed(override val name: String, val reason: Reason) : ImportItem
}

enum class Reason { NotAudio, Unsupported, Unreadable, NoSpace }

/** Copies the chosen files into the app's folder and adds them to the library. Goes on when the screen changes. */
class Importer(
    private val context: Context,
    private val songs: SongRepository,
    private val tags: TagReader,
    private val scope: CoroutineScope,
) {
    private val _items = MutableStateFlow<List<ImportItem>>(emptyList())

    /** Newest choice first. */
    val items: StateFlow<List<ImportItem>> = _items.asStateFlow()
    private val lock = Mutex()

    fun import(uris: List<Uri>): Job = scope.launch {
        val working = withContext(Dispatchers.IO) { uris.map { ImportItem.Working(nameOf(it)) } }
        _items.update { old -> working + old }
        lock.withLock {
            uris.forEachIndexed { i, uri ->
                val result = withContext(Dispatchers.IO) { bring(working[i].name) { copy(uri, it) } }
                // Two files may share a name, a row is found by its id.
                _items.update { old -> old.map { if (it === working[i]) result else it } }
            }
        }
    }

    /** Deletes copies that were cut short. Finished files are not touched. */
    suspend fun cleanLeftovers() = lock.withLock {
        withContext(Dispatchers.IO) {
            songs.musicDir.listFiles { file -> file.name.endsWith(TMP) }.orEmpty().forEach { it.delete() }
        }
    }

    /** Gives a song of a list its [file]. Title and artist stay as they are. */
    suspend fun fill(song: Song, file: File, cover: File?): ImportItem = lock.withLock {
        withContext(Dispatchers.IO) { bring(song.title, picture = cover, into = song) { temp -> file.inputStream().use { copy(it, temp) } } }
    }

    /** Puts a downloaded file through the same checks before moving it. A known title and cover replace those in the file. */
    suspend fun addDownloaded(file: File, url: String, title: String, artist: String, cover: File?): ImportItem = lock.withLock {
        withContext(Dispatchers.IO) {
            bring(title, { it.copy(title = title, artist = artist, source = SOURCE_YOUTUBE, sourceUrl = url) }, cover) { temp ->
                file.inputStream().use { copy(it, temp) }
            }
        }
    }

    /** [copy] writes the file to the given place and returns its digest. */
    private suspend fun bring(
        name: String, change: (Song) -> Song = { it }, picture: File? = null, into: Song? = null, copy: suspend (File) -> String,
    ): ImportItem {
        val temp = File(songs.musicDir, "${UUID.randomUUID()}$TMP")
        try {
            songs.musicDir.mkdirs()
            val hash = copy(temp)
            songs.byFile(hash)?.let { existing ->
                songs.undoDelete(existing.id)
                return ImportItem.Exists(name, existing.id)
            }
            val found = tags.read(temp) ?: return ImportItem.Failed(name, Reason.NotAudio)
            if (!found.playable) return ImportItem.Failed(name, Reason.Unsupported)
            // An episode keeps the picture of its podcast.
            val cover = (picture?.readBytes() ?: found.cover)?.takeIf { into?.source != SOURCE_PODCAST }?.let { bytes ->
                songs.coversDir.mkdirs()
                File(songs.coversDir, hash).writeBytes(bytes)
                hash
            }
            val song = into?.copy(file = hash, coverFile = cover) ?: change(Song(
                file = hash,
                title = found.title ?: name.substringBeforeLast('.'),
                artist = found.artist.orEmpty(),
                durationSec = found.durationSec,
                coverFile = cover,
                addedAt = System.currentTimeMillis() / 1000,
            ))
            if (!temp.renameTo(songs.fileOf(song))) throw IOException("File not moved into place")
            val id = try {
                if (into != null) into.id.also { songs.fill(into, hash, found.durationSec, cover) } else songs.add(song)
            } catch (e: Exception) {
                songs.deleteFiles(song)
                throw e
            }
            if (cover != null) into?.coverFile?.takeIf { it != cover }?.let { File(songs.coversDir, it).delete() }
            return ImportItem.Added(name, id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The app that provides the file can throw anything, the other files are still added.
            return ImportItem.Failed(name, if (e.isNoSpace()) Reason.NoSpace else Reason.Unreadable)
        } finally {
            temp.delete()
        }
    }

    /** Computes the digest while copying, so the file is read once. */
    private suspend fun copy(uri: Uri, target: File): String {
        val input = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
        return input.use { copy(it, target) }
    }

    private suspend fun copy(input: InputStream, target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        target.outputStream().use { output ->
            val buffer = ByteArray(256 * 1024)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
                output.write(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun nameOf(uri: Uri): String {
        val shown = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
        return shown ?: uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
    }

    private fun Throwable.isNoSpace(): Boolean =
        generateSequence(this) { it.cause }.any {
            it is SQLiteFullException || it is ErrnoException && it.errno == OsConstants.ENOSPC
        }

    private companion object {
        const val TMP = ".tmp"
    }
}
