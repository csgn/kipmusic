package dev.kipmusic.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

public enum class Gait { Stand, Walk, Run, Sprint }

public fun gaitOf(kmh: Double): Gait = when {
    kmh < 1.0 -> Gait.Stand
    kmh < 6.5 -> Gait.Walk
    kmh <= 14.0 -> Gait.Run
    else -> Gait.Sprint
}

public enum class DistanceUnit(public val meters: Double) { Km(1000.0), Mile(1609.344) }

/** Time for one unit of distance, `5:42`. Meaningless below 10 metres. */
public fun paceText(meters: Double, seconds: Long, unit: DistanceUnit): String =
    if (meters < 10 || seconds <= 0) "--:--" else timeText((seconds / (meters / unit.meters)).roundToLong())

public fun kcal(meters: Double, kg: Double): Int = (meters / 1000 * kg * 1.036).roundToInt()

public enum class GoalType { Distance, Time, Free }

/** [value] is metres for distance and seconds for time. */
public data class Goal(val type: GoalType, val value: Double?) {
    public fun percent(meters: Double, seconds: Long): Int? {
        val goal = value?.takeIf { it > 0 } ?: return null
        val done = when (type) {
            GoalType.Distance -> meters
            GoalType.Time -> seconds.toDouble()
            GoalType.Free -> return null
        }
        return floor(done / goal * 100).toInt().coerceIn(0, 100)
    }
}

/** [startSec] is the time since the start of the run, breaks included. */
public data class Pause(val startSec: Long, val durationSec: Long)

/**
 * The measure of a run. Time is seconds since the start and comes from a steadily rising counter.
 * A poor or jumping location is dropped. Distance is added after moving at least [MIN_STEP_M], so jitter while standing does not count.
 */
public class RunTracker(
    meters: Double = 0.0,
    activeSec: Long = 0,
    pauses: List<Pause> = emptyList(),
    at: Long = 0,
) {
    private class Fix(val sec: Long, val lat: Double, val lon: Double)

    public var meters: Double = meters
        private set
    public var activeSec: Long = activeSec
        private set
    private val done = pauses.toMutableList()
    public val pauses: List<Pause> get() = done.toList()
    public var pausedAt: Long? = null
        private set
    private var clock = at
    private var anchor: Fix? = null
    private var rejected: Fix? = null
    private var rejectedCount = 0
    private val recent = ArrayDeque<Fix>()

    public fun tick(sec: Long) {
        if (pausedAt == null && sec > clock) activeSec += sec - clock
        clock = maxOf(clock, sec)
    }

    /** `true` if the location was accepted. */
    public fun fix(sec: Long, lat: Double, lon: Double, accuracyM: Float): Boolean {
        tick(sec)
        if (pausedAt != null || accuracyM > MAX_ACCURACY_M) return false
        val now = Fix(sec, lat, lon)
        val from = anchor
        if (from == null) {
            anchor = now
            remember(now)
            return true
        }
        val step = distance(from, now)
        if (tooFast(from, now, step)) {
            // When the locations in a row agree with each other, the old one was wrong.
            val last = rejected
            rejectedCount = if (last != null && !tooFast(last, now, distance(last, now))) rejectedCount + 1 else 1
            rejected = now
            if (rejectedCount >= JUMP_CONFIRM) restartFrom(now)
            return false
        }
        rejected = null
        rejectedCount = 0
        remember(now)
        if (step >= MIN_STEP_M) {
            if (step / (sec - from.sec).coerceAtLeast(1) * 3.6 >= 1.0) meters += step
            anchor = now
        }
        return true
    }

    public fun pause(sec: Long) {
        if (pausedAt != null) return
        tick(sec)
        pausedAt = clock
        forgetPlace()
    }

    public fun resume(sec: Long) {
        val from = pausedAt ?: return
        tick(sec)
        pausedAt = null
        done += Pause(from, clock - from)
        forgetPlace()
    }

    /** Speed over the last seconds. Unknown without a new location. */
    public fun speedKmh(sec: Long): Double? {
        val last = recent.lastOrNull() ?: return null
        if (pausedAt != null || sec - last.sec > STALE_SEC) return null
        val first = recent.firstOrNull { last.sec - it.sec <= SPEED_WINDOW_SEC } ?: return null
        val time = last.sec - first.sec
        return if (time < 2) null else distance(first, last) / time * 3.6
    }

    private fun remember(fix: Fix) {
        recent += fix
        while (recent.size > 1 && fix.sec - recent.first().sec > SPEED_WINDOW_SEC) recent.removeFirst()
    }

    private fun restartFrom(fix: Fix) {
        forgetPlace()
        anchor = fix
        remember(fix)
    }

    private fun forgetPlace() {
        anchor = null
        rejected = null
        rejectedCount = 0
        recent.clear()
    }

    private fun tooFast(a: Fix, b: Fix, meters: Double) =
        meters > MIN_STEP_M && meters / (b.sec - a.sec).coerceAtLeast(1) * 3.6 > MAX_KMH

    private fun distance(a: Fix, b: Fix): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_M * asin(sqrt(h))
    }

    private companion object {
        const val EARTH_M = 6_371_000.0
        const val MAX_ACCURACY_M = 30f
        const val MAX_KMH = 30.0
        const val MIN_STEP_M = 4.0
        const val JUMP_CONFIRM = 5
        const val SPEED_WINDOW_SEC = 8
        const val STALE_SEC = 10
    }
}
