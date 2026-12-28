package dev.kipmusic.data

import dev.kipmusic.core.dayOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import kotlin.coroutines.CoroutineContext

/** Finished runs. Newest first, those waiting to be deleted are hidden. */
class RunRepository(private val dao: RunDao, scope: CoroutineScope, undoMs: Long = UNDO_MS) {
    private val deletes = PendingDeletes(scope, undoMs) { dao.delete(it) }
    val undoable: StateFlow<Long?> get() = deletes.undoable
    val runs: Flow<List<Run>> = combine(dao.finished(), deletes.hidden) { all, gone -> all.filter { it.id !in gone } }

    fun delete(id: Long) = deletes.delete(id)
    fun undoDelete(id: Long) = deletes.undo(id)
    fun plays(runId: Long): Flow<List<Play>> = dao.plays(runId)
    suspend fun breathers(runId: Long): List<Breather> = dao.breathers(runId)
    suspend fun points(runId: Long): List<RunPoint> = dao.points(runId)
    suspend fun setNote(runId: Long, note: String) = dao.setNote(runId, note)

    /** The most played songs of the range and in how many runs they played. */
    suspend fun favorites(from: Long, to: Long, count: Int): List<Pair<Play, Int>> =
        dao.playsBetween(from, to).groupBy { it.title to it.artist }.values
            .map { it.first() to it.size }.sortedByDescending { it.second }.take(count)
}

/** Photos and videos taken. The files stay in the app's folder. */
class MediaRepository(
    private val dao: MediaDao, filesDir: File, scope: CoroutineScope, undoMs: Long = UNDO_MS,
    private val io: CoroutineContext = Dispatchers.IO,
) {
    val dir = File(filesDir, "media")
    private val deletes = PendingDeletes(scope, undoMs) { id ->
        val media = dao.byId(id)
        dao.delete(id)
        if (media != null) withContext(io) { fileOf(media).delete() }
    }
    val undoable: StateFlow<Long?> get() = deletes.undoable
    val all: Flow<List<Media>> = combine(dao.all(), deletes.hidden) { all, gone -> all.filter { it.id !in gone } }

    fun fileOf(media: Media) = File(dir, media.file)

    /** The file must be in [dir] before it is saved. Only the user adds it to a memory. */
    suspend fun add(media: Media): Long = dao.insert(media.copy(inMemory = false))
    suspend fun setInMemory(id: Long, on: Boolean) = dao.setInMemory(id, on)
    fun delete(id: Long) = deletes.delete(id)
    fun undoDelete(id: Long) = deletes.undo(id)

    /** Deletes unfinished captures that have no record. */
    suspend fun cleanLeftovers(known: Set<String>) = withContext(io) {
        dir.listFiles().orEmpty().filter { it.name !in known }.forEach { it.delete() }
    }
}

class PodcastRepository(
    private val dao: PodcastDao, filesDir: File, scope: CoroutineScope, undoMs: Long = UNDO_MS,
    private val io: CoroutineContext = Dispatchers.IO,
) {
    val dir = File(filesDir, "voice")
    private val deletes = PendingDeletes(scope, undoMs) { id ->
        val episode = dao.episode(id)
        dao.delete(id)
        if (episode != null) withContext(io) { fileOf(episode).delete() }
    }
    val undoable: StateFlow<Long?> get() = deletes.undoable
    val shows: Flow<List<Show>> = dao.shows()

    /** Finished episodes, newest first. */
    val episodes: Flow<List<Episode>> =
        combine(dao.episodes(), deletes.hidden) { all, gone -> all.filter { it.finished && it.id !in gone } }

    fun fileOf(episode: Episode) = File(dir, episode.voiceFile)
    suspend fun addShow(name: String, color: Int): Long = dao.insert(Show(name = name.trim(), color = color))
    suspend fun music(id: Long): List<EpisodeMusic> = dao.music(id)
    suspend fun rename(id: Long, title: String) = edit(id) { it.copy(title = title) }
    suspend fun setVolume(id: Long, volume: Int) = edit(id) { it.copy(musicVolume = volume.coerceIn(0, 100)) }
    fun delete(id: Long) = deletes.delete(id)
    fun undoDelete(id: Long) = deletes.undo(id)

    private suspend fun edit(id: Long, change: (Episode) -> Episode) {
        dao.episode(id)?.let { dao.update(change(it)) }
    }

    /** Recordings cut short by closing the app become episodes with their last written length. Silent ones are deleted. */
    suspend fun rescue() = dao.unfinished().forEach {
        if (withContext(io) { fileOf(it).length() } > 0 && it.durationSec > 0) dao.update(it.copy(finished = true)) else dao.delete(it.id)
    }
}

class WaterRepository(private val dao: WaterDao) {
    val all: Flow<List<Water>> = dao.all()
    suspend fun add(ml: Int, utc: Long, zoneId: String): Long = dao.insert(Water(utc = utc, zoneId = zoneId, ml = ml))
    suspend fun delete(id: Long) = dao.delete(id)
}

fun List<Water>.on(day: LocalDate): List<Water> = filter { dayOf(it.utc, it.zoneId) == day }
fun List<Water>.total(day: LocalDate): Int = on(day).sumOf { it.ml }

fun utcNow(): Long = Instant.now().epochSecond
