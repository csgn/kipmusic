package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.PHONE
import dev.kipmusic.shot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PartsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `even a small icon has a 44 dp touch area`() {
        rule.setContent { IconKey(KipIcons.Back, "Back", {}, iconSize = 16.dp) }
        rule.onNodeWithContentDescription("Back").assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
    }

    @Test
    fun `a key works when pressed`() {
        var clicks = 0
        rule.setContent { Pill("Done", { clicks++ }, background = Kip.Accent) }
        rule.onNodeWithText("Done").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `look of the parts`() {
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Kip.Bg).padding(20.dp), Arrangement.spacedBy(12.dp)) {
                ScreenTitle("Add music", "Song fgjpqy ABQ", onBack = {})
                Pill("Add music", {}, Modifier.height(46.dp), Kip.Accent, KipIcons.Plus)
                Pill("Pick files from phone", {}, Modifier.fillMaxWidth().height(56.dp), Kip.Card2, KipIcons.File)
                Row {
                    listOf(
                        KipIcons.Play, KipIcons.Pause, KipIcons.Next, KipIcons.Previous, KipIcons.Shuffle, KipIcons.Repeat,
                    ).forEach { IconKey(it, "icon", {}) }
                }
                Row {
                    listOf(KipIcons.Heart, KipIcons.HeartFull, KipIcons.Plus, KipIcons.File, KipIcons.Back, KipIcons.More, KipIcons.List)
                        .forEach { IconKey(it, "icon", {}) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (id in 0L..4L) SongCover(id, null, Modifier.size(60.dp))
                }
                listOf(400, 500, 600, 700).forEach { KipText("Morning Frost $it", 24.sp, it) }
            }
        }
        rule.shot("parts")
    }
}
