package dev.kipmusic.ui.scene

import dev.kipmusic.core.Motion
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.PathParser
import dev.kipmusic.core.smooth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tan

// Counterpart of draw3 in the design: one three-dimensional place for two cameras.
// X is the running direction, Z points to the sea, Y up. The runner stands at the origin.

const val FOCAL = 330.0

/** A camera with focus, distance, height and horizon. */
class Camera(val angle: Double, val distance: Double, val height: Double, val horizon: Double) {
    companion object {
        /** [side] 0 is the runner's eye, 1 the side camera. [up] is the gaze rising from the phone to the horizon. */
        fun between(side: Double, up: Double, bob: Double = 0.0) =
            Camera(PI / 2 * side, 330 * side, 163 - 29 * side, 66 + 234 * up + 19 * side + bob * (1 - side))
    }
}

/** The drawing pen. In a selfie the same place is drawn through a lens looking down. */
interface WorldPen {
    fun sky(horizon: Double)
    fun ground(y: Double, color: String)
    fun dot(x: Double, y: Double, r: Double, opacity: String, alpha: Double)
    fun sun(x: Double, y: Double, r: Double, alpha: Double)
    fun poly(q: Poly, color: String, alpha: Double, opacity: String? = null)
    fun polys(list: List<Poly>, color: String, alpha: Double)
    fun line(q: Poly, color: String, width: Double, alpha: Double)
    fun ball(x: Double, y: Double, r: Double, alpha: Double)

    /** Light without an edge, brightest in the middle. */
    fun light(x: Double, y: Double, rx: Double, ry: Double, color: String, alpha: Double, opacity: String)
}

class CanvasPen(private val canvas: Canvas, private val vals: Vals) : WorldPen {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    private fun use(color: String, alpha: Double, opacity: String?) {
        val rgb = if (color[0] == '#') 0xFF000000.toInt() or color.drop(1).toInt(16) else vals.color(color)
        paint.color = faded(rgb, (alpha * (opacity?.let { vals.num(it).toDouble() } ?: 1.0)).toFloat())
    }

    private fun add(q: Poly, close: Boolean) {
        path.moveTo(q[0].toFloat(), q[1].toFloat())
        for (i in 2 until q.size step 2) path.lineTo(q[i].toFloat(), q[i + 1].toFloat())
        if (close) path.close()
    }

    override fun sky(horizon: Double) {
        val y = horizon.toFloat()
        paint.color = vals.color("sky")
        canvas.drawRect(-400f, -900f, 800f, y + 2, paint)
        paint.shader = LinearGradient(0f, y - 229, 0f, y + 3, vals.color("sky"), vals.color("sky2"), Shader.TileMode.CLAMP)
        canvas.drawRect(-400f, y - 229, 800f, y + 3, paint)
        paint.shader = null
    }

    override fun ground(y: Double, color: String) {
        paint.color = vals.color(color)
        canvas.drawRect(-400f, y.toFloat(), 800f, 1400f, paint)
    }

    override fun dot(x: Double, y: Double, r: Double, opacity: String, alpha: Double) {
        use("#FFFFFF", alpha, opacity)
        canvas.drawCircle(x.toFloat(), y.toFloat(), r.toFloat(), paint)
    }

    override fun sun(x: Double, y: Double, r: Double, alpha: Double) {
        use("cel", alpha, "oCel")
        if (vals.num("dSun") != 0f) return canvas.drawCircle(x.toFloat(), y.toFloat(), r.toFloat(), paint)
        val saved = canvas.save()
        canvas.translate(x.toFloat(), y.toFloat())
        canvas.rotate(-14f)
        (r * .1167).toFloat().let { canvas.scale(it, it) }
        canvas.translate(-11f, -12.3f)
        canvas.drawPath(Moon, paint)
        canvas.restoreToCount(saved)
    }

    override fun poly(q: Poly, color: String, alpha: Double, opacity: String?) {
        if (q.size < 6 || alpha <= 0 || opacity != null && vals.num(opacity) == 0f) return
        use(color, alpha, opacity)
        path.rewind()
        add(q, true)
        canvas.drawPath(path, paint)
    }

    override fun polys(list: List<Poly>, color: String, alpha: Double) {
        use(color, alpha, null)
        path.rewind()
        list.forEach { if (it.size >= 6) add(it, true) }
        canvas.drawPath(path, paint)
    }

