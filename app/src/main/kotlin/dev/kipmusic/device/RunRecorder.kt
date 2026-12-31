package dev.kipmusic.device

import dev.kipmusic.core.Checkpoint
import dev.kipmusic.core.Goal
import dev.kipmusic.core.Pause
import dev.kipmusic.core.RunTracker
import dev.kipmusic.core.Trail
import dev.kipmusic.core.TrailGuide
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

/** The current state of the run in progress. */
data class RunNow(
    val id: Long,
    val goal: Goal,
    val meters: Double = 0.0,
    val activeSec: Long = 0,
    val elapsedSec: Long = 0,
    val paused: Boolean = false,
    /** Length of the current break. */
    val breakSec: Long = 0,
    /** When `null`, the speed is unknown. */
    val kmh: Double? = null,
    /** Time since the last reliable location. */
    val lostSec: Long = 0,
    /** The route this run follows. */
    val trail: Trail? = null,
    val next: Checkpoint? = null,
    /** How far [next] is along the route. */
    val nextMeters: Double = 0.0,
    /** The checkpoint the runner has just come to. */
    val reached: Checkpoint? = null,
    /** Where the runner was seen last, also during a break. */
    val at: Pair<Double, Double>? = null,
    /** The way to the next record, when one was taken. */
    val road: RoadNow? = null,
) {
    val percent: Int? get() = goal.percent(meters, activeSec)
}

