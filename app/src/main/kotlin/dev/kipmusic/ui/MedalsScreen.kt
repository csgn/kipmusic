package dev.kipmusic.ui

import kotlinx.coroutines.delay
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.MedalState
import dev.kipmusic.core.Week
import dev.kipmusic.core.kcal
import dev.kipmusic.core.longestStreak
import dev.kipmusic.core.medals
import dev.kipmusic.core.streak
import dev.kipmusic.core.streakStart
import dev.kipmusic.core.weekOf
import dev.kipmusic.data.Media
import dev.kipmusic.data.Play
import dev.kipmusic.data.Run
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MedalsScreen(runs: List<Run>, onStory: () -> Unit, onGoals: () -> Unit) {
    val fmt = LocalFmt.current
    val facts = runs.sortedBy { it.startUtc }.map { it.facts }
    Page(gap = 12.dp) {
        Title(stringResource(R.string.awards))
        Totals(facts)
        StreakCard(facts.filter { it.counts }.map { it.day })
        // A week without a run has nothing to review.
        if (facts.ranIn(fmt.thisWeek.minusWeeks(1))) Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).key(background = Kip.Warm, onClick = onStory).padding(horizontal = 16.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            KipText(stringResource(R.string.last_week_review), 18.sp, 700, Color.Black)
            Glyph(KipIcons.Forward, 24.dp, Color.Black)
        }
        Heading(stringResource(R.string.this_week_goals), Modifier.padding(top = 8.dp)) { TextKey(stringResource(R.string.change), onGoals) }
        val week = weekOf(facts, fmt.thisWeek)
        WeekGoals(week)
        val all = medals(facts)
        Heading(stringResource(R.string.medals), Modifier.padding(top = 10.dp)) { KipText("${all.count { it.earned }} / ${all.size}", 15.sp, color = Kip.Dim) }
        val days = medalDays(facts)
        all.sortedBy { !it.earned }.chunked(3).forEach { line ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                line.forEach { MedalCell(it, days[it.medal], Modifier.weight(1f)) }
            }
        }
    }
}

/** Everything run so far. */
@Composable
internal fun Totals(facts: List<dev.kipmusic.core.RunFacts>) {
    val fmt = LocalFmt.current
    val meters = facts.sumOf { it.meters }
    Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Total(KipIcons.Distance, fmt.distance(meters), fmt.units.distanceName, Modifier.weight(1f))
            Total(KipIcons.Flame, fmt.whole(facts.sumOf { it.kcal }), "kcal", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Total(KipIcons.Time, stringResource(R.string.hours_n, facts.sumOf { it.activeSec } / 3600), stringResource(R.string.time_word), Modifier.weight(1f))
            Total(KipIcons.Shoe, fmt.whole(facts.size), stringResource(R.string.runs_word), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Total(icon: ImageVector, value: String, unit: String, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Glyph(icon, 27.dp, Kip.OnGround)
    KipText(value, 23.sp, 700)
    KipText(unit, 14.sp, color = Kip.Dim)
}

@Composable
private fun StreakCard(days: List<LocalDate>) {
    val fmt = LocalFmt.current
    val rest = fmt.settings.maxRest
    val now = streak(days, fmt.today, rest)
    val since = streakStart(days, fmt.today, rest)
    Card {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Glyph(KipIcons.Bolt, 40.dp, YellowBright)
            KipText(now.toString(), 52.sp, 700)
            Column {
                KipText(stringResource(R.string.longest_streak, longestStreak(days, rest)), 15.sp, 700)
                KipText(
                    if (since == null) stringResource(R.string.streak_new) else stringResource(R.string.run_days_since, fmt.day(since)), 15.sp, color = Kip.Dim, maxLines = 3,
                )
            }
        }
        val last = List(14) { fmt.today.minusDays(13L - it) }
        val ran = days.toSet()
        val label = stringResource(R.string.last_14_days, counted(R.plurals.n_runs, last.count { it in ran }), counted(R.plurals.n_rests, last.count { it !in ran }))
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = label }, Arrangement.SpaceBetween) {
            last.forEach { day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val on = day in ran
                    Box(Modifier.size(18.dp).clip(CircleShape).background(if (on) YellowBright else Kip.Card3), Alignment.Center) {
                        Glyph(if (on) KipIcons.Check else KipIcons.Minus, 13.dp, if (on) Color.Black else Color.White)
                    }
                    KipText(fmt.weekday(day), 13.sp, if (day == fmt.today) 700 else 400, if (day == fmt.today) Color.White else Kip.Dim)
                }
            }
        }
        val lastRun = days.filter { it <= fmt.today }.maxOrNull()
        KipText(
            if (since == null || lastRun == null) counted(R.plurals.max_rest, rest)
            else stringResource(R.string.next_run_by, fmt.day(lastRun.plusDays(rest + 1L))), 15.sp, maxLines = 3,
        )
    }
}

