package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import dev.kipmusic.data.IconLook
import dev.kipmusic.data.IconShoe
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// The app icons are drawn the same way by design/source/app_icons.py. A change here belongs there too.
private const val GRID = 108f
private const val SCALE = .78f
private val Place = Offset(46.16f, 30.64f)
private const val THICK = 5.27f
// A leg is as thick as the beam at the hip and gets thinner on its way down, so it may swing without a bump.
private const val WIDE = 9f
private const val PARTS = 24
private val Left = Offset(5.8f, 9.1f)
private val Right = Offset(32.9f, 2.5f)
// The shoe, seen from the ankle with the toes to the right. Its mouth is a ring: the back of it is behind the sock, the front before it.
private const val SHOE = "M-3.6 -.9C-3.55 2.4 -2.6 4 -2.6 7.2Q-2.6 9.2 -.6 9.2H15.7Q18.1 9.2 17.5 6.8C16.1 1.1 12.3 -1.4 8.75 -1.6Q6.5 -1.75 4.6 -.9A4.1 1.75 0 0 1 -3.6 -.9Z"
private const val SHOE_SHADE = "M-3.3 1.4C-2.95 3.2 -2.6 4.8 -2.6 7.2Q-2.6 9.2 -.6 9.2H15.7Q18.1 9.2 17.5 6.8L17.2 5.8Q16.4 6.9 14 6.9H3Q-.4 6.6 -1.1 1.9Z"
private const val SOLE = "M-.6 11H15.7Q17.9 11 17.3 12.8C16.5 16.19 14.5 17.49 12.1 17.49H2.5C-.2 17.49 -1.9 16.19 -2.4 12.8Q-2.7 11 -.6 11Z"
private const val SOLE_SHADE = "M-1.95 14.4C-1.1 16.7 .4 17.49 2.5 17.49H12.1C14.1 17.49 15.8 16.6 16.75 14.4Q15 15.3 12 15.3H2.5Q-.4 15.3 -1.95 14.4Z"
private const val LACES = "M7.6 .7L6.5 3.7M11 1.2L9.6 4.2M14 3.2L12.4 5.9"
private const val MOUTH = "M4.6 -.9A4.1 1.75 0 0 1 -3.6 -.9A4.1 1.75 0 0 1 4.6 -.9Z"
private const val RIM = "M-3.6 -.9A4.1 1.75 0 0 0 4.6 -.9"
/** Where on the way down the leg the sock begins and its stripe lies. */
private const val SOCK = .72f
private const val STRIPE = .815f
/** Where the colour of the legs begins and ends. */
private const val PALE = -4f
private const val FULL = 50f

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

/** The colours of the note. */
private class Paints(shoe: IconShoe) {
    val main = rgb(shoe.main)
    val deep = rgb(shoe.deep)
    val shade = rgb(shoe.shade)
    val leg = rgb(shoe.leg)
    val lace = rgb(shoe.lace)
    val stripe = rgb(shoe.stripe)
    val rim = lerp(main, Color.White, .42f)
}

private class Shapes {
    private fun path(text: String) = PathParser().parsePathString(text).toPath()
    val shoe = path(SHOE)
    val shoeShade = path(SHOE_SHADE)
    val sole = path(SOLE)
    val soleShade = path(SOLE_SHADE)
    val laces = path(LACES)
    val mouth = path(MOUTH)
    val rim = path(RIM)
}

/** The app icon as a runner, in the colours of [look]. See [stride]. */
@Composable
fun RunningNote(step: () -> Float, effort: () -> Float, modifier: Modifier = Modifier, look: IconLook = IconLook()) {
    val shapes = remember { Shapes() }
    val paints = remember(look.shoe) { Paints(look.shoe) }
    Canvas(modifier) { note(stride(step(), effort()), effort(), shapes, paints) }
}

/** The app icon as the phone shows it, before it is cut to the shape of its icons. */
@Composable
fun NoteIcon(look: IconLook, modifier: Modifier = Modifier) {
    val shapes = remember { Shapes() }
    val paints = remember(look.shoe) { Paints(look.shoe) }
    val legs = remember { stride(0f, 0f) }
    Canvas(modifier.clipToBounds()) {
        // The phone shows the middle two thirds of an icon.
        scale(1.5f) {
            drawRect(Brush.linearGradient(listOf(rgb(look.back.from), rgb(look.back.to)), Offset(-size.width / 4, -size.height / 4), Offset(size.width * 1.25f, size.height * 1.25f)))
            note(legs, 0f, shapes, paints)
        }
    }
}

private fun DrawScope.note(legs: List<LegNow>, much: Float, shapes: Shapes, paints: Paints) {
    val (far, near) = legs
    withTransform({
        scale(size.width / GRID, size.height / GRID, Offset.Zero)
        translate(Place.x, Place.y)
        scale(SCALE, SCALE, Offset.Zero)
    }) {
        // The far leg is darker, and a dark edge round the near one keeps them apart where they cross.
        leg(far, shapes, paints, much * .42f)
        if (much > 0) edge(near, shapes)
        drawLine(blend(paints, 0f), far.hip, near.hip, WIDE, StrokeCap.Round)
        leg(near, shapes, paints, 0f)
    }
}

