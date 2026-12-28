package dev.kipmusic.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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

private val Blue = Color(0xFF2353D0)
private val BlueBack = Color(0xFF1A3E9C)

/** [added] geri alınabilecek son bardak. [blocked] bildirim izni yoksa `true`. */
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
    var history by remember { mutableStateOf(false) }
    var reminder by remember { mutableStateOf(false) }
    LaunchedEffect(pending) {
        val ml = pending ?: return@LaunchedEffect
        added = onAdd(ml)
        pending = null
    }
    LaunchedEffect(added) {
        delay(UNDO_MS)
        added = null
    }
    Box(Modifier.fillMaxSize().background(Kip.Bg)) {
        Waves(today / goal.toFloat())
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = BAR)) {
            Title(stringResource(R.string.su)) {
                val r = fmt.settings.reminder
                Pill(
                    if (r.on) stringResource(R.string.saatte_bir, r.everyHours) else stringResource(R.string.hatirlatma_kapali), { reminder = true },
                    background = Kip.Card2, icon = KipIcons.Bell, size = 15.sp, weight = 600,
                )
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().semantics(true) { liveRegion = LiveRegionMode.Polite }, Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                KipText(fmt.water(today).ifEmpty { "0" }, 104.sp, 700)
                KipText("/ ${fmt.water(goal)} ${fmt.waterUnit}", 20.sp, 600)
                KipText(
                    if (today >= goal) stringResource(R.string.su_tamam) else stringResource(R.string.su_kaldi, "${fmt.water(goal - today)} ${fmt.waterUnit}"),
                    17.sp, 500, modifier = Modifier.padding(top = 6.dp),
                )
            }
            val undo = added
            if (undo != null) UndoBar(stringResource(R.string.su_eklendi), { added = null; onDelete(undo) }, Modifier.padding(bottom = 8.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                for ((icon, name, ml) in listOf(
                    Triple(KipIcons.Glass, R.string.bardak, 200), Triple(KipIcons.Mug, R.string.kupa, 300), Triple(KipIcons.Bottle, R.string.sise, 500),
                )) Column(
                    Modifier.weight(1f).height(116.dp).key(shape = RoundedCornerShape(30.dp), background = Color.White) { if (pending == null) pending = ml },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Glyph(icon, 36.dp, Blue)
                    KipText(stringResource(name), 17.sp, 700, Color.Black)
                    KipText(fmt.units.water(ml), 15.sp, 500, Color.Black)
                }
            }
            BigPill(stringResource(R.string.su_gecmis), { history = true }, Modifier.padding(vertical = 10.dp), Color.Black, 56.dp)
        }
        if (history) HistorySheet(all, goal, onDelete) { history = false }
        if (reminder) ReminderSheet(fmt.settings.reminder, goal, blocked, onReminder, onGoal, onAllow) { reminder = false }
    }
}

/** Su, hedefe yaklaştıkça yükselir. Tuşların arkasını her zaman kaplar. */
@Composable
private fun Waves(part: Float) {
    val animated = LocalAnimated.current
    val level by animateFloatAsState(part.coerceIn(0f, 1f), tween(if (animated) 700 else 0), label = "su")
    val shift = if (!animated) 0f else rememberInfiniteTransition("dalga").animateFloat(0f, 1f, infiniteRepeatable(tween(5_000, easing = LinearEasing)), "dalga").value
    Canvas(Modifier.fillMaxSize()) {
        val low = 230.dp.toPx()
        val y = size.height - low - (size.height * .55f - low).coerceAtLeast(0f) * level * .35f
        wave(y - 8.dp.toPx(), -shift, BlueBack)
        wave(y, shift, Blue)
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
    Sheet(stringResource(R.string.su_gecmis), onClose, BAR / sizeScale(), { BigPill(stringResource(R.string.tamam), onClose) }) {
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
            KipText(stringResource(R.string.ortalama, "${fmt.water(if (known.isEmpty()) 0 else (known.average() / 10).roundToInt() * 10)} ${fmt.waterUnit}"), 15.sp, 600)
            KipText(stringResource(R.string.hedef_n, "${fmt.water(goal)} ${fmt.waterUnit}"), 15.sp, color = Kip.Dim)
        }
        val today = all.on(fmt.today)
        if (today.isEmpty()) Hint(stringResource(R.string.su_bos))
        today.sortedByDescending { it.utc }.forEach { drink ->
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                val at = fmt.clock(localOf(drink.utc, drink.zoneId))
                KipText(at, 17.sp, 600, modifier = Modifier.width(84.dp))
                KipText(fmt.units.water(drink.ml), 17.sp, modifier = Modifier.weight(1f))
                IconKey(KipIcons.Trash, stringResource(R.string.kaydi_sil, "$at ${fmt.units.water(drink.ml)}"), { onDelete(drink.id) }, iconSize = 22.dp)
            }
        }
    }
}

@Composable
private fun ReminderSheet(
    r: WaterReminder, goal: Int, blocked: Boolean, onChange: (WaterReminder) -> Unit, onGoal: (Int) -> Unit, onAllow: () -> Unit, onClose: () -> Unit,
) {
    val fmt = LocalFmt.current
    Sheet(stringResource(R.string.hatirlatici), onClose, BAR / sizeScale()) {
        ToggleRow(stringResource(R.string.hatirlat), r.on) { onChange(r.copy(on = it)); if (it && blocked) onAllow() }
        ToggleRow(stringResource(R.string.kosudan_sonra), r.afterRun) { onChange(r.copy(afterRun = it)) }
        StepRow(stringResource(R.string.aralik), r.everyHours.toString(), stringResource(R.string.saat_sozu), r.everyHours > 1, r.everyHours < 6) { onChange(r.copy(everyHours = r.everyHours + it)) }
        StepRow(stringResource(R.string.baslangic), fmt.clock(r.startHour.toDouble()), "", r.startHour > 5, r.startHour < r.endHour - 1) { onChange(r.copy(startHour = r.startHour + it)) }
        StepRow(stringResource(R.string.bitis), fmt.clock(r.endHour.toDouble()), "", r.endHour > r.startHour + 1, r.endHour < 23) { onChange(r.copy(endHour = r.endHour + it)) }
        StepRow(stringResource(R.string.gunluk_hedef), fmt.water(goal), if (fmt.settings.ounce) "oz" else "L", goal > 1000, goal < 5000) { onGoal(goal + it * 100) }
        Hint(
            when {
                r.on && blocked -> stringResource(R.string.bildirim_kapali)
                r.on -> stringResource(R.string.gunde_n, r.hours().size)
                else -> stringResource(R.string.hatirlatma_gelmez)
            },
        )
        if (r.on && blocked) BigPill(stringResource(R.string.izin_ver), onAllow, background = Kip.Card3)
        BigPill(stringResource(R.string.tamam), onClose)
    }
}
