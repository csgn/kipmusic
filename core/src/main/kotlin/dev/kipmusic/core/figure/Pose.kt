package dev.kipmusic.core.figure

import dev.kipmusic.core.Motion
import dev.kipmusic.core.Stride
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Units of the side drawing for one unit of the model. */
public const val SIDE_SCALE: Double = 57.0

/** Length of one unit of [Stride] in the model. The standing leg of both is equally high. */
internal const val STEP: Float = HIP_HIGH / 86f

private const val RAD = (PI / 180).toFloat()
private const val TURN = 2 * PI

/** The pose of the runner. With [selfie] 1 one arm holds the phone and the other hand greets, with 0 both swing. */
public fun poseOf(m: Motion, selfie: Float): FigurePose {
    val stride = Stride(m.kmh)
    fun blend(stand: Double, walk: Double, run: Double, sprint: Double) = stride.blend(stand, walk, run, sprint).toFloat()
    val moving = blend(0.0, 1.0, 1.0, 1.0)
    val swing = sin(TURN * m.phase).toFloat()
    val breath = sin(m.time * 1.75).toFloat()
    // Who holds a phone up runs more upright.
    val lean = blend(.5, 3.0, 9.0, 14.0) * RAD * mix(1f, .35f, selfie)
    // The knees give a little, so the shorter legs of the model reach the ground at every speed.
    val hip = P3(0f, stride.hip(m.phase).toFloat() * STEP - mix(.004f, .022f, moving), 0f)
    val twist = -cos(TURN * m.phase).toFloat() * blend(0.0, .07, .13, .16) * mix(1f, .5f, selfie)

    val hips = Axes.yaw(-twist * .6f) * Axes.pitch(lean * .45f)
    val still = (1 - moving) * selfie
    val torso = Axes.yaw(twist + .03f * still) * Axes.pitch(lean) * Axes.looking(P3(0f, 0f, 1f), P3(.02f * still - .02f * swing * moving, 1f, 0f))
    fun body(x: Float, y: Float, z: Float) = hip + torso * P3(x, y + .06f, z)

    val legs = List(2) { s ->
        val leg = stride.leg(m.phase + s * .5)
        val a = leg.thigh.toFloat() * RAD
        val b = a + leg.knee.toFloat() * RAD
        val c = b + leg.ankle.toFloat() * RAD
        val side = Rest.side(s)
        val toe = P3(0f, -sin(c), cos(c))
        val up = P3(0f, cos(c), sin(c))
        val from = hip + hips * P3(side * LEG_OUT, 0f, 0f)
        // The drawing has a lower ankle than the model. The sole is where the drawing has it.
        val y = -(40 * cos(a) + 38 * cos(b)) * STEP - 9 * STEP * up.y
        val z = -(40 * sin(a) + 38 * sin(b)) * STEP - 9 * STEP * up.z
        val across = mix(.115f, mix(.06f, .10f, selfie), blend(0.0, .5, 1.0, 1.0)) * side
        val sole = P3(across, stride.hip(m.phase).toFloat() * STEP + y, z)
        val ankle = sole + up * ANKLE
        // The shoe is longer than the drawn one, so it rolls over a point farther ahead.
        val under = LegPose(from, from, ankle, toe, up).sole().minOf { it.y }.coerceAtMost(0f)
        val ran = ankle - P3(0f, under, 0f)
        if (still > 0f) {
            // The feet of who stands for a picture are apart.
            val posed = P3(side * .165f, ANKLE, if (s == 0) .05f else 0f)
            val way = Axes.looking(mix(toe, P3(side * .34f, 0f, 1f), still), mix(up, P3(0f, 1f, 0f), still))
            legTo(from, mix(ran, posed, still), way.z, way.y, side * .3f * still)
        } else legTo(from, ran, toe, up, 0f)
    }

    val arms = List(2) { s ->
        val side = Rest.side(s)
        val beat = cos(TURN * (m.phase + s * .5)).toFloat()
        val idle = breath * 1.2f
        val upper = blend(6.0, 3.0, 8.0, 6.0) + idle * (1 - moving) + beat * blend(0.0, 23.0, 40.0, 50.0)
        val bend = blend(-16.0, -26.0, -96.0, -100.0) + beat * blend(0.0, 8.0, 13.0, 16.0)
        val bent = ease(20f, 90f, -bend)
        val shoulder = body(side * .2805f, .52f + .006f * breath, -beat * .02f * moving)
        val u = (torso * (Axes.pitch(upper * RAD) * P3(side * mix(.27f, .34f, bent), -1f, 0f))).unit
        val f = (torso * (Axes.pitch((upper + bend) * RAD) * P3(side * mix(.16f, -.14f, bent), -1f, 0f))).unit
        val swinging = arm(shoulder, u, f, f, torso * P3(side, .1f, 0f))
        if (selfie <= 0f) return@List swinging
        val sway = .03f * swing * moving
        val shown = if (s == 0) {
            val elbow = body(-.43f, .27f + .01f * breath, .06f)
            val wrist = body(-.52f, .55f + .01f * breath + sway, .20f)
            arm(shoulder, (elbow - shoulder).unit, (wrist - elbow).unit, P3(-.10f, 1f, .10f).unit, P3(0f, .1f, -1f))
        } else {
            val elbow = shoulder + (body(.55f, .46f, .16f) - shoulder).unit * UPPER
            val way = (body(1.02f, .62f + sway, 1.30f) - elbow).unit
            ArmPose(shoulder, elbow, elbow + way * mix(FORE, REACH, ease(.8f, 1f, selfie)), way, P3(0f, 1f, -.2f))
        }
        if (selfie >= 1f) shown else {
            val long = if (s == 1) (shown.wrist - shown.elbow).length else FORE
            arm(shoulder, mix(swinging.elbow - shoulder, shown.elbow - shoulder, selfie).unit, mix((swinging.wrist - swinging.elbow).unit, (shown.wrist - shown.elbow).unit, selfie).unit, mix(swinging.hand, shown.hand, selfie).unit, mix(swinging.back, shown.back, selfie), long)
        }
    }

    val nod = .02f * cos(2 * TURN * m.phase).toFloat() * moving
    val calm = Axes.pitch(lean * .3f + nod + .008f * breath * (1 - moving))
    val posed = Axes.looking(P3(.12f, -.02f, 1f), P3(-.07f + .02f * swing * moving, 1f, 0f)) * Axes.pitch(nod)
    val blink = (m.time % 4.2) / 4.2
    val eyes = if (blink > .95) (abs(blink - .975) / .025 * .9 + .1).toFloat().coerceAtMost(1f) else 1f
    val tail = (blend(-6.0, 2.0, 20.0, 34.0) + sin(2 * TURN * m.phase).toFloat() * blend(0.0, 5.0, 13.0, 15.0)) * RAD
    return FigurePose(hip, hips, torso, calm.half(posed, selfie), arms, legs, eyes, tail)
}

