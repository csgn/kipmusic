package dev.kipmusic.core

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

// The step formulas come from GP, STR, CAD and legAt in the design.

/** A soft change between 0 and 1, speed and acceleration are zero at the ends. */
public fun smooth(x: Double): Double {
    val u = x.coerceIn(0.0, 1.0)
    return u * u * u * (10 - 15 * u + 6 * u * u)
}

public fun ramp(x: Double, from: Double, to: Double): Double = ((x - from) / (to - from)).coerceIn(0.0, 1.0)

private fun table(x: Double, points: Array<DoubleArray>): Double {
    for (i in 1 until points.size) {
        val (x1, y1) = points[i]
        val (x0, y0) = points[i - 1]
        if (x <= x1) return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    }
    return points.last()[1]
}

private fun at(vararg v: Double) = doubleArrayOf(*v)

private val StrideLength = arrayOf(
    at(0.0, 0.0), at(3.0, 78.0), at(4.8, 108.0), at(6.0, 124.0), at(7.5, 146.0), at(10.0, 182.0), at(14.0, 226.0), at(18.0, 262.0),
)
private val Cadence = arrayOf(
    at(0.0, 70.0), at(3.0, 95.0), at(6.0, 122.0), at(7.5, 156.0), at(10.0, 167.0), at(14.0, 180.0), at(18.0, 200.0),
)

// Share of ground contact, reach, hip height, its swing, its phase, foot lift, its tilt, strike angle, push-off angle, late lift.
private val Walk = at(.57, .43, 82.8, 1.5, .29, 1.0, .5, -17.0, 32.0, 2.0)
private val Run = at(.21, .33, 78.7, -3.0, .15, 26.0, .37, -3.0, 18.0, 10.0)
private val Sprint = at(.18, .25, 76.5, -4.0, .13, 25.0, .34, -2.0, 16.0, 17.0)

/** Leg angles in degrees. */
public data class Leg(val thigh: Double, val knee: Double, val ankle: Double)

/** The pose at a speed. The standing foot stays fixed on the ground, the hip follows one smooth curve. */
public class Stride(kmh: Double) {
    private val still = 1 - smooth(ramp(kmh, 0.0, 3.0))
    private val running = smooth(ramp(kmh, 5.0, 8.8))
    private val sprinting = smooth(ramp(kmh, 12.0, 17.0))
    private val moving = 1 - still
    private val length = table(kmh, StrideLength)
    private val g = DoubleArray(10) {
        Walk[it] * (1 - running) + Run[it] * running * (1 - sprinting) + Sprint[it] * sprinting
    }.also {
        it[3] *= moving
        it[2] += (86.3 - it[2]) * still
    }

    /** A mix of the values given for standing, walking, running and sprinting. */
    public fun blend(stand: Double, walk: Double, run: Double, sprint: Double): Double =
        stand * still + walk * (1 - running) * (1 - still) + run * running * (1 - sprinting) + sprint * sprinting

    public fun hip(phase: Double): Double = g[2] + g[3] * cos(4 * PI * (phase - g[4]))

    public fun leg(at: Double): Leg {
        val p = at - floor(at)
        val b = g[0]
        if (p <= b) return angles(p).let { Leg(it[0], it[1], it[2]) }
        val span = 1 - b
        val u = (p - b) / span
        val h = .004
        val o = DoubleArray(3) { i ->
            val a0 = contact(b)[i]
            val a1 = contact(b - h)[i]
            val a2 = contact(b - 2 * h)[i]
            val z0 = contact(0.0)[i]
            val z1 = contact(h)[i]
            val z2 = contact(2 * h)[i]
            quintic(a0, (1.5 * a0 - 2 * a1 + .5 * a2) / h * span, z0, (-1.5 * z0 + 2 * z1 - .5 * z2) / h * span, u)
        }
        val e = g[6]
        val k = 3 / e - 3
        val lift = u.pow(3) * (1 - u).pow(k) / (e.pow(3) * (1 - e).pow(k))
        val (thigh, knee) = reach(o[0], o[1] - moving * (g[5] * lift + g[9] * (u / .7).pow(7) * ((1 - u) / .3).pow(3)))
        return Leg(thigh, knee, o[2])
    }

