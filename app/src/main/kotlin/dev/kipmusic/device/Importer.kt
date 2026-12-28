package dev.kipmusic.device

import android.content.Context
import android.database.sqlite.SQLiteFullException
import android.net.Uri
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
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
import java.security.MessageDigest
import java.util.UUID

sealed interface ImportItem {
    val name: String

    data class Working(override val name: String) : ImportItem
    data class Added(override val name: String, val songId: Long) : ImportItem
    data class Exists(override val name: String) : ImportItem
    data class Failed(override val name: String, val reason: Reason) : ImportItem
}

enum class Reason { NotAudio, Unsupported, Unreadable, NoSpace }

/** Seçilen dosyaları uygulama klasörüne kopyalar ve kütüphaneye ekler. Ekran değişse de sürer. */
class Importer(
    private val context: Context,
    private val songs: SongRepository,
    private val tags: TagReader,
    private val scope: CoroutineScope,
) {
    private val _items = MutableStateFlow<List<ImportItem>>(emptyList())

    /** En yeni seçim başta. */
    val items: StateFlow<List<ImportItem>> = _items.asStateFlow()
    private val lock = Mutex()

    fun import(uris: List<Uri>): Job = scope.launch {
        val working = withContext(Dispatchers.IO) { uris.map { ImportItem.Working(nameOf(it)) } }
        _items.update { old -> working + old }
        lock.withLock {
            uris.forEachIndexed { i, uri ->
                val result = withContext(Dispatchers.IO) { importOne(uri, working[i].name) }
                // Aynı adda iki dosya olabilir, satır kimliğiyle bulunur.
                _items.update { old -> old.map { if (it === working[i]) result else it } }
            }
        }
    }

    /** Yarıda kesilen kopyaları siler. Tamamlanmış dosyalara dokunmaz. */
    suspend fun cleanLeftovers() = lock.withLock {
        withContext(Dispatchers.IO) {
            songs.musicDir.listFiles { file -> file.name.endsWith(TMP) }.orEmpty().forEach { it.delete() }
        }
    }

    private suspend fun importOne(uri: Uri, name: String): ImportItem {
        val temp = File(songs.musicDir, "${UUID.randomUUID()}$TMP")
        try {
            songs.musicDir.mkdirs()
            val hash = copy(uri, temp)
            songs.byFile(hash)?.let { existing ->
                songs.undoDelete(existing.id)
                return ImportItem.Exists(name)
            }
            val found = tags.read(temp) ?: return ImportItem.Failed(name, Reason.NotAudio)
            if (!found.playable) return ImportItem.Failed(name, Reason.Unsupported)
            val cover = found.cover?.let { bytes ->
                songs.coversDir.mkdirs()
                File(songs.coversDir, hash).writeBytes(bytes)
                hash
            }
            val song = Song(
                file = hash,
                title = found.title ?: name.substringBeforeLast('.'),
                artist = found.artist.orEmpty(),
                durationSec = found.durationSec,
                coverFile = cover,
                addedAt = System.currentTimeMillis() / 1000,
            )
            if (!temp.renameTo(songs.fileOf(song))) throw IOException("Dosya yerine taşınamadı")
            val id = try {
                songs.add(song)
            } catch (e: Exception) {
                songs.deleteFiles(song)
                throw e
            }
            return ImportItem.Added(name, id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Dosyayı veren uygulama her tür hatayı atabilir, diğer dosyalar yine de eklenir.
            return ImportItem.Failed(name, if (e.isNoSpace()) Reason.NoSpace else Reason.Unreadable)
        } finally {
            temp.delete()
        }
    }

    /** Kopyalarken özeti de hesaplar, dosya bir kez okunur. */
    private suspend fun copy(uri: Uri, target: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
        input.use {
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
