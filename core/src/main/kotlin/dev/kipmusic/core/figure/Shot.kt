package dev.kipmusic.core.figure

import kotlin.math.cos
import kotlin.math.sin

/**
 * A camera and the picture it takes. A unit of the model is [scale] pixels large at the distance [far], and [target] is seen at ([x], [y]).
 * The light and the lit edge belong to the camera, so the character is lit alike from every side.
 */
public class Shot private constructor(
    public val width: Int, public val height: Int, public val target: P3, yaw: Float, pitch: Float,
    public val far: Float, public val scale: Float, public val x: Float, public val y: Float, light: P3,
) {
    private val out = P3(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch))
    public val eye: P3 = target + out * far
    public val ahead: P3 = -out
    public val right: P3 = (ahead cross P3(0f, 1f, 0f)).unit
    public val up: P3 = right cross ahead

    /** Towards the light. */
    public val light: P3 = light.unit.let { (right * it.x + up * it.y + out * it.z).unit }

    /** The side on which the edge of the figure is lit. */
    public val edge: P3 = light.unit.let { (right * -it.x + up * .45f - out * .5f).unit }
    public val gaze: Gaze = wrapped(yaw).let { if (it < -.6f) Gaze.Right else if (it > .6f) Gaze.Left else Gaze.Ahead }

    /** Where a point of the model is seen. */
    public fun at(p: P3): Pair<Float, Float> {
        val d = p - eye
        val k = scale * far / (d dot ahead)
        return x + (d dot right) * k to y - (d dot up) * k
    }

    /** The same picture moved, so that [p] is seen at ([px], [py]). */
    private fun with(p: P3, px: Float, py: Float): Shot = at(p).let { (ax, ay) -> Shot(this, x + px - ax, y + py - ay) }
    private constructor(o: Shot, x: Float, y: Float) : this(o.width, o.height, o.target, o.yaw, o.pitch, o.far, o.scale, x, y, o.lamp)
    private val yaw = yaw
    private val pitch = pitch
    private val lamp = light

    public companion object {
        private val Ground = P3(0f, 0f, 0f)
        private val Front = P3(-.72f, .70f, .95f)

        /** The camera beside the road. [x] and [y] are where the runner stands, [scale] is the size of one unit of the side drawing. */
        public fun side(width: Int, height: Int, scale: Float, x: Float, y: Float): Shot =
            Shot(width, height, P3(0f, 1.4f, 0f), -1.40f, .06f, 9f, scale * SIDE_SCALE.toFloat(), 0f, 0f, P3(-.42f, .70f, .95f)).with(Ground, x, y)

        /** The camera in the runner's hand, or one that has gone round by [turn]. ([x], [y]) is the middle of the body and [scale] the size of a unit of the selfie. */
        public fun selfie(width: Int, height: Int, scale: Float, x: Float, y: Float, turn: Float = 0f): Shot {
            val part = selfiePart(turn)
            return Shot(width, height, P3(.02f, 1.42f, 0f), .12f + turn, mix(.12f, .24f, part), mix(7f, 5.2f, part), scale * SELFIE_SCALE, x, y, Front)
        }

        /** Seen from the front, standing at ([x], [y]) and [size] pixels large for each unit. */
        public fun front(width: Int, height: Int, size: Float, x: Float, y: Float): Shot =
            Shot(width, height, P3(0f, 1.4f, 0f), 0f, .06f, 9f, size, 0f, 0f, Front).with(Ground, x, y)

        /** [target] fills a square picture that shows [span] units of the model. */
        public fun close(size: Int, target: P3, span: Float, yaw: Float, pitch: Float): Shot =
            Shot(size, size, target, yaw, pitch, 7f, size / span, size / 2f, size / 2f, Front)
    }
}

/** Units of the selfie drawing for one unit of the model. */
public const val SELFIE_SCALE: Float = 66f
