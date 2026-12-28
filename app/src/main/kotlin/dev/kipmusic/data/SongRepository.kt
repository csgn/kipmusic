package dev.kipmusic.data

import dev.kipmusic.core.ListRef
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator
import java.util.Locale
import kotlin.coroutines.CoroutineContext

/** Şarkı kayıtları ve dosyaları. [undoMs] dizayndaki geri alma süresidir (`sureMs.geriAl`). */
class SongRepository(
    private val dao: SongDao,
    private val filesDir: File,
    private val scope: CoroutineScope,
    private val undoMs: Long = 6_000,
    private val io: CoroutineContext = Dispatchers.IO,
) {
    private val deleting = MutableStateFlow<Map<Long, Job>>(emptyMap())
    private val order = compareBy<Song, String>(Collator.getInstance(Locale.forLanguageTag("tr"))) { it.title }
        .thenBy { it.id }

    /** Ada göre sıralı. Silinmeyi bekleyen şarkılar görünmez. */
    val songs: Flow<List<Song>> = combine(dao.all(), deleting) { all, gone ->
        all.filter { it.id !in gone }.sortedWith(order)
    }.flowOn(io)

    private val _undoable = MutableStateFlow<Long?>(null)

    /** Geri alınabilecek son silme. Ekran değişse de durur. */
    val undoable: StateFlow<Long?> = _undoable.asStateFlow()

    suspend fun list(ref: ListRef): List<Song> = songs.first().inList(ref)

    // SQLite tek sorguda sınırlı sayıda değişken alır.
    suspend fun byIds(ids: List<Long>): Map<Long, Song> =
        ids.distinct().chunked(500).flatMap { dao.byIds(it) }.associateBy { it.id }

    /** Silinmeyi bekleyen şarkıyı da bulur. */
    suspend fun byFile(file: String): Song? = dao.byFile(file)

    suspend fun add(song: Song): Long = dao.insert(song)

    suspend fun setFavorite(id: Long, on: Boolean) = dao.setFavorite(id, on)

    fun delete(id: Long) {
        if (id in deleting.value) return
        val job = scope.launch {
            delay(undoMs)
            val song = dao.byIds(listOf(id)).firstOrNull()
            dao.delete(id)
            if (song != null) withContext(io) { deleteFiles(song) }
            forget(id)
        }
        deleting.update { it + (id to job) }
        _undoable.value = id
    }

    fun undoDelete(id: Long) {
        deleting.value[id]?.cancel()
        forget(id)
    }

    private fun forget(id: Long) {
        deleting.update { it - id }
        _undoable.update { if (it == id) null else it }
    }

    fun deleteFiles(song: Song) {
        fileOf(song).delete()
        song.coverFile?.let { File(coversDir, it).delete() }
    }

    val musicDir: File get() = File(filesDir, "music")
    val coversDir: File get() = File(filesDir, "covers")
    fun fileOf(song: Song): File = File(musicDir, song.file)
}

fun List<Song>.inList(ref: ListRef): List<Song> = when (ref) {
    ListRef.All -> this
    ListRef.Favorites -> filter { it.favorite }
}
