package dev.kipmusic.ui.scene

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Weather
import dev.kipmusic.core.contrast
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

/** What the classic style wears in one weather at one hour: the sky, the land under it, the bar of the menus and the cards. */
data class Air(
    val weather: Weather, val part: DayPart, val calm: Boolean,
    val top: Color, val mid: Color, val low: Color,
    val far: Color, val near: Color, val tree: Color, val cloud: Color,
    val bar: Color, val barInk: Color, val edge: Color, val card: Color, val inner: Color,
    /** How much of the sun and of the moon is seen, 0-1. */
    val sun: Float, val moon: Float, val stars: Float, val glow: Color,
) {
    val snows: Boolean get() = weather == Weather.Snow
    val wet: Boolean get() = weather == Weather.Rain || weather == Weather.Storm

    /** The colour of the [land] where texts lie on it. Fresh snow would swallow them. */
    fun behind(land: Color): Color {
        var color = mix(land.toArgb(), low.toArgb(), .5)
        while (contrast(color and 0xFFFFFF, 0xFFFFFF) < 5.5) color = mix(color, BLACK, .1)
        return Color(color)
    }
}

/** The colours of the open classic frame. Outside of it there are none and cards keep their plain grey. */
val LocalAir = compositionLocalOf<Air?> { null }

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private fun solid(vararg rgb: Int) = IntArray(rgb.size) { BLACK or rgb[it] }

private fun day(weather: Weather) = when (weather) {
    Weather.Clear -> solid(0x1C68BD, 0x1D5DA0, 0x12365F)
    Weather.Cloud -> solid(0x56687C, 0x46566A, 0x26303D)
    Weather.Rain -> solid(0x34546B, 0x284456, 0x13232F)
    Weather.Storm -> solid(0x443D6B, 0x302C50, 0x15142A)
    Weather.Snow -> solid(0x4F708D, 0x46637E, 0x2B3F52)
    Weather.Fog -> solid(0x4A5655, 0x465251, 0x323D3E)
}

private fun tone(part: DayPart) = when (part) {
    DayPart.Dawn -> solid(0x8F4F6E, 0x6A4F80, 0x262A50)
    DayPart.Day -> null
    DayPart.Dusk -> solid(0xB04A26, 0x8A3A48, 0x2C1C3A)
    DayPart.Night -> solid(0x13214D, 0x0F1A3C, 0x080D20)
}

/** The air between two parts of the day, [t] of the way from [part] to [next]. The [known] weather shows its sun and moon, a guessed one only the hour. */
fun airOf(weather: Weather, part: DayPart, next: DayPart = part, t: Double = 0.0, calm: Boolean = false, known: Boolean = true): Air {
    fun one(at: DayPart): IntArray {
        val tone = tone(at)
        val night = at == DayPart.Night
        val snow = weather == Weather.Snow
        val share = if (night) .78 else if (weather == Weather.Clear) 1.0 else .42
        val dark = doubleArrayOf(.45, .62, .7)
        val sky = day(weather).mapIndexed { i, c -> (if (tone == null) c else mix(c, tone[i], share)).let { if (calm) mix(it, BLACK, dark[i]) else it } }
        val land = BLACK or when {
            snow -> 0xDFEAF4
            weather == Weather.Fog -> 0x8B9A99
            weather == Weather.Rain || weather == Weather.Storm -> 0x2C4A4B
            else -> 0x3F8A5F
        }
        val down = if (calm) .7 else if (night) .62 else if (at != DayPart.Day) .4 else if (snow) .0 else .12
        val bar = if (snow) mix(mix(BLACK or 0xF1F7FD, sky[2], if (night) .8 else if (at == DayPart.Day) .04 else .2), BLACK, if (calm) .74 else .0)
        else mix(mix(land, sky[2], if (weather == Weather.Fog) .45 else .3), BLACK, minOf(.8, down + .18))
        val cloud = BLACK or if (weather == Weather.Storm) 0x1D1A33 else if (night) 0x6D7BA3 else if (at == DayPart.Day) 0xB4C4D6 else 0xD9A196
        return intArrayOf(
            sky[0], sky[1], sky[2],
            mix(mix(land, sky[1], if (snow) .38 else .5), BLACK, down * .6), mix(mix(land, sky[2], if (snow) .06 else .2), BLACK, down),
            mix(BLACK or if (snow) 0x5D7F86 else 0x1C4636, BLACK, down * .8), cloud, bar, mix(bar, WHITE, if (night || calm) .4 else .8),
            // Cards are dark glass before the sky, drawn as one flat colour.
            mix(sky[1], BLACK or 0x080D16, .62), mix(sky[1], BLACK or 0x2A3140, .7),
            BLACK or if (at == DayPart.Day) 0xFFE28A else 0xFFC27A,
        )
    }
    val from = one(part)
    val c = if (t <= 0 || next == part) from else one(next).let { to -> IntArray(from.size) { mix(from[it], to[it], t) } }
    val night = ((if (part == DayPart.Night) 1 - t else .0) + if (next == DayPart.Night) t else .0).toFloat()
    val clear = weather == Weather.Clear
    val dark = contrast(c[7] and 0xFFFFFF, 0x10202F) < contrast(c[7] and 0xFFFFFF, 0xFFFFFF)
    return Air(
        weather, if (t > .5) next else part, calm, Color(c[0]), Color(c[1]), Color(c[2]), Color(c[3]), Color(c[4]), Color(c[5]), Color(c[6]),
        Color(c[7]), if (dark) Color.White else Color(0xFF10202F), Color(c[8]), Color(c[9]), Color(c[10]),
        if (clear && known) 1 - night else 0f, if (clear && known) night else 0f, if (clear) night else if (weather == Weather.Cloud) night * .3f else 0f, Color(c[11]),
    )
}