/** The arm with the phone ends out of the picture. */
private const val REACH = 2.9f

private fun arm(shoulder: P3, upper: P3, fore: P3, hand: P3, back: P3, long: Float = FORE): ArmPose {
    val elbow = shoulder + upper * UPPER
    return ArmPose(shoulder, elbow, elbow + fore * long, hand, back)
}

/** A leg whose foot is at [foot]. The knee bends ahead and [out] to its side. */
private fun legTo(from: P3, foot: P3, toe: P3, up: P3, out: Float): LegPose {
    val most = (THIGH + SHIN) * .998f
    var way = foot - from
    if (way.length > most) way = way.unit * most
    val d = way.length
    // THIGH and SHIN are equally long, so the knee is above the middle.
    val high = sqrt((THIGH * THIGH - d * d / 4).coerceAtLeast(0f))
    val ahead = P3(out, 0f, 1f).let { it - way.unit * (it dot way.unit) }.let { if (it.length < .05f) P3(0f, 1f, 0f) else it.unit }
    return LegPose(from, from + way * .5f + ahead * high, from + way, toe, up)
}

/** How much of the selfie pose is left when the character is turned by [turn]. Seen from elsewhere both arms hang down. */
public fun selfiePart(turn: Float): Float = 1 - ease(.15f, 1.0f, abs(wrapped(turn)))

internal fun wrapped(angle: Float): Float = (angle + PI.toFloat()).mod(TURN.toFloat()) - PI.toFloat()
