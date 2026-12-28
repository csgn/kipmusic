package dev.kipmusic.ui

import dev.kipmusic.core.contrast
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.timeText
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunNow
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Height of the panel of a run when it is pulled down, without the phone's own bar. */
val RUN_PANEL = 142.dp

/** The same with the large distance and the keys in it. */
private val OPEN_PANEL = 262.dp

/** Height of the panel, [part] is 0 when it is up and 1 when it is pulled down. */
fun panelHeight(part: Float): Dp = lerp(OPEN_PANEL, RUN_PANEL, part)

/** What stands at the lower edge of a run, the column of keys above a small panel is higher than a large panel. */
val DECK = 440.dp

private const val FOLD_MS = 460

/** Speed of a finger in pixels per second that pulls the panel on from any height. */
private const val FLING = 700f

/** How far the panel is pulled down, only while it is [free]. It follows the finger and then goes on to one of its two places. */
class Fold(private val at: Animatable<Float, *>, val free: Boolean, val drag: Modifier) {
    val part: Float get() = at.value
}

@Composable
fun rememberFold(folded: Boolean, free: Boolean, onFold: (Boolean) -> Unit): Fold {
    val scope = rememberCoroutineScope()
    val at = remember { Animatable(if (folded) 1f else 0f) }
    val motion = if (LocalAnimated.current) tween<Float>(FOLD_MS) else snap()
    LaunchedEffect(folded) { at.animateTo(if (folded) 1f else 0f, motion) }
    val way = with(LocalDensity.current) { ((OPEN_PANEL - RUN_PANEL) * sizeScale()).toPx() }
    val fold by rememberUpdatedState(onFold)
    val state = rememberDraggableState { scope.launch { at.snapTo((at.value + it / way).coerceIn(0f, 1f)) } }
    val drag = Modifier.draggable(state, Orientation.Vertical, free, onDragStopped = { speed ->
        val to = if (speed > FLING) true else if (speed < -FLING) false else at.value > .5f
        if (to != folded) fold(to)
        scope.launch { at.animateTo(if (to) 1f else 0f, motion) }
    })
    return Fold(at, free, drag)
}

/**
 * The numbers of the run and the three keys. With [part] 0 all of it is in the panel, with 1 the keys stand in a column under the right thumb.
 * [away] sinks the numbers out of sight, [keys] is how visible the keys are. The column keeps clear of what ends at [clear].
 */
@Composable
fun RunDeck(
    run: RunNow, player: PlayerUi, commands: PlayerCommands, does: RunActions, part: Float, bottom: Dp,
    away: Float = 0f, keys: Float = 1f, clear: Dp = 0.dp, fold: Fold? = null, onEnd: () -> Unit = {},
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val tall = maxHeight
    val wide = maxWidth
    val panel = panelHeight(part)
    if (away < 1) Box(Modifier.offset(y = tall - bottom - panel - HANDLE + (panel + bottom + HANDLE) * away).fillMaxWidth().height(panel + HANDLE + bottom).then(fold?.drag ?: Modifier).leaving(away > 0)) {
        Box(Modifier.padding(top = HANDLE).fillMaxWidth().alpha((1 - 2.5f * away).coerceAtLeast(0f))) {
            if (part < .5f) Box(Modifier.alpha(1 - 2 * part)) { LargeNumbers(run, does.pause) }
            else Box(Modifier.alpha(2 * part - 1)) { SmallNumbers(run, does.pause) }
        }
        val small = part > .5f
        if (fold?.free != false) Box(
            Modifier.align(Alignment.TopCenter).size(140.dp, 44.dp).key(stringResource(if (small) R.string.unfold_panel else R.string.fold_panel)) { does.fold(!small) },
            Alignment.Center,
        ) { Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(LocalScene.current.floorInk.copy(alpha = .6f))) }
    }
    // Standing still, this box must not listen: it would take the touches meant for what is below it.
    if (keys > 0) Box(Modifier.fillMaxSize().alpha(keys).then(if (keys < 1) Modifier.leaving(true) else Modifier)) {
        RunKeys(run.paused, player, commands, does, part, wide, tall - bottom - 14.dp, tall - bottom - RUN_PANEL - 30.dp, clear, onEnd)
    }
}