/** Where a drop is that began at [from] of the height and falls [speed] a second. It leaves below and comes back above. */
fun fallen(from: Float, time: Double, speed: Float, height: Float): Float {
    val way = height + 2 * SPARE
    return ((from * way + time * speed) % way).toFloat() - SPARE
}

private const val SPARE = 40f

/** Light of the lightning over the sky. One soft flash in nine seconds. */
fun flash(time: Double): Float {
    val at = time % 9 - 8.1
    return if (at <= 0 || at >= .5) 0f else (.25 * sin(PI * at / .5)).toFloat()
}

/** Lets the weather of the classic style move. A slow cloud needs fewer pictures than rain, and a clear sky needs none. */
@Composable
fun AirClock(state: SceneState) {
    val pace = when (state.weather) {
        Weather.Clear -> 0L
        Weather.Cloud, Weather.Fog -> 90L
        else -> 24L
    }
    LaunchedEffect(state, state.animated, pace) {
        if (!state.animated || pace == 0L) return@LaunchedEffect
        // No frames arrive with the screen off, so it stops there.
        var last = withInfiniteAnimationFrameNanos { it }
        while (true) {
            delay(pace)
            withInfiniteAnimationFrameNanos { now ->
                state.airTime += ((now - last) / 1e9).coerceIn(.0, .2)
                last = now
            }
        }
    }
}

private fun path(data: String) = PathParser().parsePathString(data).toPath()

/** Shapes of the design, on a width of 390. */
private object Shapes {
    val far = path("M0 120 C60 60 120 70 180 110 C240 60 310 40 390 100 V300 H0 Z")
    val near = path("M0 170 C80 120 150 150 220 165 C290 130 340 140 390 160 V300 H0 Z")
    val trees = path("M44 158 l13 -42 13 42 z M66 160 l10 -32 10 32 z M318 152 l14 -46 14 46 z M344 156 l10 -34 10 34 z")
    val cloud = path("M30 74 a24 24 0 0 1 2 -48 a36 36 0 0 1 66 -10 a28 28 0 0 1 44 18 a21 21 0 0 1 28 40 z")
    val moon = path("M50 8 A34 34 0 1 0 72 52 A28 28 0 0 1 50 8 Z")
    val bolt = path("M56 0 L22 78 H46 L18 190 L78 62 H52 L74 0 Z")
    val crest = path("M0 12 C50 0 96 4 150 12 C210 21 270 3 330 6 C356 7 376 11 390 14 V30 H0 Z")
    val ridge = path("M0 12 C50 0 96 4 150 12 C210 21 270 3 330 6 C356 7 376 11 390 14")
    val grass = path("M22 9 l-4 -9 M24 9 v-10 M26 9 l5 -8 M118 9 l-4 -8 M120 9 l1 -10 M123 10 l5 -7 M232 13 l-4 -9 M234 13 v-10 M237 12 l5 -8 M352 8 l-4 -7 M354 8 l1 -8 M357 8 l5 -6")
    val cap = path(
        "M8 18 C10 6 30 3 60 5 C95 0 130 7 165 4 C205 0 240 8 275 4 C310 1 348 3 358 17 C350 13 338 12 326 14 C312 21 300 12 280 12 " +
            "C255 11 246 19 228 14 C200 10 180 14 160 12 C140 20 126 13 104 12 C80 11 70 17 52 13 C36 11 20 12 8 18 Z",
    )
    val splash = path("M40 12 l-5 -6 M44 12 l5 -7 M128 12 l-4 -5 M132 12 l6 -7 M214 12 l-6 -6 M218 12 l4 -7 M306 12 l-4 -7 M310 12 l6 -5")
}

private class Puff(val x: Float, val y: Float, val width: Float, val alpha: Float)

