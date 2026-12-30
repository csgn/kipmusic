package dev.kipmusic.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.WaterReminder
import dev.kipmusic.core.localOf
import dev.kipmusic.data.UNDO_MS
import dev.kipmusic.data.Water
import dev.kipmusic.data.on
import dev.kipmusic.data.total
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val Blue = Color(0xFF2353D0)
private val BlueBack = Color(0xFF1A3E9C)

/** [added] is the last glass that can be undone. [blocked] is `true` without the notification permission. */
@Composable
fun WaterScreen(
    all: List<Water>, blocked: Boolean, onAdd: suspend (Int) -> Long, onDelete: (Long) -> Unit,
    onReminder: (WaterReminder) -> Unit, onGoal: (Int) -> Unit, onAllow: () -> Unit,
) {
    val fmt = LocalFmt.current
    val goal = fmt.settings.waterGoal
    val today = all.total(fmt.today)
    var added by remember { mutableStateOf<Long?>(null) }
    var pending by remember { mutableStateOf<Int?>(null) }
    // Counts the times the goal was passed on this screen. Each one is celebrated.
    var parties by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(false) }
    var reminder by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        val ml = pending ?: return@LaunchedEffect
        val before = today
        added = onAdd(ml)
        if (before < goal && before + ml >= goal) parties++
        pending = null
    }
    LaunchedEffect(added) {
        delay(UNDO_MS)
        added = null
    }
    Box(Modifier.fillMaxSize().ground()) {
        Waves(today / goal.toFloat(), stringResource(R.string.goal_n, "${fmt.water(goal)} ${fmt.waterUnit}"))
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = if (LocalMenus.current) 14.dp else BAR * 1.2f)) {
            Title(stringResource(R.string.water)) {
                val r = fmt.settings.reminder
                Pill(
                    if (r.on) counted(R.plurals.every_n_hours, r.everyHours) else stringResource(R.string.reminder_off), { reminder = true }, Modifier.tip(Tip.Remind),
                    background = Kip.Card2, icon = KipIcons.Bell, size = 15.sp, weight = 600,
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // On a short screen the number would reach the line of the goal. There it is smaller and stands below it.
                val low = maxHeight < 330.dp
                val number = if (low) ((maxHeight - 125.dp).value / 1.4f).coerceIn(34f, 104f) else 104f
                Column(
                    Modifier.fillMaxSize().padding(top = if (low) 58.dp else 0.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }, Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    if (today >= goal) KipText(stringResource(R.string.congratulations), 32.sp, 700)
                    KipText(fmt.water(today).ifEmpty { "0" }, number.sp, 700)
                    KipText("/ ${fmt.water(goal)} ${fmt.waterUnit}", 20.sp, 600)
                    KipText(
                        if (today >= goal) stringResource(R.string.water_goal_done) else stringResource(R.string.water_left, "${fmt.water(goal - today)} ${fmt.waterUnit}"),
                        17.sp, 500, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            val undo = added
            Popup(undo) { id -> UndoBar(stringResource(R.string.water_added), { added = null; onDelete(id) }, Modifier.padding(bottom = 8.dp)) }
            Row(Modifier.fillMaxWidth().tip(Tip.Drink), Arrangement.spacedBy(8.dp)) {
                for ((icon, name, ml) in listOf(
                    Triple(KipIcons.Glass, R.string.glass, 200), Triple(KipIcons.Mug, R.string.mug, 300), Triple(KipIcons.Bottle, R.string.bottle, 500),
                )) Column(
                    Modifier.weight(1f).height(116.dp).key(shape = RoundedCornerShape(30.dp), background = Color.White) { if (pending == null) pending = ml },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Glyph(icon, 36.dp, Blue)
                    KipText(stringResource(name), 17.sp, 700, Color.Black)
                    KipText(fmt.units.water(ml), 15.sp, 500, Color.Black)
                }
            }
            BigPill(stringResource(R.string.water_history), { history = true }, Modifier.padding(vertical = 10.dp), Color.Black, 56.dp)
        }
        if (parties > 0 && LocalAnimated.current) Splash(parties)
        Popup(history) { HistorySheet(all, goal, onDelete) { history = false } }
        Popup(reminder) { ReminderSheet(fmt.settings.reminder, goal, blocked, onReminder, onGoal, onAllow) { reminder = false } }
    }
}

/** Where the goal line is, below the title. */
private val GoalLine = 96.dp

/** The water rises with every drink and reaches the line at the goal. Above it the rest of the screen fills up. It always covers the area behind the keys. */
@Composable
private fun Waves(part: Float, goal: String) {
    val animated = LocalAnimated.current
    val level by animateFloatAsState(part.coerceIn(0f, 1.5f), if (animated) spring(.55f, 60f, .001f) else snap(), label = "level")
    val shift = if (!animated) 0f else rememberInfiniteTransition("wave").animateFloat(0f, 1f, infiniteRepeatable(tween(5_000, easing = LinearEasing)), "wave").value
    Canvas(Modifier.fillMaxSize()) {
        val low = (size.height - 230.dp.toPx()).coerceAtLeast(0f)
        val line = GoalLine.toPx().coerceAtMost(low)
        val y = if (level <= 1f) low + (line - low) * level else line * (1 - (level - 1) * 2)
        wave(y - 8.dp.toPx(), -shift, BlueBack)
        wave(y, shift, Blue)
        drawLine(Color.White.copy(alpha = .6f), Offset(16.dp.toPx(), line), Offset(size.width - 16.dp.toPx(), line), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())))
    }
    KipText(goal, 14.sp, 600, modifier = Modifier.fillMaxWidth().padding(top = GoalLine + 5.dp, end = 18.dp), align = TextAlign.End)
}