/** How much of the goals of the week is done. */
@Composable
internal fun WeekGoals(week: Week) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    val counted = week.runs.count { it.counts }
    val burn = (kcal(s.weekMeters, s.weightKg) / 10.0).roundToInt() * 10
    GoalLine(stringResource(R.string.distance), "${fmt.distance(week.meters)} / ${fmt.distanceUnit(s.weekMeters)}", week.meters / s.weekMeters)
    GoalLine(stringResource(R.string.run_count), "$counted / ${s.weekRuns} ${stringResource(R.string.runs_word)}", counted.toDouble() / s.weekRuns)
    GoalLine(stringResource(R.string.calories), "${fmt.whole(week.kcal)} / ${fmt.whole(burn)} kcal", week.kcal.toDouble() / burn)
}

@Composable
private fun GoalLine(name: String, text: String, part: Double) = Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        KipText(name, 16.sp, 600)
        KipText(text, 15.sp)
    }
    Bar(part.toFloat(), height = 10.dp, back = Color(0xFF33363F))
}

/** The day each medal was first earned. */
fun medalDays(facts: List<dev.kipmusic.core.RunFacts>): Map<dev.kipmusic.core.Medal, LocalDate> {
    val left = medals(facts).filter { it.earned }.mapTo(HashSet()) { it.medal }
    val found = HashMap<dev.kipmusic.core.Medal, LocalDate>()
    // A medal is never lost, so the day is found by halving.
    for (medal in left) {
        var low = 1
        var high = facts.size
        while (low < high) {
            val mid = (low + high) / 2
            if (medals(facts.take(mid)).first { it.medal == medal }.earned) high = mid else low = mid + 1
        }
        found[medal] = facts[low - 1].day
    }
    return found
}

@Composable
internal fun MedalCell(state: MedalState, day: LocalDate?, modifier: Modifier) {
    val fmt = LocalFmt.current
    val look = state.medal.look
    val name = stringResource(look.label)
    val under = if (day != null) fmt.day(day) else stringResource(R.string.percent, state.percent)
    val blank = Kip.Card3
    val ink = if (state.earned) Color(0xFF10131A) else Kip.Dim
    Column(modifier.padding(top = 4.dp).clearAndSetSemantics { contentDescription = "$name, $under" }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(78.dp).drawBehind { medal(if (state.earned) look.color else blank) }, Alignment.Center) {
            if (look.number != null) KipText(look.number, 21.sp, 700, ink) else look.icon?.let { Glyph(it, 32.dp, ink) }
        }
        KipText(name, 14.sp, 600, maxLines = 3, align = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        KipText(under, 13.sp, color = Kip.Dim, align = TextAlign.Center)
    }
}

