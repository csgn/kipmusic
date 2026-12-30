package dev.kipmusic.ui

import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.kipmusic.R
import dev.kipmusic.core.streak
import dev.kipmusic.core.timeText
import dev.kipmusic.core.weekOf
import dev.kipmusic.core.weekStart
import dev.kipmusic.data.Media
import dev.kipmusic.data.Run
import dev.kipmusic.ui.scene.Part
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max

enum class CalendarView { Week, Month, Year }

@Composable
fun CalendarScreen(runs: List<Run>, media: List<Media>, onNew: () -> Unit, onRun: (Long) -> Unit, onGoals: () -> Unit, onDay: (LocalDate) -> Unit) {
    val fmt = LocalFmt.current
    var view by rememberSaveable { mutableStateOf(CalendarView.Month) }
    var chosen by rememberSaveable { mutableLongStateOf(fmt.today.toEpochDay()) }
    val day = LocalDate.ofEpochDay(chosen)
    fun pick(next: LocalDate) { chosen = minOf(next, fmt.today).toEpochDay() }
    val byDay = runs.groupBy { it.day }
    val photo = media.filter { it.inMemory }.groupBy { it.runId }

    Page {
        Title(stringResource(R.string.calendar)) { Pill(stringResource(R.string.new_run), onNew, background = Kip.Accent, icon = KipIcons.Plus, size = 16.sp) }
        Segments(
            listOf(CalendarView.Week to stringResource(R.string.view_week), CalendarView.Month to stringResource(R.string.view_month), CalendarView.Year to stringResource(R.string.view_year)),
            view, { view = it }, Modifier.tip(Tip.Views),
        )
        when (view) {
            CalendarView.Week -> WeekView(runs, day, ::pick, onGoals)
            CalendarView.Month -> MonthView(byDay, photo.keys, day, ::pick)
            CalendarView.Year -> YearView(runs, byDay, day, { pick(fmt.today) }) { chosen = it.toEpochDay(); view = CalendarView.Month }
        }
        if (view != CalendarView.Year) DayRuns(byDay[day].orEmpty(), runs, day, photo, onRun)
        if (view != CalendarView.Year) Box(Modifier.tip(Tip.DayReport)) { LinkRow(stringResource(R.string.day_report), stringResource(R.string.day_report_sub), { onDay(day) }) }
    }
}

/** One week, month or year. It is swiped to the next one and back. [onToday] is `null` when today is shown. */
@Composable
private fun Span(title: String, text: String, next: Boolean, onMove: (Long) -> Unit, onToday: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val swipe = rememberSwipe(title)
    Column(Modifier.swiped(swipe, if (next) ({ onMove(1) }) else null) { onMove(-1) }.moved(swipe), Arrangement.spacedBy(8.dp)) {
        Mover(title, text, next, onMove, onToday)
        content()
    }
}

@Composable
private fun Mover(title: String, text: String, next: Boolean, onMove: (Long) -> Unit, onToday: (() -> Unit)?) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    IconKey(KipIcons.Back, stringResource(R.string.previous), { onMove(-1) })
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        KipText(title, 19.sp, 700)
        KipText(text, 14.sp, color = Kip.Dim)
    }
    if (onToday != null) Pill(stringResource(R.string.today), onToday, background = Kip.Card2, size = 15.sp)
    IconKey(KipIcons.Forward, stringResource(R.string.next), { onMove(1) }, enabled = next)
}

@Composable
fun runsText(count: Int, meters: Double): String =
    if (count == 0) stringResource(R.string.no_runs) else counted(R.plurals.runs_distance, count, LocalFmt.current.distanceUnit(meters))