private val SplashColors = listOf(Color.White, Color(0xFF9FD0FF), Color(0xFFFFD23F), Color(0xFFFF7A59))

/** Drops thrown up to celebrate. */
@Composable
fun Splash(time: Int) {
    val t = remember(time) { Animatable(0f) }
    LaunchedEffect(time) { t.animateTo(1f, tween(2_400, easing = LinearEasing)) }
    val drops = remember(time) { Random(time).let { r -> List(46) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } } }
    Canvas(Modifier.fillMaxSize()) {
        if (t.value >= 1f) return@Canvas
        drops.forEachIndexed { i, (side, power, late, thick) ->
            val s = ((t.value * 2.4f - late * .5f) / 1.7f).coerceIn(0f, 1f)
            if (s <= 0f) return@forEachIndexed
            val x = size.width * (.5f + (side - .5f) * (.3f + 1.1f * s))
            val y = size.height * (.62f - (1.1f + .9f * power) * s + 1.9f * s * s)
            drawCircle(SplashColors[i % SplashColors.size], (4 + 6 * thick).dp.toPx(), Offset(x, y), alpha = ((1 - s) * 4).coerceAtMost(1f))
        }
    }
}

private fun DrawScope.wave(y: Float, shift: Float, color: Color) {
    val path = Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        while (x <= size.width + 6) {
            lineTo(x, y + (sin((x / size.width * 2.2 + shift) * 2 * PI) * 7.dp.toPx()).toFloat())
            x += 6
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

@Composable
private fun HistorySheet(all: List<Water>, goal: Int, onDelete: (Long) -> Unit, onClose: () -> Unit) {
    val fmt = LocalFmt.current
    Sheet(stringResource(R.string.water_history), onClose, if (LocalMenus.current) 0.dp else BAR / sizeScale(), { BigPill(stringResource(R.string.done), onClose) }) {
        val days = List(7) { fmt.today.minusDays(6L - it) }
        val sums = days.map { all.total(it) }
        val most = max(goal * 1.1, sums.max().toDouble())
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(150.dp)) {
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
                days.forEachIndexed { i, day ->
                    val label = "${fmt.longDay(day)}, ${fmt.units.water(sums[i])}"
                    Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = label }, Arrangement.Bottom, Alignment.CenterHorizontally) {
                        Box(Modifier.width(24.dp).height((sums[i] / most * 116).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (sums[i] >= goal) Color(0xFF6E97FF) else Color(0xFF4866B8)))
                        KipText(fmt.weekday(day), 14.sp, if (day == fmt.today) 700 else 400, modifier = Modifier.height(24.dp).padding(top = 4.dp))
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).offset(y = (-24 - goal / most * 116).dp).fillMaxWidth().height(1.5.dp).background(Kip.Off))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            val known = sums.filter { it > 0 }
            KipText(stringResource(R.string.average, "${fmt.water(if (known.isEmpty()) 0 else (known.average() / 10).roundToInt() * 10)} ${fmt.waterUnit}"), 15.sp, 600)
            KipText(stringResource(R.string.goal_n, "${fmt.water(goal)} ${fmt.waterUnit}"), 15.sp, color = Kip.Dim)
        }
        val today = all.on(fmt.today)
        if (today.isEmpty()) Hint(stringResource(R.string.no_water_today))
        today.sortedByDescending { it.utc }.forEach { drink ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val at = fmt.clock(localOf(drink.utc, drink.zoneId))
                KipText(at, 17.sp, 600, modifier = Modifier.width(84.dp))
                KipText(fmt.units.water(drink.ml), 17.sp, modifier = Modifier.weight(1f))
                IconKey(KipIcons.Trash, stringResource(R.string.delete_entry, "$at ${fmt.units.water(drink.ml)}"), { onDelete(drink.id) }, iconSize = 22.dp)
            }
        }
    }
}

@Composable
private fun ReminderSheet(
    r: WaterReminder, goal: Int, blocked: Boolean, onChange: (WaterReminder) -> Unit, onGoal: (Int) -> Unit, onAllow: () -> Unit, onClose: () -> Unit,
) {
    val fmt = LocalFmt.current
    Sheet(stringResource(R.string.reminder), onClose, if (LocalMenus.current) 0.dp else BAR / sizeScale()) {
        ToggleRow(stringResource(R.string.remind), r.on) { onChange(r.copy(on = it)); if (it && blocked) onAllow() }
        ToggleRow(stringResource(R.string.after_run_too), r.afterRun) { onChange(r.copy(afterRun = it)) }
        StepRow(stringResource(R.string.interval), r.everyHours.toString(), stringResource(R.string.hours_word), r.everyHours > 1, r.everyHours < 6) { onChange(r.copy(everyHours = r.everyHours + it)) }
        StepRow(stringResource(R.string.from_time), fmt.clock(r.startHour.toDouble()), "", r.startHour > 5, r.startHour < r.endHour - 1) { onChange(r.copy(startHour = r.startHour + it)) }
        StepRow(stringResource(R.string.until_time), fmt.clock(r.endHour.toDouble()), "", r.endHour > r.startHour + 1, r.endHour < 23) { onChange(r.copy(endHour = r.endHour + it)) }
        StepRow(stringResource(R.string.daily_goal), fmt.water(goal), if (fmt.settings.ounce) "oz" else "L", goal > 1000, goal < 5000) { onGoal(goal + it * 100) }
        Hint(
            when {
                r.on && blocked -> stringResource(R.string.notifications_blocked)
                r.on -> counted(R.plurals.reminders_a_day, r.hours().size)
                else -> stringResource(R.string.no_reminders)
            },
        )
        if (r.on && blocked) BigPill(stringResource(R.string.allow), onAllow, background = Kip.Card3)
        BigPill(stringResource(R.string.done), onClose)
    }
}