/** Badge with twelve lobes. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.medal(color: Color) {
    val path = Path()
    for (i in 0 until 144) {
        val a = i / 144.0 * 2 * Math.PI
        val r = size.width * (.455 + .029 * cos(a * 12))
        val x = (center.x + r * sin(a)).toFloat()
        val y = (center.y - r * cos(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
    drawCircle(Color.Black.copy(alpha = .28f), size.width * .365f, style = Stroke(size.width * .022f))
}

private val PageColors = listOf(Kip.Warm, Color(0xFF6E97FF), Color.Black, Kip.Yellow, Kip.Card)

/** There is something to review in the week starting on [start]. */
fun List<dev.kipmusic.core.RunFacts>.ranIn(start: LocalDate): Boolean = any { it.counts && it.day >= start && it.day < start.plusWeeks(1) }

/** The review of [week] was not opened yet. */
fun dev.kipmusic.data.Settings.reviewReady(facts: List<dev.kipmusic.core.RunFacts>, week: LocalDate) = seenWeek != week.toString() && facts.ranIn(week)

/** The review of [week] was not announced yet. */
fun dev.kipmusic.data.Settings.reviewNews(facts: List<dev.kipmusic.core.RunFacts>, week: LocalDate) = toldWeek != week.toString() && reviewReady(facts, week)

/** Announces last week's review when the app opens. The distance counts up. */
@Composable
fun RecapCard(week: Week, onSee: () -> Unit, onLater: () -> Unit) {
    val fmt = LocalFmt.current
    val animated = LocalAnimated.current
    val opening = LocalOpening.current
    val count = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!animated) return@LaunchedEffect
        delay(250)
        count.animateTo(1f, tween(1_100, easing = FastOutSlowInEasing))
    }
    BackHandler(!opening.leaving, onLater)
    val ink = readableOn(Kip.Warm)
    // Taking the touches is enough to keep them from the home screen below.
    Box(Modifier.fillMaxSize().leaving(opening.leaving).graphicsLayer { translationY = size.height * (1 - opening.part()).coerceAtLeast(0f) }.background(Kip.Warm).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).semantics(true) { liveRegion = LiveRegionMode.Polite }) {
                KipText(fmt.week(week.start), 17.sp, 600, ink, modifier = Modifier.padding(top = 10.dp))
                KipText(stringResource(R.string.recap_here), 44.sp, 700, ink, maxLines = 3, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
                val number = fmt.distance(week.meters * count.value)
                KipText(number, if (fmt.distance(week.meters).length > 4) 92.sp else 116.sp, 700, ink, modifier = Modifier.padding(top = 26.dp))
                KipText(fmt.units.distanceName, 34.sp, 700, ink)
                KipText(counted(R.plurals.runs_distance, week.count, fmt.duration(week.seconds)), 20.sp, 600, ink, maxLines = 2, modifier = Modifier.padding(top = 16.dp))
                val most = week.days.max()
                Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 12.dp).height(96.dp).clearAndSetSemantics {}, Arrangement.spacedBy(8.dp), Alignment.Bottom) {
                    week.days.forEachIndexed { i, meters ->
                        Column(Modifier.weight(1f), Arrangement.Bottom, Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height((meters / most * 66 * count.value).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(6.dp)).background(ink.copy(alpha = if (meters > 0) 1f else .3f)))
                            KipText(fmt.weekday(week.start.plusDays(i.toLong())), 15.sp, 700, ink, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
            BigPill(stringResource(R.string.recap_see), onSee, background = Color.White)
            BigPill(stringResource(R.string.later), onLater, Modifier.padding(top = 8.dp), Color.Black)
        }
        if (animated) Splash(week.start.dayOfYear)
    }
}