@Composable
private fun WeekView(runs: List<Run>, day: LocalDate, onPick: (LocalDate) -> Unit, onGoals: () -> Unit) {
    val fmt = LocalFmt.current
    val start = weekStart(day, !fmt.settings.sundayFirst)
    val week = weekOf(runs.map { it.facts }, start)
    fun move(by: Long) {
        val next = start.plusWeeks(by)
        onPick(if (by > 0 && next == fmt.thisWeek) fmt.today else next.plusDays(if (by < 0) 6 else 0))
    }
    Span(fmt.week(start), runsText(week.count, week.meters), start < fmt.thisWeek, ::move, if (day == fmt.today) null else ({ onPick(fmt.today) })) {
        val goal = fmt.settings.dayMeters
        val most = max(week.days.max(), goal * 1.25)
        Box(Modifier.fillMaxWidth().height(172.dp)) {
            Row(Modifier.fillMaxSize()) {
                week.days.forEachIndexed { i, meters ->
                    val at = start.plusDays(i.toLong())
                    val on = at == day
                    val label = "${fmt.longDay(at)}, ${if (meters > 0) fmt.distanceUnit(meters) else fmt.res.getString(R.string.no_runs)}"
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).clickable(at <= fmt.today) { onPick(at) }
                            .clearAndSetSemantics { contentDescription = label; selected = on; onClick { onPick(at); true } },
                        Arrangement.Bottom, Alignment.CenterHorizontally,
                    ) {
                        if (on && meters > 0) KipText(fmt.distance(meters), 16.sp, 700)
                        Box(
                            Modifier.width(24.dp).height((meters / most * 112).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (on) Color.White else Kip.Accent),
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Kip.Edge))
                        Box(Modifier.padding(top = 6.dp).heightIn(min = 26.dp).clip(CircleShape).background(if (on) Color.White else Color.Transparent).padding(horizontal = 8.dp), Alignment.Center) {
                            KipText(fmt.weekday(at), 15.sp, 600, if (on) Color.Black else if (at > fmt.today) Kip.Edge else Color.White)
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.BottomCenter).offset(y = (-33 - goal / most * 112).dp).fillMaxWidth().height(2.dp).dashLine())
        }
        Row(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.width(20.dp).height(2.dp).dashLine())
            KipText(stringResource(R.string.daily_goal_n, fmt.distanceUnit(goal)), 14.sp, color = Kip.Dim)
        }
        Card(gap = 8.dp) {
            val need = fmt.settings.weekMeters
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                KipText(stringResource(R.string.weekly_goal), 16.sp, 600)
                KipText("${fmt.distance(week.meters)} / ${fmt.distanceUnit(need)}", 22.sp, 700)
            }
            Bar((week.meters / need).toFloat(), height = 10.dp, back = Kip.Card3)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val left = fmt.distanceUnit(max(0.0, need - week.meters))
                KipText(
                    when {
                        week.meters >= need -> stringResource(R.string.weekly_goal_done)
                        start == fmt.thisWeek -> stringResource(R.string.to_go, left)
                        else -> stringResource(R.string.fell_short, left)
                    }, 15.sp, 500, maxLines = 2, modifier = Modifier.weight(1f),
                )
                TextKey(stringResource(R.string.change), onGoals)
            }
        }
    }
}

private fun Modifier.dashLine() = drawBehind {
    val dash = 6.dp.toPx()
    drawLine(Color(0xFF8E929B), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), size.height, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * .7f)))
}

