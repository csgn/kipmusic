package dev.kipmusic.ui

import dev.kipmusic.data.AppStyle
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.key
import org.robolectric.annotation.Config
import dev.kipmusic.data.ScreenSize
import java.time.LocalDate
import dev.kipmusic.core.weekOf
import dev.kipmusic.core.Week
import dev.kipmusic.core.RunFacts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.graphics.toPixelMap
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Settings
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunNow
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What moves between two states of a screen, with animations on and the clock moved by hand. */
class MovesTest : ScreenTestBase() {
    private var mode by mutableStateOf(RunMode.Normal)
    private var now by mutableStateOf(RunNow(1, Goal(GoalType.Distance, 6000.0), 3420.0, 1180, 1200, kmh = 10.4))

    private fun moving(content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalScene provides scene, LocalAnimated provides true, LocalFmt provides Fmt(LocalResources.current, Settings(style = AppStyle.Phone, firstPerson = true), today)) { DesignSize(content) }
        }
        rule.mainClock.advanceTimeBy(1_000)
    }

    private fun running() = moving {
        RunScreen(now, mode, PlayerUi(a, ListRef.All, true, 84_000, 217_000), "All songs", SaidCommands(), "Moda, Istanbul", null, null, 20, RunActions(mode = { mode = it }))
    }

    private fun change(block: () -> Unit) {
        rule.runOnUiThread(block)
        rule.waitForIdle()
    }

    private fun picture() = rule.onRoot().captureToImage().toPixelMap().buffer.copyOf()
    private fun apart(a: IntArray, b: IntArray) = a.indices.count { a[it] != b[it] }

    @Test
    fun `the picture blurs while the camera of the editor turns around`() {
        moving { WardrobeScreen(WardrobeMode.Clothes, false, {}, {}) }
        // Hard edges where only the picture is.
        fun edges(): Int {
            val map = rule.onRoot().captureToImage().toPixelMap()
            return (130 until 560 step 4).sumOf { y -> (20 until map.width - 20).count { x -> kotlin.math.abs(map[x, y].green - map[x + 1, y].green) > .12f } }
        }
        val sharp = edges()
        rule.onNodeWithContentDescription("Flip camera").performClick()
        rule.mainClock.advanceTimeBy(110)
        rule.shot("Flip-Blur")
        val half = edges()
        assertTrue(half < sharp / 3, "$half of $sharp edges are still sharp")
        rule.mainClock.advanceTimeBy(1_500)
        rule.shot("Flip-After")
    }

    @Test
    fun `an untouched run goes to full screen by itself`() {
        running()
        rule.mainClock.advanceTimeBy(IDLE_MS - 3_000)
        assertEquals(RunMode.Normal, mode)
        // A touch starts the wait again.
        rule.onRoot().performTouchInput { click(percentOffsetOf(.3f, .97f)) }
        rule.mainClock.advanceTimeBy(IDLE_MS - 3_000)
        assertEquals(RunMode.Normal, mode)
        rule.mainClock.advanceTimeBy(4_000)
        assertEquals(RunMode.Full, mode)
    }

    @Test
    fun `a waiting recap catches the eye until it is opened`() {
        val week = LocalDate.of(2026, 12, 21)
        var recap by mutableStateOf<Week?>(weekOf(listOf(RunFacts(week, 7, 5000.0, 1800, 300, "clear")), week))
        moving { HomeScreen(5, null, HERE, null, recap, PlayerUi(), { _, _ -> }, {}) }
        val first = picture()
        rule.mainClock.advanceTimeBy(700)
        assertTrue(apart(first, picture()) > 500)
        change { recap = null }
        rule.mainClock.advanceTimeBy(1_000)
        val still = picture()
        rule.mainClock.advanceTimeBy(700)
        assertEquals(0, apart(still, picture()))
    }

    @Test
    fun `a break keeps its keys on the screen`() {
        now = now.copy(paused = true)
        running()
        rule.mainClock.advanceTimeBy(IDLE_MS * 2)
        assertEquals(RunMode.Normal, mode)
    }

    @Test
    fun `full screen opens and closes in steps`() {
        running()
        for (to in listOf(RunMode.Full, RunMode.Normal)) {
            val before = picture()
            change { mode = to }
            rule.mainClock.advanceTimeBy(130)
            val middle = picture()
            rule.shot("Moves-$to")
            rule.mainClock.advanceTimeBy(1_000)
            val after = picture()
            assertTrue(apart(before, middle) > 5_000 && apart(middle, after) > 5_000, "$to ${apart(before, middle)} ${apart(middle, after)}")
        }
        rule.onNodeWithContentDescription("Lock screen").assertIsDisplayed()
    }

    @Test
    fun `the full screen keys leave room for the bars`() {
        for (paused in listOf(false, true)) {
            change { now = now.copy(paused = paused) }
            if (!paused) { mode = RunMode.Full; running() }
            rule.mainClock.advanceTimeBy(1_000)
            rule.shot(if (paused) "BarsFullBreak" else "BarsFull")
            val above = rule.onNodeWithText(if (paused) "Time paused" else "Pause run", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val music = rule.onNodeWithContentDescription("Pause music").fetchSemanticsNode().boundsInRoot
            // The key is 100 high and the bars rise up to 15 above it.
            assertTrue(music.top - above.bottom >= music.height * 15 / 100, "$paused $above $music")
        }
    }

    @Test
    fun `the keys travel between the panel and the column`() {
        var folded by mutableStateOf(false)
        moving { RunScreen(now, RunMode.Normal, PlayerUi(a, ListRef.All, false, 84_000, 217_000), "All songs", SaidCommands(), "Moda, Istanbul", null, null, 20, RunActions(fold = { folded = it }), folded) }
        fun places() = listOf("Previous song", "Play music", "Next song").map { rule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
        for (to in listOf(true, false)) {
            val before = places()
            change { folded = to }
            val seen = mutableListOf(before)
            repeat(40) {
                rule.mainClock.advanceTimeBy(16)
                seen += places()
                if (it == 11) rule.shot("Folding-$to")
            }
            val after = places()
            assertTrue(before.zip(after).all { (a, b) -> (a.center - b.center).getDistance() > 100 }, "$before $after")
            // No key jumps, and none runs over another one.
            val jump = seen.zipWithNext().maxOf { (a, b) -> a.zip(b).maxOf { (k, l) -> (k.center - l.center).getDistance() } }
            assertTrue(jump < rule.onRoot().fetchSemanticsNode().size.height / 8f, "a jump of $jump")
            val worst = seen.maxOf { at -> listOf(0 to 1, 1 to 2, 0 to 2).maxOf { (i, j) -> at[i].intersect(at[j]).let { minOf(it.width, it.height) } } }
            assertTrue(worst < 12, "$to: the keys overlap by $worst")
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h640dp-xhdpi")
    fun `the keys stay apart on a short phone in every size`() {
        var folded by mutableStateOf(false)
        var size by mutableStateOf(ScreenSize.Large)
        rule.setContent {
            CompositionLocalProvider(LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(LocalResources.current, Settings(style = AppStyle.Phone, size = size, firstPerson = true), today)) {
                // The size is chosen in the settings, so the run screen always opens anew with it.
                key(size) {RunScreen(now, RunMode.Normal, PlayerUi(a), "All songs", SaidCommands(), "Moda, Istanbul", null, null, 20, RunActions(), folded) }
            }
        }
        for (one in ScreenSize.entries) for (down in listOf(false, true)) {
            change { size = one; folded = down }
            rule.shot("Short-$one-$down")
            val at = listOf("Take a photo or video", "Record podcast", "Next song", "Play music", "Previous song", if (down) "Make the panel large" else "Make the panel small")
                .map { rule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
            for (i in at.indices) for (j in 0 until i) assertTrue(!at[i].deflate(2f).overlaps(at[j]), "$one $down: $i and $j overlap, $at")
        }
    }

    @Test
    fun `the panel follows the finger`() {
        var folded by mutableStateOf(false)
        moving { RunScreen(now, RunMode.Normal, PlayerUi(a), "All songs", SaidCommands(), "Moda, Istanbul", null, null, 20, RunActions(fold = { folded = it }), folded) }
        fun handle() = rule.onNodeWithContentDescription("Make the panel", substring = true)
        val first = handle().fetchSemanticsNode().boundsInRoot.top
        handle().performTouchInput { down(center); repeat(4) { moveBy(Offset(0f, 30f)) } }
        rule.mainClock.advanceTimeBy(32)
        val held = handle().fetchSemanticsNode().boundsInRoot.top
        assertTrue(held - first in 60f..121f, "$first $held")
        // Let go before the middle, it goes back up.
        handle().performTouchInput { moveBy(Offset(0f, -60f), 600); up() }
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(first, handle().fetchSemanticsNode().boundsInRoot.top)
        assertEquals(false, folded)
    }

    @Test
    fun `bars grow out of the music key only while music plays`() {
        var playing by mutableStateOf(true)
        moving { RunScreen(now, RunMode.Normal, PlayerUi(a, ListRef.All, playing, 84_000, 217_000), "All songs", SaidCommands(), "Moda, Istanbul", null, null, 20, RunActions()) }
        // The corners outside the round key show the bars, its inside does not.
        fun key(text: String) = rule.onNodeWithContentDescription(text).captureToImage().toPixelMap().let { map ->
            val part = map.width / 5 until map.width * 4 / 5
            IntArray(part.count() * part.count()) { map[part.first + it % part.count(), part.first + it / part.count()].toArgb() }
        }
        val first = picture()
        val inside = key("Pause music")
        rule.mainClock.advanceTimeBy(300)
        rule.shot("Bars")
        assertTrue(apart(first, picture()) > 500)
        assertEquals(0, apart(inside, key("Pause music")))
        change { playing = false }
        rule.mainClock.advanceTimeBy(1_000)
        val still = picture()
        rule.mainClock.advanceTimeBy(300)
        assertEquals(0, apart(still, picture()))
    }

    @Test
    fun `a panel slides in and out`() {
        var open by mutableStateOf(false)
        moving { Popup(open) { Sheet("Panel", { open = false }) { KipText("Inside", androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp), 600) } } }
        rule.onNodeWithText("Panel").assertDoesNotExist()
        change { open = true }
        rule.mainClock.advanceTimeBy(64)
        val first = rule.onNodeWithText("Panel").getUnclippedBoundsInRoot().top
        rule.mainClock.advanceTimeBy(1_000)
        val rest = rule.onNodeWithText("Panel").getUnclippedBoundsInRoot().top
        assertTrue(first > rest, "$first $rest")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.waitForIdle()
        val full = picture()
        rule.mainClock.advanceTimeBy(100)
        assertTrue(apart(full, picture()) > 1_000)
        assertEquals(false, open)
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("Panel").assertDoesNotExist()
    }

    private fun androidx.compose.ui.test.TouchInjectionScope.percentOffsetOf(x: Float, y: Float) = Offset(width * x, height * y)
}