/** Last week in review. Pages with nothing to show are left out. */
@Composable
fun WeekStoryScreen(
    week: Week, photo: Media?, photoRun: Run?, songs: List<Pair<Play, Int>>, weekMeters: Double,
    onGoal: (Int) -> Unit, onPhoto: () -> Unit, onClose: () -> Unit,
) {
    val fmt = LocalFmt.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = PageColors.indices.filter { (it != 2 || photo != null) && (it != 3 || songs.isNotEmpty()) }
    val place = pages.indexOfLast { it <= page }
    val back = PageColors[page]
    val ink = readableOn(back)
    val last = place == pages.lastIndex
    fun move(by: Int) { page = pages[(place + by).coerceIn(pages.indices)] }
    val swipe by rememberUpdatedState(::move)
    Box(
        Modifier.fillMaxSize().background(back).pointerInput(Unit) {
            var moved = 0f
            detectHorizontalDragGestures({ moved = 0f }, { if (moved < -44.dp.toPx()) swipe(1) else if (moved > 44.dp.toPx()) swipe(-1) }) { _, by -> moved += by }
        },
    ) {
        if (page == 2 && photo != null) MediaImage(photo, Modifier.fillMaxWidth().padding(bottom = 230.dp).fillMaxSize())
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 13.dp).clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
                repeat(pages.size) { Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(ink.copy(alpha = if (it <= place) 1f else .3f))) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(Modifier.heightIn(min = 34.dp).clip(CircleShape).background(Kip.Card2).padding(horizontal = 14.dp), Alignment.Center) { KipText(fmt.week(week.start), 15.sp, 600) }
                IconKey(KipIcons.Close, stringResource(R.string.close), onClose, background = Kip.Card2)
            }
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp).verticalScroll(rememberScrollState())) {
                when (page) {
                    0 -> DistancePage(week, ink)
                    1 -> BestPage(week, ink)
                    2 -> Unit
                    3 -> SongsPage(songs, ink)
                    else -> GoalPage(week, weekMeters, onGoal)
                }
            }
            if (page == 2) MemoryPage(photo, photoRun, onPhoto)
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp, top = 8.dp), Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(60.dp).clip(CircleShape).background(Color.Black.copy(alpha = if (page == 0) .35f else .85f))
                        .clickable(page > 0) { move(-1) }.semantics { contentDescription = fmt.res.getString(R.string.back) },
                    Alignment.Center,
                ) { Glyph(KipIcons.Back, 26.dp, Color.White.copy(alpha = if (page == 0) .5f else 1f)) }
                BigPill(stringResource(if (last) R.string.close else R.string.next_page), { if (last) onClose() else move(1) }, Modifier.weight(1f), if (back == Color.White) Color.Black else Color.White)
            }
        }
    }
}

@Composable
private fun Head(text: String, ink: Color) = KipText(text, 40.sp, 700, ink, maxLines = 3, modifier = Modifier.padding(top = 36.dp).semantics { heading() })

@Composable
private fun DistancePage(week: Week, ink: Color) {
    val fmt = LocalFmt.current
    if (week.count == 0) return Head(stringResource(R.string.recap_no_runs), ink)
    Head(stringResource(R.string.recap_distance), ink)
    val number = fmt.distance(week.meters)
    KipText(number, if (number.length > 4) 96.sp else 122.sp, 700, ink, modifier = Modifier.padding(top = 40.dp))
    KipText(fmt.units.distanceName, 40.sp, 700, ink)
    KipText(
        "${counted(R.plurals.runs_distance, week.count, fmt.duration(week.seconds))}\n${stringResource(R.string.about_kcal, fmt.whole(week.kcal))}",
        20.sp, 600, ink, maxLines = 3, modifier = Modifier.padding(top = 32.dp),
    )
}