    override fun line(q: Poly, color: String, width: Double, alpha: Double) {
        if (q.size < 4 || alpha <= 0) return
        use(color, alpha, null)
        path.rewind()
        add(q, false)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width.toFloat()
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    override fun ball(x: Double, y: Double, r: Double, alpha: Double) {
        for ((color, from, sweep) in BallSlices) {
            use(color, alpha, null)
            canvas.drawArc((x - r).toFloat(), (y - 2 * r).toFloat(), (x + r).toFloat(), y.toFloat(), from, sweep, true, paint)
        }
    }

    override fun light(x: Double, y: Double, rx: Double, ry: Double, color: String, alpha: Double, opacity: String) {
        if (alpha <= 0 || vals.num(opacity) == 0f) return
        val box = RectF((x - rx).toFloat(), (y - ry).toFloat(), (x + rx).toFloat(), (y + ry).toFloat())
        paint.color = faded(0xFF000000.toInt(), alpha.toFloat() * vals.num(opacity))
        paint.shader = oval(box, IntArray(Falloff.size) { faded(vals.color(color), Falloff[it].second) }, FloatArray(Falloff.size) { Falloff[it].first })
        canvas.drawOval(box, paint)
        paint.shader = null
    }

    private companion object {
        val Falloff = listOf(0f to 1f, .12f to .7f, .3f to .34f, .6f to .1f, 1f to 0f)
        val Moon: Path = PathParser.createPathFromPathData("M21 13.5A9.3 9.3 0 1 1 10.5 3A8 8 0 0 0 21 13.5Z")
        val BallSlices = listOf(
            Triple("#FFFFFF", 0f, 360f), Triple("#2F7DE1", -90f, 62f), Triple("#2F7DE1", 30f, 60f),
            Triple("#2F7DE1", 150f, 58f), Triple("#FFC93C", -28f, 58f), Triple("#FFC93C", 208f, 62f),
        )
    }
}

/** A front camera held high and tilted down. Projects the eye view again. */
class TiltedPen(private val to: WorldPen) : WorldPen {
    private val c = cos(27 * PI / 180)
    private val s = sin(27 * PI / 180)
    private val limit = 66 - FOCAL * .7 * c / s

    private fun turn(q: Poly): Poly = DoubleArray(q.size).also {
        for (i in q.indices step 2) {
            val x = (q[i] - 195) / FOCAL
            val y = (q[i + 1] - 66) / FOCAL
            val z = y * s + c
            it[i] = 195 + 250 * x / z
            it[i + 1] = 141 + 250 * (y * c - s) / z
        }
    }

    private fun clip(q: Poly): Poly = clipped(q) { _, y -> y - limit }
    private val horizon = turn(doubleArrayOf(0.0, 66.0))[1]

