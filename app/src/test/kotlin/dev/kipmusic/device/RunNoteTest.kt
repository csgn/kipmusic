package dev.kipmusic.device

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import dev.kipmusic.R
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.Place
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Sun
import dev.kipmusic.core.Trail
import dev.kipmusic.core.Weather
import dev.kipmusic.data.Settings
import dev.kipmusic.localized
import dev.kipmusic.song
import dev.kipmusic.testContext
import dev.kipmusic.ui.Kit
import dev.kipmusic.ui.scene.NoteArt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The notification as the phone opens it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS-w360dp-h780dp-night-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RunNoteTest {
    private val now = RunNow(1, Goal(GoalType.Distance, 5000.0), meters = 2140.0, activeSec = 750)
    private val song = PlayerUi(song("Night road").copy(artist = "Kip"), playing = true)

    private fun art(place: Place = Place.Forest, weather: Weather = Weather.Clear, hour: Double = 13.0) =
        NoteArt.draw(Kit, Settings(stage = Stage(place = place)), weather, Sun(7.0, 19.0), hour)

    private fun note(now: RunNow = this.now, music: PlayerUi = song, language: String = "en", art: NoteArt? = art(), moving: Boolean = true) =
        runNote(localized(language), Settings(), now, music, art, moving).build()

    private fun localized(language: String) = testContext.localized(language)

    @Suppress("DEPRECATION")
    private fun open(note: Notification, big: Boolean = true, width: Int = 253): View {
        val density = testContext.resources.displayMetrics.density
        val parent = FrameLayout(testContext)
        val view = (if (big) note.bigContentView else note.contentView).apply(testContext, parent)
        view.measure(View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        return view
    }

    private fun shot(view: View, name: String, ground: Int = Color.rgb(24, 24, 24)): Bitmap {
        val out = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(out).apply { drawColor(ground) })
        File("build/shots").mkdirs()
        File("build/shots/Note-$name.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return out
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()
    private fun View.shows(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    /** Middle of the runner in shares of the card. */
    private fun View.runnerAt(): Float {
        val runner = findViewById<View>(R.id.note_runner).parent as View
        return (runner.left + runner.width / 2f) / findViewById<View>(R.id.note_card).width
    }

    @Test
    fun `the open notification shows the run in the scenery`() {
        val view = open(note())
        assertEquals("2.14 km", view.text(R.id.note_distance))
        assertEquals("5:50 /km, 42%", view.text(R.id.note_rate))
        assertEquals("Night road, Kip", view.text(R.id.note_song))
        val time = view.findViewById<Chronometer>(R.id.note_time)
        assertTrue(abs(SystemClock.elapsedRealtime() - time.base - 750_000) < 1_500)
        assertTrue(view.height <= 200 * testContext.resources.displayMetrics.density, "${view.height}")
        shot(view, "open")
        shot(open(note(), big = false), "closed")
    }

    @Test
    fun `the runner crosses the picture with the goal`() {
        val places = listOf(0.0, 2500.0, 5000.0, 9000.0).map { open(note(now.copy(meters = it))).runnerAt() }
        assertTrue(places[0] < .13f && places[1] in .45f.. .55f && places[2] > .85f, "$places")
        assertEquals(places[2], places[3])
        // A free run has no end, the runner stays in the middle.
        assertEquals(.5f, open(note(now.copy(goal = Goal(GoalType.Free, 0.0)))).runnerAt(), .02f)
    }

    @Test
    fun `the runner stands during a break and when animations are off`() {
        assertTrue(open(note()).shows(R.id.note_runner))
        val still = open(note(now.copy(paused = true)))
        assertTrue(!still.shows(R.id.note_runner) && still.shows(R.id.note_still))
        assertEquals("Resume run", still.findViewById<View>(R.id.note_hold).contentDescription)
        shot(still, "break")
        assertTrue(!open(note(moving = false)).shows(R.id.note_runner))
    }

    @Test
    fun `without music there are no music keys`() {
        val view = open(note(music = PlayerUi()))
        for (id in listOf(R.id.note_song, R.id.note_previous, R.id.note_play, R.id.note_next)) assertTrue(!view.shows(id))
        shot(view, "no-music")
    }

    @Test
    fun `the notification works before the picture is ready`() {
        val view = open(note(art = null))
        assertEquals("2.14 km", view.text(R.id.note_distance))
        assertTrue(!view.shows(R.id.note_runner) && !view.shows(R.id.note_still))
    }

    @Test
    fun `the steps differ and the pictures stay small enough for the phone`() {
        val art = art()
        assertEquals(8, art.steps.size)
        for ((a, b) in art.steps.zipWithNext()) assertTrue(!a.sameAs(b))
        // The phone warns at two megabytes.
        assertTrue(art.road(.4f).allocationByteCount + art.still.allocationByteCount + art.steps.sumOf { it.allocationByteCount } < 1_600_000)
        assertNotEquals(true, art.road(.1f).sameAs(art.road(.9f)))
    }

    @Test
    fun `the notification fits in every language and looks right in every place`() {
        for (language in listOf("en", "tr", "de", "es")) for (paused in listOf(false, true)) {
            val view = open(note(now.copy(meters = 21_140.0, activeSec = 7_550, paused = paused), language = language), width = 240)
            val distance = view.findViewById<View>(R.id.note_distance)
            assertTrue(distance.right < (view.findViewById<View>(R.id.note_time).parent as View).left, language)
            if (paused) shot(view, "lang-$language")
        }
        Place.entries.forEachIndexed { i, place ->
            val weather = listOf(Weather.Clear, Weather.Snow, Weather.Rain, Weather.Clear, Weather.Fog, Weather.Cloud)[i % 6]
            shot(open(note(art = art(place, weather, listOf(13.0, 9.0, 16.0, 22.0, 12.0, 18.8)[i % 6])), width = 288), "place-$place")
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h780dp-notnight-420dpi")
    fun `the keys are light on a light phone`() {
        assertEquals(0xFF17181C.toInt(), testContext.getColor(R.color.note_ink))
        shot(open(note()), "light", Color.rgb(248, 248, 250))
        shot(open(note(), big = false), "light-closed", Color.rgb(248, 248, 250))
    }

    @Test
    fun `the goal flag stays in the picture on a narrow phone`() {
        val card = shot(open(note(now.copy(meters = 9_000.0)), width = 240), "flag")
        val density = testContext.resources.displayMetrics.density
        // The pole is white and stands behind the runner, seen under the shoe, eight hundredths before the edge.
        val row = (105 * density).toInt()
        val from = (card.width * .88f).toInt()
        assertTrue((from until card.width - 6).any { card.getPixel(it, row) == Color.WHITE })
    }

    @Test
    fun `the key of the run is a small round icon with a name for screen readers`() {
        val pictures = listOf(false, true).map { paused ->
            for (big in listOf(true, false)) {
                val view = open(note(now.copy(paused = paused)), big)
                val hold = view.findViewById<View>(R.id.note_hold)
                assertEquals(hold.height, hold.width)
                assertEquals(view.findViewById<View>(R.id.note_play).width, hold.width)
                assertEquals(if (paused) "Resume run" else "Pause run", hold.contentDescription)
            }
            shot(open(note(now.copy(paused = paused))), "key-$paused")
        }
        // The icons of pausing and going on differ.
        val box = open(note()).findViewById<View>(R.id.note_hold).let { IntArray(it.width * it.height) to it }
        fun Bitmap.key() = box.first.clone().also { getPixels(it, 0, box.second.width, 0, height - box.second.height, box.second.width, box.second.height) }.toList()
        assertNotEquals(pictures[0].key(), pictures[1].key())
    }

    @Test
    fun `the closed notification has the two most needed keys`() {
        val view = open(note(), big = false)
        assertEquals("Pause run", view.findViewById<View>(R.id.note_hold).contentDescription)
        assertEquals("Pause music", view.findViewById<View>(R.id.note_play).contentDescription)
        assertTrue(view.height <= 48 * testContext.resources.displayMetrics.density)
        assertNull(note().actions)
    }

    private val trail = (Trail() + (41.0 to 29.0) + (41.01 to 29.0) + (41.02 to 29.0)).noted(1, "Rest here")
    private val underWay = now.copy(trail = trail, next = trail.checkpoints[0], nextMeters = 450.0)

    @Test
    fun `the next checkpoint and the way to it stand in both forms`() {
        val open = open(note(underWay))
        assertEquals("0.45 km, Rest here", open.text(R.id.note_stop))
        // The pace is told as before.
        assertEquals("5:50 /km, 42%", open.text(R.id.note_rate))
        assertTrue(open.height <= 200 * testContext.resources.displayMetrics.density, "${open.height}")
        shot(open, "stop")
        val closed = open(note(underWay), big = false)
        assertEquals("0.45 km, Rest here", closed.text(R.id.note_stop))
        assertTrue(!closed.shows(R.id.note_rate))
        assertTrue(closed.height <= 48 * testContext.resources.displayMetrics.density)
        shot(closed, "stop-closed")
        assertEquals("0.45 km, Rest here", note(underWay).extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals("1,10 km, Ziel", open(note(underWay.copy(next = trail.checkpoints[1], nextMeters = 1100.0), language = "de")).text(R.id.note_stop))
    }

    @Test
    fun `reaching a checkpoint is told in the notification`() {
        assertEquals("Rest here reached", open(note(underWay.copy(next = trail.checkpoints[1], reached = trail.checkpoints[0]))).text(R.id.note_stop))
        assertEquals("Route completed", open(note(underWay.copy(next = null, reached = trail.checkpoints[1]))).text(R.id.note_stop))
    }

    @Test
    fun `a run without a route has no checkpoint in its notification`() {
        for (run in listOf(now, underWay.copy(next = null))) for (big in listOf(true, false)) {
            val view = open(note(run), big)
            assertTrue(!view.shows(R.id.note_stop_row) && view.shows(R.id.note_rate))
        }
    }
}
