package dev.kipmusic.ui.scene

import dev.kipmusic.core.Body
import dev.kipmusic.core.figure.Figure
import dev.kipmusic.core.figure.Glow
import dev.kipmusic.core.figure.P3
import dev.kipmusic.core.figure.Painter
import dev.kipmusic.core.figure.Shot
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import android.content.Context
import android.graphics.Canvas
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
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
import kotlin.math.roundToInt

/** Drawings and the model of the runner, read from disk once. [hand] is where pictures are painted that the engine does not draw. */
class SceneKit internal constructor(val drawings: Drawings, val world: World, figure: Figure, internal val hand: CoroutineDispatcher, open: () -> Studio?) {
    internal val painter = Painter(figure)
    internal val stills = stills()

    /** Asked for by the main thread only, the engine belongs to the thread that starts it. */
    internal val studio: Studio? by lazy(LazyThreadSafetyMode.NONE, open)

    companion object {
        const val SIDE = 1
        fun load(context: Context, hand: CoroutineDispatcher = Dispatchers.Default): SceneKit {
            val assets = context.assets
            val figure = Figure.read(assets.open("scene/figure.bin").use { direct(it.readBytes()) })
            return SceneKit(
                Drawings(listOf("parts", "side").map { assets.open("scene/$it.svg") }), World(assets.open("scene/world.json").use { it.reader().readText() }),
                figure, hand,
            ) { Studio.open(context.applicationContext ?: context, figure) }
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

    val motion = Motion()
    private var frame by mutableLongStateOf(0L)

    val weather: Weather get() = stage.weather ?: liveWeather ?: Weather.Clear
    val shownHour: Double get() = stage.part?.let(sun::hourOf) ?: hour
    val part: DayPart get() = sun.phase(shownHour).let { (a, b, t) -> if (t > .5) b else a }

    private fun valsOf(place: Place) = kit?.world?.vals(theme, place, weather, sun, shownHour)
    val vals: Vals? by derivedStateOf { valsOf(stage.place) }
    val leavingVals: Vals? by derivedStateOf { leaving?.let(::valsOf) }

    /** A colour of the scenery, between both places while one fades into the other. */
    private fun tone(color: (Vals, Place) -> Int): Int? {
        val now = color(vals ?: return null, stage.place)
        val old = color(leavingVals ?: return now, leaving ?: return now)
        return mix(old, now, fade)
    }

    /** The screens wear the weather in dark, quiet tones. */
    var calm by mutableStateOf(false)

    /** Seconds the weather behind the screens has moved. */
    var airTime by mutableDoubleStateOf(0.0)

    val air: Air by derivedStateOf {
        val (a, b, t) = sun.phase(shownHour)
        // In steps too small to see, so the screens are not built anew all through a dawn.
        airOf(weather, a, b, (t * 24).roundToInt() / 24.0, calm, (stage.weather ?: liveWeather) != null)
    }

    /** The light on the runner: a little of the colour of the hour, and a shadow as strong as the sun or the moon casts. */
    internal val glow: Glow by derivedStateOf {
        val world = kit?.world ?: return@derivedStateOf Glow()
        val (a, b, t) = sun.phase(shownHour)
        val now = world.tints.getValue(a.name.lowercase()).multiply
        val next = world.tints.getValue(b.name.lowercase()).multiply
        fun part(i: Int) = (1 - TINTED * (1 - (now[i] + (next[i] - now[i]) * t))).toFloat()
        Glow(P3(part(0), part(1), part(2)), (.12f + (vals?.num("shO") ?: 1f) * .75f).coerceIn(.12f, .32f))
    }

    /** Text colour readable on the sky. */
    val skyInk: Int by derivedStateOf { 0xFF000000.toInt() or textOn((tone { v, _ -> v.color("sky") } ?: 0) and 0xFFFFFF) }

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

/** How much of the colour of the hour the runner takes on. */
private const val TINTED = .34

/** Draws the place, and over the one being left as much of it as has arrived. What is [sheer] lets the picture behind through and does not cover the old one. */
private inline fun DrawScope.places(state: SceneState, sheer: Boolean = false, draw: DrawScope.(Vals, Place) -> Unit) {
    val now = state.vals ?: return
    val old = state.leavingVals
    val leaving = state.leaving
    if (old == null || leaving == null) return draw(now, state.stage.place)
    val c = drawContext.canvas.nativeCanvas
    val first = if (sheer) c.saveLayerAlpha(null, ((1 - state.fade) * 255).roundToInt()) else c.save()
    draw(old, leaving)
    c.restoreToCount(first)
    val saved = c.saveLayerAlpha(null, (state.fade * 255).roundToInt())
    draw(now, state.stage.place)
    c.restoreToCount(saved)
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

private fun ahead(c: Canvas, kit: SceneKit, vals: Vals, place: Place, state: SceneState) {
    val m = state.motion
    PlacePainter(kit.world, place.key, vals, CanvasPen(c, vals), Camera(163.0, 66 + state.bob), m.distance, m.time).draw()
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
            ahead(c, kit, vals, place, state)
        }
    }
}

/** Side camera. [top] is the room the visible area leaves above, 150 on the run screen, 200 in full screen. */
@Composable
fun SideView(state: SceneState, top: Float, modifier: Modifier) = Beside(state, modifier) { Frame(it.width / 390f, 0f, top) }

/** The whole runner from the side in a small wide picture, right of its middle. */
@Composable
fun RunnerView(state: SceneState, modifier: Modifier) = Beside(state, modifier) { size ->
    // The scenery is not wider than this. A flatter picture shows the runner without the legs.
    val width = (RUNNER_TALL * size.width / size.height).coerceAtMost(404f)
    // The scenery ends a little behind the runner.
    Frame(size.width / width, (width - 128f).coerceAtMost(230f) - SIDE_FEET.x, RUNNER_TALL - RUNNER_LOW - SIDE_FEET.y)
}

/** The part of the side drawing that is seen: pixels for each unit and how far the drawing is moved, in units. */
private class Frame(val unit: Float, val x: Float, val y: Float)

@Composable
private fun Beside(state: SceneState, modifier: Modifier, frame: (Size) -> Frame) {
    val now by rememberUpdatedState(frame)
    fun DrawScope.layer(name: String, vals: Vals, place: Place) = drawIntoCanvas {
        val c = it.nativeCanvas
        val f = now(size)
        val saved = c.save()
        c.scale(f.unit, f.unit)
        c.translate(f.x, f.y)
        state.kit?.drawings?.drawFile(c, SceneKit.SIDE, name, vals, sidePose(state.motion, state.weather, place == Place.Road || place == Place.City))
        c.restoreToCount(saved)
    }
    Box(modifier.clipToBounds()) {
        Canvas(Modifier.matchParentSize()) {
            if (state.kit == null) return@Canvas
            state.watch()
            places(state) { vals, place ->
                drawRect(Color(vals.color("sky")))
                layer("bg", vals, place)
            }
        }
        state.kit?.let { kit ->
            // The engine draws only the space around the runner.
            Live(kit, Modifier.matchParentSize().layout { child, all ->
                val f = now(Size(all.maxWidth.toFloat(), all.maxHeight.toFloat()))
                val drawn = child.measure(Constraints.fixed((ROOM.width * f.unit).roundToInt(), (ROOM.height * f.unit).roundToInt()))
                layout(all.maxWidth, all.maxHeight) {
                    drawn.place(((SIDE_FEET.x + f.x - ROOM_FEET.x) * f.unit).roundToInt(), ((SIDE_FEET.y + f.y - ROOM_FEET.y) * f.unit).roundToInt())
                }
            }) { size ->
                val unit = size.width / ROOM.width
                state.take(null, Shot.side(size.width, size.height, unit, ROOM_FEET.x * unit, ROOM_FEET.y * unit))
            }
        }
        Canvas(Modifier.matchParentSize()) {
            state.watch()
            places(state, sheer = true) { vals, place -> layer("bg2", vals, place) }
        }
    }
}

/** Height of the small picture, with room for the tallest runner with a hat, and the ground below the feet. */
private const val RUNNER_TALL = 232f
private const val RUNNER_LOW = 32f

/** Where the runner stands in the side camera. */
private val SIDE_FEET = Offset(190f, 303f)

/** The space around the runner and where the feet are in it. */
private val ROOM = Size(244f, 262f)
private val ROOM_FEET = Offset(116f, 230f)

/**
 * Picture of the front camera. [zoom], [x] and [y] are given for a width of 342 units. [turn] tells in radians how far the
 * character is turned, null for a picture that stands still.
 */
@Composable
fun SelfieView(state: SceneState, zoom: Float, x: Float, y: Float, modifier: Modifier, turn: (() -> Float)? = null) = Box(modifier.clipToBounds()) {
    Canvas(Modifier.matchParentSize()) { behindSelfie(state, zoom, x, y) }
    val kit = state.kit ?: return@Box
    val fill = Modifier.matchParentSize()
    if (turn == null) {
        val (look, body) = state.look to state.body
        Still(kit, listOf(look, body, zoom, x, y), fill) { kit.paint(posed(look, body, selfieShot(it.width, it.height, zoom, x, y, 0f))) }
    } else Live(kit, fill) { size -> turn().let { state.take(it, selfieShot(size.width, size.height, zoom, x, y, it)) } }
}

private fun selfieShot(width: Int, height: Int, zoom: Float, x: Float, y: Float, turn: Float): Shot {
    val unit = width / SELFIE_WIDE
    return Shot.selfie(width, height, zoom * unit, (x + SELFIE_MIDDLE.x * zoom) * unit, (y + SELFIE_MIDDLE.y * zoom) * unit, turn)
}

/** The runner of the front camera for a picture of the given size. Takes a moment. */
fun SceneState.portrait(width: Int, height: Int, zoom: Float, x: Float, y: Float): ImageBitmap? =
    kit?.run { paint(posed(look, body, selfieShot(width, height, zoom, x, y, 0f))).bitmap().asImageBitmap() }

/** The scenery behind the character in the front camera. */
fun DrawScope.behindSelfie(state: SceneState, zoom: Float, x: Float, y: Float) {
    val kit = state.kit ?: return
    state.watch()
    val m = state.motion
    places(state) { vals, place ->
        scaled(SELFIE_WIDE) { c ->
            c.translate(x, y)
            c.scale(zoom, zoom)
            c.translate(388f, -14f)
            c.scale(-1.12f, 1.12f)
            PlacePainter(
                kit.world, place.key, vals, TiltedPen(CanvasPen(c, vals)), Camera(215.0, 66.0),
                m.distance, m.time, reversed = true,
            ).draw()
            kit.drawings.drawPart(c, "g0wx", vals, fallPose(m.time))
        }
    }
}

private const val SELFIE_WIDE = 342f

/** Where the middle of the body is in the picture of the front camera. */
private val SELFIE_MIDDLE = Offset(170f, 168f)

/** One piece of the design: an icon or a picture. [box] is the drawing's own width. */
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
