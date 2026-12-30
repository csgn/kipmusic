package dev.kipmusic.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Hill
import dev.kipmusic.core.Pace
import dev.kipmusic.core.Progress
import dev.kipmusic.core.Reach
import dev.kipmusic.core.Ridge
import dev.kipmusic.core.RunFacts
import dev.kipmusic.core.progressOf
import dev.kipmusic.ui.scene.LocalAir
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Room of the hills, for the runner over the highest one and for the ground under the lowest one. */
private val TALL = 286.dp
private val HEAD = 92.dp
private val FOOT = 34.dp
private val EDGE = 24.dp
private val FACE = 52.dp

/** The weeks or months before today as hills with the runner on the chosen one, and how the pace went. */
@Composable
fun ProgressScreen(runs: List<RunFacts>, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    var reach by rememberSaveable { mutableStateOf(Reach.Weeks12) }
    val progress = remember(runs, reach, fmt.today) { progressOf(runs, fmt.today, reach, !fmt.settings.sundayFirst) }
    // The last whole week is told first. Whoever began in this one sees it.
    var chosen by rememberSaveable(reach) { mutableIntStateOf(progress.hills.lastIndex - if (progress.hills.dropLast(1).any { it.meters > 0 }) 1 else 0) }
    Column(Modifier.fillMaxSize().ground().verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 16.dp), Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
            Title(stringResource(R.string.progress), onBack)
            Segments(listOf(Reach.Weeks4 to stringResource(R.string.weeks_4), Reach.Weeks12 to stringResource(R.string.weeks_12), Reach.Year to stringResource(R.string.one_year)), reach, { reach = it })
            if (progress.count == 0) KipText(stringResource(R.string.progress_empty), 17.sp, maxLines = 6, modifier = Modifier.padding(4.dp))
            else {
                KipText(ahead(progress), 27.sp, 700, maxLines = 3, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp))
                if (progress.more != null) KipText(stringResource(if (reach.months) R.string.against_months else R.string.against_weeks), 15.sp, maxLines = 3, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
        if (progress.count == 0) return@Column
        Land(progress, chosen, { chosen = it }) { ChosenHill(progress, chosen) { chosen = it } }
        Column(Modifier.padding(horizontal = 12.dp), Arrangement.spacedBy(8.dp)) {
            if (progress.hills.count { it.pace != null } > 1) PaceCard(progress, chosen)
            Card {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    Figure(fmt.distanceUnit(progress.longest), stringResource(R.string.record_longest), Modifier.weight(1f))
                    Figure(fmt.distanceUnit(progress.meters), stringResource(R.string.total), Modifier.weight(1f))
                    Figure(progress.count.toString(), stringResource(R.string.runs_word), Modifier.weight(.7f))
                }
            }
        }
    }
}

/** `7.4 km more per week`. Without anything to compare with it is what was run. */
@Composable
private fun ahead(progress: Progress): String {
    val more = progress.more ?: return runsText(progress.count, progress.meters)
    val months = progress.reach.months
    val by = LocalFmt.current.distanceUnit(abs(more))
    return when {
        abs(more) < 100 -> stringResource(R.string.distance_same)
        more > 0 -> stringResource(if (months) R.string.more_per_month else R.string.more_per_week, by)
        else -> stringResource(if (months) R.string.less_per_month else R.string.less_per_week, by)
    }
}

