package dev.kipmusic.ui

import android.content.pm.ActivityInfo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import dev.kipmusic.MainActivity
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunNow
import dev.kipmusic.shot
import org.junit.Test
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** On a wide screen the app does not stretch, it stands in the middle as an upright phone. One dp is two pixels. */
class TabletTest : ScreenTestBase() {
    private fun area(): Pair<Rect, Rect> {
        design { Box(Modifier.fillMaxSize().testTag("screen")) }
        return rule.onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot to rule.onRoot().fetchSemanticsNode().boundsInRoot
    }

    private fun centered(width: Float, height: Float) {
        val (screen, window) = area()
        assertTrue(abs(screen.width - width * 2) <= 2 && abs(screen.height - height * 2) <= 2, "$screen")
        assertTrue(abs(screen.center.x - window.center.x) <= 2 && abs(screen.center.y - window.center.y) <= 2, "$screen $window")
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1280dp-xhdpi")
    fun `on an upright tablet it is phone sized and centred`() = centered(430f, 932f)

    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-land-xhdpi")
    fun `it stays upright on a sideways tablet`() = centered(430f, 800f)

    @Test
    @Config(qualifiers = "en-rUS-w1024dp-h600dp-land-xhdpi")
    fun `the proportions are kept on a low tablet`() = centered(337.5f, 600f)

    @Test
    fun `it fills the screen on a phone`() = centered(390f, 844f)

    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-land-xhdpi")
    fun `home screen on a tablet`() {
        phone(bare = true) { HomeScreen(5, null, HERE, null, null, PlayerUi(), { _, _ -> }, {}) }
        rule.shot("Tablet")
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1280dp-xhdpi")
    fun `run on a tablet`() {
        val none = RunActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        design { RunScreen(RunNow(1, Goal(GoalType.Free, null), 3420.0, 1180, 1200, kmh = 10.4), RunMode.Normal, PlayerUi(), "", SaidCommands(), "Moda, Istanbul", null, null, 20, none) }
        rule.shot("TabletRun")
    }

    @Test
    fun `the screen stays upright when a phone is turned`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)
    }

    @Test
    @Config(qualifiers = "en-rUS-w1280dp-h800dp-land-xhdpi")
    fun `a tablet can be turned`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }
}