/** Room above the panel for the line it is pulled by. */
private val HANDLE = 28.dp

@Composable
private fun LargeNumbers(run: RunNow, onPause: () -> Unit) {
    val fmt = LocalFmt.current
    val ink = LocalScene.current.floorInk
    val distance = fmt.units.distance(run.meters)
    val label = "${stringResource(R.string.distance)} ${fmt.units.distanceName}"
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp)) {
        Row(Modifier.fillMaxWidth().height(84.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$label $distance" }, Arrangement.spacedBy(8.dp)) {
                KipText(distance, (if (distance.length > 4) 60 else 74).sp, 700, ink, modifier = Modifier.weight(1f, false).alignByBaseline())
                KipText(fmt.units.distanceName, 24.sp, 700, ink, modifier = Modifier.alignByBaseline())
            }
            if (run.paused) KipText(stringResource(R.string.time_paused), 17.sp, 700, ink)
            else Pill(stringResource(R.string.pause_run), onPause, Modifier.widthIn(max = 156.dp).heightIn(min = 52.dp), Kip.Accent, KipIcons.Pause, size = 16.sp)
        }
        val percent = run.percent
        Box(Modifier.padding(end = 4.dp, bottom = 10.dp)) { if (percent != null) Bar(percent / 100f, color = floorTint(), back = ink.copy(alpha = .28f)) else Box(Modifier.height(8.dp)) }
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Fact(KipIcons.Time, timeText(run.activeSec), "", stringResource(R.string.time))
            Fact(KipIcons.Pace, fmt.units.rateOf(run.kmh), fmt.rateName, stringResource(if (fmt.settings.speed) R.string.speed else R.string.pace))
            Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp, Alignment.End), Alignment.CenterVertically) {
                if (percent != null) KipText(stringResource(R.string.percent, percent), 21.sp, 700, ink)
                KipText(goalText(run), 14.sp, 500, ink, modifier = Modifier.weight(1f, false))
            }
        }
    }
}

@Composable
private fun Fact(icon: ImageVector, value: String, unit: String, label: String) = Row(
    Modifier.clearAndSetSemantics { contentDescription = "$label $value $unit".trim() }, Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
) {
    val ink = LocalScene.current.floorInk
    Glyph(icon, 22.dp, floorTint())
    KipText(value, 21.sp, 700, ink)
    if (unit.isNotEmpty()) KipText(unit, 14.sp, 500, ink)
}

@Composable
private fun SmallNumbers(run: RunNow, onPause: () -> Unit) {
    val ink = LocalScene.current.floorInk
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp), Arrangement.spacedBy(10.dp)) {
        val percent = run.percent
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), Arrangement.SpaceBetween) {
            KipText(goalText(run), 16.sp, 600, ink)
            if (percent != null) KipText(stringResource(R.string.percent, percent), 16.sp, 600, ink)
        }
        Box(Modifier.padding(end = 4.dp)) { if (percent != null) Bar(percent / 100f, color = floorTint(), back = ink.copy(alpha = .28f)) else Box(Modifier.height(8.dp)) }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            RunNumbers(run, ink, floorTint(), 25)
            val text = stringResource(if (run.paused) R.string.time_paused else R.string.pause_run)
            if (run.paused) KipText(text, 16.sp, 600, ink, maxLines = 2, align = TextAlign.Center, modifier = Modifier.width(82.dp))
            else Box(Modifier.size(82.dp, 60.dp).key(shape = Kip.KeyShape, background = Kip.Accent, onClick = onPause).padding(horizontal = 8.dp), Alignment.Center) {
                KipText(text, 15.sp, 700, readableOn(Kip.Accent), maxLines = 2, align = TextAlign.Center, fit = true)
            }
        }
    }
}

/** The accent on the ground, or the text colour where the accent would be lost on it. */
@Composable
private fun floorTint(): Color {
    val scene = LocalScene.current
    return if (contrast(Kip.Accent.toArgb() and 0xFFFFFF, scene.floor.toArgb() and 0xFFFFFF) >= 3) Kip.Accent else scene.floorInk
}

