package dev.kipmusic.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.sp
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Settings
import dev.kipmusic.device.Release
import dev.kipmusic.device.UpdateNow
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.device.UpdateStage.*
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class UpdateStripTest : ScreenTestBase() {
    private val release = Release("0.13.0", "f", 40_000_000, null, "p")

    @Test
    fun `every step from the download on is shown above the menus`() {
        assertEquals(setOf(Loading, Loaded, Installing, Asking, Broken, NoSpace), UpdateStage.entries.filter { UpdateNow(it, release).underway }.toSet())
        assertTrue(!UpdateNow(Loading).underway)
    }

    @Test
    fun `the strip stands right above the menus and leads to the update`() {
        var opened = 0
        design(Settings(style = AppStyle.Classic)) {
            PhoneFrame(null, tab = Tab.Home, above = { UpdateStrip(UpdateNow(Loading, release, 10_000_000)) { opened++ } }) { KipText("page", 16.sp) }
        }
        val strip = rule.onNodeWithText("Version 0.13.0 is downloading").assertIsDisplayed()
        rule.onNodeWithText("25%", substring = true).assertIsDisplayed()
        val menus = rule.onNodeWithText("Calendar").getUnclippedBoundsInRoot()
        assertTrue(strip.getUnclippedBoundsInRoot().bottom < menus.top)
        strip.performClick()
        assertEquals(1, opened)
    }
}
