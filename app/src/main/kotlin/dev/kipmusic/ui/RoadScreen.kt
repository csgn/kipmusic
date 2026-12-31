package dev.kipmusic.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.RoadKind
import dev.kipmusic.core.TaskState
import dev.kipmusic.data.Media
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Roads
import dev.kipmusic.data.Run
import dev.kipmusic.data.Walked
import dev.kipmusic.data.beginning

class RoadActions(
    val choose: (Long) -> Unit = {}, val giveUp: (Long) -> Unit = {}, val start: () -> Unit = {}, val open: (Long) -> Unit = {},
    val record: (Long) -> Unit = {}, val coupons: () -> Unit = {}, val memory: (Long) -> Unit = {},
)

/** The way from record to record. What lies ahead is at the top, below it one scrolls back to where it all began. */
@Composable
fun RoadScreen(roads: Roads, runs: List<Run>, media: List<Media>, running: Boolean, does: RoadActions, onBack: () -> Unit) {
    var looked by rememberSaveable { mutableStateOf(RoadKind.Single) }
    var tasks by remember { mutableStateOf<Walked?>(null) }
    var leaving by remember { mutableStateOf<Walked?>(null) }
    val chosen = roads.taken?.road?.kind ?: looked
    val records = remember(roads.past, runs, media) { roads.past.map { recordOf(it, runs, media) } }
    val photos = remember(media) { media.filter { it.type == MediaType.Photo }.mapNotNullTo(HashSet()) { it.runId } }
    val old = remember(roads.since, runs, photos) { beginning(runs, photos, roads.since) }
    val waiting = roads.waiting
    Box(Modifier.fillMaxSize().testTag("road")) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            Title(stringResource(R.string.record_road), onBack, 30.sp) {
                val fresh = roads.coupons.count { it.usedUtc == null }
                val name = stringResource(R.string.coupons)
                Row(
                    Modifier.heightIn(min = 44.dp).key("$name, ${counted(R.plurals.coupons_new, fresh)}", background = Kip.Card2, onClick = does.coupons).padding(horizontal = 14.dp),
                    Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
                ) {
                    Glyph(KipIcons.Ticket, 22.dp, YellowBright)
                    KipText(fresh.toString(), 18.sp, 700)
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                // A little of the past looks up from below.
                val tall = (maxHeight - if (records.isEmpty() && old.isEmpty()) 0.dp else 30.dp).coerceIn(350.dp, 560.dp)
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
                    item { Fork(roads.ahead, chosen, roads.taken, tall, records.isNotEmpty(), { looked = it }) { tasks = it } }
                    itemsIndexed(records, { _, it -> it.walked.id }) { i, it -> PastRecord(it, i % 2 == 0, i == records.lastIndex && old.isEmpty()) { if (it.walked.opened) does.record(it.walked.id) else does.open(it.walked.id) } }
                    if (old.isNotEmpty()) {
                        item { KipText(stringResource(R.string.the_beginning), 20.sp, 700, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 18.dp, bottom = 8.dp).semantics { heading() }) }
                        itemsIndexed(old, { _, it -> "run ${it.id}" }) { _, it -> OldRun(it, media.filter { one -> one.runId == it.id && one.type == MediaType.Photo }.maxByOrNull { it.takenUtc }) { does.memory(it.id) } }
                    }
                }
            }
            val now = roads.ahead.find { it.road.kind == chosen }
            if (waiting != null) Card(Modifier.padding(bottom = 6.dp), gap = 12.dp) {
                KipText(stringResource(R.string.road_done, waiting.road.kind.label()), 21.sp, 700)
                BigPill(stringResource(R.string.open_record), { does.open(waiting.id) }, height = 54.dp)
            } else if (now != null) Panel(now, running, does) { leaving = now }
        }
        Popup(tasks?.let { open -> roads.ahead.find { it.id == open.id } }) { TaskSheet(it) { tasks = null } }
        Popup(leaving) { road -> GiveUpSheet(road, { leaving = null; does.giveUp(road.id) }) { leaving = null } }
    }
}

