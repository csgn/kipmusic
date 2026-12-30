package dev.kipmusic.core.figure

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One piece of the model. The bytes of its points go to the engine as they are, the painter unpacks them. */
public class Part internal constructor(public val count: Int, public val points: ByteBuffer, public val faces: ByteBuffer) {
    public val indices: IntArray by lazy { faces.shorts().let { s -> IntArray(s.remaining()) { s.get(it).toInt() and 0xFFFF } } }

    /** Place and normal of each point: six numbers. */
    internal val shape: FloatArray by lazy {
        val s = points.shorts()
        FloatArray(count * 6).also { out ->
            for (i in 0 until count) {
                val at = i * (POINT / 2)
                fun n(k: Int) = s.get(at + k) / 32767f
                for (k in 0..2) out[i * 6 + k] = n(k) * SPAN
                // The normal is stored as the turn that takes z to it.
                val (x, y, z, w) = floatArrayOf(n(4), n(5), n(6), n(7))
                out[i * 6 + 3] = 2 * (x * z + w * y)
                out[i * 6 + 4] = 2 * (y * z - w * x)
                out[i * 6 + 5] = 1 - 2 * (x * x + y * y)
            }
        }
    }

    internal fun paint(i: Int): Int = byte(i, 16)

    /** How much light reaches the corner the point lies in. */
    internal fun open(i: Int): Float = byte(i, 17) / 255f
    public fun bone(i: Int, k: Int): Int = byte(i, 20 + k)
    public fun weight(i: Int, k: Int): Float = byte(i, 24 + k) / 255f
    private fun byte(i: Int, at: Int) = points.get(i * POINT + at).toInt() and 255
    private fun ByteBuffer.shorts() = duplicate().order(ByteOrder.LITTLE_ENDIAN).rewind().let { (it as ByteBuffer).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer() }

    public companion object {
        /** Bytes of one point. */
        public const val POINT: Int = 28

        /** The places are stored as parts of this many units. */
        public const val SPAN: Float = 3.5f
    }
}

/** The model of the character: all clothes, hair and things in one pose. Written by `design/source/figure`. */
public class Figure private constructor(public val parts: Map<String, Part>) {
    public companion object {
        public fun read(file: ByteBuffer): Figure {
            val b = file.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            require(ByteArray(4).also { b.get(it) }.decodeToString() == "KFG1") { "Not a figure" }
            fun take(bytes: Int): ByteBuffer {
                val part = b.duplicate().apply { limit(b.position() + bytes) }.slice().order(ByteOrder.LITTLE_ENDIAN)
                b.position(b.position() + bytes)
                return part
            }
            return Figure((0 until b.getInt()).associate {
                val name = ByteArray(12).also { b.get(it) }.decodeToString().trimEnd('\u0000')
                val points = b.getInt()
                val corners = b.getInt()
                val part = Part(points, take(points * Part.POINT), take(corners * 2))
                if (corners % 2 == 1) take(2)
                name to part
            })
        }
    }
}