/** Measures and records the run. Time comes from the [clockMs] counter so it stays right when the clock changes. */
class RunRecorder(
    private val dao: RunDao,
    private val scope: CoroutineScope,
    private val clockMs: () -> Long,
    private val utc: () -> Long,
    private val walker: RoadWalker? = null,
    private val weightKg: suspend () -> Double,
) {
    /** The countdown is running. The service stays open meanwhile, so the run starts even if the screen turns off. */
    val starting = MutableStateFlow(false)

    private class Live(var run: Run, val tracker: RunTracker, val zeroMs: Long, val trail: Trail?) {
        val guide = trail?.let { TrailGuide(it, run.distanceM) }
        var reachedAt = 0L
        var at: Pair<Double, Double>? = null
        var atSec = 0L
        var fixAt = run.elapsedSec
        var savedAt = run.elapsedSec
        var song: Long? = null

        /** Seconds spent in the places before this one. */
        val stayed = mutableMapOf<String, Long>()
        var place = run.place
        var placeAt = 0L
        fun stay(sec: Long) { stayed.merge(place, sec - placeAt, Long::plus); placeAt = sec }
    }

    private var live: Live? = null
    private val state = MutableStateFlow<RunNow?>(null)
    val now: StateFlow<RunNow?> = state.asStateFlow()
    private var playing: Song? = null

    /** Records are written in the order they were given. */
    private val writing = Mutex()
    private fun write(block: suspend () -> Unit) {
        scope.launch { writing.withLock { block() } }
    }

    private val Live.sec get() = (clockMs() - zeroMs) / 1000

    suspend fun start(goal: Goal, place: String, weather: String, tempC: Double?, zoneId: String, trail: Trail? = null) {
        if (live != null) return
        val fresh = Run(
            startUtc = utc(), zoneId = zoneId, place = place, weather = weather, tempC = tempC, goalType = goal.type, goalValue = goal.value,
        )
        val run = fresh.copy(id = dao.insert(fresh))
        begin(Live(run, RunTracker(), clockMs(), trail))
    }

    private suspend fun begin(next: Live) {
        // What an earlier run still has to write comes first, it may have ended the road.
        writing.withLock { walker?.begin(next.run.id, next.run.distanceM, next.run.activeSec, next.run.elapsedSec) }
        live = next
        publish()
        playing?.let(::song)
    }

    fun fix(lat: Double, lon: Double, accuracyM: Float) {
        val live = live ?: return
        val sec = live.sec
        // About the right place is better than none, and than an old one.
        if (accuracyM <= EXACT_M) { live.at = lat to lon; live.atSec = sec } else if (live.at == null || sec - live.atSec > TOLD_SEC) live.at = lat to lon
        if (live.tracker.fix(sec, lat, lon, accuracyM)) {
            live.fixAt = sec
            live.guide?.run {
                val old = reached
                fix(lat, lon)
                if (reached != old) live.reachedAt = sec
            }
            val speed = (live.tracker.speedKmh(sec) ?: 0.0) / 3.6
            val point = RunPoint(runId = live.run.id, tSec = sec, lat = lat, lon = lon, speedMps = speed.toFloat(), accuracyM = accuracyM)
            write { dao.insert(point) }
        }
        tick()
    }

    /** The runner has come to another [place]. The run is remembered in the one where it was longest. */
    fun place(place: String) {
        val live = live ?: return
        live.stay(live.sec)
        live.place = place
    }

    fun tick() {
        val live = live ?: return
        live.tracker.tick(live.sec)
        walk(live)
        if (live.sec - live.savedAt >= SAVE_EVERY_SEC) save(live)
        publish()
    }

    private fun walk(live: Live) {
        if (walker?.at(live.tracker.meters, live.tracker.activeSec, live.sec) == true) write { walker.finish() }
    }

    /** Another road was taken, or the one under way given up. */
    suspend fun rejoin() {
        val live = live ?: return
        writing.withLock { walker?.join() }
        if (this.live === live) publish()
    }

    fun pause() {
        val live = live ?: return
        live.tracker.pause(live.sec)
        walk(live)
        walker?.pause()
        save(live)
        publish()
    }

    fun resume() {
        val live = live ?: return
        if (live.tracker.pausedAt == null) return
        live.tracker.resume(live.sec)
        walk(live)
        walker?.resume()
        live.fixAt = live.sec
        val last = live.tracker.pauses.last()
        write { dao.insert(Breather(live.run.id, last.startSec, last.durationSec)) }
        save(live)
        publish()
    }

    /** Id of the finished run. */
    suspend fun finish(): Long? {
        val live = live ?: return null
        resume()
        live.tracker.tick(live.sec)
        walk(live)
        this.live = null
        state.value = null
        val run = live.snapshot().copy(state = RunState.Finished, endUtc = utc())
        writing.withLock {
            walker?.end()
            dao.update(run.copy(kcal = kcal(run.distanceM, weightKg())))
        }
        return run.id
    }

    /** A run left unfinished by an earlier launch. */
    suspend fun unfinished(): Run? = if (live != null) null else dao.open()

    suspend fun carryOn(run: Run, trail: Trail? = null) {
        if (live != null) return
        val pauses = dao.breathers(run.id).map { Pause(it.startSec, it.durationSec) }
        begin(Live(run, RunTracker(run.distanceM, run.activeSec, pauses, run.elapsedSec), clockMs() - run.elapsedSec * 1000, trail))
        save(live!!)
    }

    suspend fun save(run: Run) = dao.update(
        run.copy(state = RunState.Finished, endUtc = run.startUtc + run.elapsedSec, kcal = kcal(run.distanceM, weightKg())),
    )

    /** The song playing. Pausing and resuming opens no new record. */
    fun song(song: Song?) {
        playing = song
        val live = live ?: return
        walk(live)
        walker?.song(song)
        if (song == null || song.id == live.song) return
        live.song = song.id
        val play = Play(runId = live.run.id, songId = song.id, title = song.title, artist = song.artist, startUtc = utc())
        write {
            walker?.meet(song)
            dao.insert(play)
        }
    }

    private fun Live.snapshot(): Run {
        stay(sec)
        run = run.copy(
            place = stayed.maxBy { it.value }.key,
            distanceM = tracker.meters, activeSec = tracker.activeSec, elapsedSec = sec,
            state = if (tracker.pausedAt == null) RunState.Active else RunState.Paused,
        )
        return run
    }

    private fun save(live: Live) {
        live.savedAt = live.sec
        val run = live.snapshot()
        write {
            if (this.live?.run?.id != run.id) return@write
            dao.update(run)
            walker?.save()
        }
    }

    private fun publish() {
        val live = live ?: return
        val sec = live.sec
        val pausedAt = live.tracker.pausedAt
        state.value = RunNow(
            live.run.id, live.run.goal, live.tracker.meters, live.tracker.activeSec, sec, pausedAt != null,
            if (pausedAt == null) 0 else sec - pausedAt, live.tracker.speedKmh(sec), sec - live.fixAt,
            live.trail, live.guide?.next, live.guide?.left ?: 0.0, live.guide?.reached?.takeIf { sec - live.reachedAt < TOLD_SEC }, live.at,
            walker?.now,
        )
    }

    private companion object {
        const val SAVE_EVERY_SEC = 5

        /** A reached checkpoint is shown this long. */
        const val TOLD_SEC = 30
    }
}