@Composable
internal fun GiveUpSheet(road: Walked, onGiveUp: () -> Unit, onClose: () -> Unit) = Sheet(stringResource(R.string.ask_give_up), onClose) {
    KipText(stringResource(R.string.give_up_text, LocalFmt.current.run { "${wayText(road.road).substringBefore(" /")} ${units.distanceName}" }), 16.sp, maxLines = 5)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigPill(stringResource(R.string.give_up), onGiveUp, Modifier.weight(1f), Kip.Card3, 56.dp)
        BigPill(stringResource(R.string.stay_on_road), onClose, Modifier.weight(1f), height = 56.dp)
    }
}

@Composable
private fun Panel(road: Walked, running: Boolean, does: RoadActions, onGiveUp: () -> Unit) = Card(Modifier.padding(bottom = 6.dp).tip(Tip.Road), gap = 12.dp) {
    val fmt = LocalFmt.current
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        KipText(road.road.kind.label(), 21.sp, 700, modifier = Modifier.weight(1f))
        KipText(if (road.taken) fmt.wayText(road.road) else "${fmt.distanceUnit(road.road.length)}, ${counted(R.plurals.coupons_n, 1 + road.road.tasks.size)}", 16.sp, 600, maxLines = 1)
    }
    if (!road.taken) BigPill(stringResource(R.string.take_road), { does.choose(road.id) }, height = 54.dp)
    else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!running) BigPill(stringResource(R.string.give_up), onGiveUp, Modifier.weight(1f), Kip.Card3, 54.dp)
        BigPill(stringResource(if (running) R.string.back_to_run else R.string.start_run), does.start, Modifier.weight(1.3f), height = 54.dp)
    }
}

/** Where the sleeves lie on the map, in parts of its width and height. */
private fun RoadKind.spot() = when (this) { RoadKind.Ep -> .17f to .25f; RoadKind.Single -> .5f to .29f; RoadKind.Album -> .81f to .22f }
private fun RoadKind.sleeve() = when (this) { RoadKind.Ep -> 60.dp; RoadKind.Single -> 50.dp; RoadKind.Album -> 72.dp }

/** Below its sleeve each road has room for its name. */
private val NAME = 50.dp

/** The road from the runner to the sleeve. */
private fun wayTo(kind: RoadKind, from: Offset, to: Offset, wide: Float): Path = Path().apply {
    moveTo(from.x, from.y)
    val up = from.y - to.y
    when (kind) {
        RoadKind.Single -> lineTo(to.x, to.y)
        RoadKind.Ep -> cubicTo(from.x - wide * .24f, from.y, to.x, from.y - up * .3f, to.x, to.y)
        RoadKind.Album -> {
            cubicTo(from.x + wide * .3f, from.y + up * .02f, from.x + wide * .46f, from.y - up * .1f, from.x + wide * .4f, from.y - up * .32f)
            cubicTo(from.x + wide * .34f, from.y - up * .5f, from.x + wide * .17f, from.y - up * .46f, from.x + wide * .19f, from.y - up * .66f)
            cubicTo(from.x + wide * .2f, from.y - up * .84f, to.x, to.y + up * .2f, to.x, to.y)
        }
    }
}

private val Quiet = Color.White.copy(alpha = .42f)

private fun DrawScope.dots(path: Path) = drawPath(path, Quiet, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(.1f, 11.dp.toPx()))))

