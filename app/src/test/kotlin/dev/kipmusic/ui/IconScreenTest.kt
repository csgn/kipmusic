package dev.kipmusic.ui

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.IconBack
import dev.kipmusic.data.IconLook
import dev.kipmusic.data.IconShoe
import dev.kipmusic.data.Settings
import dev.kipmusic.shot
import dev.kipmusic.testContext
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The page where the colours of the app icon are chosen. */
class IconScreenTest : ScreenTestBase() {
    private fun icon(look: IconLook) = testContext.packageManager.getActivityInfo(ComponentName(testContext, look.door), PackageManager.MATCH_DISABLED_COMPONENTS)
        .loadIcon(testContext.packageManager) as AdaptiveIconDrawable

    private fun picture(side: Int, draw: (Canvas) -> Unit): Bitmap = createBitmap(side, side).also { draw(Canvas(it)) }

    @Test
    fun `the colours are chosen one by one`() {
        var look by mutableStateOf(IconLook())
        phone(Settings(style = AppStyle.Classic)) { IconScreen(look, { look = it }) {} }
        rule.shot("IconPage")
        rule.onNodeWithContentDescription("Shoes: blue").assertIsSelected()
        rule.onNodeWithContentDescription("Shoes: yellow").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Icon background: purple").performScrollTo().performClick()
        assertEquals(IconLook(IconShoe.Yellow, IconBack.Purple), look)
        rule.shot("IconPageChosen")
    }

    @Test
    fun `the page shows what the phone will show`() {
        var look by mutableStateOf(IconLook())
        rule.setContent { NoteIcon(look, Modifier.size(144.dp).testTag("icon")) }
        for (i in IconShoe.entries.indices) {
            look = IconLook(IconShoe.entries[i], IconBack.entries[i % IconBack.entries.size])
            rule.waitForIdle()
            val seen = rule.onNodeWithTag("icon").captureToImage().asAndroidBitmap()
            val side = seen.width
            val real = picture(side) { c ->
                // The phone cuts the middle two thirds out of both layers.
                val out = side / 4
                for (part in listOf(icon(look).background, icon(look).foreground)) { part.setBounds(-out, -out, side + out, side + out); part.draw(c) }
            }
            var off = 0
            var all = 0
            for (y in side / 6 until side * 5 / 6 step 2) for (x in side / 6 until side * 5 / 6 step 2) {
                val (a, b) = seen[x, y] to real[x, y]
                all++
                if (abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b)) > 60) off++
            }
            assertTrue(off < all * .02, "$look: $off of $all")
        }
    }

    @Test
    fun `nothing of the note is cut off and the background is whole`() {
        for (shoe in IconShoe.entries) {
            val front = picture(216) { c -> icon(IconLook(shoe)).foreground.apply { setBounds(0, 0, 216, 216) }.draw(c) }
            for (y in 0 until 216) for (x in 0 until 216) if (Color.alpha(front[x, y]) > 40) assertTrue(hypot(x - 107.5, y - 107.5) < 71, "$shoe $x $y")
        }
        for (back in IconBack.entries) {
            val behind = picture(108) { c -> icon(IconLook(back = back)).background.apply { setBounds(0, 0, 108, 108) }.draw(c) }
            for (y in 0 until 108 step 9) for (x in 0 until 108 step 9) assertEquals(255, Color.alpha(behind[x, y]), "$back")
        }
    }

    @Test
    fun `every icon can be looked at`() {
        rule.setContent { Column { IconShoe.entries.forEach { shoe -> Row { IconBack.entries.forEach { NoteIcon(IconLook(shoe, it), Modifier.size(48.dp)) } } } } }
        rule.shot("IconAll")
    }
}
