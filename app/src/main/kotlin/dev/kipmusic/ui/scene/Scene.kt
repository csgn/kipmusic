package dev.kipmusic.ui.scene

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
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
import kotlin.math.max

/** Diskten bir kez okunan çizimler. */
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

/** Sahnenin canlı durumu: ne giyildiği, nerede ve ne zaman olunduğu, ne hızla koşulduğu. */
@Stable
class SceneState {
    var kit by mutableStateOf<SceneKit?>(null)
    var look by mutableStateOf(Look())
    var theme by mutableStateOf(KeyTheme())
    var stage by mutableStateOf(Stage())

    /** Gerçek hava. Bilinmiyorsa açık çizilir. */
    var liveWeather by mutableStateOf<Weather?>(null)
    var sun by mutableStateOf(Sun(7.0, 19.0))

    /** Yerel saat, ondalık. */
    var hour by mutableDoubleStateOf(12.0)
    var speed by mutableDoubleStateOf(0.0)

    /** Koşu sürüyor. Göz görünümü yalnız o zaman akar. */
    var running by mutableStateOf(false)
    var animated by mutableStateOf(true)

    val motion = Motion()
    private var frame by mutableLongStateOf(0L)

    val weather: Weather get() = stage.weather ?: liveWeather ?: Weather.Clear
    val shownHour: Double get() = stage.part?.let(sun::hourOf) ?: hour
    val part: DayPart get() = sun.phase(shownHour).let { (a, b, t) -> if (t > .5) b else a }

    val vals: Vals? by derivedStateOf { kit?.world?.vals(look, theme, stage.place, weather, sun, shownHour) }

    /** Gökyüzü üstünde okunan yazı rengi. */
    val skyInk: Int by derivedStateOf { 0xFF000000.toInt() or textOn((vals?.color("sky") ?: 0) and 0xFFFFFF) }

    /** Çizim bu değeri okur, her karede yeniden çizilir. */
    fun watch(): Long = frame

    fun step(dt: Double) {
        if (animated) motion.step(dt, speed) else motion.snap(speed)
        frame++
    }

    val bob: Double get() = if (animated && motion.kmh > 1) 2.2 * cos(4 * PI * motion.phase) else 0.0
}

/** Sahne ekrandayken saati yürütür. Ekran kapanınca kare gelmez, çizim durur. */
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

/** Telefonun arkasındaki yer, koşanın gözünden. */
@Composable
fun EyeView(state: SceneState, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    state.watch()
    scaled(390f) { c -> eye(c, kit, vals, state, 0.0, 0.0) }
}

private fun eye(c: Canvas, kit: SceneKit, vals: Vals, state: SceneState, side: Double, up: Double) {
    val m = state.motion
    EyePainter(
        kit.world, state.stage.place.key, vals, CanvasPen(c, vals), Camera.between(side, up, if (state.running) state.bob else 0.0), side,
        if (state.running) m.distance else null, m.distance, m.time, inTurn = side > 0,
    ).draw()
    kit.drawings.drawPart(c, "g0wx", vals)
}

/** Arka kamera görüntüsü, 342 birim genişlikte. [top] ufkun üstünde bırakılan pay. */
@Composable
fun BackView(state: SceneState, top: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    state.watch()
    drawRect(Color(vals.color("sky")))
    scaled(342f) { c ->
        c.translate(-24f, top)
        eye(c, kit, vals, state, 0.0, 0.0)
    }
}

/** Yan kamera. [top] görünen alanın üstte bıraktığı pay, koşu ekranında 150, tam ekranda 200. */
@Composable
fun SideView(state: SceneState, top: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    state.watch()
    drawRect(Color(vals.color("sky")))
    scaled(390f) { c ->
        c.translate(0f, top)
        kit.drawings.drawFile(c, SceneKit.SIDE, vals, state.sidePose())
    }
}

private fun SceneState.sidePose(alpha: Float = 1f) =
    sidePose(motion, weather, stage.place == Place.Road || stage.place == Place.City, alpha)

/** Göz ile yan kamera arasındaki kesintisiz geçiş. [progress] 0 göz, 1 yan. [cut] koşu ekranının altta telefona bıraktığı pay. */
@Composable
fun TurnView(state: SceneState, progress: () -> Float, modifier: Modifier, cut: Float = 0f) = Canvas(modifier) {
    // Taslak 844 birim uzunluktadır. Daha uzun telefonda koşan aşağıda durur, geçişin sonunda oraya iner.
    val extra = size.height / size.width * 390f - 844f - cut
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    state.watch()
    val p = progress().toDouble()
    val side = smooth((p - .14) / .86)
    val up = smooth(p / .6)
    drawRect(Color(vals.color("sky")))
    scaled(390f) { c ->
        c.translate(0f, extra * side.toFloat())
        eye(c, kit, vals, state, side, up)
        val plane = EyePainter.runnerPlane(Camera.between(side, up)) ?: return@scaled
        val saved = c.save()
        c.concat(plane)
        c.translate(0f, 150f)
        kit.drawings.drawFile(c, SceneKit.SIDE, vals, state.sidePose(max(0.0, (p - .965) / .035).toFloat().coerceAtMost(.999f)))
        c.restoreToCount(saved)
    }
}

/** Ön kamera görüntüsü. [zoom], [x] ve [y] 342 birim genişlikte yazılır. */
@Composable
fun SelfieView(state: SceneState, zoom: Float, x: Float, y: Float, width: Float, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    state.watch()
    val m = state.motion
    scaled(width) { c ->
        c.translate(x, y)
        c.scale(zoom, zoom)
        val saved = c.save()
        c.translate(388f, -14f)
        c.scale(-1.12f, 1.12f)
        EyePainter(
            kit.world, state.stage.place.key, vals, TiltedPen(CanvasPen(c, vals)), Camera(0.0, 0.0, 215.0, 66.0), 0.0,
            if (state.running) m.distance else null, m.distance, m.time, inTurn = false, reversed = true,
        ).draw()
        kit.drawings.drawPart(c, "g0wx", vals)
        c.restoreToCount(saved)
        val pose = selfiePose(m)
        kit.drawings.drawPart(c, "back", vals, pose)
        val body = c.save()
        c.concat(Tilt)
        c.scale(4f, 4f)
        c.translate(60f, 70f)
        kit.drawings.drawPart(c, "body", vals, pose)
        c.restoreToCount(body)
        kit.drawings.drawPart(c, "face", vals, pose)
    }
}

/** Yukarıdan bakan merceğin gövdeyi küçülten eğimi. */
private val Tilt = Matrix().apply {
    setValues(floatArrayOf(.25f, .11952f, 30.47f, 0f, .29675f, 70.41f, 0f, .00072f, .545f))
}

/** Taslaktan tek parça: simge, uygulama resmi, el. [box] çizimin kendi genişliğidir. */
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

/** Telefonu tutan el. Taslak 390x844 çizildi, ekran ölçüsüne esner. */
@Composable
fun HandPart(state: SceneState, id: String, modifier: Modifier) = Canvas(modifier) {
    val kit = state.kit ?: return@Canvas
    val vals = state.vals ?: return@Canvas
    drawIntoCanvas {
        val c = it.nativeCanvas
        val saved = c.save()
        c.scale(size.width / 390f, size.height / 844f)
        kit.drawings.drawPart(c, id, vals)
        c.restoreToCount(saved)
    }
}