@Composable
private fun Fork(ahead: List<Walked>, chosen: RoadKind, taken: Walked?, tall: Dp, past: Boolean, onLook: (RoadKind) -> Unit, onTasks: (Walked) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth().height(tall)) {
    val density = LocalDensity.current
    val wide = maxWidth
    val fmt = LocalFmt.current
    val start = with(density) { Offset(wide.toPx() / 2, (tall - 34.dp).toPx()) }
    val end = with(density) { Offset(wide.toPx() / 2, tall.toPx() * .075f) }
    fun middle(kind: RoadKind) = kind.spot().let { (x, y) -> with(density) { Offset(wide.toPx() * x, tall.toPx() * y) } }
    fun foot(kind: RoadKind) = with(density) { middle(kind).let { Offset(it.x, it.y + (kind.sleeve() / 2 + NAME).toPx()) } }
    val ways = remember(wide, tall, density) { RoadKind.entries.associateWith { wayTo(it, start, foot(it), with(density) { wide.toPx() }) } }
    fun at(kind: RoadKind, part: Float) = PathMeasure().run { setPath(ways.getValue(kind), false); getPosition(length * part) }
    val part by animateFloatAsState(taken?.road?.let { (it.meters / it.length).toFloat() } ?: 0f, if (LocalAnimated.current) tween(900) else snap(), label = "way")
    Canvas(Modifier.fillMaxSize()) {
        val line = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
        for (kind in RoadKind.entries.sortedBy { it == chosen }) {
            val color = if (kind == chosen) kind.color else Quiet
            drawPath(ways.getValue(kind), color, style = line)
            val top = middle(kind).let { Offset(it.x, it.y - (kind.sleeve() / 2 + 10.dp).toPx()) }
            drawPath(Path().apply { moveTo(end.x, end.y); if (kind == RoadKind.Single) lineTo(top.x, top.y) else cubicTo((end.x + top.x) / 2, end.y, top.x, end.y + (top.y - end.y) * .1f, top.x, top.y) }, color, style = line)
        }
        if (taken != null) {
            val run = Path()
            PathMeasure().run { setPath(ways.getValue(chosen), false); getSegment(0f, length * part, run, true) }
            drawPath(run, Color.White, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
        }
        // Nobody knows what comes after the next record.
        for (side in listOf(-1, 1)) dots(Path().apply { moveTo(end.x + side * 14.dp.toPx(), end.y - 10.dp.toPx()); lineTo(end.x + side * 62.dp.toPx(), -8.dp.toPx()) })
        drawCircle(Color.White, 10.dp.toPx(), end)
        drawCircle(chosen.color, 6.dp.toPx(), end)
        if (past) drawLine(Color.White, start, Offset(start.x, size.height), 5.dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White, 9.dp.toPx(), start)
    }
    for (one in ahead) {
        val kind = one.road.kind
        val spot = middle(kind)
        val size = kind.sleeve()
        val length = fmt.distanceUnit(one.road.length)
        val label = "${kind.label()}, $length"
        val free = taken == null
        Column(
            with(density) { Modifier.offset(spot.x.toDp() - 54.dp, spot.y.toDp() - size / 2) }.width(108.dp).clip(RoundedCornerShape(16.dp))
                .then(if (free) Modifier.key(null, RoundedCornerShape(16.dp)) { onLook(kind) } else Modifier)
                .clearAndSetSemantics { contentDescription = label; if (free) { role = Role.Button; selected = kind == chosen; onClick { onLook(kind); true } } },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.width(size).wrapContentWidth(Alignment.Start, unbounded = true)) { Sleeve(size) { Unknown(if (free || kind == chosen) kind.color else lerp(kind.color, Color.Black, .45f), size) } }
            KipText(kind.label(), 16.sp, 700, modifier = Modifier.padding(top = 4.dp), align = TextAlign.Center)
            KipText(length, 15.sp, 500, align = TextAlign.Center)
        }
    }
    for (one in ahead) if (one.road.tasks.isNotEmpty()) {
        val kind = one.road.kind
        val name = stringResource(R.string.show_tasks, kind.label())
        one.road.tasks.forEachIndexed { i, task ->
            val spot = at(kind, (i + .5f) / kind.tasks)
            val state = one.road.states[i]
            val on = kind == chosen
            Box(
                with(density) { Modifier.offset(spot.x.toDp() - 22.dp, spot.y.toDp() - 22.dp) }.size(44.dp)
                    .key("$name, ${stringResource(task.kind.label)}") { onTasks(one) },
                Alignment.Center,
            ) {
                val ground = when { !on -> Color(0xFFA9A3A6); taken != null && state == TaskState.Done -> RoadGreen; taken != null && state == TaskState.Missed -> Kip.PlainCard3; else -> kind.color }
                Box(Modifier.size(28.dp).clip(CircleShape).background(ground), Alignment.Center) {
                    Glyph(if (on && taken != null && state == TaskState.Done) KipIcons.Check else if (on && taken != null && state == TaskState.Missed) KipIcons.Close else KipIcons.Note, 17.dp, readableOn(ground))
                }
            }
        }
    }
    // The runner stands where the last run ended.
    val here = if (taken == null) start else at(chosen, part)
    Face(with(density) { Modifier.offset(here.x.toDp() - 21.dp, here.y.toDp() - 21.dp) }.size(42.dp).border(3.dp, Color.White, CircleShape))
}