@Composable
private fun MonthView(byDay: Map<LocalDate, List<Run>>, withPhoto: Set<Long?>, day: LocalDate, onPick: (LocalDate) -> Unit) {
    val fmt = LocalFmt.current
    val month = YearMonth.from(day)
    val inMonth = byDay.filterKeys { YearMonth.from(it) == month }.values.flatten()
    val now = YearMonth.from(fmt.today)
    fun move(by: Long) {
        val next = month.plusMonths(by)
        onPick(if (next == now) fmt.today else next.atDay(1))
    }
    Span(fmt.month(month), runsText(inMonth.size, inMonth.sumOf { it.distanceM }), month < now, ::move, if (day == fmt.today) null else ({ onPick(fmt.today) })) {
        val first = weekStart(month.atDay(1), !fmt.settings.sundayFirst)
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { KipText(fmt.weekday(first.plusDays(it.toLong())), 14.sp, color = Kip.Dim, align = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        val days = byDay.filterValues { all -> all.any { it.counts } }.keys.toList()
        var line = first
        Column {
            while (line <= month.atEndOfMonth()) {
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { i ->
                        val at = line.plusDays(i.toLong())
                        Box(Modifier.weight(1f).height(44.dp), Alignment.Center) {
                            if (YearMonth.from(at) == month) DayCell(at, byDay[at].orEmpty(), at == day, withPhoto, streak(days, at, fmt.settings.maxRest) > 0) { onPick(at) }
                        }
                    }
                }
                line = line.plusWeeks(1)
            }
        }
    }
}

@Composable
private fun DayCell(at: LocalDate, runs: List<Run>, on: Boolean, withPhoto: Set<Long?>, inStreak: Boolean, onPick: () -> Unit) {
    val fmt = LocalFmt.current
    val meters = runs.sumOf { it.distanceM }
    val done = runs.isNotEmpty() && meters >= fmt.settings.dayMeters
    val future = at > fmt.today
    val back = when {
        done -> Kip.Accent
        runs.isEmpty() && inStreak && !future -> Kip.Card3
        else -> Color.Transparent
    }
    val label = "${fmt.longDay(at)}, ${if (runs.isEmpty()) fmt.res.getString(R.string.no_runs) else fmt.distanceUnit(meters)}"
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(!future, onClick = onPick)
            .clearAndSetSemantics { contentDescription = label; selected = on; if (!future) onClick { onPick(); true } }
            .then(if (on) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier),
        Alignment.Center,
    ) {
        Box(
            Modifier.size(35.dp).clip(CircleShape).background(back)
                .then(if (runs.isNotEmpty() && !done) Modifier.border(2.5.dp, Kip.Accent, CircleShape) else Modifier),
            Alignment.Center,
        ) { KipText(at.dayOfMonth.toString(), 16.sp, 600, if (done) readableOn(Kip.Accent) else if (future) Kip.Off else Color.White) }
        if (runs.any { it.id in withPhoto }) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(11.dp).clip(CircleShape).background(Kip.Yellow).border(1.5.dp, Color.Black, CircleShape))
    }
}

/** Colour of a day in the year view. */
fun yearColor(meters: Double, future: Boolean): Color = when {
    future -> Color(0xFF17191E)
    meters <= 0 -> Color(0xFF2B2E36)
    meters < 5_000 -> Color(0xFF4866B8)
    meters < 8_000 -> Color(0xFF7DA2FF)
    else -> Color(0xFFD3DFFF)
}

@Composable
private fun YearView(runs: List<Run>, byDay: Map<LocalDate, List<Run>>, day: LocalDate, onToday: () -> Unit, onMonth: (LocalDate) -> Unit) {
    val fmt = LocalFmt.current
    var year by rememberSaveable { mutableStateOf(day.year) }
    val inYear = runs.filter { it.day.year == year }
    val meters = inYear.sumOf { it.distanceM }
    Span(year.toString(), runsText(inYear.size, meters), year < fmt.today.year, { year += it.toInt() }, if (year == fmt.today.year) null else ({ year = fmt.today.year; onToday() })) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), Arrangement.SpaceBetween) {
            for ((value, name) in listOf(
                fmt.whole(meters / fmt.units.distance.meters) to fmt.units.distanceName, inYear.size.toString() to stringResource(R.string.runs_word),
                stringResource(R.string.hours_n, inYear.sumOf { it.activeSec } / 3600) to stringResource(R.string.time_word), fmt.whole(inYear.sumOf { it.kcal }) to "kcal",
            )) Column {
                KipText(value, 20.sp, 700)
                KipText(name, 14.sp, color = Kip.Dim)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            (1..12).chunked(3).forEach { line ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    line.forEach { MiniMonth(YearMonth.of(year, it), byDay, Modifier.weight(1f), onMonth) }
                }
            }
        }
    }
}

