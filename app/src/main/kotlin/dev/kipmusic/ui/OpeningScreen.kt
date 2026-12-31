package dev.kipmusic.ui

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Sample
import dev.kipmusic.data.Walked
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** What is heard while a record opens. */
interface OpeningSound {
    fun play()
    fun stop()
}

/** Milliseconds after the touch. */
private const val SHOOT = 350f
private const val BEAMS = 750f
internal const val FLASH = 4_400f
private const val SHOWN = 5_000f

/** The confetti is down. */
private const val END = 9_000f

/** When the picture [i] of [count] stops. */
internal fun stopOf(i: Int, count: Int): Float = if (count == 1) 3_000f else 2_000f + 2_300f * i / (count - 1)

/** So many pictures pass by before the right one. */
internal const val REEL = 26

/** Which picture is in the window, in parts between two of them. It slows down and stops on the last one. */
internal fun reelAt(t: Float, i: Int, count: Int): Float {
    val part = ((t - BEAMS) / (stopOf(i, count) - BEAMS)).coerceIn(0f, 1f)
    return if (part == 1f) REEL.toFloat() else REEL * (1 - (1 - part).pow(2.4f))
}

private fun part(t: Float, from: Float, time: Float) = ((t - from) / time).coerceIn(0f, 1f)

/** Shoots a little over its end and comes back. */
private fun spring(p: Float) = if (p >= 1f) 1f else (1 + 2.7f * (p - 1).pow(3) + 1.7f * (p - 1).pow(2))

/** The record comes out of its sleeve and shows the coupons it holds. What they are was decided when the road ended. */
@Composable
fun OpeningScreen(record: Walked, sound: OpeningSound?, onTouch: () -> Unit, onDone: () -> Unit) {
    val animated = LocalAnimated.current
    // One that was opened before only shows what it held.
    var open by rememberSaveable { mutableStateOf(record.opened) }
    var over by rememberSaveable { mutableStateOf(record.opened) }
    var t by remember { mutableFloatStateOf(if (over) END else 0f) }
    // Before the touch another clock lets the sleeve tremble.
    var idle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(open, over, animated) {
        if (!animated || open && t >= END) return@LaunchedEffect
        val from = withFrameMillis { it }
        val at = t
        if (!open) while (true) withInfiniteAnimationFrameMillis { idle = (it - from).toFloat() }
        while (t < END) withFrameMillis { t = at + (it - from) }
    }
    DisposableEffect(sound) { onDispose { sound?.stop() } }
    val samples = record.coupons.map { it.sample }
    val shown by remember { derivedStateOf { over || open && t >= SHOWN } }
    val color = record.road.kind.color
    Box(Modifier.fillMaxSize()) {
        val pictures = Sample.entries.associateWith { rememberVectorPainter(it.icon) }
        val note = rememberVectorPainter(KipIcons.Note)
        Canvas(Modifier.fillMaxSize()) {
            rays(if (animated) (idle + t) / 1000 else 0f)
            when {
                !open -> closed(idle, color)
                over || t >= FLASH -> Unit
                else -> opening(t, color, samples, pictures, note)
            }
            if (open && !over && t in FLASH - 120..FLASH + 420) drawRect(Color.White, Offset(0f, -AROUND.toPx()), Size(size.width, size.height + 2 * AROUND.toPx()), alpha = if (t < FLASH) part(t, FLASH - 120, 120f) else 1 - part(t, FLASH, 420f))
        }
        if (!open) Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
            KipText(stringResource(R.string.road_done, record.road.kind.label()), 32.sp, 700, maxLines = 2, align = TextAlign.Center, modifier = Modifier.padding(top = 40.dp).semantics { heading() })
            BigPill(stringResource(R.string.open_record), {
                if (!open) {
                    open = true
                    onTouch()
                    if (animated) sound?.play() else over = true
                }
            }, height = 64.dp)
        }
        if (open && !shown) Pill(stringResource(R.string.skip), { over = true; t = SHOWN; sound?.stop() }, Modifier.align(Alignment.TopEnd).padding(16.dp).heightIn(min = 48.dp), Color.Black)
        // The coupons come while the light of the flash goes.
        val here by remember { derivedStateOf { over || open && t >= FLASH } }
        if (here) Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 56.dp, bottom = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                KipText(counted(R.plurals.coupons_n, samples.size), 46.sp, 700, YellowBright, align = TextAlign.Center, modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite })
                val tasks = record.road.tasks.size
                if (tasks > 0) KipText(stringResource(R.string.tasks_of, record.road.done, tasks), 17.sp, 600, align = TextAlign.Center, modifier = Modifier.padding(bottom = 12.dp))
                samples.forEachIndexed { i, sample ->
                    Ticket(sample, false, Modifier.graphicsLayer {
                        val p = if (over || !animated) 1f else spring(part(t, FLASH + 150 + i * 120, 320f))
                        scaleX = p
                        scaleY = p
                        alpha = p.coerceIn(0f, 1f)
                    })
                }
            }
            if (shown) BigPill(stringResource(R.string.coupons_add), onDone, Modifier.padding(bottom = 16.dp), height = 64.dp)
        }
        if (animated) Canvas(Modifier.fillMaxSize()) { if (open && t in FLASH..END) confetti((t - FLASH) / 1000) }
    }
}