private fun clouds(weather: Weather) = when (weather) {
    Weather.Clear, Weather.Fog -> emptyList()
    Weather.Cloud -> listOf(Puff(200f, 72f, 180f, .5f), Puff(270f, 146f, 165f, .34f))
    Weather.Rain -> listOf(Puff(200f, 72f, 190f, .42f), Puff(275f, 140f, 165f, .3f))
    Weather.Storm -> listOf(Puff(190f, 62f, 230f, .75f), Puff(260f, 130f, 190f, .6f))
    Weather.Snow -> listOf(Puff(205f, 74f, 180f, .42f), Puff(275f, 146f, 160f, .3f))
}

/** Banks of fog: height of the top, thickness, strength. */
private val Banks = listOf(floatArrayOf(60f, 170f, .2f), floatArrayOf(230f, 200f, .16f), floatArrayOf(430f, 220f, .2f), floatArrayOf(600f, 200f, .22f))

private class Drop(val x: Float, val y: Float, val size: Float)

private val Drops = Random(7).let { r -> List(72) { Drop(r.nextFloat(), r.nextFloat(), r.nextFloat()) } }

/**
 * The sky behind a classic screen. The [front] page has its texts on cards and shows the whole landscape.
 * On the others texts lie right on it, so the land is darker and what is in the sky is faint. [clear] is the height of the status bar.
 */
@Composable
fun AirView(state: SceneState, front: Boolean, clear: Dp) {
    AirClock(state)
    val seen = if (front) 1f else .22f
    Landscape({ state.air }, front, clear)
    Box(Modifier.fillMaxSize().graphicsLayer().drawBehind { moving(state, seen, clear.toPx()) })
}

/** The sky and the land without what moves in it. [light] fades the sun and the moon where texts lie on them. The drawing reads [now], so a changing sky does not build the screen anew. */
@Composable
fun Landscape(now: () -> Air, front: Boolean, clear: Dp, light: () -> Float = { 1f }) {
    Box(
        Modifier.fillMaxSize().graphicsLayer().drawWithCache {
            val u = size.width / 390f
            val air = now()
            val seen = (if (front) 1f else .22f) * light()
            val sky = Brush.verticalGradient(0f to air.top, .42f to air.mid, 1f to air.low)
            val far = if (front) air.far else air.behind(air.far)
            val near = if (front) air.near else air.behind(air.near)
            val sun = Offset(306 * u, clear.toPx() + 136 * u)
            // Small texts of the other pages scroll over the sun, so it is only a hint there.
            val power = (if (front) 1f else .08f) * light() * if (air.calm) .6f else 1f
            val shine = Brush.radialGradient(listOf(air.glow.copy(alpha = .4f * power * air.sun), air.glow.copy(alpha = 0f)), sun, 210 * u)
            onDrawBehind {
                drawRect(sky)
                for (i in 0 until (46 * air.stars).roundToInt()) Drops[i].let {
                    drawCircle(Color.White, (.6f + it.size) * u, Offset(it.x * size.width, it.y * size.height * .6f), alpha = (.4f + .5f * it.size) * if (front) 1f else .5f)
                }
                if (air.sun > 0) {
                    drawRect(shine)
                    drawCircle(air.glow, 50 * u, sun, alpha = power * air.sun)
                }
                if (air.moon > 0) shape(u, 286 * u, clear.toPx() + 88 * u, .95f) { drawPath(Shapes.moon, Color(0xFFF3ECD2), alpha = seen * air.moon) }
                shape(u, 0f, size.height - 268 * u, 1f) {
                    drawPath(Shapes.far, far)
                    drawPath(Shapes.near, near)
                    if (front) drawPath(Shapes.trees, air.tree)
                }
            }
        },
    )
}

private inline fun DrawScope.shape(u: Float, x: Float, y: Float, k: Float, draw: DrawScope.() -> Unit) = translate(x, y) { scale(u * k, u * k, Offset.Zero) { draw() } }

