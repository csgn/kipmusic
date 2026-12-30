package dev.kipmusic.ui

import androidx.core.graphics.get
import android.graphics.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import dev.kipmusic.R
import dev.kipmusic.shot
import dev.kipmusic.testContext
import androidx.core.graphics.createBitmap
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The start screen of the app, like a phone turning on. */
class BootTest : ScreenTestBase() {
    private var ready by mutableStateOf(false)
    private var taps = 0

    private fun boot(animated: Boolean = true) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().clickable { taps++ })
            Boot(ready, animated)
        }
    }

    private fun shown() = rule.onAllNodes(androidx.compose.ui.test.hasText("kipmusic")).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `it stays until everything is loaded and takes the touches`() {
        boot()
        rule.mainClock.advanceTimeBy(5_000)
        rule.onNodeWithText("kipmusic").assertIsDisplayed()
        rule.shot("Boot")
        rule.onRoot().performTouchInput { click() }
        assertEquals(0, taps)
        rule.runOnUiThread { ready = true }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(false, shown())
        rule.onRoot().performTouchInput { click() }
        rule.mainClock.advanceTimeBy(100)
        assertEquals(1, taps)
    }

    private fun road() = rule.onNode(androidx.compose.ui.test.hasProgressBarRangeInfo(androidx.compose.ui.semantics.ProgressBarRangeInfo.Indeterminate)).fetchSemanticsNode().boundsInRoot

    private fun lit(color: Int) = maxOf(android.graphics.Color.red(color), android.graphics.Color.green(color), android.graphics.Color.blue(color)) > 128

    /** The bright points of the logo, above the road. */
    private fun logo(): Set<Pair<Int, Int>> {
        val all = rule.onRoot().captureToImage().asAndroidBitmap()
        val name = road().top.toInt()
        return buildSet { for (y in name - 400 until name step 2) for (x in 0 until all.width step 2) if (lit(all.getPixel(x, y))) add(x to y) }
    }

    private fun alike(a: Set<Pair<Int, Int>>, b: Set<Pair<Int, Int>>) = a.count(b::contains) / (a + b).size.toFloat()

    @Test
    fun `the note runs while the app loads`() {
        boot()
        rule.mainClock.advanceTimeByFrame()
        val still = logo()
        rule.mainClock.advanceTimeBy(1_000)
        val looks = List(8) { i -> rule.mainClock.advanceTimeBy(64); rule.shot("BootRun$i"); logo() }
        assertTrue(looks.zipWithNext().all { (a, b) -> alike(a, b) < .97f }, "the legs stand still")
        assertTrue(looks.any { alike(it, still) < .7f }, "the steps are too small")
    }

    @Test
    fun `the feet stand on the loading bar`() {
        boot()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(road().top, logo().maxOf { it.second }.toFloat(), 4f)
    }

    @Test
    fun `the note starts from the look of the app icon`() {
        boot()
        rule.mainClock.advanceTimeByFrame()
        rule.shot("BootStill")
        val still = logo()
        val side = (200 * rule.density.density).toInt()
        val icon = createBitmap(side, side)
        val part = testContext.getDrawable(R.drawable.ic_launcher_on)!!
        part.setBounds(0, 0, side, side)
        part.draw(Canvas(icon))
        val points = buildSet { for (y in 0 until side) for (x in 0 until side) if (lit(icon[x, y])) add(x to y) }
        val (left, top) = points.minOf { it.first } to points.minOf { it.second }
        val (l, t) = still.minOf { it.first } to still.minOf { it.second }
        // The corners may differ by a point.
        val best = (-2..2).maxOf { dx -> (-2..2).maxOf { dy ->
            alike(points.map { (x, y) -> (x - left + l + dx) to (y - top + t + dy) }.filter { (x, y) -> x % 2 == l % 2 && y % 2 == t % 2 }.toSet(), still)
        } }
        assertTrue(best > .93f, "$best")
    }

    @Test
    fun `it does not flash by when loading is fast`() {
        ready = true
        boot()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(true, shown())
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(false, shown())
    }

    @Test
    fun `without animations it leaves as soon as loading ends`() {
        ready = true
        boot(animated = false)
        rule.mainClock.advanceTimeBy(100)
        assertEquals(false, shown())
    }
}
