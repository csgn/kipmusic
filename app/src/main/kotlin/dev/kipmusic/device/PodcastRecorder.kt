package dev.kipmusic.device

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dev.kipmusic.data.Episode
import dev.kipmusic.data.EpisodeMusic
import dev.kipmusic.data.PodcastDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.CoroutineContext

/** Writes the microphone to a file. */
interface VoiceRecorder {
    fun start(file: File)
    fun pause()
    fun resume()
    fun stop()

    /** The loudest sound since last asked, 0-1. */
    fun level(): Float
}

/** An ADTS stream needs no closing. If the app closes, what was written so far still plays. */
class Microphone(private val context: Context) : VoiceRecorder {
    private var recorder: MediaRecorder? = null

    @Suppress("DEPRECATION")
    override fun start(file: File) {
        val next = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        try {
            next.setAudioSource(MediaRecorder.AudioSource.MIC)
            next.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
            next.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            next.setAudioSamplingRate(44_100)
            next.setAudioEncodingBitRate(96_000)
            next.setOutputFile(file)
            next.prepare()
            next.start()
        } catch (e: Exception) {
            next.release()
            throw e
        }
        recorder = next
    }

    override fun pause() { recorder?.pause() }
    override fun resume() { recorder?.resume() }
    override fun stop() {
        // Stopping before any sound was written throws, the file is still closed.
        try { recorder?.stop() } catch (_: RuntimeException) {}
        recorder?.release()
        recorder = null
    }

    override fun level() = (recorder?.maxAmplitude ?: 0) / 32_767f
}

data class NowPlaying(val songId: Long? = null, val positionMs: Long = 0, val playing: Boolean = false)

data class PodcastNow(val episodeId: Long, val sec: Long = 0, val paused: Boolean = false, val levels: List<Float> = emptyList())

/** Voice recording during a run. The music is not recorded, only which song played from where. */
class PodcastRecorder(
    private val dao: PodcastDao,
    private val voice: VoiceRecorder,
    private val dir: File,
    private val scope: CoroutineScope,
    private val music: StateFlow<NowPlaying>,
    private val io: CoroutineContext = Dispatchers.IO,
    private val clockMs: () -> Long,
) {
    private class Take(val episode: Episode, var startedAt: Long) {
        var beforeMs = 0L
        var paused = false
        var piece: EpisodeMusic? = null
    }

    private var take: Take? = null
    private var jobs = emptyList<Job>()
    private val writing = Mutex()
    private val state = MutableStateFlow<PodcastNow?>(null)
    val now: StateFlow<PodcastNow?> = state.asStateFlow()

    private val Take.ms get() = beforeMs + if (paused) 0 else clockMs() - startedAt

    /** `false` if the microphone cannot be opened, no record is left behind. */
    suspend fun start(showId: Long, runId: Long?, title: String, volume: Int, utc: Long, zoneId: String): Boolean {
        if (take != null) return false
        val file = File(dir, "${UUID.randomUUID()}.aac")
        val opened = withContext(io) {
            dir.mkdirs()
            runCatching { voice.start(file) }.onFailure { file.delete() }.isSuccess
        }
        if (!opened) return false
        val at = clockMs()
        val fresh = Episode(
            showId = showId, runId = runId, title = title, voiceFile = file.name, musicVolume = volume, recordedUtc = utc, zoneId = zoneId,
        )
        val next = Take(fresh.copy(id = dao.insert(fresh)), at)
        take = next
        state.value = PodcastNow(next.episode.id)
        jobs = listOf(
            scope.launch { music.collect { follow(next, it) } },
            scope.launch {
                var saved = 0L
                while (true) {
                    delay(LEVEL_MS)
                    val sec = next.ms / 1000
                    state.value = state.value?.let {
                        it.copy(sec = sec, levels = if (next.paused) it.levels else (it.levels + voice.level()).takeLast(BARS))
                    }
                    if (sec - saved >= 5) {
                        saved = sec
                        save(next, false)
                    }
                }
            },
        )
        return true
    }

    fun pause() {
        val take = take?.takeIf { !it.paused } ?: return
        voice.pause()
        take.beforeMs = take.ms
        take.paused = true
        scope.launch { follow(take, NowPlaying()) }
        state.value = state.value?.copy(paused = true)
    }

    fun resume() {
        val take = take?.takeIf { it.paused } ?: return
        voice.resume()
        take.startedAt = clockMs()
        take.paused = false
        scope.launch { follow(take, music.value) }
        state.value = state.value?.copy(paused = false)
    }

    /** Id of the finished episode. */
    suspend fun finish(volume: Int): Long? {
        val done = take ?: return null
        take = null
        jobs.forEach { it.cancel() }
        val ms = done.ms
        voice.stop()
        close(done, ms)
        writing.withLock { dao.update(done.episode.copy(durationSec = (ms + 500) / 1000, musicVolume = volume, finished = true)) }
        state.value = null
        return done.episode.id
    }

    /** The piece is not split while the same song goes on without a break. */
    private suspend fun follow(take: Take, playing: NowPlaying) {
        val ms = take.ms
        val open = take.piece
        val song = playing.songId.takeIf { playing.playing && !take.paused }
        if (open != null) {
            val expected = open.songPositionMs + ms - open.offsetMs
            if (open.songId == song && kotlin.math.abs(expected - playing.positionMs) < SAME_MS) return
            close(take, ms)
        }
        if (song == null) return
        writing.withLock {
            val piece = EpisodeMusic(
                episodeId = take.episode.id, songId = song, offsetMs = ms, songPositionMs = playing.positionMs, durationMs = 0,
            )
            take.piece = piece.copy(id = dao.insert(piece))
        }
    }

    private suspend fun close(take: Take, ms: Long) = writing.withLock {
        take.piece?.let { dao.setMusicDuration(it.id, ms - it.offsetMs) }
        take.piece = null
    }

    private suspend fun save(take: Take, finished: Boolean) = writing.withLock {
        if (this.take === take) {
            dao.update(take.episode.copy(durationSec = take.ms / 1000, finished = finished))
            take.piece?.let { dao.setMusicDuration(it.id, take.ms - it.offsetMs) }
        }
    }

    private companion object {
        const val LEVEL_MS = 150L
        const val BARS = 14
        const val SAME_MS = 1_500L
    }
}
