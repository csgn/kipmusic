package dev.kipmusic.ui.scene

import dev.kipmusic.core.Body
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.DisposableEffect
import dev.kipmusic.ui.LocalScene
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.Look
import dev.kipmusic.core.Motion
import dev.kipmusic.core.Place
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Sun
import dev.kipmusic.core.Weather
import dev.kipmusic.core.smooth
import dev.kipmusic.core.textOn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

/** Drawings read from disk once. */
class SceneKit(val drawings: Drawings, val world: World) {
    companion object {
        const val SIDE = 1
        const val SELFIE = 3
        fun load(context: Context): SceneKit {
            val assets = context.assets
            val files = listOf("parts", "side", "hand", "selfie", "apps").map { assets.open("scene/$it.svg") }
            return SceneKit(Drawings(files), World(assets.open("scene/world.json").use { it.reader().readText() }))
        }
    }
}

/** Live state of the scene: what is worn, where and when it is, how fast the run goes. */
@Stable
class SceneState {
    var kit by mutableStateOf<SceneKit?>(null)
    var look by mutableStateOf(Look())
    var theme by mutableStateOf(KeyTheme())

    private var scenery by mutableStateOf(Stage())
    var stage: Stage
        get() = scenery
        set(new) {
            val old = scenery
            if (new.place != old.place) {
                leaving = old.place.takeIf { animated && new.auto && old.auto }
                arrived = 0.0
            }
            scenery = new
        }

    /** The place the runner is leaving. It fades into the next one while the scene follows the map. */
    var leaving by mutableStateOf<Place?>(null)
        private set

    /** How much of the next place is seen, 0-1. */
    private var arrived by mutableDoubleStateOf(0.0)
    val fade: Double get() = smooth(arrived)
    var body by mutableStateOf(Body())

    /** The real weather. Drawn as clear when unknown. */
    var liveWeather by mutableStateOf<Weather?>(null)
    var sun by mutableStateOf(Sun(7.0, 19.0))

    /** Local time in decimal hours. */
    var hour by mutableDoubleStateOf(12.0)
    var speed by mutableDoubleStateOf(0.0)

    var animated by mutableStateOf(true)

    /** The phone is held up for a selfie, so the eyes look at the sky behind it. */
    var high by mutableStateOf(false)
    val gaze = Animatable(0f)

    val motion = Motion()
    private var frame by mutableLongStateOf(0L)

    val weather: Weather get() = stage.weather ?: liveWeather ?: Weather.Clear
    val shownHour: Double get() = stage.part?.let(sun::hourOf) ?: hour
    val part: DayPart get() = sun.phase(shownHour).let { (a, b, t) -> if (t > .5) b else a }

    private fun valsOf(place: Place) = kit?.world?.vals(look, theme, place, weather, sun, shownHour, body)
    val vals: Vals? by derivedStateOf { valsOf(stage.place) }
    val leavingVals: Vals? by derivedStateOf { leaving?.let(::valsOf) }

    /** A colour of the scenery, between both places while one fades into the other. */
    private fun tone(color: (Vals, Place) -> Int): Int? {
        val now = color(vals ?: return null, stage.place)
        val old = color(leavingVals ?: return now, leaving ?: return now)
        return mix(old, now, fade)
    }

    /** The classic style wears the weather in dark, quiet tones. */
    var calm by mutableStateOf(false)

    /** Seconds the weather behind the classic screens has moved. */
    var airTime by mutableDoubleStateOf(0.0)

    val air: Air by derivedStateOf {
        val (a, b, t) = sun.phase(shownHour)
        // In steps too small to see, so the screens are not built anew all through a dawn.
        airOf(weather, a, b, (t * 24).roundToInt() / 24.0, calm, (stage.weather ?: liveWeather) != null)
    }

    /** Text colour readable on the sky. */
    val skyInk: Int by derivedStateOf { 0xFF000000.toInt() or textOn((tone { v, _ -> v.color("sky") } ?: 0) and 0xFFFFFF) }

    /** The tone of the sky, dark enough for text. The lower part of the screens fades into it. */
    val ground: Color by derivedStateOf {
        val hsv = FloatArray(3)
        val sky = tone { v, _ -> mix(v.color("sky"), v.color("sky2"), .5) } ?: return@derivedStateOf Color.Black
        android.graphics.Color.colorToHSV(sky, hsv)
        // A night sky is darker than a day sky but not black.
        hsv[2] = .18f + .1f * hsv[2]
        Color(android.graphics.Color.HSVToColor(hsv))
    }

