package dev.kipmusic.ui.scene

import android.graphics.Matrix
import android.graphics.RectF
import dev.kipmusic.core.Motion
import dev.kipmusic.core.Weather
import kotlin.math.floor
import kotlin.math.max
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

/** The flowing ground, the cars and the weather in the side camera. */
fun sidePose(m: Motion, weather: Weather, cars: Boolean): Pose = Pose().apply {
    val t = m.time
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
}

/** Rain and snow repeat every [height] units. */
private fun Pose.fall(t: Double, height: Int) {
    move("rain", 0.0, (t * 720) % height)
    move("snow", sin(t * .8) * 8, (t * 52) % height)
}

/** Rain and snow in the views that look ahead. The drawing covers the whole height once. */
fun fallPose(t: Double): Pose = Pose().apply { fall(t, 1100) }