/** The hills on the full width with the [content] on their ground. A touch or a finger moving over them chooses one. */
@Composable
private fun Land(progress: Progress, chosen: Int, onChoose: (Int) -> Unit, content: @Composable () -> Unit) {
    val fmt = LocalFmt.current
    val hills = progress.hills
    val most = hills.maxOf { it.meters }
    val ridge = remember(progress) { Ridge(hills.map { it.meters / most }) }
    val at by animateFloatAsState(chosen.toFloat(), if (LocalAnimated.current) tween(420) else snap(), label = "runner")
    val air = LocalAir.current
    val ground = air?.behind(air.near) ?: Color(0xFF24523C)
    val crest = lerp(ground, Color.White, .6f)
    val choose by rememberUpdatedState(onChoose)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth
        val step = (wide - EDGE * 2) / hills.lastIndex
        fun x(i: Float): Dp = EDGE + step * i
        fun y(i: Float): Dp = HEAD + (TALL - HEAD - FOOT) * (1 - ridge.at(i.toDouble()).toFloat())
        fun DrawScope.spot(i: Float) = Offset(x(i).toPx(), y(i).toPx())
        fun DrawScope.line(from: Float, to: Float) = Path().apply {
            val parts = ((to - from) * 16).roundToInt()
            for (k in 0..parts) spot(from + (to - from) * k / parts).let { if (k == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) }
        }
        Column(
            Modifier.fillMaxWidth().drawBehind {
                val last = hills.lastIndex.toFloat()
                val land = line(0f, last).apply {
                    lineTo(size.width, spot(last).y); lineTo(size.width, size.height); lineTo(0f, size.height); lineTo(0f, spot(0f).y); close()
                }
                drawPath(land, Brush.verticalGradient(0f to ground, .7f to ground, 1f to ground.copy(alpha = 0f)))
                val width = 3.dp.toPx()
                drawPath(line(0f, last - 1), crest, style = Stroke(width, cap = StrokeCap.Round))
                // The open week still grows.
                drawPath(line(last - 1, last), crest, style = Stroke(width, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, width * 2.4f))))
                for (i in hills.indices) if (hills[i].open) drawCircle(crest, 4.dp.toPx(), spot(i.toFloat()), style = Stroke(2.dp.toPx())) else drawCircle(Color.White, 4.dp.toPx(), spot(i.toFloat()))
                val foot = spot(at)
                drawLine(Color.White, foot, foot.copy(y = foot.y - 12.dp.toPx()), width)
            },
        ) {
            val name = stringResource(R.string.tip_hills)
            Box(
                Modifier.fillMaxWidth().tip(Tip.Hills).height(TALL).testTag("hills").semantics { contentDescription = name }
                    .pointerInput(hills.size, step) {
                        fun pick(x: Float) = choose(((x - EDGE.toPx()) / step.toPx()).roundToInt().coerceIn(0, hills.lastIndex))
                        detectTapGestures { pick(it.x) }
                    }
                    .pointerInput(hills.size, step) {
                        fun pick(x: Float) = choose(((x - EDGE.toPx()) / step.toPx()).roundToInt().coerceIn(0, hills.lastIndex))
                        detectHorizontalDragGestures { change, _ -> change.consume(); pick(change.position.x) }
                    },
            ) {
                val left = (x(at) - FACE / 2).coerceIn(2.dp, wide - FACE - 2.dp)
                val top = y(at) - FACE - 10.dp
                Face(Modifier.absoluteOffset(left, top).size(FACE).border(3.dp, Color.White, CircleShape))
                Tag(fmt.distanceUnit(hills[chosen].meters), x(at), top - 28.dp, wide)
                val high = hills.indexOfFirst { it.meters == most }
                // Next to the runner there is no room for a second number.
                if (step * abs(high - chosen) > 130.dp) Tag(fmt.distanceUnit(most), x(high.toFloat()), y(high.toFloat()) - 32.dp, wide)
                val rest = hills.indices.lastOrNull { i -> hills[i].meters <= 0 && !hills[i].open && hills.take(i).any { it.meters > 0 } }
                if (rest != null) Tag(stringResource(R.string.no_runs), x(rest.toFloat()), TALL - FOOT + 8.dp, wide)
            }
            Box(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) { content() }
        }
    }
}

private val TAG = 120.dp

/** A [text] in the middle of [x], moved in where it would leave the screen. */
@Composable
private fun Tag(text: String, x: Dp, y: Dp, wide: Dp) = Box(
    Modifier.absoluteOffset((x - TAG / 2).coerceIn(12.dp, wide - TAG - 12.dp), y).width(TAG),
    if (x < TAG / 2) Alignment.CenterStart else if (x > wide - TAG / 2) Alignment.CenterEnd else Alignment.Center,
) { KipText(text, 16.sp, 700) }

@Composable
private fun ChosenHill(progress: Progress, chosen: Int, onChoose: (Int) -> Unit) = Card {
    val fmt = LocalFmt.current
    val hill = progress.hills[chosen]
    val count = if (hill.runs.isEmpty()) stringResource(R.string.no_runs) else counted(R.plurals.n_runs, hill.runs.size)
    val highest = hill.meters > 0 && progress.hills.none { it.meters > hill.meters }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconKey(KipIcons.Back, stringResource(R.string.previous), { onChoose(chosen - 1) }, enabled = chosen > 0)
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            KipText(fmt.nameOf(hill, progress.reach), 18.sp, 700, fit = true)
            KipText(if (highest) "$count. ${stringResource(R.string.highest_hill)}" else count, 14.sp, color = Kip.Dim)
        }
        IconKey(KipIcons.Forward, stringResource(R.string.next), { onChoose(chosen + 1) }, enabled = chosen < progress.hills.lastIndex)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), Arrangement.spacedBy(8.dp)) {
        Figure(fmt.distanceUnit(hill.meters), stringResource(R.string.distance), Modifier.weight(1f))
        Figure(fmt.duration(hill.runs.sumOf { it.activeSec }), stringResource(R.string.time), Modifier.weight(1f))
        Figure(hill.pace?.let { fmt.units.rate(it.meters, it.seconds) } ?: "--", fmt.rateName, Modifier.weight(.8f))
    }
}

