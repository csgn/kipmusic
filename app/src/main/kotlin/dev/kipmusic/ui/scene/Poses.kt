package dev.kipmusic.ui.scene

import android.graphics.Matrix
import android.graphics.RectF
import dev.kipmusic.core.Look
import dev.kipmusic.core.Motion
import dev.kipmusic.core.Stride
import dev.kipmusic.core.Weather
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The design's fixed random number, the same result in every frame. */
fun noise(n: Double): Double {
    val x = sin(n * 127.1) * 43758.5
    return x - floor(x)
}

const val LOOP = 780.0

/** Shift of the layers. A far layer flows slowly, a near one fast. */
class Scroll(private val distance: Double, private val time: Double) {
    fun at(factor: Double, drift: Double = 0.0): Double = -((distance * factor + time * drift) % LOOP)
    val surf: Double get() = 3.5 + 3.5 * sin(time * 1.2)
}

/** The road lies farther from the runner than the path, so it passes more slowly. */
const val ROAD_FLOW = .5

/**
 * A lane of the road beside the runner. Cars come one after another, every camera shows the same ones.
 * [z] and [width] are the place of a car on the road, [speed] is seen from the runner.
 */
enum class Lane(val sprite: String, val z: Double, val width: Double, private val speed: Double) {
    /** Goes the way of the runner and overtakes. */
    Near("car", 150.0, 100.0, 200.0),

    /** Comes towards the runner. */
    Far("van", 275.0, 100.0, -380.0);

    val ahead get() = speed > 0

    /** Height of the wheels in the flat side drawing. */
    val sideY get() = 169 + 330 * 134 / (z + 330)

    /** The car nearest to the runner. The others follow every [GAP]. */
    fun at(time: Double): Double = (time * speed + 900).mod(GAP) - 700

    companion object {
        const val GAP = 2600.0

        /** Size of the car drawings on the road. */
        const val SIZE = 1.8
    }
}

/** The runner and the flowing ground in the side camera. */
fun sidePose(m: Motion, weather: Weather, cars: Boolean, alpha: Float = 1f): Pose = Pose().apply {
    val stride = Stride(m.kmh)
    val p = m.phase
    val t = m.time
    fun turn(name: String, degrees: Double) {
        rotate(name, degrees)
        rotate("s$name", degrees)
    }
    for ((end, offset) in listOf("" to 0.0, "D" to .5)) {
        val leg = stride.leg(p + offset)
        turn("th$end", leg.thigh)
        turn("kn$end", leg.knee)
        turn("an$end", leg.ankle)
        val swing = cos(2 * PI * (p + offset))
        val idle = sin(t * 1.8) * 1.5
        turn("ar$end", stride.blend(5 + idle, 3 + 23 * swing, 5 + 40 * swing, 4 + 54 * swing))
        turn("el$end", stride.blend(-14.0, -24 + 8 * swing, -91 + 13 * swing, -96 + 16 * swing))
    }
    val bob = 86 - stride.hip(p)
    move("bob", 0.0, bob)
    move("sbob", 0.0, bob)
    val lean = stride.blend(1.0, 3.0, 9.0, 15.0)
    turn("lean", lean)
    turn("lean2", lean)
    rotate("tail", stride.blend(-8.0, -2.0, 10.0, 22.0) + sin(4 * PI * p) * stride.blend(0.0, 4.0, 12.0, 14.0))

    val s = Scroll(m.distance, t)
    move("l0", s.at(.015, 5.0), 0.0)
    for ((name, factor) in listOf(
        "l1" to .02, "l3" to .32, "l4" to .32, "l5" to 1.0, "l6" to 1.4,
        "o1" to .02, "o2" to .3, "o7" to if (cars) ROAD_FLOW else .76, "o8" to .87, "o5" to 1.0, "o9" to 1.0, "o6" to 1.4,
    )) move(name, s.at(factor), 0.0)
    move("l2", s.at(.09, 8.0), 0.0)
    move("eb", 0.0, s.surf)
    fall(t, 440)
    if (cars) {
        for ((name, lane) in listOf("c1" to Lane.Near, "c2" to Lane.Far)) move(name, 195 + lane.at(t) * 330 / (lane.z + 330), lane.sideY)
    }
    if (weather == Weather.Rain || weather == Weather.Storm) for (i in 0 until 9) {
        val u = t * 1.15 + i / 9.0
        val n = floor(u)
        val f = u - n
        val y = if (i % 3 == 2) 360 + noise(n * 3 + i) * 220 else 290 + noise(n * 3 + i) * 42
        val x = noise(n * 7 + i * 5) * 470 - f * m.groundPerSec / 1.15
        val rx = 2 + f * 15
        val ry = .6 + f * 3.6
        ovals["q$i"] = RectF((x - rx).toFloat(), (y - ry).toFloat(), (x + rx).toFloat(), (y + ry).toFloat())
        alphas["q$i"] = (.8 * (1 - f)).toFloat()
    }
    alphas["bolt"] = if (weather == Weather.Storm) max(0.0, 1 - ((t + 4) % 6) * 2.2).toFloat() else 0f
    if (alpha < 1f) {
        alphas["bg"] = alpha
        alphas["bg2"] = alpha
    }
}