private fun blend(paints: Paints, dark: Float) = Brush.verticalGradient(listOf(lerp(Color.White, Color.Black, dark), lerp(paints.leg, Color.Black, dark)), PALE, FULL)

private fun LegNow.at(t: Float): Offset {
    val left = 1 - t
    return hip * (left * left * left) + upper * (3 * left * left * t) + lower * (3 * left * t * t) + ankle * (t * t * t)
}

/** The way down the leg at [t], one long. */
private fun LegNow.way(t: Float): Offset {
    val left = 1 - t
    val d = (upper - hip) * (left * left) + (lower - upper) * (2 * left * t) + (ankle - lower) * (t * t)
    return d / d.getDistance()
}

private fun Offset.side() = Offset(y, -x)
private fun half(t: Float) = (THICK + (WIDE - THICK) * (1 - t) * (1 - t)) / 2
/** The sock is a little wider than the leg and narrower in the shoe, so the mouth of the shoe is seen beside it. */
private fun sock(t: Float) = half(t) + .4f - .85f * (t - SOCK) / (1 - SOCK)

/** The part of a leg between two moments of its way, from [left] to its right side. Both are parts of [wide], -1 is the whole left side. */
private fun LegNow.part(from: Float, to: Float, wide: (Float) -> Float, left: (Float) -> Float = { -1f }) = Path().apply {
    val all = List(PARTS + 1) { from + (to - from) * it / PARTS }
    all.forEachIndexed { i, t -> (at(t) + way(t).side() * (wide(t) * left(t))).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    for (t in all.reversed()) (at(t) + way(t).side() * wide(t)).let { lineTo(it.x, it.y) }
    close()
}

/** A ring round the leg at [t], from [from] to [to] below it. It hangs down a little in the middle. */
private fun LegNow.ring(t: Float, from: Float, to: Float, wide: (Float) -> Float) = Path().apply {
    val way = way(t)
    fun point(u: Float, low: Float) = (low + SAG * (1 - u * u)).let { at(t) + way * it + way.side() * (u * wide(t + it * STEP)) }
    val all = List(9) { -1 + it / 4f }
    all.forEachIndexed { i, u -> point(u, from).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    for (u in all.reversed()) point(u, to).let { lineTo(it.x, it.y) }
    close()
}

private const val SAG = .9f
/** One unit of the picture as a part of the way down the leg, near its end. */
private const val STEP = 1 / 38f

private fun DrawScope.foot(leg: LegNow, draw: DrawScope.() -> Unit) = withTransform({
    translate(leg.ankle.x, leg.ankle.y)
    rotate(leg.turn, Offset.Zero)
    scale(-SHOE_SIZE, SHOE_SIZE, Offset.Zero)
}, draw)

private fun DrawScope.edge(leg: LegNow, shapes: Shapes) {
    drawPath(leg.part(0f, 1f, ::half), Color.Black, style = Stroke(3.4f))
    foot(leg) { for (part in listOf(shapes.shoe, shapes.sole, shapes.mouth)) drawPath(part, Color.Black, style = Stroke(3.4f)) }
}

private fun DrawScope.leg(leg: LegNow, shapes: Shapes, paints: Paints, dark: Float) {
    fun Color.far() = lerp(this, Color.Black, dark)
    val shade = paints.shade.far()
    val rim = Stroke(1.1f)
    foot(leg) {
        drawPath(shapes.mouth, paints.deep.far())
        drawPath(shapes.mouth, paints.rim.far(), style = rim)
    }
    drawPath(leg.part(0f, SOCK + .02f, ::half), blend(paints, dark))
    // The light comes from the upper left. The shadow grows out of the edge.
    drawPath(leg.part(.2f, SOCK + .02f, ::half) { 1 - .72f * ((it - .2f) / .2f).coerceAtMost(1f) }, shade, .2f)
    drawPath(leg.part(SOCK, END, ::sock), Color.White.far())
    drawPath(leg.ring(STRIPE, 0f, 1.8f, ::sock), paints.stripe.far())
    drawPath(leg.ring(SOCK, .6f, 2.3f, ::sock), shade, .2f)
    drawPath(leg.part(SOCK, END, ::sock) { .28f }, shade, .2f)
    val top = leg.at(SOCK)
    val across = leg.way(SOCK).side() * (sock(SOCK) - .1f)
    val low = top + leg.way(SOCK) * (SAG * 1.6f)
    drawPath(Path().apply { moveTo(top.x - across.x, top.y - across.y); quadraticTo(low.x, low.y, top.x + across.x, top.y + across.y) }, Color.White.far(), style = Stroke(3.4f, cap = StrokeCap.Round))
    foot(leg) {
        drawPath(shapes.shoe, paints.main.far())
        drawPath(shapes.shoeShade, shade, .32f)
        drawPath(shapes.sole, paints.main.far())
        drawPath(shapes.soleShade, shade, .38f)
        drawPath(shapes.laces, paints.lace.far(), style = Stroke(1.6f, cap = StrokeCap.Round))
        drawPath(shapes.rim, paints.rim.far(), style = rim)
    }
}

/** The sock ends inside the shoe, a little below the ankle. */
private const val END = 1.015f