@Composable
private fun BestPage(week: Week, ink: Color) {
    val fmt = LocalFmt.current
    val best = week.best ?: return Head(stringResource(R.string.recap_no_runs), ink)
    Head(stringResource(R.string.recap_longest_day, fmt.longDay(week.start.plusDays(best.toLong()))), ink)
    val most = week.days.max()
    Row(Modifier.fillMaxWidth().padding(top = 40.dp).height(290.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
        week.days.forEachIndexed { i, meters ->
            Column(Modifier.weight(1f), Arrangement.Bottom, Alignment.CenterHorizontally) {
                if (i == best) KipText(fmt.distance(meters), 20.sp, 700, ink, modifier = Modifier.wrapContentWidth(unbounded = true))
                Box(Modifier.width(28.dp).height((meters / most * 210).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(ink.copy(alpha = if (meters > 0) 1f else .3f)))
                KipText(fmt.weekday(week.start.plusDays(i.toLong())), 16.sp, 700, ink, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
private fun MemoryPage(photo: Media?, run: Run?, onPhoto: () -> Unit) {
    val fmt = LocalFmt.current
    Column(Modifier.fillMaxWidth().height(148.dp).padding(horizontal = 6.dp), Arrangement.spacedBy(6.dp)) {
        KipText(stringResource(if (photo == null) R.string.recap_no_photos else R.string.recap_memory), 31.sp, 700, maxLines = 2, modifier = Modifier.semantics { heading() })
        if (photo != null) Row(Modifier.heightIn(min = 48.dp).key(shape = RoundedCornerShape(12.dp), onClick = onPhoto), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            val day = dev.kipmusic.core.dayOf(photo.takenUtc, photo.zoneId)
            KipText(listOfNotNull(fmt.longDay(day), run?.let { "${fmt.distanceUnit(it.distanceM)}, ${fmt.place(it.place)}" }).joinToString("\n"), 18.sp, 600, maxLines = 2)
            Glyph(KipIcons.Forward, 24.dp)
        }
    }
}

@Composable
private fun SongsPage(songs: List<Pair<Play, Int>>, ink: Color) {
    if (songs.isEmpty()) return Head(stringResource(R.string.recap_no_songs), ink)
    Head(stringResource(R.string.recap_songs), ink)
    Column(Modifier.padding(top = 28.dp)) {
        songs.forEachIndexed { i, (play, count) ->
            Box(Modifier.fillMaxWidth().height(2.dp).background(ink))
            Row(Modifier.fillMaxWidth().heightIn(min = 76.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                KipText("${i + 1}", 40.sp, 700, ink, modifier = Modifier.width(34.dp))
                Column(Modifier.weight(1f)) {
                    KipText(play.title, 20.sp, 700, ink, maxLines = 2)
                    if (play.artist.isNotEmpty()) KipText(play.artist, 16.sp, color = ink)
                }
                KipText(counted(R.plurals.in_n_runs, count), 16.sp, 700, ink)
            }
        }
    }
}

@Composable
private fun GoalPage(week: Week, goal: Double, onGoal: (Int) -> Unit) {
    val fmt = LocalFmt.current
    val part = (week.meters / goal).toFloat()
    Column(Modifier.fillMaxWidth().padding(top = 26.dp), Arrangement.spacedBy(22.dp), Alignment.CenterHorizontally) {
        val percent = (part * 100).toInt()
        KipText(
            if (percent >= 100) stringResource(R.string.recap_goal_done) else stringResource(R.string.recap_goal_part, percent), 32.sp, 700, maxLines = 3, align = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        val accent = Kip.Accent
        Box(
            Modifier.size(210.dp).drawBehind {
                val line = Stroke(20.dp.toPx(), cap = StrokeCap.Round)
                val r = 90.dp.toPx()
                val at = Offset(center.x - r, center.y - r)
                drawArc(Color(0xFF33363F), 0f, 360f, false, at, Size(2 * r, 2 * r), style = line)
                if (part > 0) drawArc(accent, -90f, 360 * part.coerceAtMost(1f), false, at, Size(2 * r, 2 * r), style = line)
            }, Alignment.Center,
        ) { KipText(stringResource(R.string.percent, percent), 50.sp, 700) }
        StepRow(stringResource(R.string.this_week_goal), fmt.distance(goal), fmt.units.distanceName, onStep = onGoal)
    }
}