private fun DrawScope.moving(state: SceneState, seen: Float, clear: Float) {
    val air = state.air
    val time = state.airTime
    val u = size.width / 390f
    val calm = if (air.calm) .5f else 1f
    clouds(air.weather).forEachIndexed { i, one ->
        val drift = 20 * sin(2 * PI * time / (44 + 14 * i)).toFloat()
        shape(u, (one.x + drift) * u, clear + (one.y - 12) * u, one.width / 200f) { drawPath(Shapes.cloud, air.cloud, alpha = one.alpha * calm * seen.coerceAtLeast(.25f)) }
    }
    when (air.weather) {
        Weather.Fog -> Banks.forEachIndexed { i, (y, tall, alpha) ->
            val x = 195 + 30 * sin(2 * PI * time / (28 + 10 * i)).toFloat()
            mist(Rect(Offset((x - 285) * u, clear + y * u), Size(570 * u, tall * u)), alpha * (if (air.part == DayPart.Night) .5f else 1f) * calm * if (seen < 1) .6f else 1f)
        }
        Weather.Rain, Weather.Storm -> {
            val storm = air.weather == Weather.Storm
            if (storm) {
                shape(u, 268 * u, clear + 50 * u, .9f) { drawPath(Shapes.bolt, Color(0xFFFFE9A3), alpha = .85f * seen * calm.coerceAtLeast(.7f)) }
                flash(time).let { if (it > 0) drawRect(Color(0xFFCFD3FF), alpha = it * calm) }
            }
            val slant = if (storm) .21f else .09f
            for (i in 0 until if (storm) 72 else 48) Drops[i].let { d ->
                val close = i % 3 == 0
                val long = if (close) 28 * u else 16 * u
                val y = fallen(d.y, time, (if (close) 880 else 560) * u, size.height)
                val x = (d.x * 1.2f * size.width - y * slant).let { if (it < 0) it + size.width else it }
                drawLine(Color(0xFFCDE8FA), Offset(x, y), Offset(x - long * slant, y + long), (if (close) 1.8f else 1.2f) * u, StrokeCap.Round, alpha = (if (close) .5f else .34f) * calm.coerceAtLeast(.7f))
            }
        }
        Weather.Snow -> for (i in 0 until 52) Drops[i].let { d ->
            val close = i % 3 == 0
            val y = fallen(d.y, time, (if (close) 76 else 44) * u, size.height)
            val x = d.x * size.width + 14 * u * cos(2 * PI * (time / 9 + d.size)).toFloat()
            drawCircle(Color.White, (if (close) 2 + 2 * d.size else 1 + d.size) * u, Offset(x, y), alpha = (if (close) .85f else .6f) * calm.coerceAtLeast(.7f))
        }
        else -> Unit
    }
}

/** An oval of fog without an edge. */
private fun DrawScope.mist(area: Rect, alpha: Float) = translate(area.left, area.top) {
    scale(1f, area.height / area.width, Offset.Zero) {
        val middle = Offset(area.width / 2, area.width / 2)
        val haze = Color(0xFFE2EAEC)
        drawCircle(Brush.radialGradient(listOf(haze.copy(alpha = alpha), haze.copy(alpha = 0f)), middle, area.width / 2), area.width / 2, middle)
    }
}

/** How far the hills of the menu bar rise above it, on a width of 390. */
private const val RISE = 13f

/** The bar of the menus is the ground nearest to the viewer: grass, a wet field with puddles, or snow. */
fun Modifier.barGround(air: Air, front: Boolean): Modifier = drawBehind {
    val u = size.width / 390f
    drawRect(air.bar)
    // Other pages have keys close to the bar, so its hills are low there.
    val high = if (front) 1f else .5f
    translate(0f, -RISE * u * high) { scale(u, u * high, Offset.Zero) {
        // The crest ends below the edge of the bar, so there is no line between them.
        drawPath(Shapes.crest, air.bar)
        if (air.snows) drawPath(Shapes.ridge, air.edge, style = Stroke(5f))
        else if (front && !air.wet && air.weather != Weather.Fog) drawPath(Shapes.grass, air.bar, style = Stroke(2.6f, cap = StrokeCap.Round))
        if (air.wet) for ((x, y, r) in Puddles) for ((k, alpha) in listOf(1f to .4f, .46f to .6f)) {
            drawOval(Color(0xFFBFE0F7), Offset(x - r * k, y - r * k * .19f), Size(2 * r * k, 2 * r * k * .19f), alpha, Stroke(1.4f))
        }
    } }
    if (air.weather == Weather.Fog) mist(Rect(Offset(-40 * u, -36 * u), Size(470 * u, 60 * u)), if (air.calm) .14f else .3f)
}

private val Puddles = listOf(floatArrayOf(78f, 19f, 18f), floatArrayOf(238f, 20f, 21f), floatArrayOf(352f, 18f, 13f))

/** The weather reaches the card too: snow settles on its upper edge, rain splashes there. */
fun Modifier.weathered(air: Air?): Modifier = if (air == null || !(air.snows || air.wet)) this else drawWithContent {
    drawContent()
    val u = density
    val wide = size.width / 366f
    translate(0f, if (air.snows) -9 * u else -13 * u) {
        scale(wide, u, Offset.Zero) {
            if (air.snows) drawPath(Shapes.cap, if (air.calm || air.part == DayPart.Night) Color(0xFFC4D0E0) else Color(0xFFEEF5FC))
            else drawPath(Shapes.splash, Color(0xFFBFE0F7), alpha = if (air.calm) .5f else .75f, style = Stroke(1.6f, cap = StrokeCap.Round))
        }
    }
}