@Composable
internal fun TaskSheet(road: Walked, onClose: () -> Unit) = Sheet(stringResource(R.string.road_tasks, road.road.kind.label()), onClose) {
    val states = road.road.states
    road.road.tasks.forEachIndexed { i, task ->
        val state = states[i].takeIf { road.taken } ?: TaskState.Ahead
        val ground = when (state) { TaskState.Done -> RoadGreen; TaskState.Active -> Kip.Accent; else -> Kip.Card3 }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(true) {}, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(ground), Alignment.Center) { Glyph(if (state == TaskState.Done) KipIcons.Check else task.kind.icon, 25.dp, readableOn(ground)) }
            Column(Modifier.weight(1f)) {
                KipText(stringResource(task.kind.label), 18.sp, 700, maxLines = 2)
                KipText(stringResource(task.kind.text), 15.sp, color = Kip.Dim, maxLines = 4)
                val note = when {
                    state == TaskState.Active && task.kind.songs > 1 -> stringResource(R.string.task_song, task.count + 1, task.kind.songs)
                    state == TaskState.Active -> stringResource(R.string.task_now)
                    state == TaskState.Done -> stringResource(R.string.task_done)
                    state == TaskState.Missed -> stringResource(R.string.task_missed)
                    else -> null
                }
                if (note != null) KipText(note, 15.sp, 700, if (state == TaskState.Done) RoadGreen else if (state == TaskState.Active) Kip.Accent else Color.White)
            }
        }
    }
    KipText(stringResource(R.string.tasks_note), 15.sp, maxLines = 4)
    BigPill(stringResource(R.string.close), onClose, height = 56.dp)
}

/** A finished record beside the road. Its sleeves stand on both sides in turn. */
@Composable
private fun PastRecord(record: Record, left: Boolean, last: Boolean, onOpen: () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth().height(172.dp)) {
    val wide = maxWidth
    val x = if (left) .2f else .8f
    val fmt = LocalFmt.current
    Canvas(Modifier.fillMaxSize()) {
        val middle = size.width / 2
        val side = size.width * x
        val line = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
        // The two roads that were not taken.
        for (by in listOf(.16f, .3f)) dots(Path().apply { moveTo(middle, size.height); val to = if (left) middle + size.width * by else middle - size.width * by; quadraticTo(to, size.height, to, size.height - (if (by < .2f) 44 else 26).dp.toPx()) })
        drawPath(Path().apply { moveTo(middle, 0f); cubicTo(middle, 34.dp.toPx(), side, 0f, side, size.height * .3f); lineTo(side, size.height * .7f); cubicTo(side, size.height, middle, size.height - 34.dp.toPx(), middle, size.height) }, Color.White, style = line)
        drawCircle(Color.White, 8.dp.toPx(), Offset(middle, size.height))
    }
    val size = 98.dp
    val waits = !record.walked.opened
    val kind = record.walked.road.kind
    val title = if (waits) stringResource(R.string.road_done, kind.label()) else record.title()
    val more = "${kind.label()}, ${record.runs.lastOrNull()?.let { fmt.day(it.day) } ?: fmt.dayAt(record.walked.entry.finishedUtc ?: 0)}"
    Row(
        Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd).width(wide).height(118.dp).key(null, RoundedCornerShape(20.dp), onClick = onOpen).padding(horizontal = wide * .2f - size / 2),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        val words = @Composable { modifier: Modifier ->
            Column(modifier, horizontalAlignment = if (left) Alignment.Start else Alignment.End) {
                KipText(title, 18.sp, 700, maxLines = 2, align = if (left) TextAlign.Start else TextAlign.End)
                KipText(more, 15.sp, 500, maxLines = 2, align = if (left) TextAlign.Start else TextAlign.End)
            }
        }
        if (!left) words(Modifier.weight(1f))
        RecordSleeve(record, size)
        if (left) words(Modifier.weight(1f))
    }
}

/** A run from the time before the road. */
@Composable
private fun OldRun(run: Run, photo: Media?, onOpen: () -> Unit) {
    val fmt = LocalFmt.current
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth().heightIn(min = 72.dp).key(null, RoundedCornerShape(22.dp), Kip.Card2, onOpen).padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        RunThumb(run, photo, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
        Column(Modifier.weight(1f)) {
            KipText("${fmt.distanceUnit(run.distanceM)}, ${fmt.place(run.place)}", 17.sp, 600)
            KipText(fmt.day(run.day), 14.sp, color = Kip.Dim)
        }
        Glyph(KipIcons.Forward, 22.dp)
    }
}