/** A key as light or as dark as the ground gets an edge. */
@Composable
private fun Modifier.edged(color: Color, shape: Shape, part: Float): Modifier {
    val scene = LocalScene.current
    return if (part < .5f && contrast(color.toArgb() and 0xFFFFFF, scene.floor.toArgb() and 0xFFFFFF) < 1.6) border(1.5.dp, scene.floorInk.copy(alpha = .35f), shape) else this
}

@Composable
private fun goalText(run: RunNow): String {
    val fmt = LocalFmt.current
    val value = run.goal.value ?: 0.0
    return when (run.goal.type) {
        GoalType.Distance -> "${stringResource(R.string.goal)} ${fmt.distanceUnit(value)}"
        GoalType.Time -> "${stringResource(R.string.goal)} ${(value / 60).roundToInt()} ${stringResource(R.string.minutes)}"
        GoalType.Free -> stringResource(R.string.open_run)
    }
}

@Composable
internal fun RowScope.RunNumbers(run: RunNow, ink: Color, tint: Color, size: Int) {
    val fmt = LocalFmt.current
    val icon = if (size > 30) 32.dp else 26.dp
    Stat(KipIcons.Distance, fmt.units.distance(run.meters), "${stringResource(R.string.distance)} ${fmt.units.distanceName}", Modifier.weight(1f), size.sp, ink, tint, icon)
    Stat(KipIcons.Time, timeText(run.activeSec), stringResource(R.string.time), Modifier.weight(1f), size.sp, ink, tint, icon)
    val rate = stringResource(if (fmt.settings.speed) R.string.speed else R.string.pace)
    Stat(KipIcons.Pace, fmt.units.rateOf(run.kmh), "$rate ${fmt.rateName}", Modifier.weight(1f), size.sp, ink, tint, icon)
}

/** Height of the keys while they stand in a row. */
internal val ROW_KEYS = 60.dp

/** Place of a key. */
private class Spot(val x: Dp, val y: Dp, val w: Dp, val h: Dp)

/** On the way from [row] to [column] a key goes up first and then aside, so it does not run over its neighbours. */
private fun Modifier.between(row: Spot, column: Spot, part: Float): Modifier {
    val aside = part * part * part
    val up = 1 - (1 - part) * (1 - part)
    return offset(lerp(row.x, column.x, aside), lerp(row.y, column.y, up)).size(lerp(row.w, column.w, aside), lerp(row.h, column.h, up))
}

/** Previous, play and next. In a break they are music, continue and finish. The row ends at the height [low], the column at [columnLow]. */
@Composable
internal fun RunKeys(
    paused: Boolean, player: PlayerUi, commands: PlayerCommands, does: RunActions, part: Float, wide: Dp, low: Dp, columnLow: Dp, clear: Dp, onEnd: () -> Unit,
) {
    val has = player.song != null
    // On a tablet the row stays as wide as two hands reach.
    val row = minOf(wide - 28.dp, 520.dp)
    val left = (wide - row) / 2
    val top = low - ROW_KEYS
    val side = 80.dp
    val gap = 10.dp
    // On a short screen the column stands beside the keys above it.
    val x = wide - 86.dp - if (columnLow - 260.dp < clear) 58.dp else 0.dp
    val alone = !has && !paused
    val first = Modifier.between(Spot(left, top, side, ROW_KEYS), Spot(x, columnLow - 64.dp, 72.dp, 64.dp), part)
    val last = Modifier.between(Spot(left + row - side, top, side, ROW_KEYS), Spot(x, columnLow - 260.dp, 72.dp, 64.dp), part)
    val main = Modifier.between(
        if (alone) Spot(left, top, row, ROW_KEYS) else Spot(left + side + gap, top, row - (side + gap) * 2, ROW_KEYS), Spot(x, columnLow - 186.dp, 72.dp, 112.dp), part,
    )
    val shape = RoundedCornerShape(minOf(Kip.BigCorner, 28.dp))
    val ink = readableOn(Kip.Side)
    val (icon, text) = when {
        paused -> KipIcons.Play to R.string.continue_run
        !has && player.list == ListRef.Other -> KipIcons.Note to R.string.open_music_app
        !has -> KipIcons.Plus to R.string.add_music
        player.playing -> KipIcons.Pause to R.string.pause_music
        else -> KipIcons.Play to R.string.play_music
    }
    val color by animateColorAsState(if (paused) Kip.Accent else Kip.Main, if (LocalAnimated.current) tween(250) else snap(), label = "main key")
    val toggle: () -> Unit = { if (has) commands.toggle() else does.music() }
    Row(
        main.bars(!paused && has && player.playing, color, part).edged(color, shape, part).key(stringResource(text), shape, color) { if (paused) does.resume() else toggle() }.padding(horizontal = 10.dp),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Glyph(icon, 36.dp, readableOn(color))
        // Only the row has room for words.
        if ((paused || !has) && part == 0f) KipText(stringResource(text), 17.sp, 700, readableOn(color), modifier = Modifier.weight(1f, false))
    }
    // Without music there is nothing to skip.
    if (alone) return
    if (paused) {
        Box(first.edged(Kip.Side, shape, part).key(stringResource(if (player.playing) R.string.pause_music else R.string.play_music), shape, Kip.Side, toggle), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Glyph(if (player.playing) KipIcons.Pause else KipIcons.Play, 26.dp, ink)
                KipText(stringResource(R.string.music), 14.sp, 700, ink, modifier = Modifier.clearAndSetSemantics {})
            }
        }
        HoldKey(stringResource(R.string.hold_to_finish), does.finish, last.edged(Kip.Side, shape, part), shape, Kip.Side, Recording, onEnd) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Glyph(KipIcons.Stop, 26.dp, ink)
                KipText(stringResource(R.string.finish), 14.sp, 700, ink)
            }
        }
    } else {
        Box(first.edged(Kip.Side, shape, part).key(stringResource(R.string.previous_song), shape, Kip.Side) { commands.previous() }, Alignment.Center) { Glyph(KipIcons.Previous, 30.dp, ink) }
        Box(last.edged(Kip.Side, shape, part).key(stringResource(R.string.next_song), shape, Kip.Side) { commands.next() }, Alignment.Center) { Glyph(KipIcons.Next, 30.dp, ink) }
    }
}

