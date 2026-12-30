package dev.kipmusic.core.figure

import dev.kipmusic.core.Body

/** The order is that of the numbers in the model file. A pair is the right and the left side of the runner. */
internal enum class Bone {
    Hip, Torso, Head, UpperArm, UpperArmL, Elbow, ElbowL, ForeArm, ForeArmL, Hand, HandL,
    Thigh, ThighL, Knee, KneeL, Shin, ShinL, Foot, FootL, HipTurn, HipTurnL, Shoulder, ShoulderL, Eyes, Tail,
}

public const val BONES: Int = 25
public const val THIGH: Float = .43f
public const val SHIN: Float = .43f
public const val UPPER: Float = .30f
public const val FORE: Float = .31f

/** Height of the ankle over the ground. */
internal const val ANKLE = .1666f
internal const val HIP_HIGH = ANKLE + THIGH + SHIN
private const val HEAD_SIZE = 1.16f

/** The joints as the model was built: standing, the arms held out. Side 0 is the runner's right. */
internal object Rest {
    val hip = P3(0f, HIP_HIGH, 0f)
    fun torso(x: Float, y: Float, z: Float) = P3(x, y + HIP_HIGH + .06f, z)
    val neck = torso(0f, .745f, .02f)
    private val head = neck + P3(0f, .37f * HEAD_SIZE, .02f)
    val eyes = head + P3(0f, .015f, .302f) * HEAD_SIZE
    val tail = head + P3(0f, .12f, -.38f) * HEAD_SIZE
    fun side(s: Int) = if (s == 0) -1f else 1f
    val shoulder = List(2) { torso(side(it) * .2805f, .52f, 0f) }
    val arm = List(2) { P3(side(it) * .66f, -.75f, 0f).unit }

    /** Out of the back of the hand. */
    val hand = List(2) { P3(side(it) * .75f, .66f, 0f).unit }
    val elbow = List(2) { shoulder[it] + arm[it] * UPPER }
    val wrist = List(2) { elbow[it] + arm[it] * FORE }
    val leg = List(2) { hip + P3(side(it) * LEG_OUT, 0f, 0f) }
    val knee = List(2) { leg[it] - P3(0f, THIGH, 0f) }
    val ankle = List(2) { knee[it] - P3(0f, SHIN, 0f) }
}

internal const val LEG_OUT = .115f

/** Where a leg is. [toe] is the way the foot points, [up] the way out of its instep. */
public class LegPose(public val hip: P3, public val knee: P3, public val ankle: P3, public val toe: P3, public val up: P3) {
    /** Heel and toes on the underside of the shoe. */
    internal fun sole(): List<P3> = listOf(-.075f, .265f).map { ankle - up * ANKLE + toe * it }
}

/** [hand] is the way the fingers point, [back] the way out of the back of the hand. */
public class ArmPose(public val shoulder: P3, public val elbow: P3, public val wrist: P3, public val hand: P3, public val back: P3)

/** All joints of the runner at one moment. [eyes] is how far they are open and [tail] how far tied hair swings, in radians. */
public class FigurePose(
    public val hip: P3, internal val hips: Axes, internal val torso: Axes, internal val head: Axes,
    public val arms: List<ArmPose>, public val legs: List<LegPose>, public val eyes: Float, internal val tail: Float,
)

