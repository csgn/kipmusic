package dev.kipmusic.core.figure

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A point or a direction. x is to the runner's left hand, y up and z ahead. */
public data class P3(val x: Float, val y: Float, val z: Float) {
    public operator fun plus(o: P3): P3 = P3(x + o.x, y + o.y, z + o.z)
    public operator fun minus(o: P3): P3 = P3(x - o.x, y - o.y, z - o.z)
    public operator fun times(k: Float): P3 = P3(x * k, y * k, z * k)
    public operator fun unaryMinus(): P3 = P3(-x, -y, -z)
    public infix fun dot(o: P3): Float = x * o.x + y * o.y + z * o.z
    public infix fun cross(o: P3): P3 = P3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    public val length: Float get() = sqrt(this dot this)
    public val unit: P3 get() = this * (1 / length.coerceAtLeast(1e-9f))
}

internal fun mix(a: Float, b: Float, t: Float): Float = a + (b - a) * t
internal fun mix(a: P3, b: P3, t: Float): P3 = a + (b - a) * t
internal fun ease(from: Float, to: Float, x: Float): Float = ((x - from) / (to - from)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Three axes, a turn in space. */
public class Axes(public val x: P3, public val y: P3, public val z: P3) {
    public operator fun times(p: P3): P3 = x * p.x + y * p.y + z * p.z
    public operator fun times(o: Axes): Axes = Axes(this * o.x, this * o.y, this * o.z)
    public val back: Axes get() = Axes(P3(x.x, y.x, z.x), P3(x.y, y.y, z.y), P3(x.z, y.z, z.z))

    /** Halfway between two turns that lie near each other. */
    public fun half(o: Axes, t: Float = .5f): Axes = looking(mix(z, o.z, t), mix(y, o.y, t))

    public companion object {
        public val None: Axes = Axes(P3(1f, 0f, 0f), P3(0f, 1f, 0f), P3(0f, 0f, 1f))

        /** z goes along [ahead], y as near to [up] as it can. */
        public fun looking(ahead: P3, up: P3): Axes {
            val z = ahead.unit
            val x = (up cross z).unit
            return Axes(x, z cross x, z)
        }

        /** Around the axis from hand to hand, a positive angle takes what hangs down to the back. */
        public fun pitch(angle: Float): Axes = Axes(P3(1f, 0f, 0f), P3(0f, cos(angle), sin(angle)), P3(0f, -sin(angle), cos(angle)))
        public fun yaw(angle: Float): Axes = Axes(P3(cos(angle), 0f, -sin(angle)), P3(0f, 1f, 0f), P3(sin(angle), 0f, cos(angle)))

        /** Longer or thicker along each axis. */
        public fun scale(x: Float, y: Float, z: Float): Axes = Axes(P3(x, 0f, 0f), P3(0f, y, 0f), P3(0f, 0f, z))
    }
}