    private fun stance(p: Double): DoubleArray {
        val total = g[0] * length
        val q = p / g[0]
        val x = total * g[1] - total * q
        val pitch = moving * (g[7] * (1 - smooth(q / .3)) + g[8] * smooth((q - .45) / 1.1) * 2)
        val pivot = if (pitch < 0) -7 else 12
        val c = cos(pitch * RAD)
        val n = sin(pitch * RAD)
        return at(x + pivot - (pivot * c - 9 * n), hip(p) - (pivot * n + 9 * c), pitch)
    }

    private fun angles(p: Double): DoubleArray {
        val (x, y, pitch) = stance(p)
        val (thigh, knee) = reach(x, y)
        return at(thigh, knee, pitch - thigh - knee)
    }

    private fun contact(p: Double): DoubleArray {
        val (x, y, pitch) = stance(p)
        val (thigh, knee) = reach(x, y)
        return at(x, y, pitch - thigh - knee)
    }

    /** Thigh and knee angle when the ankle is at (x, y). */
    private fun reach(x: Double, y: Double): DoubleArray {
        var d = hypot(x, y)
        if (d > MAX_REACH) d = MAX_REACH + 2.3 * (1 - exp(-(d - MAX_REACH) / 2.3))
        val knee = acos(((d * d - 3044) / 3040).coerceIn(-1.0, 1.0))
        val thigh = atan2(-x, y) - atan2(38 * sin(knee), 40 + 38 * cos(knee))
        return at(thigh / RAD, knee / RAD)
    }

    private fun quintic(a: Double, va: Double, b: Double, vb: Double, u: Double): Double {
        val u3 = u * u * u
        val u4 = u3 * u
        val u5 = u4 * u
        return a * (1 - 10 * u3 + 15 * u4 - 6 * u5) + va * (u - 6 * u3 + 8 * u4 - 3 * u5) +
            b * (10 * u3 - 15 * u4 + 6 * u5) + vb * (-4 * u3 + 7 * u4 - 3 * u5)
    }

    private companion object {
        const val RAD = PI / 180
        const val MAX_REACH = 75.5
    }
}

/** Size of the runner in the side camera. The ground flows by as much, so it belongs to both. */
public const val RUNNER_SIZE: Double = .67

/** The shared clock of the character and the ground. The ground flows exactly one stride, so the foot does not slide. */
public class Motion {
    public var kmh: Double = 0.0
        private set
    private var target = 0.0

    /** Phase of the step, 0-1. */
    public var phase: Double = .9
        private set

    /** Distance covered in scene units. */
    public var distance: Double = START
        private set
    public var time: Double = 0.0
        private set

    public fun step(dt: Double, speed: Double) {
        val k = 1 - exp(-dt * 1.7)
        target += (speed - target) * k
        kmh += (target - kmh) * k
        if (kotlin.math.abs(speed - kmh) < .02 && kotlin.math.abs(speed - target) < .02) snapSpeed(speed)
        val cycles = dt * table(kmh, Cadence) / 120
        phase = (phase + cycles) % 1
        distance += table(kmh, StrideLength) * RUNNER_SIZE * cycles
        time += dt
    }

    /** The pose without a transition, when animation is off. */
    public fun snap(speed: Double) {
        snapSpeed(speed)
        phase = .9
    }

    private fun snapSpeed(speed: Double) {
        kmh = speed
        target = speed
    }

    /** The ground flowing in one second. */
    public val groundPerSec: Double get() = table(kmh, StrideLength) * RUNNER_SIZE * table(kmh, Cadence) / 120

    public companion object {
        /** The distance at the first picture. */
        public const val START: Double = 140.0
    }
}
