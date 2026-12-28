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
    fun `kucuk simge de en az 44 dp dokunulur`() {
        rule.setContent { IconKey(KipIcons.Back, "Geri", {}, iconSize = 16.dp) }
        rule.onNodeWithContentDescription("Geri").assertTouchHeightIsEqualTo(48.dp).assertTouchWidthIsEqualTo(48.dp)
    }

    @Test
    fun `tus basilinca calisir`() {
        var clicks = 0
        rule.setContent { Pill("Tamam", { clicks++ }, background = Kip.Accent) }
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `parcalarin gorunumu`() {
        rule.setContent {
            Column(Modifier.fillMaxSize().background(Kip.Bg).padding(20.dp), Arrangement.spacedBy(12.dp)) {
                ScreenTitle("Müzik ekle", "Şarkı ğüşıöç İĞÜŞÖÇ", onBack = {})
                Pill("Müzik ekle", {}, Modifier.height(46.dp), Kip.Accent, KipIcons.Plus)
                Pill("Telefondan dosya seç", {}, Modifier.fillMaxWidth().height(56.dp), Kip.Card2, KipIcons.File)
                Row {
                    listOf(
                        KipIcons.Play, KipIcons.Pause, KipIcons.Next, KipIcons.Previous, KipIcons.Shuffle, KipIcons.Repeat,
                    ).forEach { IconKey(it, "simge", {}) }
                }
                Row {
                    listOf(KipIcons.Heart, KipIcons.HeartFull, KipIcons.Plus, KipIcons.File, KipIcons.Back, KipIcons.More, KipIcons.List)
                        .forEach { IconKey(it, "simge", {}) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (id in 0L..4L) SongCover(id, null, Modifier.size(60.dp))
                }
                listOf(400, 500, 600, 700).forEach { KipText("Sabah Ayazı $it", 24.sp, it) }
            }
        }
        rule.shot("parts")
    }
}
