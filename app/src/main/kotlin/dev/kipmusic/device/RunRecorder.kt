package dev.kipmusic.device

import dev.kipmusic.core.Goal
import dev.kipmusic.core.Pause
import dev.kipmusic.core.RunTracker
import dev.kipmusic.core.kcal
import dev.kipmusic.data.Breather
import dev.kipmusic.data.Play
import dev.kipmusic.data.Run
import dev.kipmusic.data.RunDao
import dev.kipmusic.data.RunPoint
import dev.kipmusic.data.RunState
import dev.kipmusic.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Süren koşunun anlık hali. */
data class RunNow(
    val id: Long,
    val goal: Goal,
    val meters: Double = 0.0,
    val activeSec: Long = 0,
    val elapsedSec: Long = 0,
    val paused: Boolean = false,
    /** Süren molanın süresi. */
    val breakSec: Long = 0,
    /** `null` ise hız bilinmiyor. */
    val kmh: Double? = null,
    /** Son güvenilir konumdan beri geçen süre. */
    val lostSec: Long = 0,
) {
    val percent: Int? get() = goal.percent(meters, activeSec)
}

/** Koşuyu ölçer ve kaydeder. Süre, saat değişse de doğru kalsın diye [clockMs] sayacından gelir. */
class RunRecorder(
    private val dao: RunDao,
    private val scope: CoroutineScope,
    private val clockMs: () -> Long,
    private val utc: () -> Long,
    private val weightKg: suspend () -> Double,
) {
    /** Geri sayım sürüyor. Servis o sırada açık kalır, ekran kapansa da koşu başlar. */
    val starting = MutableStateFlow(false)

    private class Live(var run: Run, val tracker: RunTracker, val zeroMs: Long) {
        var fixAt = run.elapsedSec
        var savedAt = run.elapsedSec
        var song: Long? = null
    }

    private var live: Live? = null
    private val state = MutableStateFlow<RunNow?>(null)
    val now: StateFlow<RunNow?> = state.asStateFlow()
    private var playing: Song? = null

    /** Kayıtlar verildiği sırayla yazılır. */
    private val writing = Mutex()
    private fun write(block: suspend () -> Unit) {
        scope.launch { writing.withLock { block() } }
    }

    private val Live.sec get() = (clockMs() - zeroMs) / 1000

    suspend fun start(goal: Goal, place: String, weather: String, tempC: Double?, zoneId: String) {
        if (live != null) return
        val fresh = Run(
            startUtc = utc(), zoneId = zoneId, place = place, weather = weather, tempC = tempC, goalType = goal.type, goalValue = goal.value,
        )
        val run = fresh.copy(id = dao.insert(fresh))
        begin(Live(run, RunTracker(), clockMs()))
    }

    private fun begin(next: Live) {
        live = next
        publish()
        playing?.let(::song)
    }

    fun fix(lat: Double, lon: Double, accuracyM: Float) {
        val live = live ?: return
        val sec = live.sec
        if (live.tracker.fix(sec, lat, lon, accuracyM)) {
            live.fixAt = sec
            val speed = (live.tracker.speedKmh(sec) ?: 0.0) / 3.6
            val point = RunPoint(runId = live.run.id, tSec = sec, lat = lat, lon = lon, speedMps = speed.toFloat(), accuracyM = accuracyM)
            write { dao.insert(point) }
        }
        tick()
    }

    fun tick() {
        val live = live ?: return
        live.tracker.tick(live.sec)
        if (live.sec - live.savedAt >= SAVE_EVERY_SEC) save(live)
        publish()
    }

    fun pause() {
        val live = live ?: return
        live.tracker.pause(live.sec)
        save(live)
        publish()
    }

    fun resume() {
        val live = live ?: return
        if (live.tracker.pausedAt == null) return
        live.tracker.resume(live.sec)
        live.fixAt = live.sec
        val last = live.tracker.pauses.last()
        write { dao.insert(Breather(live.run.id, last.startSec, last.durationSec)) }
        save(live)
        publish()
    }

    /** Biten koşunun kimliği. */
    suspend fun finish(): Long? {
        val live = live ?: return null
        resume()
        live.tracker.tick(live.sec)
        this.live = null
        state.value = null
        val run = live.snapshot().copy(state = RunState.Finished, endUtc = utc())
        writing.withLock { dao.update(run.copy(kcal = kcal(run.distanceM, weightKg()))) }
        return run.id
    }

    /** Önceki açılıştan yarım kalan koşu. */
    suspend fun unfinished(): Run? = if (live != null) null else dao.open()

    suspend fun carryOn(run: Run) {
        if (live != null) return
        val pauses = dao.breathers(run.id).map { Pause(it.startSec, it.durationSec) }
        begin(Live(run, RunTracker(run.distanceM, run.activeSec, pauses, run.elapsedSec), clockMs() - run.elapsedSec * 1000))
        save(live!!)
    }

    suspend fun save(run: Run) = dao.update(
        run.copy(state = RunState.Finished, endUtc = run.startUtc + run.elapsedSec, kcal = kcal(run.distanceM, weightKg())),
    )

    /** Çalan şarkı. Duraklatıp sürdürmek yeni kayıt açmaz. */
    fun song(song: Song?) {
        playing = song
        val live = live ?: return
        if (song == null || song.id == live.song) return
        live.song = song.id
        val play = Play(runId = live.run.id, songId = song.id, title = song.title, artist = song.artist, startUtc = utc())
        write { dao.insert(play) }
    }

    private fun Live.snapshot(): Run {
        run = run.copy(
            distanceM = tracker.meters, activeSec = tracker.activeSec, elapsedSec = sec,
            state = if (tracker.pausedAt == null) RunState.Active else RunState.Paused,
        )
        return run
    }

    private fun save(live: Live) {
        live.savedAt = live.sec
        val run = live.snapshot()
        write { if (this.live?.run?.id == run.id) dao.update(run) }
    }

    private fun publish() {
        val live = live ?: return
        val sec = live.sec
        val pausedAt = live.tracker.pausedAt
        state.value = RunNow(
            live.run.id, live.run.goal, live.tracker.meters, live.tracker.activeSec, sec, pausedAt != null,
            if (pausedAt == null) 0 else sec - pausedAt, live.tracker.speedKmh(sec), sec - live.fixAt,
        )
    }

    private companion object {
        const val SAVE_EVERY_SEC = 5
    }
}
