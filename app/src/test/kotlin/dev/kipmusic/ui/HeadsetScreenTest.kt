package dev.kipmusic.ui

import dev.kipmusic.ui.scene.SceneState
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
        CompositionLocalProvider(LocalScene provides SceneState(), LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
            HeadsetScreen(map, { map = it }, {})
        }
    }

    @Test
    fun `an action is chosen and reset to default`() {
        show()
        rule.shot("Headset")
        rule.onNodeWithText("Next song").assertIsSelected()
        click("15 s forward")
        assertEquals(HeadsetMap(double = Forward15), map)
        rule.onNodeWithText("15 s forward").assertIsSelected()
        click("15 s back")
        assertEquals(HeadsetMap(Forward15, Back15), map)
        click("Back to default")
        assertEquals(HeadsetMap(), map)
    }

    @Test
    fun `nothing overflows with larger text`() {
        show(fontScale = 2f)
        rule.shot("HeadsetLarge")
        rule.onNodeWithText("Back to default").performScrollTo().assertIsDisplayed()
    }
}
