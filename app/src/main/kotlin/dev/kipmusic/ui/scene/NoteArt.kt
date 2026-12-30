package dev.kipmusic.ui.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import dev.kipmusic.core.Motion
import dev.kipmusic.core.Place
import dev.kipmusic.core.Sun
import dev.kipmusic.core.Weather
import dev.kipmusic.data.Settings

/** Pictures of the run notification: the scenery, the steps of the runner and the runner standing. */
class NoteArt private constructor(private val scenery: Bitmap, val steps: List<Bitmap>, val still: Bitmap, private val accent: Int) {

    /** The scenery with the road to the flag, covered up to [part]. Without a goal there is no road. */
    fun road(part: Float?): Bitmap {
        if (part == null) return scenery
        val out = scenery.copy(Bitmap.Config.RGB_565, true)
        val c = Canvas(out)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 9f; strokeCap = Paint.Cap.ROUND }
        val end = WIDE - EDGE
        val at = EDGE + (end - EDGE) * part.coerceIn(0f, 1f)
        line.color = 0x73000000
        c.drawLine(EDGE, ROAD, end, ROAD, line)
        line.color = accent
        c.drawLine(EDGE, ROAD, at, ROAD, line)
        flag(c, end)
        return out
    }

    private fun flag(c: Canvas, x: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND }
        c.drawLine(x, ROAD, x, ROAD - 92, paint)
        paint.color = accent
        c.drawPath(Path().apply { moveTo(x + 2, ROAD - 92); lineTo(x + 46, ROAD - 76); lineTo(x + 2, ROAD - 58); close() }, paint)
    }

    companion object {
        private const val STEPS = 8

        /** The part of the side camera on the card. The scenery repeats after 780 units, so it is not wider. */
        private const val PANEL = 390
        private const val WIDE = 2 * PANEL
        private const val TALL = 303
        private const val TOP = 64f

        /** Room at both ends of the road, half of the runner's picture. */
        private const val EDGE = 65f
        private const val ROAD = 288f

        /** The picture of the runner around the feet at (190, 303). */
        private const val STEP_W = 130
        private const val STEP_H = 195

        /** [check] runs before every picture and stops the work by throwing. */
        fun draw(kit: SceneKit, settings: Settings, live: Weather, sun: Sun, hour: Double, check: () -> Unit = {}): NoteArt {
            val stage = settings.stage
            val weather = stage.weather ?: live
            val shown = stage.part?.let(sun::hourOf) ?: hour
            fun vals(weather: Weather) = kit.world.vals(settings.look, settings.theme, stage.place, weather, sun, shown, settings.body)
            val runner = vals(Weather.Clear)
            fun step(speed: Double, at: Int): Bitmap {
                check()
                val motion = Motion()
                motion.snap(speed)
                // One whole cycle of the two legs is one second long here.
                while (motion.time < CYCLE * at / STEPS - 1e-6) motion.step(CYCLE / STEPS, speed)
                return Bitmap.createBitmap(STEP_W, STEP_H, Bitmap.Config.ARGB_8888).also {
                    val c = Canvas(it)
                    c.translate(STEP_W / 2f - 190, STEP_H - 12f - 303)
                    val pose = sidePose(motion, Weather.Clear, false)
                    for (name in listOf("bg", "bg2")) pose.alphas[name] = 0f
                    kit.drawings.drawFile(c, SceneKit.SIDE, runner, pose)
                }
            }
            return NoteArt(
                scenery(kit, vals(weather), weather, stage.place), List(STEPS) { step(SPEED, it) }, step(0.0, 0), accentOn(settings.theme.accent),
            )
        }

        private const val SPEED = 10.0

        /** Seconds in which both legs step once at [SPEED]. */
        private const val CYCLE = 120.0 / 167

        /** Time between two steps shown, in milliseconds. */
        val FRAME_MS = (CYCLE * 1000 / STEPS).toInt()

        private fun scenery(kit: SceneKit, vals: Vals, weather: Weather, place: Place): Bitmap {
            val out = Bitmap.createBitmap(WIDE, TALL, Bitmap.Config.RGB_565)
            val c = Canvas(out)
            val motion = Motion()
            for (i in 0..1) {
                val pose = sidePose(motion, weather, place == Place.Road || place == Place.City)
                pose.alphas["me"] = 0f
                if (i == 1) {
                    // The second half goes on where the first one ends.
                    for (name in LAYERS) pose.moves[name]?.preTranslate(-PANEL.toFloat(), 0f)
                    vals.nums["oCel"] = 0f
                }
                c.save()
                c.clipRect(i * PANEL, 0, (i + 1) * PANEL, TALL)
                c.translate(i * PANEL.toFloat(), -TOP)
                kit.drawings.drawFile(c, SceneKit.SIDE, vals, pose)
                c.restore()
            }
            // White text is readable on this in every weather.
            val shade = Paint().apply { shader = LinearGradient(0f, 0f, 0f, TALL * .62f, 0x99000000.toInt(), 0, Shader.TileMode.CLAMP) }
            c.drawRect(0f, 0f, WIDE.toFloat(), TALL.toFloat(), shade)
            return out
        }

        private val LAYERS = listOf("l0", "l1", "l2", "l3", "l4", "l5", "l6", "o1", "o2", "o5", "o6", "o7", "o8", "o9", "c1", "c2")
    }
}
