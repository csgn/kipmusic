package dev.kipmusic.core.figure

import dev.kipmusic.core.Body
import dev.kipmusic.core.Dye
import dev.kipmusic.core.Look
import dev.kipmusic.core.Motion
import dev.kipmusic.core.Pick
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FigureTest {
    private val figure = Figure.read(ByteBuffer.wrap(File("../app/src/main/assets/scene/figure.bin").readBytes()))

    private fun running(kmh: Double, seconds: Double = 0.0) = Motion().apply { snap(kmh); var t = 0.0; while (t < seconds) { step(.01, kmh); t += .01 } }

    @Test
    fun `every look finds its parts in every view`() {
        val missing = Pick.entries.flatMap { pick -> pick.options.flatMap { one -> Pick.Head.options.map { hat -> Look().with(Pick.Head, hat).with(pick, one) } } }
            .flatMap { look -> Hand.entries.flatMap { hand -> Gaze.entries.flatMap { dress(look, hand, it) } } }.toSet() - figure.parts.keys
        assertEquals(emptySet(), missing)
    }

    @Test
    fun `points are drawn by bones that exist and weights add up to one`() {
        for ((name, part) in figure.parts) {
            assertTrue(part.indices.all { it in 0 until part.count }, name)
            for (i in 0 until part.count) {
                assertTrue((0 until 4).all { part.bone(i, it) < BONES }, name)
                assertEquals(1f, (0 until 4).map { part.weight(i, it) }.sum(), .01f, name)
            }
        }
    }

    @Test
    fun `long sleeves bend at the elbow with the arm`() {
        for (top in listOf(2, 3, 7, 8)) {
            val part = figure.parts.getValue("top$top")
            for (bone in listOf(Bone.ForeArm, Bone.ForeArmL)) {
                val cuff = (0 until part.count).count { i -> (0 until 4).any { part.bone(i, it) == bone.ordinal && part.weight(i, it) > .95f } }
                assertTrue(cuff > 100, "top$top $bone: $cuff")
            }
        }
    }

    @Test
    fun `a headscarf covers hair and earrings and a pattern is only for plain tops`() {
        val scarf = dress(Look().with(Pick.Head, 4).with(Pick.Hair, 2).with(Pick.Jewel, 15), Hand.Fist, Gaze.Ahead)
        assertTrue(scarf.none { it.startsWith("hair") || it == "ring" || it == "neckl" })
        assertTrue("watch" in scarf)
        val plain = palette(Look().with(Pick.Top, 8).with(Pick.Pattern, 2))
        val striped = palette(Look().with(Pick.Top, 0).with(Pick.Pattern, 2))
        fun FloatArray.paint(i: Int) = toList().subList(i * 4, i * 4 + 3)
        // Point material 34 is under a stripe only.
        assertEquals(plain.paint(32), plain.paint(34))
        assertNotEquals(striped.paint(32), striped.paint(34))
    }

    @Test
    fun `chosen colours reach the figure`() {
        val a = palette(Look())
        for (dye in Dye.entries.filter { it != Dye.Glove && it != Dye.Glass }) assertNotEquals(a.toList(), palette(Look().with(dye, 0x3FA65A)).toList(), dye.name)
        assertNotEquals(palette(Look().with(Pick.Glove, 1)).toList(), palette(Look().with(Pick.Glove, 1).with(Dye.Glove, 0x3FA65A)).toList())
    }

    /** The ground flows by as much as the standing foot moves back. */
    @Test
    fun `the standing foot does not slide`() {
        for (kmh in listOf(4.0, 9.0, 11.0, 15.0)) {
            val m = running(kmh)
            var last: Pair<P3, Double>? = null
            var seen = 0
            repeat(400) {
                m.step(.002, kmh)
                val pose = poseOf(m, 0f)
                val foot = pose.legs[0]
                val low = foot.sole().minOf { it.y }
                assertTrue(low > -.035f, "$kmh: the foot is $low under the ground")
                val spot = foot.ankle
                last?.let { (before, distance) ->
                    val flat = abs(foot.toe.y) < .02f
                    if (flat && low < .02f) {
                        seen++
                        val slip = (spot.z - before.z) * SIDE_SCALE + (m.distance - distance)
                        assertTrue(abs(slip) < .35, "$kmh: slips $slip")
                    }
                }
                last = spot to m.distance
            }
            assertTrue(seen > 3, "$kmh $seen")
        }
    }

    @Test
    fun `limbs keep their length and the hands stay away from the body`() {
        for (kmh in listOf(0.0, 3.0, 5.0, 8.0, 10.6, 16.0)) repeat(20) { i ->
            val pose = poseOf(running(kmh, i * .037), 0f)
            for (s in 0..1) {
                val leg = pose.legs[s]
                assertEquals(THIGH, (leg.knee - leg.hip).length, .002f)
                assertEquals(SHIN, (leg.ankle - leg.knee).length, .002f)
                val arm = pose.arms[s]
                assertEquals(UPPER, (arm.elbow - arm.shoulder).length, .002f)
                assertEquals(FORE, (arm.wrist - arm.elbow).length, .002f)
                val out = if (s == 0) -arm.wrist.x else arm.wrist.x
                assertTrue(out > .15f || arm.wrist.z > .24f, "$kmh $i $s ${arm.wrist}")
            }
        }
    }

    @Test
    fun `the pose moves without jumps`() {
        for (kmh in listOf(0.0, 4.0, 10.6, 16.0)) for (selfie in listOf(0f, 1f)) {
            val m = running(kmh)
            var last = bones(poseOf(m, selfie), Body())
            repeat(300) {
                m.step(.004, kmh)
                val now = bones(poseOf(m, selfie), Body())
                // Every bone but the eyes, which close quickly.
                val jump = (0 until BONES * 16).filter { it / 16 != Bone.Eyes.ordinal }.maxOf { abs(now[it] - last[it]) }
                assertTrue(jump < .16f, "$kmh $selfie: $jump")
                last = now
            }
        }
    }

    @Test
    fun `a heavier runner is wider and a taller one higher`() {
        fun size(body: Body): Pair<Float, Float> {
            val picture = Painter(figure).draw(Look(), poseOf(running(0.0), 0f), body, Shot.front(300, 400, 100f, 150f, 360f), Hand.Fist)
            return picture.columns(180..230) to picture.rows()
        }
        val (wide, high) = size(Body())
        assertTrue(size(Body(172, 110.0)).first > wide * 1.1f)
        assertTrue(size(Body(195, 90.0)).second > high * 1.03f)
    }

    /** The place in the picture is the same for the engine and the painter, both use [Shot.at]. */
    @Test
    fun `the side camera puts the feet where the scenery wants them`() {
        val shot = Shot.side(390, 844, 1f, 190f, 503f)
        val (x, y) = shot.at(P3(0f, 0f, 0f))
        assertEquals(190f, x, .5f)
        assertEquals(503f, y, .5f)
        val top = shot.at(P3(0f, 3f, 0f)).second
        assertEquals(3 * SIDE_SCALE, 503.0 - top, 12.0)
        assertTrue(shot.at(P3(0f, 0f, 1f)).first > 230f, "the runner looks to the right")
    }

    @Test
    fun `the selfie turns by finger from the front to the back and the arm comes down`() {
        val front = selfieAt(0f)
        val back = selfieAt(3.14f)
        assertEquals(1f, front.first)
        assertEquals(0f, back.first)
        assertEquals(Gaze.Ahead, front.second.gaze)
        assertEquals(Gaze.Right, selfieAt(-1.4f).second.gaze)
        assertEquals(Gaze.Left, selfieAt(1.4f).second.gaze)
    }

    private fun selfieAt(turn: Float) = selfiePart(turn) to Shot.selfie(342, 408, 1f, 170f, 165f, turn)

    @Test
    fun `the painter draws a solid runner with a soft shadow`() {
        val picture = Painter(figure).draw(Look(), poseOf(running(10.6), 0f), Body(), Shot.side(300, 300, 1.4f, 150f, 280f), Hand.Fist)
        val alphas = picture.pixels.map { it ushr 24 }
        val solid = alphas.count { it == 255 }
        assertTrue(solid in 9_000..40_000, "$solid")
        assertTrue(alphas.count { it in 20..110 } > 400)
        val top = Look()[Dye.Top]
        fun far(c: Int) = listOf(16, 8, 0).maxOf { abs((c ushr it and 255) - (top ushr it and 255)) }
        assertTrue(picture.pixels.count { it ushr 24 == 255 && far(it) < 26 } > 700)
    }

    @Test
    fun `the eyes close for a moment`() {
        val open = (0..420).map { i -> Motion().apply { snap(0.0); repeat(i) { step(.01, 0.0) } }.let { poseOf(it, 1f).eyes } }
        assertTrue(open.min() < .4f && open.count { it == 1f } > 350)
    }

    private fun Picture.columns(rows: IntRange): Float = rows.map { y -> (0 until width).count { pixels[y * width + it] ushr 24 == 255 } }.average().toFloat()
    private fun Picture.rows(): Float = (0 until height).count { y -> (0 until width).any { pixels[y * width + it] ushr 24 == 255 } }.toFloat()
}