/** The light reaches under the bars of the phone. */
private val AROUND = 120.dp

private val Deep = Color(0xFF261A40)
private val Ray = Color(0xFF392A5E)

private fun DrawScope.rays(sec: Float) {
    val around = AROUND.toPx()
    val middle = Offset(size.width / 2, size.height * .69f)
    drawRect(Deep, Offset(0f, -around), Size(size.width, size.height + 2 * around))
    val far = size.height * 1.3f
    val turn = sec * .06f
    val path = Path()
    for (i in 0 until 16) {
        val a = turn + i * PI.toFloat() / 8
        path.moveTo(middle.x, middle.y)
        path.lineTo(middle.x + far * cos(a), middle.y + far * sin(a))
        path.lineTo(middle.x + far * cos(a + PI.toFloat() / 16), middle.y + far * sin(a + PI.toFloat() / 16))
        path.close()
    }
    drawPath(path, Ray)
}

private fun DrawScope.sleeve(top: Offset, side: Float, color: Color) {
    drawRoundRect(color, top, Size(side, side), CornerRadius(side * .06f))
    translate(top.x + side * .2f, top.y + side * .2f) { mark(side * .6f) }
}

/** A question mark in a square of this [side]. */
private fun DrawScope.mark(side: Float) {
    val u = side / 24
    drawPath(Path().apply { moveTo(6.5f * u, 8.5f * u); cubicTo(6.5f * u, 1.5f * u, 17.5f * u, 1.5f * u, 17.5f * u, 8.2f * u); cubicTo(17.5f * u, 12f * u, 12f * u, 11.5f * u, 12f * u, 16f * u) }, Color.Black, style = Stroke(4.2f * u))
    drawCircle(Color.Black, 2.5f * u, Offset(12f * u, 21f * u))
}

private fun DrawScope.closed(t: Float, color: Color) {
    val side = size.minDimension * .62f
    val top = Offset((size.width - side) / 2, (size.height - side) * .54f)
    // Every two seconds it cannot wait any longer.
    val beat = t % 2_000
    val shake = if (beat < 520) sin(beat / 520 * PI.toFloat() * 7) * (1 - beat / 520) else 0f
    withTransform({ rotate(shake * 5, top + Offset(side / 2, side)) }) {
        disc(top + Offset(side / 2, side * (.18f - .05f * kotlin.math.abs(shake))), side * .45f, shake * 30)
        sleeve(top, side, color)
    }
}

private fun DrawScope.opening(t: Float, color: Color, samples: List<Sample>, pictures: Map<Sample, Painter>, note: Painter) {
    val side = size.minDimension * .58f
    // It crouches first and then lets go.
    val crouch = if (t < SHOOT) sin(part(t, 0f, SHOOT) * PI.toFloat()) * .1f else 0f
    val out = spring(part(t, SHOOT, 500f))
    val shake = if (t > SHOOT) sin(t / 28) * (2.5f + 3 * part(t, 3_200f, 1_200f)).dp.toPx() else 0f
    val top = Offset((size.width - side) / 2 + shake, size.height * .95f - side)
    val radius = side * .43f
    val middle = Offset(size.width / 2 + shake, top.y + side * .2f - out * side * .22f)
    val count = samples.size
    // The windows shrink where four have to stand side by side.
    val window = minOf(116.dp.toPx(), (size.width - 20.dp.toPx()) / count - 10.dp.toPx())
    val row = size.height * .23f
    fun windowAt(i: Int) = Offset(size.width / 2 + (i - (count - 1) / 2f) * (window + 10.dp.toPx()), row + if (count > 2 && (i == 0 || i == count - 1)) window * .12f else 0f)
    for (i in 0 until count) {
        val grown = part(t, BEAMS + i * 130, 320f)
        if (grown <= 0f) continue
        val to = middle + (windowAt(i) - middle) * grown
        val half = window * (.12f + .34f * grown)
        val beam = samples[i].color.takeIf { t >= stopOf(i, count) } ?: SampleColors[(i + (t / 160).toInt()) % SampleColors.size]
        val shape = Path().apply { moveTo(middle.x - window * .1f, middle.y); lineTo(to.x - half, to.y); lineTo(to.x + half, to.y); lineTo(middle.x + window * .1f, middle.y); close() }
        drawPath(shape, Brush.verticalGradient(listOf(beam.copy(alpha = .9f), Color.White.copy(alpha = .75f)), to.y, middle.y))
    }
    notes(t, middle, note)
    disc(middle, radius, t * .5f)
    sleeve(top + Offset(0f, side * crouch), side, color)
    for (i in 0 until count) {
        val grown = spring(part(t, BEAMS + i * 130, 320f))
        // The pictures are kept in one size and only stretched, they are drawn anew for each other size.
        if (grown > 0f) scale(grown * (1 + .16f * bump(t, stopOf(i, count))), windowAt(i)) { slot(windowAt(i), window, reelAt(t, i, count), i, samples[i], pictures) }
    }
}

