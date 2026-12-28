package dev.kipmusic.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import dev.kipmusic.core.HeadsetAction.Back15
import dev.kipmusic.core.HeadsetAction.Forward15
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals

class HeadsetScreenTest : ScreenTestBase() {
    private var map by mutableStateOf(HeadsetMap())

    private fun show(fontScale: Float = 1f) = rule.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            HeadsetScreen(map, { map = it }, {})
        }
    }

    @Test
    fun `gorev secilir ve varsayilana doner`() {
        show()
        rule.shot("Kulaklik")
        rule.onNodeWithText("Sonraki şarkı").assertIsSelected()
        click("15 sn ileri")
        assertEquals(HeadsetMap(double = Forward15), map)
        rule.onNodeWithText("15 sn ileri").assertIsSelected()
        click("15 sn geri")
        assertEquals(HeadsetMap(Forward15, Back15), map)
        click("Varsayılana dön")
        assertEquals(HeadsetMap(), map)
    }

    @Test
    fun `yazi buyutulunce tasma yok`() {
        show(fontScale = 2f)
        rule.shot("KulaklikBuyuk")
        rule.onNodeWithText("Varsayılana dön").performScrollTo().assertIsDisplayed()
    }
}