    /** The colour of the ground nearest to the viewer in the side camera. The panel of the run goes on in it. */
    val floor: Color by derivedStateOf {
        val tone = tone { v, place ->
            val key = when (place) { Place.Beach -> "sand"; Place.Road -> "g7"; Place.Desert -> "g3"; Place.City -> "g5"; else -> "g4" }
            val fog = if (weather == Weather.Fog) v.num("oFog2").toDouble() else 0.0
            mix(v.color(key), FOG, fog)
        }
        tone?.let { Color(it) } ?: Color.Black
    }

    /** Text colour readable on [floor]. */
    val floorInk: Color by derivedStateOf { Color(0xFF000000.toInt() or textOn(floor.toArgb() and 0xFFFFFF)) }

    /** The drawing reads this value and is redrawn every frame. */
    fun watch(): Long = frame

    fun step(dt: Double) {
        if (animated) motion.step(dt, speed) else motion.snap(speed)
        if (leaving != null) {
            arrived += dt / FADE_SEC
            if (arrived >= 1 || !animated) leaving = null
        }
        frame++
    }

    val bob: Double get() = if (animated && motion.kmh > 1) 2.2 * cos(4 * PI * motion.phase) else 0.0
}

/** Seconds in which one place fades into the next. */
private const val FADE_SEC = 6.0

/** Draws the place, and over the one being left as much of it as has arrived. */
private inline fun DrawScope.places(state: SceneState, draw: DrawScope.(Vals, Place) -> Unit) {
    val now = state.vals ?: return
    val old = state.leavingVals
    val leaving = state.leaving
    if (old == null || leaving == null) return draw(now, state.stage.place)
    draw(old, leaving)
    val c = drawContext.canvas.nativeCanvas
    val saved = c.saveLayerAlpha(null, (state.fade * 255).roundToInt())
    draw(now, state.stage.place)
    c.restoreToCount(saved)
}

/**
 * Black that fades into the colour of the weather in its lowest [part], or in its lower half.
 * [below] pixels of the same fade are drawn by whatever lies under it.
 */
fun Modifier.weatherGround(state: SceneState, part: Dp? = null, below: Float = 0f): Modifier = drawBehind {
    val end = size.height + below
    val from = if (part == null) end * .45f else end - part.toPx()
    drawRect(Brush.verticalGradient(listOf(Color.Black, state.ground), from, end))
}

/** Colour of the haze in the side camera. */
private val FOG = 0xFFDCE4EA.toInt()

/** Height over which the scenery fades into the panel below it. */
val PANEL_FADE = 130.dp

/** The ground of a [panel] at the lower edge, in the colour of the place. The scenery above it fades into it. With [away] 1 it is out of sight. */
fun Modifier.panelGround(state: SceneState, panel: Dp, away: Float = 0f): Modifier = drawBehind {
    val fade = PANEL_FADE.toPx()
    val tall = panel.toPx() + fade
    val top = size.height - tall * (1 - away)
    // An eased rise has no visible start or end, a straight one would show both as lines.
    val ground = state.floor
    val stops = Array(11) { i ->
        val t = i / 10f
        t * fade / tall to ground.copy(alpha = t * t * (3 - 2 * t))
    }
    drawRect(Brush.verticalGradient(*stops, 1f to ground, startY = top, endY = top + tall), Offset(0f, top), Size(size.width, tall))
}

/** Runs the clock while the scene is on screen. No frames arrive with the screen off, so drawing stops. */
@Composable
fun SceneClock(state: SceneState, live: Boolean) {
    LaunchedEffect(state, live, state.animated, state.speed) {
        if (!live || !state.animated) return@LaunchedEffect state.step(0.0)
        var last = withInfiniteAnimationFrameNanos { it }
        while (true) withInfiniteAnimationFrameNanos { now ->
            state.step(((now - last) / 1e9).coerceIn(0.0, .05))
            last = now
        }
    }
}