    override fun sky(horizon: Double) = to.sky(this.horizon)
    override fun ground(y: Double, color: String) = to.ground(horizon, color)
    override fun sun(x: Double, y: Double, r: Double, alpha: Double) = Unit
    override fun ball(x: Double, y: Double, r: Double, alpha: Double) = Unit
    override fun dot(x: Double, y: Double, r: Double, opacity: String, alpha: Double) {
        if (y > limit) turn(doubleArrayOf(x, y)).let { to.dot(it[0], it[1], r, opacity, alpha) }
    }
    override fun light(x: Double, y: Double, rx: Double, ry: Double, color: String, alpha: Double, opacity: String) {
        if (y - ry <= limit) return
        val q = turn(doubleArrayOf(x, y, x + 1, y, x, y + 1))
        to.light(q[0], q[1], rx * hypot(q[2] - q[0], q[3] - q[1]), ry * hypot(q[4] - q[0], q[5] - q[1]), color, alpha, opacity)
    }
    override fun poly(q: Poly, color: String, alpha: Double, opacity: String?) = to.poly(turn(clip(q)), color, alpha, opacity)
    override fun polys(list: List<Poly>, color: String, alpha: Double) = to.polys(list.map { turn(clip(it)) }, color, alpha)
    override fun line(q: Poly, color: String, width: Double, alpha: Double) {
        val seen = q.asSequence().chunked(2).filter { it[1] > limit }.flatten().toList().toDoubleArray()
        if (seen.size < 4) return
        val a = turn(doubleArrayOf(seen[0], seen[1]))
        val b = turn(doubleArrayOf(seen[0] + 1, seen[1]))
        to.line(turn(seen), color, width * hypot(b[0] - a[0], b[1] - a[1]), alpha)
    }
}

/** The part of a polygon where [side] is positive. */
private inline fun clipped(q: Poly, side: (Double, Double) -> Double): Poly {
    val out = DoubleArray(q.size * 2)
    var n = 0
    for (i in q.indices step 2) {
        val j = (i + 2) % q.size
        val a = side(q[i], q[i + 1])
        val b = side(q[j], q[j + 1])
        if (a >= 0) {
            out[n++] = q[i]
            out[n++] = q[i + 1]
        }
        if ((a >= 0) != (b >= 0)) {
            val t = a / (a - b)
            out[n++] = q[i] + (q[j] - q[i]) * t
            out[n++] = q[i + 1] + (q[j + 1] - q[i + 1]) * t
        }
    }
    return out.copyOf(n)
}

private inline fun map(q: Poly, to: (Double, Double, Int) -> Unit) {
    for (i in q.indices step 2) to(q[i], q[i + 1], i)
}

private const val NEAR = 6.0

/**
 * Draws the place through [camera]. [side] 0 is the eye view, 1 the side view. Everything flows with [distance],
 * so nothing jumps when the runner starts or stops. With [reversed] the ground flows backwards for a selfie.
 */
class EyePainter(
    private val world: World,
    private val place: String,
    private val vals: Vals,
    private val pen: WorldPen,
    private val camera: Camera,
    private val side: Double,
    distance: Double,
    time: Double,
    private val inTurn: Boolean,
    private val reversed: Boolean = false,
) {
    private val sn = sin(camera.angle)
    private val cs = cos(camera.angle)
    private val far = 1 - smooth(min(1.0, side / .45))
    private val near = if (inTurn) smooth(((side - .4) / .3).coerceIn(0.0, 1.0)) else 0.0
    private val travel = (distance - Motion.START) * if (reversed) -1 else 1
    private val scroll = Scroll(distance, time)
    private fun back(factor: Double, drift: Double) = (distanceNow * factor - timeNow * drift) % LOOP
    private val distanceNow = distance
    private val timeNow = time
    private val beach = place == "beach"
    private val layers = HashMap<Int, Double>().apply {
        put(0, if (reversed) back(.015, 5.0) else scroll.at(.015, 5.0))
        put(1, scroll.at(.02))
        put(2, when { reversed -> back(.09, 8.0); beach -> scroll.at(.09, 8.0); else -> scroll.at(.3) })
        put(3, if (reversed) back(.32, 0.0) else scroll.at(.32))
        put(4, scroll.at(.32))
        put(5, scroll.at(1.0))
        put(6, scroll.at(1.4))
        put(7, scroll.at(if (world.places[place]?.road == true) ROAD_FLOW else .76))
        put(8, scroll.at(.87))
    }
    private val waves = if (reversed) back(.09, 8.0) else scroll.at(.09, 8.0)
    private val map = world.places[place]
    private val sea = map == null || map.sea

    private fun layer(l: Int) = layers.getValue(l)

    private class Spot(val x: Double, val y: Double, val scale: Double, val depth: Double)

    private fun depth(x: Double, z: Double) = x * cs + (z + camera.distance) * sn

    private fun project(x: Double, z: Double, y: Double = 0.0): Spot {
        val d = depth(x, z)
        return Spot(195 + FOCAL * (x * sn - (z + camera.distance) * cs) / d, camera.horizon + FOCAL * (camera.height - y) / d, FOCAL / d, d)
    }

    private fun projected(q: Poly): Poly = DoubleArray(q.size).also { out ->
        map(q) { x, z, i -> project(x, z).let { out[i] = it.x; out[i + 1] = it.y } }
    }

    /** A polygon on the ground, the part behind the camera is cut off. */
    private fun flat(q: Poly): Poly = projected(clipped(q) { x, z -> depth(x, z) - NEAR })

    private fun sky(azimuth: Double, up: Double): DoubleArray? {
        val t = azimuth - camera.angle
        return if (abs(t) > 1.35) null else doubleArrayOf(195 - FOCAL * tan(t), camera.horizon + up)
    }

    private fun azimuth(x: Double) = PI / 2 - atan((x - 195) / FOCAL)

    /** Where a point of the side scene is on the ground. */
    private fun fromSide(q: Poly, dx: Double = 0.0, dy: Double = 0.0): Poly = DoubleArray(q.size).also { out ->
        map(q) { x, y, i ->
            val d = FOCAL * 134 / (y + dy - 169)
            out[i] = (x + dx - 195) * d / FOCAL
            out[i + 1] = d - 330
        }
    }

    private fun mod(a: Double) = ((a % LOOP) + LOOP) % LOOP

    /** Position of an object flowing through the eye view. Repeats over [period]. */
    private fun flow(x: Double, period: Double, margin: Double = 90.0) =
        margin + (((x - margin - travel) % period) + period) % period

    private fun fromLine(z: Double, color: String) =
        pen.poly(flat(doubleArrayOf(-60000.0, z, 0.0, z, 60000.0, z, 60000.0, -60000.0, -60000.0, -60000.0)), color, 1.0)

    private fun shoreHalf(edge: Poly, color: String) {
        val q = DoubleArray(edge.size + 8)
        q[0] = -60000.0
        q[1] = edge[1]
        edge.copyInto(q, 2)
        val n = edge.size + 2
        q[n] = 60000.0
        q[n + 1] = edge[edge.size - 1]
        q[n + 2] = 60000.0
        q[n + 3] = -60000.0
        q[n + 4] = -60000.0
        q[n + 5] = -60000.0
        pen.poly(flat(q), color, 1.0)
    }

    private fun sprite(name: String, x: Double, y: Double, k: Double, mirror: Double, alpha: Double) {
        if (k <= 0 || x < -260 * k - 60 || x > 450 + 260 * k) return
        val lean = vals.num("shA")
        val squash = vals.num("shB")
        val dark = vals.num("shO")
        world.shadows[name]?.takeIf { dark > 0 }?.let { q ->
            val o = DoubleArray(q.size)
            map(q) { px, py, i ->
                o[i] = x + (px + lean * py) * k
                o[i + 1] = y + squash * py * k
            }
            pen.poly(o, "#000000", alpha * dark)
        }
        for (part in world.sprites.getValue(name)) {
            val o = DoubleArray(part.points.size)
            map(part.points) { px, py, i ->
                o[i] = x + mirror * px * k
                o[i + 1] = y + py * k
            }
            if (part.width > 0) pen.line(o, part.color, part.width * k, alpha) else pen.poly(o, part.color, alpha)
        }
        if (name == "lamp") {
            pen.light(x + mirror * 34 * k, y + 3 * k, 95 * k, 13 * k, "gl", alpha, "oBeam")
            pen.light(x + mirror * 34 * k, y - 172 * k, 64 * k, 64 * k, "gl", alpha, "oLit")
        }
    }

    fun draw() {
        pen.sky(camera.horizon)
        skies()
        if (map != null) ridges(map)
        if (sea) hills()
        if (map != null) {
            if (far > 0) for (f in map.far) sky(f.azimuth, 1.0)?.let { sprite(f.name, it[0], it[1], f.scale, 1.0, far) }
            things(map, 1)
        }
        pen.ground(camera.horizon, map?.ground ?: "sea1")
        if (sea) shore()
        if (map != null) inland(map) else beach()
    }

    private fun skies() {
        for ((az, up, r) in EyeStars) if (far > 0) sky(az, up)?.let { pen.dot(it[0], it[1], r, "oStar", far) }
        if (near > 0) for ((x, y) in SideStars) sky(azimuth(x), y - 169)?.let { pen.dot(it[0], it[1], 1.4, "oStar", near) }
        if (far > 0) sky(atan((195 - vals.num("sunX")) / FOCAL), vals.num("sunY") - 66.0)?.let { pen.sun(it[0], it[1], 17.0, far) }
        if (near > 0) sky(azimuth(vals.num("mx").toDouble()), vals.num("my") - 169.0)?.let { pen.sun(it[0], it[1], 21.0, near) }
        fun cloud(at: DoubleArray, s: Double, alpha: Double) {
            val o = DoubleArray(world.cloud.size)
            map(world.cloud) { x, y, i ->
                o[i] = at[0] + x * s
                o[i + 1] = at[1] + y * s
            }
            pen.poly(o, "cloud", alpha, "oCloud")
        }
        if (far > 0) for ((az, up, s) in EyeClouds) sky((az - timeNow * .015 + 1).mod(2.0) - 1, up)?.let { cloud(it, s, far) }
        if (near > 0) for ((x, y, s) in SideClouds) {
            val u = mod(x + layer(0))
            sky(azimuth(if (u > 560) u - LOOP else u), y - 169)?.let { cloud(it, s, near) }
        }
    }

    private fun ridges(map: PlaceMap) {
        for (ridge in map.ridges) {
            fun strip(alpha: Double, at: (Double, Double) -> DoubleArray?) {
                val points = ArrayList<DoubleArray>()
                for (turn in 0..2) map(ridge.points) { x, y, _ -> at(x + turn * LOOP, y)?.let(points::add) }
                if (points.size < 2) return
                val o = DoubleArray(points.size * 2 + 4)
                o[0] = points.first()[0]
                o[1] = camera.horizon + 3
                points.forEachIndexed { i, p -> p.copyInto(o, 2 + i * 2) }
                o[o.size - 2] = points.last()[0]
                o[o.size - 1] = camera.horizon + 3
                pen.poly(o, ridge.color, alpha)
            }
            if (far > 0) strip(far) { x, y -> if (x > 1000) null else sky(map.azimuth - x / 440, y) }
            if (near > 0) strip(near) { x, y -> sky(azimuth(x - LOOP + layer(ridge.layer)), y) }
        }
    }

    private fun hills() {
        fun hill(q: Poly, alpha: Double, limit: Double, at: (Double, Double) -> DoubleArray?) {
            val o = DoubleArray(q.size)
            map(q) { x, y, i -> (at(x, y) ?: return).copyInto(o, i) }
            if (abs(o[0] - o[o.size - 2]) < limit) pen.poly(o, "hill", alpha)
        }
        hill(EyeHill, 1.0, Double.MAX_VALUE, ::sky)
        if (near > 0) for (h in world.hills) for (shift in listOf(0.0, LOOP)) {
            hill(h, near, 2500.0) { x, y -> sky(azimuth(x + layer(1) + shift), y) }
        }
    }

    private fun shore() {
        fromLine(1308.0, "sea2")
        fromLine(395.0, "sea3")
        val surf = scroll.surf
        fun calm(x: Double) = 1 + (max(0.0, abs(x - 195) - 240) / 420).pow(2)
        fun edge(dy: Double): Poly {
            val xs = (-700..1700 step 13).toList()
            val o = DoubleArray(xs.size * 2)
            xs.forEachIndexed { i, x ->
                val s = x - layer(3)
                o[i * 2] = x.toDouble()
                o[i * 2 + 1] = 266 + surf + dy - 6.5 * (.42 + .58 * side) * sin(s * 2 * PI / 130) / calm(x.toDouble())
            }
            return fromSide(o)
        }
        for ((row, size, period) in listOf(Triple(36.0, 2.5, 130.0), Triple(67.0, 3.5, 97.5))) {
            val q = ArrayList<Double>()
            for (x in -700..1500 step 13) {
                val y = 169 + row - size * (.3 + .7 * side) * sin((x - waves) * 2 * PI / period) / calm(x.toDouble())
                val g = fromSide(doubleArrayOf(x.toDouble(), y))
                val p = project(g[0], g[1])
                if (p.depth > 8) {
                    q += p.x
                    q += p.y
                }
            }
            pen.line(q.toDoubleArray(), "#FFFFFF", 2.6, .3)
        }
        if (map == null) {
            shoreHalf(edge(6.0), "foam")
            shoreHalf(edge(15.0), "wet")
            fromLine(18.0, "sand")
        }
    }

    /** An upright rectangle: a wall, the face of a building. */
    private fun upright(x0: Double, z0: Double, x1: Double, z1: Double, low: Double, high: Double): Poly {
        return face(listOf(Triple(x0, z0, low), Triple(x1, z1, low), Triple(x1, z1, high), Triple(x0, z0, high)))
    }

    /** A flat piece anywhere in the place, corners as x, z and height. The part behind the camera is cut off. */
    private fun face(c: List<Triple<Double, Double, Double>>): Poly {
        val o = ArrayList<Double>()
        for (i in c.indices) {
            val (ax, az, ay) = c[i]
            val (bx, bz, by) = c[(i + 1) % c.size]
            val a = depth(ax, az)
            val b = depth(bx, bz)
            fun add(x: Double, z: Double, y: Double) = project(x, z, y).let {
                o += it.x
                o += it.y
            }
            if (a >= NEAR) add(ax, az, ay)
            if ((a >= NEAR) != (b >= NEAR)) {
                val t = (NEAR - a) / (b - a)
                add(ax + (bx - ax) * t, az + (bz - az) * t, ay + (by - ay) * t)
            }
        }
        return o.toDoubleArray()
    }

    private fun inland(map: PlaceMap) {
        for (band in map.bands) fromLine(FOCAL * 134 / (band.y - 169) - 330, band.color)
        if (far > 0) roadMarks(map)
        if (map.facades) facades(map) else for (w in map.walls) pen.poly(upright(w.from, w.z, w.to, w.z, w.low, w.high), w.color, 1.0)
        if (sea && far > 0) {
            var x = 3510 - travel.mod(130.0)
            while (x > 60) {
                val q = project(x, 415.0)
                if (q.depth > 25) {
                    val w = 3 * q.scale
                    val top = q.y - 44 * q.scale
                    pen.poly(doubleArrayOf(q.x - w, q.y, q.x + w, q.y, q.x + w, top, q.x - w, top), "g8", far)
                }
                x -= 130
            }
        }
        puddlesAhead(if (map.road) "road" else "trail")
        decals(map, 7)
        puddles(map.road, 7)
        val near = map.near.map { Near(it.name, flow(it.x, 2700.0), it.z, it.scale) }
        val (front, behind) = near.partition { map.road && it.z in 0.0..Lane.Far.z }
        plants(behind)
        things(map, 2)
        things(map, 7)
        if (map.road) cars()
        plants(front)
        decals(map, 5)
        puddles(map.road, 5)
        things(map, 8)
        decals(map, 6)
        puddles(map.road, 6)
        things(map, 6)
    }

    private fun plants(near: List<Near>) {
        for (n in near.sortedByDescending { it.x }) {
            val alpha = (if (n.z > 0) far else 1.0) * ((2790 - n.x) / 300).coerceIn(0.0, 1.0)
            val q = project(n.x, n.z)
            if (alpha > 0 && q.depth > 25) sprite(n.name, q.x, q.y, q.scale * n.scale, 1.0, alpha)
        }
    }

    private fun cars() {
        for (lane in listOf(Lane.Far, Lane.Near)) for (n in 1 downTo -1) {
            val x = (lane.at(timeNow) + n * Lane.GAP) * if (reversed) -1 else 1
            val alpha = ((2500 - x) / 400).coerceIn(0.0, 1.0)
            if (alpha > 0 && x > -900) car(lane, x, if (lane.ahead != reversed) 1 else -1, alpha)
        }
    }

    /** A solid car: the outline of its side drawing pulled across the lane, then the drawing itself on the near side. */
    private fun car(lane: Lane, at: Double, dir: Int, alpha: Double) {
        val z0 = lane.z
        val z1 = lane.z + lane.width
        val shell = Shells.getValue(lane.sprite)
        fun corner(px: Double, z: Double, py: Double) = Triple(at + dir * px * Lane.SIZE, z, -py * Lane.SIZE)
        fun across(ax: Double, ay: Double, bx: Double, by: Double, from: Double, to: Double) =
            face(listOf(corner(ax, from, ay), corner(bx, from, by), corner(bx, to, by), corner(ax, to, ay)))
        val end = shell.points[shell.points.size - 2]
        pen.poly(across(-end - 4, 0.0, end + 4, 0.0, z0 - 5, z1 + 5), "#000000", alpha * .22)
        // The headlights fall on the road ahead of the car. Many faint layers leave no edge.
        for (n in 1..BEAM) pen.poly(
            flat(puddle(at + dir * (end + 110) * Lane.SIZE, (z0 + z1) / 2, 125 * Lane.SIZE * n / BEAM, lane.width * .62 * n / BEAM, 20, false)), "gl", alpha / BEAM, "oBeam",
        )
        // The camera is at the start of x. The end of the car that points there is seen, the other is hidden by it.
        val seen = if (at * dir > 0) -1 else 1
        for (z in listOf(z0, z1 - 16)) pen.poly(across(seen * 70.0, 0.0, seen * 70.0, -20.0, z, z + 16), "gt", alpha)
        val sheets = shell.colors.indices.sortedByDescending { abs(at + dir * shell.points[it * 2] * Lane.SIZE) }
        for (i in sheets) {
            val (ax, ay, bx, by) = shell.points.slice(i * 2..i * 2 + 3)
            // Turned away from the camera. The outline runs from the back over the roof to the front.
            val toward = (by - ay) * (-at * dir / Lane.SIZE - ax) - (bx - ax) * (-camera.height / Lane.SIZE - ay)
            if (toward > 0) pen.poly(across(ax, ay, bx, by, z0, z1), shell.colors[i], alpha)
        }
        val plate = seen * (end + 1)
        if (abs(at) > end * Lane.SIZE) {
            if (lane.sprite == "van" && seen < 0) pen.poly(across(plate, -78.0, plate, -50.0, z0 + 10, z1 - 10), "gw", alpha)
            for (z in listOf(z0 + 5, z1 - 23)) pen.poly(across(plate, -35.0, plate, -25.0, z, z + 18), if (seen > 0) "gl" else "gr", alpha)
        }
        for (part in world.sprites.getValue(lane.sprite)) {
            pen.poly(face(List(part.points.size / 2) { corner(part.points[it * 2], z0, part.points[it * 2 + 1]) }), part.color, alpha)
        }
        // The end of the car that faces the camera shines.
        if (abs(at) > end * Lane.SIZE) for (z in listOf(z0 + 14, z1 - 14)) {
            val q = project(at + dir * plate * Lane.SIZE, z, 30 * Lane.SIZE)
            if (q.depth > 40) (30 * Lane.SIZE * q.scale).let { pen.light(q.x, q.y, it, it, if (seen > 0) "gl" else "gr", alpha, "oLit") }
        }
    }

    /** Outline of a car from the back over the roof to the front, with the colour of each piece. */
    private class Shell(val points: List<Double>, val colors: List<String>)

    private fun roadMarks(map: PlaceMap) {
        for ((_, row) in map.roadDecals.groupBy { it.points[1] }) {
            val xs = row.map { it.points[0] }.sorted()
            val period = if (row.size > 1) row.size * (xs[1] - xs[0]) else 0.0
            for (d in row) {
                val shift = if (row.size < 3) 0.0 else flow(d.points[0], period, -160.0) - d.points[0]
                pen.poly(flat(DoubleArray(d.points.size) { d.points[it] + if (it % 2 == 0) shift else 0.0 }), d.color, far)
            }
        }
    }

    private fun facades(map: PlaceMap) {
        if (far <= 0) return
        class Front(val from: Double, val to: Double, val seed: Double, val wall: Wall)
        val fronts = listOf(-1.0, 1.0).flatMap { sg ->
            val row = map.walls.filter { sign(it.z) == sg }
            val low = row.minOf { it.from }
            val period = row.maxOf { it.to } - low + 40
            row.map {
                val shift = flow(it.to, period, 10.0) - it.to
                Front(it.from + shift, it.to + shift, it.from, it)
            }
        }.sortedByDescending { it.from }
        for (f in fronts) {
            val w = f.wall
            val h = w.high
            pen.poly(upright(f.from, w.z, f.from, w.z + sign(w.z) * 300, 0.0, h), w.color + "d", far)
            pen.poly(upright(f.from, w.z, f.to, w.z, 0.0, h), w.color, far)
            val columns = min(7, Math.round((f.to - f.from) / 90).toInt())
            val rows = Math.round(h / 66).toInt()
            val lit = ArrayList<Poly>()
            val dark = ArrayList<Poly>()
            for (i in 0 until columns) for (j in 0 until rows) {
                val dx = (f.to - f.from) / columns
                val dy = (h - 34) / rows
                val u = upright(f.from + dx * (i + .2), w.z, f.from + dx * (i + .8), w.z, 30 + dy * (j + .2), 30 + dy * (j + .75))
                if (u.size >= 6) (if (noise(f.seed + i * 7 + j * 13) > .45) lit else dark) += u
            }
            if (lit.isNotEmpty()) pen.polys(lit, "gl", far)
            if (dark.isNotEmpty()) pen.polys(dark, "gw", far)
        }
    }

    private fun things(map: PlaceMap, l: Int) {
        if (near <= 0) return
        for (t in map.side) if (t.layer == l) {
            val u = mod(t.x + layer(l))
            for (v in listOf(u + LOOP, u, u - LOOP)) if (v > -420 && v < 1400) {
                val g = fromSide(doubleArrayOf(v, t.y))
                val q = project(g[0], g[1])
                if (q.depth > 25) sprite(t.name, q.x, q.y, q.scale * t.scale * (g[1] + 330) / FOCAL, 1.0, near)
            }
        }
    }

    private fun decals(map: PlaceMap, l: Int) {
        if (near <= 0) return
        for (d in map.decals) if (d.layer == l) for (o in Shifts) sideGround(d.points, layer(l) + o, 0.0, d.color, d.opacity, 60.0)
    }

    private fun sideGround(q: Poly, dx: Double, dy: Double, color: String, opacity: String? = null, margin: Double = 60.0) {
        var left = Double.MAX_VALUE
        var right = -Double.MAX_VALUE
        map(q) { x, _, _ ->
            left = min(left, x + dx)
            right = max(right, x + dx)
        }
        if (right > -margin && left < 460) pen.poly(flat(fromSide(q, dx, dy)), color, near, opacity)
    }

    private fun puddle(x: Double, y: Double, r: Double, r2: Double, n: Int = 16, blob: Boolean = true) = DoubleArray(n * 2) {
        val i = it / 2
        val a = i * 2 * PI / n
        if (it % 2 == 0) x + r * cos(a) * if (blob) 1 + .14 * sin(i * 2.4) else 1.0 else y + r2 * sin(a)
    }

    private fun puddlesAhead(kind: String) {
        if (kind == "road" && vals.num("oTrk") > 0) for (t in world.tracks) {
            val z1 = FOCAL * 134 / (t[0] - 169) - 330
            val z2 = FOCAL * 134 / (t[1] - 169) - 330
            pen.poly(flat(doubleArrayOf(-900.0, z1, 9000.0, z1, 9000.0, z2, -900.0, z2)), "trk", 1.0, "oTrk")
        }
        if (far > 0 && vals.num("oPud") > 0) for (p in world.eyePuddles.getValue(kind)) {
            pen.poly(flat(puddle(flow(p.x, 1900.0, -150.0), p.y, p.r, p.r2)), "pud", far, "oPud")
        }
    }

    private fun puddles(road: Boolean, l: Int) {
        if (near <= 0) return
        if (vals.num("oPud") > 0) for (p in world.sidePuddles.getValue(if (road) "road" else "trail")) if (p.layer == l) for (o in Shifts) {
            val v = p.x + layer(l) + o
            if (v > -90 && v < 480) pen.poly(flat(fromSide(puddle(v, p.y, p.r, p.r2))), "pud", near, "oPud")
        }
        if (l == 5 && vals.num("oTrk") > 0) for ((x, y) in world.steps) {
            val v = mod(x + layer(5))
            if (v < 172) pen.poly(flat(fromSide(puddle(v, y, 9.0, 2.4, 8, false))), "trk", near, "oTrk")
        }
    }

    private fun beach() {
        puddlesAhead("trail")
        puddles(false, 5)
        puddles(false, 6)
        if (far > 0) for (i in 0 until 9) {
            pen.poly(flat(puddle(flow(150.0 + i * 95, 855.0, -40.0), if (i % 2 == 1) -16.0 else 4.0, 13.0, 5.0, 12, false)), "wet", far)
        }
        fun palm(x: Double, z: Double, s: Double, alpha: Double, mirror: Double) {
            val q = project(x, z)
            if (q.depth < 25 || alpha <= 0) return
            val k = q.scale * s
            world.palm.forEachIndexed { n, b ->
                val o = DoubleArray(b.size)
                map(b) { px, py, i ->
                    o[i] = q.x + mirror * px * k
                    o[i + 1] = q.y + py * k
                }
                pen.line(o, if (n == 0) "trunk" else "frond", 8 * k, alpha)
            }
        }
        val palms = EyePalms.map { doubleArrayOf(flow(it[0], 2400.0), it[1], it[2], it[3]) }
        for ((x, z, s, m) in palms.sortedByDescending { it[0] }) {
            palm(x, z, s, far * ((2490 - x) / 250).coerceIn(0.0, 1.0), m)
        }
        if (near <= 0) return
        for ((x, y, s) in SidePalms) {
            val u = mod(x + layer(4))
            for (v in listOf(u, u - LOOP)) if (v > -120 && v < 510) {
                val g = fromSide(doubleArrayOf(v, y))
                palm(g[0], g[1], s * (g[1] + 330) / FOCAL, near, 1.0)
            }
        }
        for (o in listOf(0.0, LOOP)) {
            val l5 = layer(5) + o
            val l6 = layer(6) + o
            sideGround(world.stars[0], l5, 0.0, "#FF8E72")
            sideGround(world.stars[1], l6, 0.0, "#FF8E72")
            sideGround(doubleArrayOf(18.0, 0.0, 168.0, 0.0, 150.0, 46.0, 0.0, 46.0), l6 + 70, 392.0, "#F4F1EA")
            for (x in listOf(0.0, 50.0, 100.0)) {
                sideGround(doubleArrayOf(18 + x, 0.0, 42 + x, 0.0, 24 + x, 46.0, x, 46.0), l6 + 70, 392.0, "#E5484D")
            }
            for ((x, y, w) in Ripples) sideGround(doubleArrayOf(x, y - 2, x + w, y - 2, x + w, y + 2, x, y + 2), l5, 0.0, "wet")
            val x = 410 + l6
            if (x > -60 && x < 450) {
                val g = fromSide(doubleArrayOf(x + 4, 502.0))
                val q = project(g[0], g[1])
                if (q.depth > 25) pen.ball(q.x, q.y, 32 * q.scale * (g[1] + 330) / FOCAL, near)
            }
        }
    }

    companion object {
        private val Shifts = listOf(-LOOP, 0.0, LOOP)
        private val EyeStars = listOf(
            Triple(.5, -44.0, 1.5), Triple(.2, -54.0, 1.3), Triple(-.15, -36.0, 1.5), Triple(.3, -126.0, 1.5),
            Triple(-.05, -186.0, 1.5), Triple(-.38, -156.0, 1.3), Triple(.4, -256.0, 1.5),
        )
        private val SideStars = listOf(38.0 to 96.0, 60.0 to -52.0, 206.0 to -34.0, 330.0 to -60.0, 92.0 to 30.0)
        private val EyeClouds = listOf(Triple(-.02, -34.0, .62), Triple(.42, -120.0, 1.0), Triple(-.25, -170.0, 1.2))
        private val SideClouds = listOf(
            Triple(50.0, 86.0, 1.1), Triple(190.0, 66.0, .8), Triple(300.0, 104.0, 1.25),
            Triple(450.0, 74.0, 1.0), Triple(570.0, 100.0, 1.3), Triple(690.0, 70.0, .85),
        )
        private val EyeHill = doubleArrayOf(
            .13, 1.0, .05, -14.0, -.04, -28.0, -.12, -30.0, -.2, -22.0, -.3, -34.0, -.45, -38.0, -.62, -26.0, -.8, 1.0,
        )
        private val EyePalms = listOf(
            doubleArrayOf(2300.0, -460.0, 3.3, 1.0), doubleArrayOf(1500.0, -460.0, 3.1, -1.0),
            doubleArrayOf(1000.0, -470.0, 3.0, 1.0), doubleArrayOf(640.0, -390.0, 2.8, -1.0),
        )
        private val SidePalms = listOf(Triple(560.0, 302.0, 1.85), Triple(120.0, 300.0, 2.1))
        private const val BEAM = 12
        private val Shells = mapOf(
            "car" to Shell(
                listOf(-97.0, -14.0, -97.0, -36.0, -58.0, -43.0, -34.0, -66.0, 22.0, -67.0, 50.0, -43.0, 96.0, -31.0, 97.0, -14.0),
                listOf("k1d", "k1", "gw", "k1", "gw", "k1", "k1d"),
            ),
            "van" to Shell(
                listOf(-100.0, -14.0, -100.0, -84.0, -94.0, -90.0, 44.0, -90.0, 70.0, -50.0, 96.0, -42.0, 100.0, -14.0),
                listOf("k2d", "k2", "k2", "gw", "k2", "k2d"),
            ),
        )
        private val Ripples = listOf(
            Triple(20.0, 326.0, 34.0), Triple(150.0, 312.0, 22.0), Triple(300.0, 340.0, 46.0),
            Triple(480.0, 324.0, 30.0), Triple(620.0, 314.0, 20.0),
        )

        /** Transform that projects the flat side drawing through [camera]. `null` when it is behind the camera. */
        fun runnerPlane(camera: Camera): Matrix? {
            val sn = sin(camera.angle)
            val cs = cos(camera.angle)
            val a0 = -195 * cs + camera.distance * sn
            if (a0 + 100 * cs <= 12) return null
            val v = doubleArrayOf(
                195 * cs + FOCAL * sn, 0.0, 195 * a0 + FOCAL * (-195 * sn - camera.distance * cs),
                camera.horizon * cs, FOCAL, camera.horizon * a0 + FOCAL * (camera.height - 453),
                cs, 0.0, a0,
            )
            return Matrix().apply { setValues(FloatArray(9) { (v[it] / FOCAL).toFloat() }) }
        }
    }
}
