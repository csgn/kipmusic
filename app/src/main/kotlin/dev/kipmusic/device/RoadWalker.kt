package dev.kipmusic.device

import dev.kipmusic.core.Heard
import dev.kipmusic.core.Pace
import dev.kipmusic.core.Road
import dev.kipmusic.core.TaskKind
import dev.kipmusic.data.RoadRepository
import dev.kipmusic.data.RunDao
import dev.kipmusic.data.SOURCE_PODCAST
import dev.kipmusic.data.Song
import kotlinx.coroutines.flow.first

/** The road during a run. */
data class RoadNow(
    val road: Road,
    /** The task that has just been done. */
    val told: TaskKind? = null,
    /** The first song is over, a warm-up has to wait for the next run. */
    val late: Boolean = false,
)

/** Follows a run along the road that was taken. The [RunRecorder] tells it the distance, the songs and the breaks. */
class RoadWalker(private val roads: RoadRepository, private val runs: RunDao) {
    private class On(val id: Long, var road: Road, /** Metres of this run on the road. */ var meters: Double)

    /** The song that plays, and where the run was when it began. */
    private class Listening(val song: Song, val first: Boolean, val fromMeters: Double, val fromSec: Long, var fresh: Boolean = false) {
        var sec = 0L
        var paused = false
    }

    private var run = 0L
    private var on: On? = null
    private var pace: Pace? = null
    private var meters = 0.0
    private var activeSec = 0L
    private var sec = 0L
    private var songs = 0
    private var listening: Listening? = null
    private var playing = false
    private var paused = false
    private var told: TaskKind? = null
    private var toldAt = 0L

    val now: RoadNow?
        get() = on?.let { RoadNow(it.road, told.takeIf { sec - toldAt < TOLD_SEC }, songs > 1 || songs == 1 && listening?.first != true) }

    suspend fun begin(run: Long, meters: Double, activeSec: Long, sec: Long) {
        this.run = run
        this.meters = meters
        this.activeSec = activeSec
        this.sec = sec
        songs = runs.playCount(run)
        listening = null
        paused = false
        told = null
        pace = roads.pace()
        join()
    }

    /** Looks which road is taken now. It may have changed during the run. */
    suspend fun join() {
        val taken = roads.all.first().taken
        val now = on
        if (now != null && (now.id == taken?.id || taken == null && now.road.finished)) return
        on = taken?.let { On(it.id, it.road, roads.ranOn(it.id, run)) }
    }

    /** `true` when the road has just come to its end. */
    fun at(meters: Double, activeSec: Long, sec: Long): Boolean {
        val more = (meters - this.meters).coerceAtLeast(0.0)
        val passed = (sec - this.sec).coerceAtLeast(0)
        this.meters = meters
        this.activeSec = activeSec
        this.sec = sec
        if (playing) listening?.let { it.sec += passed }
        val on = on
        val before = on?.road
        if (on != null && !on.road.finished) {
            on.road = on.road.run(more)
            on.meters += on.road.meters - before!!.meters
        }
        heard()
        return before?.finished == false && on.road.finished
    }

    private fun heard() {
        val now = listening ?: return
        val whole = if (now.song.durationSec > 0) now.song.durationSec else UNKNOWN_SEC
        if (now.sec < whole - END_SEC) return
        // It may play once more.
        listening = Listening(now.song, false, meters, activeSec).also { it.sec = now.sec - whole; it.paused = paused }
        val on = on ?: return
        val before = on.road
        on.road = before.heard(Heard(now.first, now.fresh, now.song.favorite, meters - now.fromMeters, activeSec - now.fromSec, now.paused), pace)
        if (on.road.done > before.done) {
            told = before.active?.kind
            toldAt = sec
        }
    }

    fun pause() {
        paused = true
        listening?.paused = true
        on?.let { it.road = it.road.pause() }
    }

    fun resume() { paused = false }

    /** Pausing and resuming the music goes on with the same song. */
    fun song(song: Song?) {
        playing = song != null && song.source != SOURCE_PODCAST
        if (song == null || !playing || song.id == listening?.song?.id) return
        listening = Listening(song, songs == 0, meters, activeSec).also { it.paused = paused }
        songs++
    }

    /** Asked before the song is written down as played in this run. */
    suspend fun meet(song: Song) {
        val fresh = !runs.knows(song.id, run)
        listening?.let { if (it.song.id == song.id && it.sec <= END_SEC) it.fresh = fresh }
    }

    suspend fun save() { on?.let { roads.save(it.id, run, it.road, it.meters) } }

    suspend fun finish() { on?.let { save(); roads.finish(it.id, it.road) } }

    suspend fun end() {
        save()
        on = null
        listening = null
    }

    private companion object {
        /** A song counts as whole this long before its end, files are often a little shorter than they say. */
        const val END_SEC = 5

        /** The length of a song that does not tell its own. */
        const val UNKNOWN_SEC = 180L

        /** A task that was done is shown this long. */
        const val TOLD_SEC = 12
    }
}