internal val Recording = Color(0xFFC73A3F)

/** The most the sound bars rise out of their key. */
internal val BARS = 32.dp

/**
 * Sound bars growing out of a key of the colour [ink] while music plays, out of its upper edge and with [left] 1 out of its left one.
 * They are decoration and do not measure the music.
 */
@Composable
private fun Modifier.bars(on: Boolean, ink: Color, left: Float): Modifier {
    val animated = LocalAnimated.current
    val rise by animateFloatAsState(if (on) 1f else 0f, if (animated) tween(350) else snap(), label = "bars")
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on, animated) {
        if (!on || !animated) return@LaunchedEffect
        val start = withInfiniteAnimationFrameMillis { it } - (time * 1_000).toLong()
        while (true) withInfiniteAnimationFrameMillis { time = (it - start) / 1_000f }
    }
    return drawBehind {
        if (rise <= 0) return@drawBehind
        val step = 11.dp.toPx()
        val wide = 5.dp.toPx()
        // The foot goes on inside the edge, so the round corners of the key leave no gap.
        val foot = 16.dp.toPx()
        val corner = minOf(Kip.BigCorner, 28.dp).toPx() * .8f
        for (aside in listOf(false, true)) {
            val much = rise * if (aside) left else 1 - left
            if (much <= 0) continue
            // Only the straight part of the edge carries bars, not the round corners.
            val edge = if (aside) size.height else size.width
            val count = ((edge - 2 * corner + step - wide) / step).toInt()
            val from = (edge - (count - 1) * step - wide) / 2
            for (i in 0 until count) {
                // Three waves of unlike speeds, so no bar repeats its neighbour.
                val wave = sin(time * 5.2f + i * .7f) * .45f + sin(time * 8.3f + i * 2.1f) * .35f + sin(time * 3.1f - i * .33f) * .2f
                // Lower towards both ends, so the row joins the key softly.
                val hill = sin(PI.toFloat() * (i + 1) / (count + 1))
                val tall = BARS.toPx() * (.15f + .85f * (.5f + wave / 2)) * (.35f + .65f * hill) * much
                val at = from + i * step
                drawRoundRect(ink, if (aside) Offset(-tall, at) else Offset(at, -tall), if (aside) Size(tall + foot, wide) else Size(wide, tall + foot), CornerRadius(wide / 2))
            }
        }
    }
}
