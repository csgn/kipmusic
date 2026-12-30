package dev.kipmusic.core.figure

import dev.kipmusic.core.Body
import dev.kipmusic.core.Look
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/** Pixels as 0xAARRGGBB, the colours not multiplied by alpha. */
public class Picture(public val width: Int, public val height: Int, public val pixels: IntArray)

/** How the world lights the runner: [tone] colours it and [shadow] is how dark it makes the ground, 0-1. */
public data class Glow(val tone: P3 = P3(1f, 1f, 1f), val shadow: Float = .30f)

/**
 * Draws the figure without a graphics chip, with the same light as `figure.mat`.
 * Used for still pictures, and for all of them where the engine cannot start.
 */
public class Painter(private val figure: Figure) {

    private class Mesh(val count: Int, val at: FloatArray, val normal: FloatArray, val paint: IntArray, val open: FloatArray, val faces: IntArray)

    /** [ground] adds the shadow below the runner. The picture is drawn [FINE] times as fine and made smaller, a [quick] one is not. */
    public fun draw(look: Look, pose: FigurePose, body: Body, shot: Shot, hand: Hand, glow: Glow = Glow(), ground: Boolean = true, quick: Boolean = false, only: ((String) -> Boolean)? = null): Picture {
        val fine = if (quick) 1 else FINE
        val matrices = bones(pose, body)
        val meshes = dress(look, hand, shot.gaze).filter { only == null || only(it) }.map { moved(figure.parts.getValue(it), matrices) }
        val shade = Shade(meshes, shot, if (quick) 450 else 900)
        val w = shot.width * fine
        val h = shot.height * fine
        val depth = FloatArray(w * h) { Float.MAX_VALUE }
        val seen = arrayOfNulls<Mesh>(w * h)
        val face = IntArray(w * h)
        val spot = FloatArray(w * h * 2)
        for (mesh in meshes) cover(mesh, shot, fine, w, h, depth, seen, face, spot)

        val paints = palette(look)
        val color = FloatArray(4)
        val sum = FloatArray(shot.width * shot.height * 4)
        val floor = if (ground) Floor(pose, body, shot, glow, shade) else null
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val mesh = seen[i]
            if (mesh != null) surface(mesh, face[i], spot[i * 2], spot[i * 2 + 1], shot, shade, paints, glow.tone, color)
            else if (floor == null || !floor.at((x + .5f) / fine, (y + .5f) / fine, color)) continue
            val o = (y / fine * shot.width + x / fine) * 4
            for (k in 0..2) sum[o + k] += color[k] * color[3]
            sum[o + 3] += color[3]
        }
        return Picture(shot.width, shot.height, IntArray(shot.width * shot.height) { i ->
            val a = sum[i * 4 + 3]
            if (a <= 0f) 0 else {
                fun level(k: Int) = (srgb(sum[i * 4 + k] / a) * 255 + .5f).toInt()
                ((a / (fine * fine) * 255 + .5f).toInt().coerceAtMost(255) shl 24) or (level(0) shl 16) or (level(1) shl 8) or level(2)
            }
        })
    }

    private fun moved(part: Part, m: FloatArray): Mesh {
        val n = part.count
        val shape = part.shape
        val at = FloatArray(n * 3)
        val normal = FloatArray(n * 3)
        val blend = FloatArray(12)
        for (i in 0 until n) {
            blend.fill(0f)
            for (k in 0 until 4) {
                val weight = part.weight(i, k)
                if (weight == 0f) continue
                val o = part.bone(i, k) * 16
                for (c in 0 until 4) for (r in 0 until 3) blend[c * 3 + r] += m[o + c * 4 + r] * weight
            }
            val s = i * 6
            for (r in 0 until 3) {
                at[i * 3 + r] = blend[r] * shape[s] + blend[3 + r] * shape[s + 1] + blend[6 + r] * shape[s + 2] + blend[9 + r]
                normal[i * 3 + r] = blend[r] * shape[s + 3] + blend[3 + r] * shape[s + 4] + blend[6 + r] * shape[s + 5]
            }
        }
        return Mesh(n, at, normal, IntArray(n, part::paint), FloatArray(n, part::open), part.indices)
    }

    /** Finds which face is nearest at every pixel and where on it. */
    private fun cover(mesh: Mesh, shot: Shot, fine: Int, w: Int, h: Int, depth: FloatArray, seen: Array<Mesh?>, face: IntArray, spot: FloatArray) {
        val n = mesh.count
        val sx = FloatArray(n)
        val sy = FloatArray(n)
        val near = FloatArray(n)
        val e = shot.eye
        for (i in 0 until n) {
            val dx = mesh.at[i * 3] - e.x
            val dy = mesh.at[i * 3 + 1] - e.y
            val dz = mesh.at[i * 3 + 2] - e.z
            val z = dx * shot.ahead.x + dy * shot.ahead.y + dz * shot.ahead.z
            val k = shot.scale * shot.far / z
            sx[i] = (shot.x + (dx * shot.right.x + dy * shot.right.y + dz * shot.right.z) * k) * fine
            sy[i] = (shot.y - (dx * shot.up.x + dy * shot.up.y + dz * shot.up.z) * k) * fine
            near[i] = if (z < .2f) 0f else 1 / z
        }
        val f = mesh.faces
        for (t in f.indices step 3) {
            val a = f[t]; val b = f[t + 1]; val c = f[t + 2]
            if (near[a] == 0f || near[b] == 0f || near[c] == 0f) continue
            val area = (sx[b] - sx[a]) * (sy[c] - sy[a]) - (sx[c] - sx[a]) * (sy[b] - sy[a])
            // Faces that look away are behind others.
            if (area >= 0f) continue
            val x0 = max(0, (min(sx[a], min(sx[b], sx[c])) - .5f).toInt())
            val x1 = min(w - 1, (max(sx[a], max(sx[b], sx[c])) + .5f).toInt())
            val y0 = max(0, (min(sy[a], min(sy[b], sy[c])) - .5f).toInt())
            val y1 = min(h - 1, (max(sy[a], max(sy[b], sy[c])) + .5f).toInt())
            for (y in y0..y1) for (x in x0..x1) {
                val px = x + .5f
                val py = y + .5f
                val v = ((px - sx[a]) * (sy[c] - sy[a]) - (sx[c] - sx[a]) * (py - sy[a])) / area
                val u = ((sx[b] - sx[a]) * (py - sy[a]) - (px - sx[a]) * (sy[b] - sy[a])) / area
                val s = 1 - v - u
                if (v < 0f || u < 0f || s < 0f) continue
                val z = s * near[a] + v * near[b] + u * near[c]
                val i = y * w + x
                if (1 / z >= depth[i]) continue
                depth[i] = 1 / z
                seen[i] = mesh
                face[i] = t
                spot[i * 2] = v * near[b] / z
                spot[i * 2 + 1] = u * near[c] / z
            }
        }
    }

    private fun surface(mesh: Mesh, t: Int, v: Float, u: Float, shot: Shot, shade: Shade, paints: FloatArray, tone: P3, out: FloatArray) {
        val a = mesh.faces[t]
        val b = mesh.faces[t + 1]
        val c = mesh.faces[t + 2]
        val s = 1 - v - u
        fun of(from: FloatArray, k: Int) = from[a * 3 + k] * s + from[b * 3 + k] * v + from[c * 3 + k] * u
        val px = of(mesh.at, 0); val py = of(mesh.at, 1); val pz = of(mesh.at, 2)
        var nx = of(mesh.normal, 0); var ny = of(mesh.normal, 1); var nz = of(mesh.normal, 2)
        (1 / sqrt(nx * nx + ny * ny + nz * nz)).let { nx *= it; ny *= it; nz *= it }
        val e = shot.eye
        var vx = e.x - px; var vy = e.y - py; var vz = e.z - pz
        (1 / sqrt(vx * vx + vy * vy + vz * vz)).let { vx *= it; vy *= it; vz *= it }
        val l = shot.light
        val open = mesh.open[a] * s + mesh.open[b] * v + mesh.open[c] * u
        val p = mesh.paint[a] * 4
        val face = if (paints[p + 3] >= 1f) 1f else 0f
        val gloss = paints[p + 3] - face
        val nl = nx * l.x + ny * l.y + nz * l.z
        val seen = mix(shade.lit(px + nx * .02f, py + ny * .02f, pz + nz * .02f), 1f, face * .55f)
        val lit = ease(-.05f, .29f, nl) * ease(.04f, .80f, seen)
        val up = ny * .5f + .5f
        val away = 1 - max(0f, nx * vx + ny * vy + nz * vz)
        val bright = .90f + .20f * nl.coerceIn(0f, 1f)
        val dim = .80f + .42f * up
        val turn = away * away * away
        val edge = shot.edge
        val rim = ease(.42f, .52f, away.pow(2.2f)) * ease(0f, .4f, nx * edge.x + ny * edge.y + nz * edge.z) * open * (1 - lit * .6f) * .20f
        val hx = l.x + vx; val hy = l.y + vy; val hz = l.z + vz
        val nh = max(0f, (nx * hx + ny * hy + nz * hz) / sqrt(hx * hx + hy * hy + hz * hz))
        val shine = ease(.958f, .975f, nh) * lit * gloss
        val warm = lit * (1 - lit) * 4 * face
        for (k in 0..2) {
            val base = paints[p + k]
            val dark = base * mix(DARK[k], DARK_FACE[k], face) * dim + base * TURN_IN[k] * turn
            var x = mix(dark, base * bright, lit) + base * WARM[k] * warm
            x *= mix(CORNER[k], 1f, open)
            x += RIM[k] * rim
            out[k] = mix(x, 1f, shine) * (if (k == 0) tone.x else if (k == 1) tone.y else tone.z)
        }
        out[3] = 1f
    }

    /** What the light sees. A point farther from it than that is in shadow. */
    private class Shade(meshes: List<Mesh>, shot: Shot, private val size: Int) {
        private val l = shot.light
        private val sx = (P3(0f, 1f, 0f) cross l).unit
        private val sy = l cross sx
        private val unit = size * .211f
        private val map = FloatArray(size * size) { -Float.MAX_VALUE }

        init {
            for (mesh in meshes) {
                val n = mesh.count
                val a = FloatArray(n * 3)
                for (i in 0 until n) {
                    val x = mesh.at[i * 3]; val y = mesh.at[i * 3 + 1] - MIDDLE; val z = mesh.at[i * 3 + 2]
                    a[i * 3] = (x * sx.x + y * sx.y + z * sx.z) * unit + size / 2f
                    a[i * 3 + 1] = (x * sy.x + y * sy.y + z * sy.z) * unit + size / 2f
                    a[i * 3 + 2] = x * l.x + y * l.y + z * l.z
                }
                val f = mesh.faces
                for (t in f.indices step 3) face(a, f[t] * 3, f[t + 1] * 3, f[t + 2] * 3)
            }
        }

        private fun face(p: FloatArray, a: Int, b: Int, c: Int) {
            val area = (p[b] - p[a]) * (p[c + 1] - p[a + 1]) - (p[c] - p[a]) * (p[b + 1] - p[a + 1])
            if (abs(area) < 1e-6f) return
            val x0 = max(0, min(p[a], min(p[b], p[c])).toInt())
            val x1 = min(size - 1, max(p[a], max(p[b], p[c])).toInt())
            val y0 = max(0, min(p[a + 1], min(p[b + 1], p[c + 1])).toInt())
            val y1 = min(size - 1, max(p[a + 1], max(p[b + 1], p[c + 1])).toInt())
            for (y in y0..y1) for (x in x0..x1) {
                val dx = x + .5f - p[a]
                val dy = y + .5f - p[a + 1]
                val v = (dx * (p[c + 1] - p[a + 1]) - (p[c] - p[a]) * dy) / area
                val u = ((p[b] - p[a]) * dy - dx * (p[b + 1] - p[a + 1])) / area
                if (v < 0f || u < 0f || v + u > 1f) continue
                val z = p[a + 2] + (p[b + 2] - p[a + 2]) * v + (p[c + 2] - p[a + 2]) * u
                val i = y * size + x
                if (z > map[i]) map[i] = z
            }
        }

        /** How much of the light reaches a point, 0-1. The edge of a shadow is soft. */
        fun lit(x: Float, y0: Float, z: Float): Float {
            val y = y0 - MIDDLE
            val mx = (x * sx.x + y * sx.y + z * sx.z) * unit + size / 2f - .5f
            val my = (x * sy.x + y * sy.y + z * sy.z) * unit + size / 2f - .5f
            val d = x * l.x + y * l.y + z * l.z + 11f / size
            val ix = kotlin.math.floor(mx).toInt()
            val iy = kotlin.math.floor(my).toInt()
            if (ix < 1 || iy < 1 || ix >= size - 3 || iy >= size - 3) return 1f
            val fx = mx - ix
            val fy = my - iy
            var sum = 0f
            for (j in -1..2) {
                val wy = if (j == -1) 1 - fy else if (j == 2) fy else 1f
                for (i in -1..2) if (map[(iy + j) * size + ix + i] <= d) sum += wy * if (i == -1) 1 - fx else if (i == 2) fx else 1f
            }
            return sum / 9
        }

        private companion object {
            const val MIDDLE = 1.4f
        }
    }

    /** The shadow on the ground and the darker spots under the feet. */
    private class Floor(pose: FigurePose, body: Body, private val shot: Shot, private val glow: Glow, private val shade: Shade) {
        private val tall = body.tall.toFloat()
        private val feet = contacts(pose)

        fun at(px: Float, py: Float, out: FloatArray): Boolean {
            val way = shot.ahead * (shot.scale * shot.far) + shot.right * (px - shot.x) - shot.up * (py - shot.y)
            if (way.y >= 0f) return false
            val p = shot.eye + way * (-shot.eye.y / way.y)
            val far = sqrt(p.x * p.x + p.z * p.z) / (SHADOW_REACH * tall)
            var spots = 0f
            for (s in 0..1) {
                val dx = (p.x / tall - feet[s * 4]) / .17f
                val dz = (p.z / tall - feet[s * 4 + 1]) / .32f
                spots += feet[s * 4 + 3] * exp(-2.2f * (dx * dx + dz * dz))
            }
            spots = spots.coerceIn(0f, .45f) * (glow.shadow / .30f).coerceIn(.4f, 1f)
            val cast = if (far >= 1f) 0f else glow.shadow * (1 - ease(.45f, 1f, far)) * (1 - shade.lit(p.x, p.y, p.z))
            val dark = 1 - (1 - spots) * (1 - cast)
            if (dark < .004f) return false
            out.fill(0f)
            out[3] = dark
            return true
        }
    }

    private companion object {
        const val FINE = 2
        val DARK = floatArrayOf(.50f, .45f, .62f)
        val DARK_FACE = floatArrayOf(.61f, .495f, .546f)
        val TURN_IN = floatArrayOf(.16f, .09f, .06f)
        val WARM = floatArrayOf(.16f, .02f, 0f)
        val CORNER = floatArrayOf(.55f, .48f, .62f)
        val RIM = floatArrayOf(.80f, .90f, 1f)
        fun srgb(x: Float): Float = if (x <= .0031308f) (x * 12.92f).coerceAtLeast(0f) else (1.055f * x.coerceAtMost(1f).pow(1 / 2.4f) - .055f)
    }
}

/** How far from the runner the shadow is seen, in units of the model. */
public const val SHADOW_REACH: Float = 1.35f

/** Two times four numbers: where a foot is on the ground and, last, how near it comes to it. */
public fun contacts(pose: FigurePose): FloatArray = FloatArray(8).also { out ->
    pose.legs.forEachIndexed { s, leg ->
        val low = leg.ankle - leg.up.unit * ANKLE + leg.toe.unit * .115f
        out[s * 4] = low.x
        out[s * 4 + 1] = low.z
        out[s * 4 + 3] = .62f * (1 - ease(0f, .30f, low.y))
    }
}
