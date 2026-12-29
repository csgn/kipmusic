package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The measures of ic_launcher_on.xml. A change there belongs here too.
private const val GRID = 108f
private const val SCALE = .722f
private val Place = Offset(46.74f, 32.37f)
private const val THICK = 5.27f
// A leg is as thick as the beam at the hip and gets thinner on its way down, so it may swing without a bump.
private const val WIDE = 9f
private const val PARTS = 24
private val Left = Offset(5.8f, 9.1f)
private val Right = Offset(32.9f, 2.5f)
// The heel goes on from the round end of the leg, however the foot turns.
private const val SHOE = "M-2.44 0V7.2Q-2.44 9.2 -.5 9.2H15.7Q18.1 9.2 17.5 6.8C16.1 1.1 12.3 -1.4 8.75 -1.6C5.9 -1.7 3.6 -1.5 2.44 0Z"
private const val SOLE = "M-.6 11H15.7Q17.9 11 17.3 12.8C16.5 16.19 14.5 17.49 12.1 17.49H2.5C-.2 17.49 -1.9 16.19 -2.4 12.8Q-2.7 11 -.6 11Z"

/** The underside of the shoe, for the contact with the road. */
private val Under = listOf(Offset(-2.4f, 12.8f), Offset(-.6f, 16.6f), Offset(2.5f, 17.49f), Offset(12.1f, 17.49f), Offset(15.6f, 16.2f), Offset(17.3f, 12.8f), Offset(17.6f, 8f))
private const val SHOE_SIZE = 1.08f

/** A leg of the note at rest: a stem that ends in a shoe. [upper] and [lower] give the stem its curve. */
private class Leg(val hip: Offset, val upper: Offset, val lower: Offset, val ankle: Offset, val tilt: Float, val lag: Float)

private val Legs = listOf(
    Leg(Left, Offset(3.6f, 23f), Offset(1.95f, 31.53f), Offset(0f, 44.43f), 12f, 0f),
    Leg(Right, Offset(35.6f, 15f), Offset(32.85f, 23.96f), Offset(30.9f, 36.86f), 0f, .5f),
)

/** A leg at one moment. [low] is the height of its lowest point, downwards. */
internal class LegNow(val hip: Offset, val upper: Offset, val lower: Offset, val ankle: Offset, val turn: Float, val low: Float) {
    fun down(by: Float) = Offset(0f, by).let { LegNow(hip + it, upper + it, lower + it, ankle + it, turn, low + by) }
}

/** The height of the road under the icon. */
internal val GROUND = lowest(Legs[0].ankle, Legs[0].tilt)

private fun lowest(ankle: Offset, turn: Float): Float {
    val a = turn * RAD
    return ankle.y + Under.maxOf { (-it.x * sin(a) + it.y * cos(a)) * SHOE_SIZE }
}

private const val RAD = PI.toFloat() / 180

/** A sprint, seen from the side: the moment, the thigh before the body, the bend of the knee, the turn of the foot with the toes up. In degrees. */
private val Sprint = listOf(
    floatArrayOf(0f, 27f, 22f, 4f), floatArrayOf(.11f, 4f, 24f, 0f), floatArrayOf(.23f, -23f, 12f, -34f), floatArrayOf(.33f, -20f, 52f, -58f),
    floatArrayOf(.45f, 8f, 92f, -58f), floatArrayOf(.57f, 42f, 98f, -30f), floatArrayOf(.69f, 58f, 78f, -6f), floatArrayOf(.81f, 50f, 42f, 10f), floatArrayOf(.91f, 38f, 22f, 10f),
)

/** One value of the sprint at a moment from 0 to 1, on a smooth line through the table. */
private fun sprint(at: Float, column: Int): Float {
    val t = at - floor(at)
    val n = Sprint.size
    val i = Sprint.indexOfLast { it[0] <= t }
    fun time(k: Int) = Sprint[k.mod(n)][0] + k.floorDiv(n)
    fun value(k: Int) = Sprint[k.mod(n)][column]
    fun slope(k: Int) = (value(k + 1) - value(k - 1)) / (time(k + 1) - time(k - 1))
    val span = time(i + 1) - time(i)
    val u = (t - time(i)) / span
    val (u2, u3) = u * u to u * u * u
    return (2 * u3 - 3 * u2 + 1) * value(i) + (u3 - 2 * u2 + u) * span * slope(i) + (3 * u2 - 2 * u3) * value(i + 1) + (u3 - u2) * span * slope(i + 1)
}

