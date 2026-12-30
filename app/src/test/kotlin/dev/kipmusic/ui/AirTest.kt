package dev.kipmusic.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Weather
import dev.kipmusic.core.contrast
import dev.kipmusic.core.weekOf
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Backdrop
import dev.kipmusic.data.Settings
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.Sky
import dev.kipmusic.device.SkyHour
import dev.kipmusic.shot
import dev.kipmusic.ui.scene.Air
import dev.kipmusic.ui.scene.airOf
import dev.kipmusic.ui.scene.flash
import dev.kipmusic.ui.scene.fallen
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AirTest : ScreenTestBase() {
    private fun Color.rgb() = toArgb() and 0xFFFFFF
    private fun every(check: (String, Air) -> Unit) {
        for (weather in Weather.entries) for (part in DayPart.entries) for (calm in listOf(false, true)) check("$weather $part calm=$calm", airOf(weather, part, calm = calm))
    }

    @Test
    fun `texts are readable in every weather at every hour`() = every { name, air ->
        fun ask(what: String, ink: Color, back: Color, least: Double) = contrast(ink.rgb(), back.rgb()).let { assertTrue(it >= least, "$name: $what $it") }
        for ((i, sky) in listOf(air.top, air.mid, air.low).withIndex()) {
            ask("white on sky $i", Color.White, sky, 4.5)
            ask("dim on sky $i", Kip.Dim, sky, 3.0)
        }
        ask("white on the far hill", Color.White, air.behind(air.far), 4.5)
        ask("white on the near hill", Color.White, air.behind(air.near), 4.5)
        ask("bar", air.barInk, air.bar, 4.5)
        ask("accent on card", Kip.Accent, air.card, 4.5)
        ask("dim on card", Kip.Dim, air.card, 6.0)
        ask("white on inner card", Color.White, air.inner, 6.0)
    }

    @Test
    fun `every weather has its own sky and calm is darker`() {
        for (part in DayPart.entries) assertEquals(Weather.entries.size, Weather.entries.map { airOf(it, part).top }.toSet().size, "$part")
        for (weather in Weather.entries) assertEquals(DayPart.entries.size, DayPart.entries.map { airOf(weather, it).top }.toSet().size, "$weather")
        every { name, air -> if (!air.calm) assertTrue(contrast(airOf(air.weather, air.part, calm = true).mid.rgb(), 0) < contrast(air.mid.rgb(), 0), name) }
    }

    @Test
    fun `without a known weather there is neither sun nor moon`() {
        for (part in DayPart.entries) airOf(Weather.Clear, part, known = false).let { assertEquals(0f to 0f, it.sun to it.moon) }
        assertEquals(1f, airOf(Weather.Clear, DayPart.Day).sun)
        assertEquals(1f, airOf(Weather.Clear, DayPart.Night).moon)
    }

    @Test
    fun `drops come back to the top and lightning is rare`() {
        for (i in 0..400) assertTrue(fallen(.4f, i * .1, 90f, 800f) in -40f..840f)
        assertTrue(fallen(.4f, .1, 90f, 800f) > fallen(.4f, .0, 90f, 800f))
        assertEquals(0f, flash(.0))
        val lit = (0 until 900).count { flash(it * .01) > 0 }
        assertTrue(lit in 20..100, "$lit")
        assertTrue((0 until 900).maxOf { flash(it * .01) } <= .25f)
    }

    private fun home(settings: Settings, sky: Sky? = Sky(Weather.Snow, -2.0, List(6) { SkyHour(1_798_472_400L + it * 3600, Weather.Snow, -2.0 - it) }), open: (Screen) -> Unit = {}) = design(settings) {
        PhoneFrame(null, tab = Tab.Home, front = true) {
            ClassicHome(5, sky, HERE, null, null, PlayerUi(a), weekOf(emptyList(), today.toLocalDate()), open, {})
        }
    }

    private fun pixels(): PixelMap { rule.waitForIdle(); return rule.onRoot().captureToImage().toPixelMap() }

    @Test
    fun `the classic style wears the weather from the sky to the menus`() {
        var backdrop by mutableStateOf(Backdrop.Vivid)
        val now = Settings(style = AppStyle.Classic)
        home(now)
        val tops = mutableSetOf<Int>()
        val bars = mutableSetOf<Int>()
        for (weather in Weather.entries) {
            rule.runOnUiThread { scene.stage = Stage(weather = weather, part = DayPart.Day) }
            val map = pixels()
            tops += map[2, 2].toArgb()
            bars += map[2, map.height - 3].toArgb()
            rule.shot("Air$weather")
        }
        assertEquals(Weather.entries.size, tops.size)
        assertTrue(Color.Black.toArgb() !in tops)
        assertTrue(bars.size >= 5, "$bars")
        for (part in listOf(DayPart.Dawn, DayPart.Dusk, DayPart.Night)) {
            rule.runOnUiThread { scene.stage = Stage(weather = if (part == DayPart.Night) Weather.Snow else Weather.Clear, part = part) }
            rule.waitForIdle()
            rule.shot("Air$part")
        }
        rule.runOnUiThread { scene.stage = Stage(weather = Weather.Snow, part = DayPart.Day) }
        val vivid = pixels()[2, 2]
        rule.runOnUiThread { scene.calm = true; backdrop = Backdrop.Calm }
        assertNotEquals(vivid, pixels()[2, 2])
        rule.shot("AirCalm")
    }

    @Test
    fun `the first page tells the weather on the sky and the coming hours below`() {
        val opened = mutableListOf<Screen>()
        home(Settings(style = AppStyle.Classic)) { opened += it }
        rule.onAllNodesWithText("-2°")[0].performClick()
        rule.onNodeWithText("Snow").assertExists()
        rule.onNodeWithText("The road may be slippery.").assertExists()
        rule.onNodeWithText("-5°").performScrollTo()
        assertEquals(listOf(Screen.Time), opened)
    }

    @Test
    fun `without a known weather the first page says so`() {
        home(Settings(style = AppStyle.Classic), sky = null)
        rule.onNodeWithText("Weather unknown", substring = true).assertExists()
    }

    @Test
    fun `the strength of the background is chosen in the classic style`() {
        var own by mutableStateOf(Settings(style = AppStyle.Classic))
        rule.setContent {
            CompositionLocalProvider(LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(androidx.compose.ui.platform.LocalResources.current, own, today)) {
                DesignSize { PhoneFrame(null) { SettingsScreen(true, HERE, { own = it(own) }, {}) } }
            }
        }
        rule.onNodeWithText("Weather background").assertExists()
        rule.onNodeWithText("Calm").performScrollTo().performClick()
        assertEquals(Backdrop.Calm, own.backdrop)
        own = own.copy(style = AppStyle.Phone)
        rule.onNodeWithText("Weather background").assertDoesNotExist()
    }
}