private inline fun DrawScope.scaled(width: Float, block: (Canvas) -> Unit) = drawIntoCanvas {
    val c = it.nativeCanvas
    val saved = c.save()
    c.scale(size.width / width, size.width / width)
    block(c)
    c.restoreToCount(saved)
}

/** Raises the phone for a selfie while [on], lowers it when the screen closes. */
@Composable
fun HeldHigh(on: Boolean) {
    val scene = LocalScene.current
    DisposableEffect(scene, on) {
        scene.high = on
        onDispose { scene.high = false }
    }
}

/** Moves the eyes with the phone. */
@Composable
private fun Gaze(state: SceneState) = LaunchedEffect(state, state.high, state.animated) {
    val to = if (state.high) 1f else 0f
    if (state.animated) state.gaze.animateTo(to, tween(800, easing = CubicBezierEasing(.3f, .6f, .2f, 1f))) else state.gaze.snapTo(to)
}

/** How far the view sinks when the eyes look up. */
private const val LIFT = 235f

/** The place behind the phone, seen by the runner. */
@Composable
fun EyeView(state: SceneState, modifier: Modifier) {
    Gaze(state)
    Canvas(modifier) {
        val kit = state.kit ?: return@Canvas
        state.watch()
        places(state) { vals, place ->
            scaled(390f) { c ->
                c.translate(0f, LIFT * state.gaze.value)
                eye(c, kit, vals, place, state, 0.0, 0.0)
            }
        }
    }
}

private fun eye(c: Canvas, kit: SceneKit, vals: Vals, place: Place, state: SceneState, side: Double, up: Double) {
    val m = state.motion
    EyePainter(
        kit.world, place.key, vals, CanvasPen(c, vals), Camera.between(side, up, state.bob), side,
        m.distance, m.time, inTurn = side > 0,
    ).draw()
    kit.drawings.drawPart(c, "g0wx", vals, fallPose(m.time))
}

/** Picture of the back camera, 342 units wide. [top] is the room left above the horizon. */
@Composable
fun BackView(state: SceneState, top: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    state.watch()
    places(state) { vals, place ->
        drawRect(Color(vals.color("sky")))
        scaled(342f) { c ->
            c.translate(-24f, top)
            eye(c, kit, vals, place, state, 0.0, 0.0)
        }
    }
}

/** Side camera. [top] is the room the visible area leaves above, 150 on the run screen, 200 in full screen. */
@Composable
fun SideView(state: SceneState, top: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    state.watch()
    places(state) { vals, place ->
        drawRect(Color(vals.color("sky")))
        scaled(390f) { c ->
            c.translate(0f, top)
            kit.drawings.drawFile(c, SceneKit.SIDE, vals, state.sidePose(place))
        }
    }
}

/** The whole runner from the side in a small wide picture, right of its middle. */
@Composable
fun RunnerView(state: SceneState, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    state.watch()
    // The scenery is not wider than this. A flatter picture shows the runner without the legs.
    val width = (RUNNER_TALL * size.width / size.height).coerceAtMost(404f)
    places(state) { vals, place ->
        drawRect(Color(vals.color("sky")))
        scaled(width) { c ->
            // The scenery ends a little behind the runner.
            c.translate((width - 128f).coerceAtMost(230f) - SIDE_FEET.x, RUNNER_TALL - 18f - SIDE_FEET.y)
            kit.drawings.drawFile(c, SceneKit.SIDE, vals, state.sidePose(place))
        }
    }
}

/** Room for the tallest runner with a hat. */
private const val RUNNER_TALL = 218f

/** Where the runner stands in the side camera. */
private val SIDE_FEET = Offset(190f, 339f)

private fun SceneState.sidePose(place: Place, alpha: Float = 1f) =
    sidePose(motion, weather, place == Place.Road || place == Place.City, alpha)

/** Seamless transition between the eye and the side camera. [progress] 0 is the eye, 1 the side. [cut] is the room the run screen leaves at the bottom. */
@Composable
fun TurnView(state: SceneState, progress: () -> Float, modifier: Modifier, cut: Float = 0f) {
    Gaze(state)
    Canvas(modifier) { turn(state, progress, cut) }
}

