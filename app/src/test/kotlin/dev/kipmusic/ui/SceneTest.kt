package dev.kipmusic.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Dye
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.Look
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Place
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Sun
import dev.kipmusic.core.Weather
import dev.kipmusic.shot
import dev.kipmusic.testContext
import dev.kipmusic.ui.scene.BackView
import dev.kipmusic.ui.scene.EyeView
import dev.kipmusic.ui.scene.SceneKit
import dev.kipmusic.ui.scene.SceneState
import dev.kipmusic.ui.scene.SelfieView
import dev.kipmusic.ui.scene.SideView
import dev.kipmusic.ui.scene.TurnView
import dev.kipmusic.ui.scene.vals
import org.junit.Test
import kotlin.test.assertEquals

/** The drawings are compared with the design by eye. Here every place is checked to draw without errors. */
class SceneTest : ScreenTestBase() {
    private val state = SceneState().apply {
        kit = Kit
        sun = Sun(8.4, 17.7)
        hour = 13.2
        speed = 10.6
        motion.snap(10.6)
    }

    @Test
    fun `side camera`() {
        rule.setContent { SideView(state, 200f, Modifier.fillMaxSize()) }
        for ((place, weather, part) in listOf(
            Triple(Place.Beach, Weather.Clear, DayPart.Day), Triple(Place.Road, Weather.Rain, DayPart.Dusk),
            Triple(Place.Forest, Weather.Fog, DayPart.Dawn), Triple(Place.Mount, Weather.Snow, DayPart.Day),
            Triple(Place.City, Weather.Clear, DayPart.Night), Triple(Place.Desert, Weather.Cloud, DayPart.Day),
        )) {
            state.stage = Stage(place, weather, part)
            rule.waitForIdle()
            rule.shot("Side-$place")
        }
    }

    @Test
    fun `eye view and transition`() {
        state.stage = Stage(Place.Beach)
        val p = androidx.compose.runtime.mutableFloatStateOf(0f)
        rule.setContent { if (p.floatValue == 0f) EyeView(state, Modifier.fillMaxSize()) else TurnView(state, { p.floatValue }, Modifier.fillMaxSize()) }
        for (place in listOf(Place.Beach, Place.City, Place.Forest)) for (at in listOf(0f, .5f, .8f, .99f)) {
            state.stage = Stage(place)
            p.floatValue = at
            rule.waitForIdle()
            rule.shot("Eye-$place-$at")
        }
    }

    @Test
    fun `selfie`() {
        state.speed = 0.0
        state.motion.snap(0.0)
        rule.setContent { SelfieView(state, 1.9f, -178f, -4f, 342f, Modifier.fillMaxSize()) }
        rule.shot("Selfie")
        state.look = Look().with(Pick.Top, 8).with(Dye.Top, 0xFFD23F).with(Pick.Hair, 3).with(Pick.Head, 0).with(Pick.Sex, 0).with(Pick.Glass, 1)
        state.stage = Stage(Place.Forest)
        state.running = true
        state.motion.snap(10.6)
        rule.waitForIdle()
        rule.shot("Selfie-2")
    }

    private fun picture(): IntArray {
        rule.waitForIdle()
        return rule.onRoot().captureToImage().toPixelMap().buffer.copyOf()
    }

    /** Pixels that differ after a fifth of a second. */
    private fun change(): Int {
        val before = picture()
        repeat(4) { state.step(.05) }
        val after = picture()
        return before.indices.count { before[it] != after[it] }
    }

    /** The rain behind the phone once stood still while the rain of the side camera fell. */
    @Test
    fun `rain and snow fall in every camera`() {
        val camera = androidx.compose.runtime.mutableStateOf<@androidx.compose.runtime.Composable () -> Unit>({})
        rule.setContent { camera.value() }
        state.speed = 0.0
        state.motion.snap(0.0)
        val still = mutableListOf<String>()
        for ((name, view) in mapOf<String, @androidx.compose.runtime.Composable () -> Unit>(
            "eye" to { EyeView(state, Modifier.fillMaxSize()) },
            "back" to { BackView(state, 200f, Modifier.fillMaxSize()) },
            "selfie" to { SelfieView(state, 1.9f, -178f, -4f, 342f, Modifier.fillMaxSize()) },
            "turn" to { TurnView(state, { .5f }, Modifier.fillMaxSize()) },
            "side" to { SideView(state, 200f, Modifier.fillMaxSize()) },
        )) for (weather in listOf(Weather.Rain, Weather.Storm, Weather.Snow)) {
            camera.value = view
            state.stage = Stage(Place.Desert, weather, DayPart.Night)
            val falling = change()
            // Clouds, waves and breathing move in clear weather too.
            state.stage = Stage(Place.Desert, Weather.Clear, DayPart.Night)
            val clear = change()
            if (falling < clear + 1500) still += "$name $weather $falling $clear"
        }
        assertEquals(emptyList(), still)
    }

    @Test
    fun `falling rain covers the whole eye view at any time`() {
        state.stage = Stage(Place.Desert, Weather.Rain, DayPart.Night)
        rule.setContent { EyeView(state, Modifier.fillMaxSize()) }
        val empty = (0 until 40).flatMap { step ->
            val before = picture()
            state.step(.05)
            val after = picture()
            val part = before.size / 8
            (0 until 8).filter { band -> (band * part until (band + 1) * part).count { before[it] != after[it] } < 100 }.map { "$step $it" }
        }
        rule.shot("Eye-Rain")
        assertEquals(emptyList(), empty)
    }

    /** Every option has a drawing and a small picture. */
    @Test
    fun `every option is drawn`() {
        val missing = Pick.entries.flatMap { pick -> pick.options.map { Look().with(pick, it) } }.flatMap { look ->
            Kit.world.vals(look, KeyTheme(), Place.Beach, Weather.Clear, Sun(7.0, 19.0), 12.0).parts.let { p ->
                listOf(
                    "th" to "bt", "sn" to "bt", "fo" to "sh", "sk" to "sk", "ua" to "sl", "fa" to "sl", "gv" to "gv", "to" to "tp", "pa" to "pt",
                    "bb" to "bb", "bf" to "bb", "hf" to "hr", "hd" to "hh", "ph" to "pn", "gl" to "gg", "be" to "be", "fs" to "sx", "sp" to "sx",
                    "ff" to "sx", "fd" to "be", "gf" to "hr", "gb" to "hr", "fh" to "hh", "fn" to "pn", "fq" to "gg", "ft" to "tp", "fp" to "sx",
                ).map { (a, b) -> a + p.getValue("z_$b") }.filterNot(Kit.drawings::has)
            }
        }
        assertEquals(emptyList(), missing.distinct())
    }

}
