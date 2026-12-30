package dev.kipmusic.core

import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The parts of the sound that are turned up and down, from the deepest to the highest. */
public enum class Band(public val hz: Int) { Bass(110), Low(280), Mid(1_000), High(3_500), Treble(8_000) }

/** The most a band is turned up or down, in dB. */
public const val MAX_GAIN: Int = 10

/** Every band as it was recorded. */
public val Flat: List<Int> = List(Band.entries.size) { 0 }

/**
 * Turns the bands of 16 bit sound up and down by [gains], one value in dB for each [Band].
 * New values are reached in small steps, so nothing clicks. What gets too loud is turned down for a moment instead of being cut off.
 */
public class Equalizer(private val rate: Int, private val channels: Int, gains: List<Int>) {
    /** May be set from any thread. */
    @Volatile
    public var gains: List<Int> = gains

    private val now = DoubleArray(Band.entries.size) { gains[it].toDouble() }
    private val filters = List(now.size) { Filter(channels) }
    private var quieter = 1.0
    private var limit = 1.0
    private val release = 1 / (RELEASE_SEC * rate)
    private val frame = DoubleArray(channels)
    private var untilStep = 0

    init { tune() }

    /** Reads all of [from] and writes as much to [to]. */
    public fun process(from: ShortBuffer, to: ShortBuffer) {
        while (from.remaining() >= channels) {
            if (untilStep-- == 0) {
                untilStep = STEP_FRAMES - 1
                step()
            }
            if (now.all { it == 0.0 }) {
                repeat(channels) { to.put(from.get()) }
                continue
            }
            var peak = 0.0
            for (c in 0 until channels) {
                var x = from.get() * quieter
                for (filter in filters) x = filter.next(x, c)
                frame[c] = x
                peak = max(peak, abs(x))
            }
            limit = min(limit + (1 - limit) * release, if (peak > LOUDEST) LOUDEST / peak else 1.0)
            for (x in frame) to.put((x * limit).toInt().toShort())
        }
    }

    private fun step() {
        val goal = gains
        var moved = false
        for (i in now.indices) if (now[i] != goal[i].toDouble()) {
            now[i] += (goal[i] - now[i]).coerceIn(-STEP_DB, STEP_DB)
            moved = true
        }
        if (moved) tune()
    }

    private fun tune() {
        // Half of what is raised is taken from everything, so there is room for it.
        quieter = 10.0.pow(-now.max().coerceAtLeast(0.0) / 2 / 20)
        Band.entries.forEachIndexed { i, band -> filters[i].tune(band, now[i], rate) }
        if (now.all { it == 0.0 }) {
            filters.forEach(Filter::clear)
            limit = 1.0
        }
    }

    private companion object {
        const val STEP_FRAMES = 64
        const val STEP_DB = .25
        const val LOUDEST = 32_000.0
        const val RELEASE_SEC = .2
    }
}

/** A filter of the second order after the "Audio EQ Cookbook" of Robert Bristow-Johnson. */
private class Filter(channels: Int) {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private val z1 = DoubleArray(channels)
    private val z2 = DoubleArray(channels)

    fun next(x: Double, c: Int): Double {
        val y = b0 * x + z1[c]
        z1[c] = b1 * x - a1 * y + z2[c]
        z2[c] = b2 * x - a2 * y
        return y
    }

    fun clear() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    fun tune(band: Band, db: Double, rate: Int) {
        val a = 10.0.pow(db / 40)
        // A poor recording ends below the highest band.
        val w = 2 * PI * min(band.hz.toDouble(), rate * .4) / rate
        val cos = cos(w)
        if (band != Band.Bass && band != Band.Treble) {
            val wide = sin(w) / (2 * WIDTH)
            set(1 + wide * a, -2 * cos, 1 - wide * a, 1 + wide / a, -2 * cos, 1 - wide / a)
            return
        }
        // The lowest and the highest band move everything beyond them.
        val s = if (band == Band.Bass) 1 else -1
        val slope = 2 * sqrt(a) * sin(w) / sqrt(2.0)
        set(
            a * (a + 1 - s * (a - 1) * cos + slope), s * 2 * a * (a - 1 - s * (a + 1) * cos), a * (a + 1 - s * (a - 1) * cos - slope),
            a + 1 + s * (a - 1) * cos + slope, -s * 2 * (a - 1 + s * (a + 1) * cos), a + 1 + s * (a - 1) * cos - slope,
        )
    }

    private fun set(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
        this.b0 = b0 / a0
        this.b1 = b1 / a0
        this.b2 = b2 / a0
        this.a1 = a1 / a0
        this.a2 = a2 / a0
    }

    private companion object {
        const val WIDTH = .9
    }
}