private fun DrawScope.turn(state: SceneState, progress: () -> Float, cut: Float) {
    // The design is 844 units tall. On a taller phone the runner stands lower and gets there at the end of the transition.
    val extra = size.height / size.width * 390f - 844f - cut
    val kit = state.kit ?: return
    state.watch()
    val p = progress().toDouble()
    val side = smooth((p - .14) / .86)
    val up = smooth(p / .6)
    places(state) { vals, place ->
        drawRect(Color(vals.color("sky")))
        scaled(390f) { c ->
            c.translate(0f, extra * side.toFloat())
            // A phone still held high comes down in the first half of the turn.
            val lift = LIFT * state.gaze.value * (1 - up.toFloat())
            c.translate(0f, lift)
            eye(c, kit, vals, place, state, side, up)
            c.translate(0f, -lift)
            val plane = EyePainter.runnerPlane(Camera.between(side, up)) ?: return@scaled
            val saved = c.save()
            c.concat(plane)
            c.translate(0f, 150f)
            kit.drawings.drawFile(c, SceneKit.SIDE, vals, state.sidePose(place, max(0.0, (p - .965) / .035).toFloat().coerceAtMost(.999f)))
            c.restoreToCount(saved)
        }
    }
}

/** Picture of the front camera. [zoom], [x] and [y] are given for a width of 342 units. */
@Composable
fun SelfieView(state: SceneState, zoom: Float, x: Float, y: Float, width: Float, modifier: Modifier) = Canvas(modifier) { selfie(state, zoom, x, y, width) }

fun DrawScope.selfie(state: SceneState, zoom: Float, x: Float, y: Float, width: Float) {
    val kit = state.kit ?: return
    state.watch()
    val m = state.motion
    places(state) { vals, place ->
        scaled(width) { c ->
            c.translate(x, y)
            c.scale(zoom, zoom)
            val saved = c.save()
            c.translate(388f, -14f)
            c.scale(-1.12f, 1.12f)
            EyePainter(
                kit.world, place.key, vals, TiltedPen(CanvasPen(c, vals)), Camera(0.0, 0.0, 215.0, 66.0), 0.0,
                m.distance, m.time, inTurn = false, reversed = true,
            ).draw()
            kit.drawings.drawPart(c, "g0wx", vals, fallPose(m.time))
            c.restoreToCount(saved)
            // Shorter or taller around the feet. The arm that holds the phone still reaches past the edge.
            val tall = state.body.tall.toFloat()
            c.scale(tall, tall, SELFIE_FEET.x, SELFIE_FEET.y)
            val pose = selfiePose(m)
            kit.drawings.drawPart(c, "back", vals, pose)
            fun tilted(part: String) {
                val body = c.save()
                c.concat(Tilt)
                c.scale(4f, 4f)
                c.translate(60f, 70f)
                kit.drawings.drawPart(c, part, vals, pose)
                c.restoreToCount(body)
            }
            // The arm that holds the phone comes out from behind the top.
            tilted("ground")
            kit.drawings.drawPart(c, "reach", vals, pose)
            tilted("body")
            kit.drawings.drawPart(c, "face", vals, pose)
        }
    }
}

/** Where the runner stands in the picture of the front camera. */
private val SELFIE_FEET = Offset(161f, 261f)

/** Tilt of a lens looking down, which makes the body smaller. */
private val Tilt = Matrix().apply {
    setValues(floatArrayOf(.25f, .11952f, 30.47f, 0f, .29675f, 70.41f, 0f, .00072f, .545f))
}

/** One piece of the design: an icon, an app picture, the hand. [box] is the drawing's own width. */
@Composable
fun Part(state: SceneState, id: String, box: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    drawIntoCanvas {
        val c = it.nativeCanvas
        val saved = c.save()
        c.clipRect(0f, 0f, size.width, size.height)
        c.scale(size.width / box, size.width / box)
        kit.drawings.drawPart(c, id, vals)
        c.restoreToCount(saved)
    }
}

/** The hand holding the phone. Drawn for 390x844, stretched to the screen and moved sideways by [shift] units. */
@Composable
fun HandPart(state: SceneState, id: String, shift: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    drawIntoCanvas {
        val c = it.nativeCanvas
        val saved = c.save()
        c.scale(size.width / 390f, size.height / 844f)
        c.translate(shift, 0f)
        kit.drawings.drawPart(c, id, vals)
        c.restoreToCount(saved)
    }
}