/** Both legs at a moment of the run, the rear one first. [step] goes from 0 to 1 with every two steps. With an [effort] of 0 they stand like the icon. */
internal fun stride(step: Float, effort: Float): List<LegNow> {
    val middle = (Legs[0].hip + Legs[1].hip) / 2f
    val legs = Legs.map { leg ->
        // While it runs, the beam is flatter and shorter, so both legs move alike and reach the road.
        val hip = leg.hip + (middle - leg.hip).let { Offset(it.x * .42f, it.y * .4f) } * effort
        val bone = (GROUND - hip.y - 17.49f * SHOE_SIZE) / 2 + 1f
        val at = step + leg.lag
        val thigh = sprint(at, 1) * RAD
        val shin = thigh - sprint(at, 2) * RAD
        // Forward is to the left.
        val knee = hip + Offset(-sin(thigh), cos(thigh)) * bone
        val ankle = knee + Offset(-sin(shin), cos(shin)) * bone
        val end = lerp(leg.ankle, ankle, effort)
        val turn = leg.tilt + (sprint(at, 3) - leg.tilt) * effort
        LegNow(hip, lerp(leg.upper, hip + (knee - hip) * 1.08f, effort), lerp(leg.lower, ankle + (knee - ankle) * 1.08f, effort), end, turn, lowest(end, turn))
    }
    // The lowest foot is on the road. Between two steps the runner flies.
    val part = (step * 2).let { it - floor(it) }
    val flight = if (part > CONTACT) sin((part - CONTACT) / (1 - CONTACT) * PI.toFloat()) * FLIGHT * effort else 0f
    val down = GROUND - legs.maxOf { it.low } - flight
    return legs.map { it.down(down) }
}

/** The part of a step with a foot on the road, and how high the runner flies after it. */
private const val CONTACT = .5f
private const val FLIGHT = 3.2f

/** Where the road lies in the picture, as a part of its height. */
internal val ROAD_AT = (Place.y + GROUND * SCALE) / GRID

/** The app icon as a runner. See [stride]. */
@Composable
fun RunningNote(step: () -> Float, effort: () -> Float, modifier: Modifier = Modifier) {
    val (shoe, sole) = remember { listOf(SHOE, SOLE).map { PathParser().parsePathString(it).toPath() } }
    Canvas(modifier) {
        val much = effort()
        val (far, near) = stride(step(), much)
        withTransform({
            scale(size.width / GRID, size.height / GRID, Offset.Zero)
            translate(Place.x, Place.y)
            scale(SCALE, SCALE, Offset.Zero)
        }) {
            // The far leg is darker, and a dark edge round the near one keeps them apart where they cross.
            leg(far, shoe, sole, lerp(Color.White, Color(0xFF8F95A3), much))
            leg(near, shoe, sole, Color.Black, 3.4f)
            drawLine(Color.White, far.hip, near.hip, WIDE, StrokeCap.Round)
            leg(near, shoe, sole, Color.White)
        }
    }
}

private fun DrawScope.leg(leg: LegNow, shoe: Path, sole: Path, color: Color, edge: Float = 0f) {
    var last = leg.hip
    for (i in 1..PARTS) {
        val t = i / PARTS.toFloat()
        val left = 1 - t
        val next = leg.hip * (left * left * left) + leg.upper * (3 * left * left * t) + leg.lower * (3 * left * t * t) + leg.ankle * (t * t * t)
        drawLine(color, last, next, THICK + (WIDE - THICK) * left * left + edge, StrokeCap.Round)
        last = next
    }
    withTransform({
        translate(leg.ankle.x, leg.ankle.y)
        rotate(leg.turn, Offset.Zero)
        scale(-SHOE_SIZE, SHOE_SIZE, Offset.Zero)
    }) {
        for (part in listOf(shoe, sole)) if (edge > 0) drawPath(part, color, style = Stroke(edge)) else drawPath(part, color)
    }
}