/** One matrix of 16 numbers for each bone, column after column. It takes a point of the model to its place in the pose. */
public fun bones(pose: FigurePose, body: Body): FloatArray {
    val out = FloatArray(BONES * 16)
    val tall = body.tall.toFloat()
    val wide = body.girth.toFloat()
    val chest = 1 + (wide - 1) * .75f
    val limb = 1 + (wide - 1) * .6f
    fun place(bone: Int, turn: Axes, to: P3, from: P3) {
        val o = (to - turn * from) * tall
        listOf(turn.x * tall, turn.y * tall, turn.z * tall, o).forEachIndexed { i, p ->
            val k = bone * 16 + i * 4
            out[k] = p.x; out[k + 1] = p.y; out[k + 2] = p.z; out[k + 3] = if (i == 3) 1f else 0f
        }
    }
    fun place(bone: Bone, turn: Axes, to: P3, from: P3, side: Int = 0) = place(bone.ordinal + side, turn, to, from)
    val thick = Axes.scale(chest, 1f, 1 + (wide - 1) * .9f)
    place(Bone.Hip, pose.hips * thick, pose.hip, Rest.hip)
    place(Bone.Torso, pose.torso * thick, pose.hip, Rest.hip)
    val neck = pose.hip + pose.torso * (Rest.neck - Rest.hip)
    place(Bone.Head, pose.head, neck, Rest.neck)
    place(Bone.Eyes, pose.head * Axes.scale(1f, pose.eyes, 1f), neck + pose.head * (Rest.eyes - Rest.neck), Rest.eyes)
    place(Bone.Tail, pose.head * Axes.pitch(pose.tail), neck + pose.head * (Rest.tail - Rest.neck), Rest.tail)
    for (s in 0..1) {
        val apart = Rest.side(s) * (chest - 1)
        val arm = pose.arms[s]
        val shift = pose.torso.x * (apart * .2805f)
        val rest = Axes.looking(Rest.arm[s], Rest.hand[s])
        fun turned(way: P3, back: P3, long: Float = 1f, by: Float = limb) = Axes.looking(way, back) * Axes.scale(by, by, long) * rest.back
        val upper = arm.elbow - arm.shoulder
        val fore = arm.wrist - arm.elbow
        val hinge = (fore cross upper).let { if (it.length < .01f) P3(1f, 0f, 0f) else it.unit }
        val a = turned(upper, upper cross hinge)
        val f = turned(fore, arm.back, fore.length / FORE)
        val thinA = Axes.looking(upper, upper cross hinge)
        val thinF = Axes.looking(fore, arm.back)
        place(Bone.UpperArm, a, arm.shoulder + shift, Rest.shoulder[s], s)
        place(Bone.Shoulder, pose.torso.half(thinA * rest.back) * Axes.scale(limb, limb, limb), arm.shoulder + shift, Rest.shoulder[s], s)
        place(Bone.ForeArm, f, arm.elbow + shift, Rest.elbow[s], s)
        place(Bone.Elbow, thinA.half(thinF) * Axes.scale(limb, limb, 1f) * rest.back, arm.elbow + shift, Rest.elbow[s], s)
        place(Bone.Hand, turned(arm.hand, arm.back, 1f, 1f), arm.wrist + shift, Rest.wrist[s], s)

        val leg = pose.legs[s]
        val out2 = pose.hips.x * (apart * LEG_OUT)
        val side = ((leg.knee - leg.hip) cross (leg.ankle - leg.knee)).let { if (it.length < .01f) P3(1f, 0f, 0f) else if (it.x < 0) -it.unit else it.unit }
        // The front of the leg keeps the way of the knee.
        val down = Axes.looking(P3(0f, -1f, 0f), P3(1f, 0f, 0f) cross P3(0f, -1f, 0f))
        fun legTurn(way: P3) = Axes.looking(way, side cross way) * Axes.scale(limb, limb, 1f) * down.back
        fun plain(way: P3) = Axes.looking(way, side cross way) * down.back
        val thigh = leg.knee - leg.hip
        val shin = leg.ankle - leg.knee
        place(Bone.Thigh, legTurn(thigh), leg.hip + out2, Rest.leg[s], s)
        place(Bone.HipTurn, pose.hips.half(plain(thigh)) * Axes.scale(limb, 1f, limb), leg.hip + out2, Rest.leg[s], s)
        place(Bone.Shin, legTurn(shin), leg.knee + out2, Rest.knee[s], s)
        place(Bone.Knee, plain(thigh).half(plain(shin)) * Axes.scale(limb, 1f, limb), leg.knee + out2, Rest.knee[s], s)
        place(Bone.Foot, Axes.looking(leg.toe, leg.up), leg.ankle + out2, Rest.ankle[s], s)
    }
    return out
}