/** A short swelling when a picture stops. */
private fun bump(t: Float, at: Float) = if (t < at) 0f else (1 - part(t, at, 320f)).pow(2)

private fun DrawScope.slot(at: Offset, side: Float, reel: Float, i: Int, won: Sample, pictures: Map<Sample, Painter>) {
    val box = Rect(at - Offset(side / 2, side / 2), Size(side, side))
    val shape = Path().apply { addRoundRect(RoundRect(box, CornerRadius(side * .2f))) }
    fun of(n: Int) = if (n >= REEL) won else Sample.entries[(n * 5 + i * 3) % Sample.entries.size]
    clipPath(shape) {
        val first = reel.toInt()
        for (n in first..first + 1) {
            val y = box.top + (n - reel) * side
            val one = of(n)
            drawRect(one.color, Offset(box.left, y), Size(side, side + 1))
            val big = side * .56f
            translate(box.left + (side - big) / 2, y + (side - big) / 2) { with(pictures.getValue(one)) { draw(Size(big, big), colorFilter = ColorFilter.tint(Color.Black)) } }
        }
    }
    drawPath(shape, Color.White, style = Stroke(5.dp.toPx()))
}

/** Notes and small records fly out of the sleeve. Each has its own way, the same every time. */
private fun DrawScope.notes(t: Float, from: Offset, note: Painter) {
    val whole = 30.dp.toPx()
    for (i in 0 until 44) {
        val age = (t - SHOOT - 100 - i * 85) / 1_500
        if (age !in 0f..1f) continue
        val aside = sin(i * 12.99f) * size.width * .62f
        val high = size.height * (.5f + .28f * cos(i * 7.31f))
        val at = Offset(from.x + aside * age, from.y - high * (2.1f * age - 1.25f * age * age))
        val big = (15 + i % 4 * 5).dp.toPx() * max(.4f, minOf(1f, age * 6))
        rotate(i * 40f + age * 260f * if (i % 2 == 0) 1 else -1, at) {
            if (i % 4 == 0) disc(at, big * .6f, 0f)
            else scale(big / whole, at) { translate(at.x - whole / 2, at.y - whole / 2) { with(note) { draw(Size(whole, whole), 1 - part(age, .8f, .2f), ColorFilter.tint(SampleColors[i % SampleColors.size])) } } }
        }
    }
}

private fun DrawScope.confetti(sec: Float) {
    val colors = SampleColors + Color.White
    val around = AROUND.toPx()
    for (i in 0 until 90) {
        val late = (i * 37 % 90) / 90f * 1.6f
        val age = sec - late
        if (age <= 0) continue
        val y = -around + (size.height + 2 * around) * age / (2f + (i % 5) * .22f)
        if (y > size.height + around) continue
        val x = (i * 61 % 97) / 97f * size.width + sin(age * 3 + i) * 14.dp.toPx()
        val wide = (7 + i % 3 * 2).dp.toPx()
        // It turns over in falling and looks thinner then.
        val thin = wide * (.3f + .7f * kotlin.math.abs(cos(age * 5 + i)))
        rotate(i * 33f + age * 140, Offset(x, y)) { drawRect(colors[i % colors.size], Offset(x - wide / 2, y - thin / 2), Size(wide, thin)) }
    }
}