@Composable
private fun Fmt.nameOf(hill: Hill, reach: Reach): String = when {
    hill.open -> stringResource(if (reach.months) R.string.this_month else R.string.this_week)
    reach.months -> month(YearMonth.from(hill.start))
    else -> week(hill.start)
}

@Composable
private fun Figure(value: String, name: String, modifier: Modifier) = Column(modifier) {
    KipText(value, 19.sp, 700, fit = true)
    KipText(name, 14.sp, color = Kip.Dim, fit = true)
}

/** `40 sec faster` */
@Composable
private fun quicker(paces: Pair<Pace, Pace>): String {
    val fmt = LocalFmt.current
    val (before, after) = paces
    val unit = fmt.units.distance.meters
    val by = if (fmt.units.speed) {
        val more = (after.meters / after.seconds - before.meters / before.seconds) * 3600 / unit
        if (abs(more) < .05) null else "${String.format(fmt.locale, "%.1f", abs(more))} ${fmt.rateName}"
    } else {
        val less = ((before.perKm - after.perKm) * unit / 1000).roundToLong()
        if (less == 0L) null else stringResource(R.string.seconds_n, abs(less))
    }
    return when {
        by == null -> stringResource(R.string.pace_same)
        after.perKm < before.perKm -> stringResource(R.string.pace_faster, by)
        else -> stringResource(R.string.pace_slower, by)
    }
}

/** The pace of every week as a line, the fast ones are high. A week without runs leaves a gap. */
@Composable
private fun PaceCard(progress: Progress, chosen: Int) = Card(gap = 4.dp) {
    val fmt = LocalFmt.current
    KipText(stringResource(R.string.average_pace), 15.sp, color = Kip.Dim)
    val paces = progress.hills.map { it.pace }
    val known = paces.filterNotNull()
    progress.paces?.let { KipText(quicker(it), 24.sp, 700, maxLines = 2) }
    val up = stringResource(R.string.pace_up)
    KipText(if (fmt.units.speed) up else "${stringResource(R.string.per_distance, fmt.units.distanceName)} $up", 15.sp, color = Kip.Dim, maxLines = 2)
    val accent = Kip.Accent
    val card = Kip.Card2
    Canvas(Modifier.padding(top = 6.dp).fillMaxWidth().height(96.dp)) {
        val fast = known.minOf { it.perKm }
        val wide = (known.maxOf { it.perKm } - fast).coerceAtLeast(20.0)
        val edge = 9.dp.toPx()
        fun spot(i: Int) = paces[i]?.let { Offset(edge + (size.width - 2 * edge) * i / paces.lastIndex, edge + (size.height - 2 * edge) * ((it.perKm - fast) / wide).toFloat()) }
        for (i in 1..paces.lastIndex) {
            val (a, b) = (spot(i - 1) ?: continue) to (spot(i) ?: continue)
            drawLine(accent, a, b, 2.5.dp.toPx(), StrokeCap.Round)
        }
        for (i in paces.indices) spot(i)?.let {
            drawCircle(card, (if (i == chosen) 9 else 6).dp.toPx(), it)
            drawCircle(if (i == chosen) Color.White else accent, (if (i == chosen) 7 else 4).dp.toPx(), it)
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        for (one in listOf(known.first(), known.last())) KipText(fmt.rateUnit(one.meters, one.seconds), 14.sp, color = Kip.Dim)
    }
}

/** How the last weeks went, on the first page. */
@Composable
fun ProgressCard(progress: Progress, modifier: Modifier, onOpen: () -> Unit) = Column(
    modifier.fillMaxWidth().key(null, RoundedCornerShape(26.dp), Kip.Card2, onOpen).padding(16.dp), Arrangement.spacedBy(4.dp),
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        KipText(stringResource(R.string.progress), 18.sp, 700, modifier = Modifier.weight(1f))
        Glyph(KipIcons.Forward, 24.dp)
    }
    KipText(ahead(progress), 15.sp, color = Kip.Dim, maxLines = 2)
    val accent = Kip.Accent
    val edge = Kip.Edge
    Canvas(Modifier.padding(top = 8.dp).fillMaxWidth().height(58.dp)) {
        val hills = progress.hills
        val most = hills.maxOf { it.meters }.coerceAtLeast(1.0)
        val gap = 4.dp.toPx()
        val wide = (size.width - gap * hills.lastIndex) / hills.size
        val low = 3.dp.toPx()
        hills.forEachIndexed { i, hill ->
            val high = (size.height * (hill.meters / most)).toFloat().coerceAtLeast(low)
            // The open week is pale, it still grows.
            val color = if (hill.meters <= 0) edge else accent
            drawRoundRect(color, Offset(i * (wide + gap), size.height - high), Size(wide, high), CornerRadius(minOf(4.dp.toPx(), high / 2)), alpha = if (hill.open) .55f else 1f)
        }
    }
}