/** Rain and snow repeat every [height] units. */
private fun Pose.fall(t: Double, height: Int) {
    move("rain", 0.0, (t * 720) % height)
    move("snow", sin(t * .8) * 8, (t * 52) % height)
}

/** Rain and snow in the views that look ahead. The drawing covers the whole height once. */
fun fallPose(t: Double): Pose = Pose().apply { fall(t, 1100) }

/** Front camera. The character poses when standing and runs towards the camera when running. */
fun selfiePose(m: Motion): Pose = Pose().apply {
    val w = min(1.0, m.kmh / 3.5)
    val high = .35 + .65 * ((m.kmh - 4) / 6).coerceIn(0.0, 1.0)
    fun mixed(a: Double, b: Double) = a + (b - a) * w

    class Limb(val points: FloatArray, val foot: Matrix)

    fun leg(i: Int, hx: Double, hy: Double, knx: Double, kny: Double, ax: Double, ay: Double, tilt: Double, curved: Boolean): Limb {
        val p = (m.phase + i * .5) % 1
        val z = if (i == 1) 1.0 else -1.0
        val y: Double
        val kx: Double
        val ky: Double
        val scale: Double
        if (p < .42) {
            val q = p / .42
            y = 82 - 15 * q
            kx = z * (10 + 1.5 * q)
            ky = 41 - 4 * q
            scale = 1.06 - .14 * q
        } else {
            val q = (p - .42) / .58
            val b = sin(PI * q)
            y = 67 + 15 * q * q * (3 - 2 * q) - high * 30 * b
            kx = z * (11.5 - 1.5 * q + 3 * b * high)
            ky = 37 + 4 * q - high * 6 * b
            scale = .92 + .14 * q - high * .34 * b
        }
        val x1 = mixed(ax, z * 7.5 + 1)
        val y1 = mixed(ay, y)
        val kX = mixed(knx, kx + 1)
        val kY = mixed(kny, ky)
        val points = FloatArray(50)
        for (j in 0 until 25) {
            val (px, py) = when {
                curved -> (j / 24.0).let { t ->
                    val a = (1 - t) * (1 - t)
                    val b = 2 * t * (1 - t)
                    a * hx + b * kX + t * t * x1 to a * hy + b * kY + t * t * y1
                }
                j < 12 -> (j / 12.0).let { t -> hx + (kX - hx) * t to hy + (kY - hy) * t }
                else -> ((j - 12) / 12.0).let { t -> kX + (x1 - kX) * t to kY + (y1 - kY) * t }
            }
            points[j * 2] = px.toFloat()
            points[j * 2 + 1] = py.toFloat()
        }
        val foot = Matrix().apply {
            setTranslate(x1.toFloat(), y1.toFloat())
            preRotate(mixed(tilt, z * -5).toFloat())
            preScale(mixed(1.0, .94 + .06 * scale).toFloat(), mixed(1.0, scale).toFloat())
        }
        return Limb(points, foot)
    }

    val left = leg(0, -6.0, 2.0, -22.0, 36.0, -20.0, 72.0, 20.0, true)
    val right = leg(1, 8.0, 2.0, 9.0, 42.0, 9.0, 77.0, -5.0, false)
    legs = arrayOf(left.points, right.points)
    feet = arrayOf(left.foot, right.foot)
    val by = -w * (1.2 + 1.8 * high) * cos(4 * PI * (m.phase - .1))
    val sway = w * (1 + high) * sin(2 * PI * m.phase)
    moves["sr-b"] = Matrix().apply {
        setTranslate((sway * .5).toFloat(), by.toFloat())
        preRotate((sway * .7).toFloat())
    }
    moves["sr-a"] = Matrix().apply { setRotate((sway * 4).toFloat(), -14f, -50f) }
    move("sr-h", sway * 1.1, by * 2.1)
    move("sr-r", 0.0, by * 1.1)
    move("br", 0.0, -.6 + .6 * cos(m.time * 1.75))
    val blink = (m.time % 4.2) / 4.2
    val open = if (blink > .95) kotlin.math.abs(blink - .975) / .025 * .9 + .1 else 1.0
    moves["blink"] = Matrix().apply { setScale(1f, open.toFloat(), 0f, -78f) }
}