@Composable
private fun MiniMonth(month: YearMonth, byDay: Map<LocalDate, List<Run>>, modifier: Modifier, onMonth: (LocalDate) -> Unit) {
    val fmt = LocalFmt.current
    fun meters(at: LocalDate) = byDay[at].orEmpty().sumOf { it.distanceM }
    val total = (1..month.lengthOfMonth()).sumOf { meters(month.atDay(it)) }
    val open = month <= YearMonth.from(fmt.today)
    val label = "${fmt.month(month)}, ${fmt.distanceUnit(total)}"
    val first = weekStart(month.atDay(1), !fmt.settings.sundayFirst)
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).clickable(open) { onMonth(if (month == YearMonth.from(fmt.today)) fmt.today else month.atDay(1)) }
            .clearAndSetSemantics { contentDescription = label; if (open) onClick { onMonth(month.atDay(1)); true } },
        Arrangement.spacedBy(3.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = 3.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
            KipText(fmt.monthName(month), 13.sp, 700, modifier = Modifier.weight(1f))
            if (total > 0) KipText("${fmt.whole(total / fmt.units.distance.meters)} ${fmt.units.distanceName}", 11.sp, color = Kip.Dim)
        }
        repeat(6) { w ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(3.dp)) {
                repeat(7) { d ->
                    val at = first.plusDays(w * 7L + d)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(3.dp))
                            .background(if (YearMonth.from(at) == month) yearColor(meters(at), at > fmt.today) else Color.Transparent),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayRuns(runs: List<Run>, all: List<Run>, day: LocalDate, photo: Map<Long?, List<Media>>, onRun: (Long) -> Unit) {
    val fmt = LocalFmt.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(Kip.Card3))
    val goal = fmt.settings.dayMeters
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        KipText(fmt.longDay(day), 17.sp, 700, modifier = Modifier.weight(1f))
        KipText(
            if (runs.sumOf { it.distanceM } >= goal) stringResource(R.string.goal_reached) else stringResource(R.string.goal_n, fmt.distanceUnit(goal)),
            14.sp, 600, Kip.OnGround,
        )
    }
    if (runs.isEmpty()) Hint(
        stringResource(
            when {
                day == fmt.today -> R.string.no_run_today
                streak(all.filter { it.counts }.map { it.day }, day, fmt.settings.maxRest) > 0 -> R.string.rest_day
                else -> R.string.no_run_that_day
            },
        ),
    )
    runs.sortedBy { it.startUtc }.forEach { RunRow(it, photo[it.id]?.firstOrNull()) { onRun(it.id) } }
}

@Composable
fun RunRow(run: Run, media: Media?, onClick: () -> Unit) {
    val fmt = LocalFmt.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).key(shape = RoundedCornerShape(18.dp), onClick = onClick).padding(4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        RunThumb(run, media, Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)))
        Column(Modifier.weight(1f)) {
            KipText("${fmt.distanceUnit(run.distanceM)}, ${fmt.place(run.place)}", 17.sp, 600)
            KipText("${fmt.clock(run.local)}, ${timeText(run.activeSec)}, ${fmt.rateUnit(run.distanceM, run.activeSec)}", 14.sp, color = Kip.Dim)
        }
        Glyph(KipIcons.Forward, 22.dp)
    }
}

/** Photo of the run, or a small picture of the place. */
@Composable
fun RunThumb(run: Run?, media: Media?, modifier: Modifier) {
    if (media != null) return MediaImage(media, modifier)
    val place = dev.kipmusic.core.Place.entries.indexOfFirst { it.key == run?.place }.coerceAtLeast(0)
    Part(LocalScene.current, "i-place-$place", ICON_BOX, modifier)
}

/** The selection icons are drawn on a 48 unit square. */
const val ICON_BOX = 48f

/** A thin edge, so a dark photo stands out from the black ground. */
fun Modifier.photoEdge(shape: Shape) = border(1.5.dp, Color.White.copy(alpha = .32f), shape)

@Composable
fun MediaImage(media: Media, modifier: Modifier, scale: ContentScale = ContentScale.Crop) =
    AsyncImage(File(LocalContext.current.filesDir, "media/${media.file}"), null, modifier.background(Kip.Card3), contentScale = scale)
