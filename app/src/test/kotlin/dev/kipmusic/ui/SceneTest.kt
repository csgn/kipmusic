package dev.kipmusic.ui

import dev.kipmusic.core.contrast
import androidx.compose.ui.graphics.toArgb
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
import kotlin.test.assertTrue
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
    fun `an automatic scene changes smoothly and a chosen one at once`() {
        rule.mainClock.autoAdvance = false
        rule.setContent { SideView(state, 200f, Modifier.fillMaxSize()) }
        val day = Stage(Place.City, Weather.Clear, DayPart.Day, auto = true)
        fun corner(): Triple<Float, Float, Float> { rule.mainClock.advanceTimeByFrame(); return rule.onRoot().captureToImage().toPixelMap().let { map -> (0 until map.width).groupingBy { map[it, map.height - 3] }.eachCount().maxByOrNull { it.value }!!.key }.let { Triple(it.red, it.green, it.blue) } }
        fun far(a: Triple<Float, Float, Float>, b: Triple<Float, Float, Float>) = kotlin.math.abs(a.first - b.first) + kotlin.math.abs(a.second - b.second) + kotlin.math.abs(a.third - b.third)
        state.stage = day
        assertEquals(null, state.leaving)
        val city = corner()
        val floor = state.floor
        state.stage = day.copy(place = Place.Beach)
        assertEquals(Place.City, state.leaving)
        assertTrue(far(city, corner()) < .02f)
        assertEquals(floor, state.floor)
        var last = city
        val seen = mutableListOf<Triple<Float, Float, Float>>()
        while (state.leaving != null) {
            repeat(6) { state.step(.05) }
            val now = corner()
            // No step is large enough to be seen as a jump.
            assertTrue(far(last, now) < .15f, "${far(last, now)}")
            last = now
            seen += now
            if (seen.size == 10) rule.shot("SceneChange")
        }
        assertTrue(seen.size in 15..30, "${seen.size}")
        assertTrue(far(city, last) > .3f)
        // Chosen by hand, or without animations, it is there at once.
        state.stage = day.copy(place = Place.Forest, auto = false)
        assertEquals(null, state.leaving)
        state.stage = day
        state.animated = false
        state.stage = day.copy(place = Place.Beach)
        assertEquals(null, state.leaving)
    }

    @Test
    fun `a place found by the map does not undo what is being tried on`() {
        val old = dev.kipmusic.data.Settings(stage = Stage(Place.City, auto = true))
        state.follow(null, old)
        val tried = state.look.with(dev.kipmusic.core.Pick.Top, 3)
        state.look = tried
        val new = old.copy(stage = old.stage.copy(place = Place.Forest))
        state.follow(old, new)
        assertEquals(tried to Place.Forest, state.look to state.stage.place)
        // A place just chosen by hand stays as well.
        state.stage = Stage(Place.Desert)
        state.follow(new, old)
        assertEquals(Stage(Place.Desert), state.stage)
        state.follow(old, old.copy(stage = Stage(Place.Beach)))
        assertEquals(old.look to Place.Beach, state.look to state.stage.place)
    }

    @Test
    fun `the panel has the colour of the ground the runner is on`() {
        rule.setContent { SideView(state, 200f, Modifier.fillMaxSize()) }
        for (place in Place.entries) for ((weather, part) in listOf(Weather.Clear to DayPart.Day, Weather.Rain to DayPart.Night, Weather.Fog to DayPart.Dawn, Weather.Snow to DayPart.Dusk)) {
            state.stage = Stage(place, weather, part)
            rule.waitForIdle()
            val seen = rule.onRoot().captureToImage().toPixelMap()
            // The commonest colour of the lowest line, a stone or a drop of rain can lie on it.
            val y = seen.height - 3
            val ground = (0 until seen.width).groupingBy { seen[it, y] }.eachCount().maxByOrNull { it.value }!!.key
            val floor = state.floor
            for ((a, b) in listOf(ground.red to floor.red, ground.green to floor.green, ground.blue to floor.blue)) assertEquals(a, b, .02f, "$place $weather $part")
            assertTrue(contrast(state.floorInk.toArgb() and 0xFFFFFF, floor.toArgb() and 0xFFFFFF) >= 4.5, "$place $weather $part")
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
        state.motion.snap(10.6)
        rule.waitForIdle()
        rule.shot("Selfie-2")
    }

    @Test
    fun `every piece of clothing shows in a selfie, standing and running`() {
        rule.setContent { SelfieView(state, 1.9f, -178f, -4f, 342f, Modifier.fillMaxSize()) }
        for (speed in listOf(0.0, 10.6)) {
            state.motion.snap(speed)
            for (pick in listOf(Pick.Top, Pick.Bottom, Pick.Shoe, Pick.Sock, Pick.Glove, Pick.Head, Pick.Bag)) {
                val seen = pick.options.map { state.look = Look().with(Pick.Phone, 2).with(pick, it); picture() }
                for (i in seen.indices) for (j in 0 until i) {
                    val apart = seen[i].indices.count { seen[i][it] != seen[j][it] }
                    assertTrue(apart > 60, "$pick ${pick.options[i]} looks like ${pick.options[j]} at $speed km/h: $apart")
                }
            }
        }
        // The same looks at several moments of a step, to be looked at.
        val looks = listOf(
            Look(), Look().with(Pick.Top, 8).with(Pick.Bottom, 2).with(Pick.Bag, 1), Look().with(Pick.Top, 1).with(Pick.Bottom, 9).with(Pick.Sex, 0).with(Pick.Hair, 2).with(Pick.Sock, 2),
            Look().with(Pick.Top, 3).with(Pick.Bottom, 8).with(Pick.Bag, 3).with(Pick.Head, 7), Look().with(Pick.Top, 9).with(Pick.Bottom, 5).with(Pick.Shoe, 1).with(Pick.Glove, 1).with(Pick.Head, 2),
            Look().with(Pick.Top, 2).with(Pick.Bottom, 1).with(Pick.Bag, 2).with(Pick.Shoe, 2).with(Pick.Head, 4),
        )
        looks.forEachIndexed { i, look ->
            state.look = look
            repeat(3) { state.step(.05) }
            rule.waitForIdle()
            rule.shot("Dress-$i")
        }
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

    /** Behind the phone only the shore once moved in the speed trial, the palms and the trees stood still. */
    @Test
    fun `everything beside the road passes by at any speed`() {
        state.stage = Stage(Place.City, Weather.Clear, DayPart.Day)
        val camera = androidx.compose.runtime.mutableStateOf<@androidx.compose.runtime.Composable () -> Unit>({})
        rule.setContent { camera.value() }
        state.speed = 12.0
        state.motion.snap(12.0)
        val still = mutableListOf<String>()
        for ((name, view) in mapOf<String, @androidx.compose.runtime.Composable () -> Unit>(
            "eye" to { EyeView(state, Modifier.fillMaxSize()) }, "back" to { BackView(state, 200f, Modifier.fillMaxSize()) },
        )) for (place in listOf(Place.City, Place.Forest, Place.Desert)) {
            camera.value = view
            state.stage = Stage(place, Weather.Clear, DayPart.Day)
            val moving = change()
            if (moving < 3000) still += "$name $place $moving"
        }
        assertEquals(emptyList(), still)
    }

    /** Cars were drawn for the side camera only. */
    @Test
    fun `cars pass in every camera`() {
        val camera = androidx.compose.runtime.mutableStateOf<@androidx.compose.runtime.Composable () -> Unit>({})
        rule.setContent { camera.value() }
        state.speed = 0.0
        state.motion.snap(0.0)
        val empty = mutableListOf<String>()
        for ((name, view) in mapOf<String, @androidx.compose.runtime.Composable () -> Unit>(
            "eye" to { EyeView(state, Modifier.fillMaxSize()) },
            "back" to { BackView(state, 200f, Modifier.fillMaxSize()) },
            "selfie" to { SelfieView(state, 1f, 0f, 60f, 342f, Modifier.fillMaxSize()) },
            "turn" to { TurnView(state, { .6f }, Modifier.fillMaxSize()) },
            "side" to { SideView(state, 200f, Modifier.fillMaxSize()) },
        )) for (place in listOf(Place.Road, Place.City)) {
            camera.value = view
            state.stage = Stage(place, Weather.Clear, DayPart.Day)
            // Both lanes have passed once after 14 seconds. The red of the car and the green of the van are no colours of the place.
            val seen = (0 until 28).map { step ->
                repeat(10) { state.step(.05) }
                val pixels = picture()
                if (step == 9) rule.shot("Cars-$name-$place")
                pixels.count { it == state.vals!!.color("k1") } to pixels.count { it == state.vals!!.color("k2") }
            }
            if (seen.maxOf { it.first } < 300) empty += "$name $place car"
            if (seen.maxOf { it.second } < 300) empty += "$name $place van"
        }
        assertEquals(emptyList(), empty)
    }

    /** The road once touched the path and a second one ran on the other side of it, so the cars seemed to come at the runner. */
    @Test
    fun `the road keeps away from the runner`() {
        val runner = 303.0
        for (place in listOf("road", "city")) {
            val map = Kit.world.places.getValue(place)
            val asphalt = if (place == "city") "g4" else "g2"
            val from = map.bands.indexOfFirst { it.color == asphalt }
            assertEquals(1, map.bands.count { it.color == asphalt }, "$place has one road")
            // The path starts 48 units beside the runner. A strip of green lies between it and the road.
            assertTrue(map.bands[from + 1].y < runner - 30, place)
            assertTrue(map.bands.drop(from).any { it.color == "g7" && it.y < 270 }, place)
            assertTrue(dev.kipmusic.ui.scene.Lane.entries.all { it.sideY > map.bands[from].y && it.sideY < map.bands[from + 1].y }, place)
        }
        assertTrue(Kit.world.places.getValue("city").walls.all { kotlin.math.abs(it.z) >= 300 })
    }

    /** At night the lamps and the headlights only had a warm colour, no light came from them. */
    @Test
    fun `lamps and cars light the dark`() {
        val camera = androidx.compose.runtime.mutableStateOf<@androidx.compose.runtime.Composable () -> Unit>({})
        rule.setContent { camera.value() }
        state.speed = 0.0
        state.motion.snap(0.0)
        repeat(100) { state.step(.05) }
        val dark = mutableListOf<String>()
        for ((name, view) in mapOf<String, @androidx.compose.runtime.Composable () -> Unit>(
            "eye" to { EyeView(state, Modifier.fillMaxSize()) },
            "back" to { BackView(state, 200f, Modifier.fillMaxSize()) },
            "selfie" to { SelfieView(state, 1f, 0f, 60f, 342f, Modifier.fillMaxSize()) },
            "side" to { SideView(state, 200f, Modifier.fillMaxSize()) },
        )) for (place in listOf(Place.Road, Place.City)) {
            // 14 seconds in, both lanes have a car beside the runner. The other cameras look ahead or back.
            if (name == "side") while (state.motion.time < 14.0) state.step(.05)
            camera.value = view
            state.stage = Stage(place, Weather.Clear, DayPart.Night)
            rule.waitForIdle()
            rule.shot("Night-$name-$place")
            val lit = picture()
            // The same picture with every light out.
            val nums = state.vals!!.nums
            val kept = nums.toMap()
            nums["oLit"] = 0f
            nums["oBeam"] = 0f
            state.step(0.0)
            val out = picture()
            nums += kept
            val changed = lit.indices.count { lit[it] != out[it] }
            if (changed < 3000) dark += "$name $place $changed"
        }
        assertEquals(emptyList(), dark)
    }

    @Test
    fun `nothing stands between the pavement and the houses`() {
        assertEquals(emptyList(), Kit.world.places.getValue("city").near.filter { it.z < 0 }.map { it.name })
    }

    /** A tree, a lamp or a house is taller than the runner who passes it. */
    @Test
    fun `the scenery is taller than the runner`() {
        val runner = 144.0
        val world = Kit.world
        fun height(name: String) = world.sprites.getValue(name).maxOf { s -> -(1 until s.points.size step 2).minOf { s.points[it] } }
        val tall = mapOf("pine" to 2.0, "oak" to 1.8, "ctree" to 2.0, "palm" to 1.4, "lamp" to 1.9, "b1" to 3.0, "b2" to 3.0, "b3" to 3.0, "b4" to 3.0)
        val small = world.places.flatMap { (place, map) ->
            // On the picture itself: the top is well above the head of the runner, who stands at 303.
            map.side.filter { it.layer != 6 && it.name in tall }.mapNotNull { t ->
                val top = t.y - t.scale * height(t.name)
                if (303 - top < runner * 1.4) "$place top ${t.name} $top" else null
            } + map.side.mapNotNull { t ->
                val times = t.scale * height(t.name) / (runner * (t.y - 169) / 134)
                if (times < (tall[t.name] ?: 0.0)) "$place side ${t.name} $times" else null
            } + map.near.mapNotNull { t ->
                val times = t.scale * height(t.name) / 175
                if (times < (tall[t.name] ?: 0.0)) "$place eye ${t.name} $times" else null
            }
        }
        assertEquals(emptyList(), small)
        // Houses of the street, seen from the pavement.
        assertTrue(world.places.getValue("city").walls.all { it.high > 3 * runner })
        // The mountains stand above the runner's head, which is 10 units above the horizon.
        assertTrue(world.places.getValue("mount").side.filter { it.layer == 1 }.all { it.scale * height(it.name) > 100 })
    }

    @Test
    fun `the view does not jump when the runner stops`() {
        state.stage = Stage(Place.Beach, Weather.Clear, DayPart.Day)
        rule.setContent { EyeView(state, Modifier.fillMaxSize()) }
        state.speed = 12.0
        state.motion.snap(12.0)
        repeat(60) { state.step(.05) }
        val before = picture()
        rule.shot("Eye-running")
        state.speed = 0.0
        state.motion.snap(0.0)
        state.step(0.0)
        val after = picture()
        // The bob of the steps ends, the palms stay where they were.
        val changed = before.indices.count { before[it] != after[it] }
        assertTrue(changed < before.size / 12, "$changed of ${before.size}")
    }

    @Test
    fun `clouds ahead drift`() {
        state.stage = Stage(Place.Desert, Weather.Cloud, DayPart.Day)
        state.speed = 0.0
        state.motion.snap(0.0)
        rule.setContent { BackView(state, 400f, Modifier.fillMaxSize()) }
        val before = picture()
        repeat(20) { state.step(.05) }
        val after = picture()
        assertTrue(before.indices.count { before[it] != after[it] } > 200)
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
