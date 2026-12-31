package dev.kipmusic.ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.data.Walked
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.newMedals
import dev.kipmusic.core.streak
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Breather
import dev.kipmusic.core.follows
import dev.kipmusic.core.trailMeters
import dev.kipmusic.data.Music
import dev.kipmusic.data.missing
import dev.kipmusic.data.Run
import dev.kipmusic.ui.scene.SelfieView
import kotlin.math.roundToInt

/** Changes the goal by one step: half of the chosen unit for distance, five minutes for time. */
fun Goal.step(by: Int, unitMeters: Double): Goal = when (type) {
    GoalType.Distance -> copy(value = ((value ?: 0.0) / unitMeters * 2).roundToInt().plus(by).coerceIn(2, 100) / 2.0 * unitMeters)
    GoalType.Time -> copy(value = ((value ?: 0.0) / 300).roundToInt().plus(by).coerceIn(1, 60) * 300.0)
    GoalType.Free -> this
}

/** The four ways to say how far a run goes. Only one of them holds, so a route and a typed distance never stand side by side. */
private enum class Way(val type: GoalType, @StringRes val label: Int, val icon: ImageVector) {
    Distance(GoalType.Distance, R.string.distance, KipIcons.Shoe),
    Route(GoalType.Distance, R.string.trail, KipIcons.Distance),
    Time(GoalType.Time, R.string.time, KipIcons.Time),
    Free(GoalType.Free, R.string.free, KipIcons.Wind),
}

/** [list] is the music chosen at first. [onLocate] is given while the distance cannot be measured. [onStart] gets `null` for a run without music. */
@Composable
fun SetupScreen(
    goal: Goal, weather: String, music: Music, list: ListRef?, theme: KeyTheme,
    onGoal: (Goal) -> Unit, onScene: () -> Unit, onEdit: () -> Unit, onLocate: (() -> Unit)? = null,
    other: OtherMusic? = null, trail: List<MapPoint> = emptyList(), onTrail: () -> Unit = {}, onStart: (ListRef?) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(list?.name.orEmpty()) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val ref = ListRef.of(chosen)
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 10.dp), Arrangement.spacedBy(12.dp),
        ) {
            Title(stringResource(R.string.new_run), size = 32.sp) {
                WeatherKey(weather, 52.dp, CircleShape, onScene)
            }
            Box(Modifier.tip(Tip.Goal)) { GoalCard(goal, trail, onGoal, onTrail) }
            ChoiceRow(
                stringResource(R.string.music),
                when (ref) { null -> stringResource(R.string.start_without_music); ListRef.Other -> stringResource(R.string.other_app); else -> listName(music, ref) },
                { choosing = true }, Modifier.tip(Tip.RunMusic),
            ) { Glyph(KipIcons.Note, 26.dp, Kip.Accent) }
            val ready = KeyTheme.Ready.indexOf(theme)
            ChoiceRow(
                stringResource(R.string.look), if (ready < 0) stringResource(R.string.own_look) else LocalResources.current.getStringArray(R.array.theme_names)[ready], onEdit,
            ) { ThemeSwatch(theme) }
        }
        if (onLocate != null) Row(
            Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(24.dp)).background(Kip.Card2).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) {
            KipText(stringResource(R.string.no_distance), 15.sp, 600, Kip.Error, 2, Modifier.weight(1f))
            Pill(stringResource(R.string.turn_on), onLocate, background = Color.White, size = 16.sp)
        }
        BigPill(stringResource(R.string.start_run), { onStart(ref) }, Modifier.padding(vertical = 4.dp).tip(Tip.Start), height = 66.dp)
    }
    Popup(choosing) { Sheet(stringResource(R.string.music), { choosing = false }) {
        MusicCards(music, ref, stringResource(R.string.add_later), stringResource(R.string.start_without_music), other != null) {
            chosen = it?.name.orEmpty()
            // Another app still has to be opened from here.
            if (it != ListRef.Other) choosing = false
        }
        if (other != null && ref == ListRef.Other) OtherRow(other)
        BigPill(stringResource(R.string.done), { choosing = false })
    } }
}

/** One line for a choice that is already made. A touch opens the others. */
@Composable
private fun ChoiceRow(name: String, value: String, onOpen: () -> Unit, modifier: Modifier = Modifier, sign: @Composable () -> Unit) = Row(
    modifier.fillMaxWidth().heightIn(min = 66.dp).clip(RoundedCornerShape(26.dp)).background(Kip.Card2).clickable(role = Role.Button, onClick = onOpen).semantics(true) {}
        .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Box(Modifier.size(34.dp), Alignment.Center) { sign() }
    Column(Modifier.weight(1f)) {
        KipText(name, 14.sp, color = Kip.Dim)
        KipText(value, 18.sp, 700)
    }
    Glyph(KipIcons.Forward, 20.dp, Kip.Dim)
}

@Composable
private fun GoalCard(goal: Goal, trail: List<MapPoint>, onGoal: (Goal) -> Unit, onTrail: () -> Unit) {
    val unit = LocalFmt.current.units.distance.meters
    val now = if (goal.follows(trail)) Way.Route else Way.entries.first { it.type == goal.type }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Kip.Card2).padding(8.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
            Way.entries.forEach { way ->
                val on = way == now
                val ink = if (on) readableOn(Kip.Accent) else Color.White
                Column(
                    Modifier.weight(1f).heightIn(min = 62.dp).clip(RoundedCornerShape(22.dp)).background(if (on) Kip.Accent else Color.Transparent)
                        .clickable(role = Role.RadioButton) {
                            if (on) return@clickable
                            when (way) {
                                Way.Distance -> onGoal(Goal(GoalType.Distance, 6 * unit))
                                // Without a drawn route the map comes first, its length then becomes the goal.
                                Way.Route -> if (trail.size > 1) onGoal(Goal(GoalType.Distance, trailMeters(trail))) else onTrail()
                                Way.Time -> onGoal(Goal(GoalType.Time, 1800.0))
                                Way.Free -> onGoal(Goal(GoalType.Free, null))
                            }
                        }.semantics(true) { selected = on }.padding(horizontal = 4.dp, vertical = 8.dp),
                    Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
                ) {
                    Glyph(way.icon, 24.dp, ink)
                    KipText(stringResource(way.label), 14.sp, 600, ink, fit = true)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(88.dp).padding(horizontal = 6.dp), Alignment.Center) {
            if (now == Way.Route) TrailRow(trail, onTrail) else GoalRow(goal, unit, onGoal)
        }
    }
}

/** The drawn route with the length it gives the run. A touch opens the map again. */
@Composable
private fun TrailRow(trail: List<MapPoint>, onOpen: () -> Unit) {
    val units = LocalFmt.current.units
    val change = stringResource(R.string.change_trail)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        TrailShape(trail, 64.dp)
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.Bottom) {
            KipText(units.distance(trailMeters(trail)), 44.sp, 700)
            KipText(units.distanceName, 22.sp, 700, modifier = Modifier.padding(bottom = 7.dp))
        }
        IconKey(KipIcons.Pencil, change, onOpen, Modifier.size(56.dp), background = Kip.Card3)
    }
}

@Composable
private fun GoalRow(goal: Goal, unit: Double, onGoal: (Goal) -> Unit) {
    val fmt = LocalFmt.current
    val value = goal.value ?: 0.0
    val (number, name) = when (goal.type) {
        GoalType.Distance -> fmt.distance(value) to fmt.units.distanceName
        GoalType.Time -> (value / 60).roundToInt().toString() to stringResource(R.string.minutes)
        GoalType.Free -> "" to stringResource(R.string.open_run)
    }
    Row(Modifier.fillMaxWidth().height(60.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        val steps = goal.type != GoalType.Free
        if (steps) StepKey(KipIcons.Minus, stringResource(R.string.decrease), goal.step(-1, unit) != goal, 60.dp, Kip.Card3) { onGoal(goal.step(-1, unit)) }
        Row(
            Modifier.weight(1f).padding(horizontal = 8.dp).semantics(true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.Bottom,
        ) {
            if (number.isNotEmpty()) KipText(number, 54.sp, 700)
            KipText(name, 24.sp, 700, modifier = Modifier.padding(bottom = if (steps) 9.dp else 0.dp))
        }
        if (steps) StepKey(KipIcons.Plus, stringResource(R.string.increase), goal.step(1, unit) != goal, 60.dp, Kip.Card3) { onGoal(goal.step(1, unit)) }
    }
}

/** The music apps of the phone. [song] is what one of them plays, [apps] are their packages and names. */
class OtherMusic(val apps: List<Pair<String, String>>, val onOpen: (String) -> Unit)

@Composable
private fun OtherRow(other: OtherMusic) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Kip.Card2).padding(14.dp), Arrangement.spacedBy(10.dp),
) {
    KipText(stringResource(R.string.other_how), 15.sp, 500, maxLines = 5)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        other.apps.forEach { (app, name) -> Pill(stringResource(R.string.open_app, name), { other.onOpen(app) }, background = Kip.Card3, size = 16.sp) }
    }
}

/** Moods, all songs and the option without music. Empty lists are hidden. */
@Composable
fun MusicCards(music: Music, chosen: ListRef?, noneTitle: String, noneText: String, other: Boolean = false, onChoose: (ListRef?) -> Unit) {
    val lists = music.lists.moods.map { ListRef.Mood(it.id) } + ListRef.All + ListRef.Favorites + music.lists.albums.map { ListRef.Album(it.id) } + music.lists.feeds.map { ListRef.Feed(it.id) }
    val cards = lists.map { it to music.songsIn(it).count { song -> !song.missing } }.filter { it.second > 0 }
        .map { (ref, count) -> Triple(ref as ListRef?, listName(music, ref), counted(if (ref is ListRef.Feed) R.plurals.n_episodes else R.plurals.n_songs, count)) } +
        listOfNotNull(Triple(ListRef.Other, stringResource(R.string.other_app), stringResource(R.string.other_app_which)).takeIf { other }, Triple(null, noneTitle, noneText))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.chunked(2).forEach { line ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                line.forEach { (ref, title, text) ->
                    val on = ref == chosen
                    val ink = if (on) readableOn(Kip.Accent) else Color.White
                    Column(
                        Modifier.weight(1f).heightIn(min = 58.dp).clip(RoundedCornerShape(24.dp)).background(if (on) Kip.Accent else Kip.Card2)
                            .clickable(role = Role.RadioButton) { onChoose(ref) }.semantics(true) { selected = on }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        Arrangement.Center,
                    ) {
                        KipText(title, 17.sp, 700, ink)
                        KipText(text, 14.sp, color = ink)
                    }
                }
                if (line.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun listName(music: Music, ref: ListRef): String =
    music.nameOf(ref) ?: stringResource(if (ref == ListRef.Favorites) R.string.favorites else R.string.all_songs)

/** The colours of the run keys. */
@Composable
private fun ThemeSwatch(theme: KeyTheme) = Box(
    Modifier.size(32.dp).clip(CircleShape).background(rgb(theme.main)).drawBehind {
        drawPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }, rgb(theme.side))
    }.border(1.dp, Kip.Edge, CircleShape),
)

/** Result of the finished run. [runs] is every run, streak and medals are computed from them. */
@Composable
fun SummaryScreen(run: Run, runs: List<Run>, breathers: List<Breather>, onMedals: () -> Unit, onMemory: () -> Unit, onNew: () -> Unit, onHome: () -> Unit, onCollage: () -> Unit, won: Walked? = null, onRecord: () -> Unit = {}) {
    val fmt = LocalFmt.current
    val before = runs.filter { it.id != run.id && it.startUtc <= run.startUtc }
    val fresh = newMedals(before.map { it.facts }, (before + run).map { it.facts })
    val days = streak((before + run).filter { it.counts }.map { it.day }, run.day, fmt.settings.maxRest)
    val percent = run.goal.percent(run.distanceM, run.activeSec)
    val goal = when {
        percent == null -> stringResource(R.string.free_run_done)
        percent >= 100 -> stringResource(R.string.goal_completed)
        else -> stringResource(R.string.goal_part, percent)
    }
    val pauses = if (breathers.isEmpty()) null else counted(R.plurals.breaks_n, breathers.size, timeText(breathers.sumOf { it.durationSec }))
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // On a short screen the picture gives way, so the medal below it is never cut.
        val picture = (maxHeight - 480.dp).coerceIn(120.dp, 250.dp / sizeScale())
        Column {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(picture).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
                SelfieView(LocalScene.current, 1.12f, -30f, -52f, Modifier.fillMaxSize())
                Pill(stringResource(R.string.collage_make), onCollage, Modifier.align(Alignment.BottomEnd).padding(12.dp).tip(Tip.Collage).heightIn(min = 48.dp), Kip.Accent, KipIcons.Share, size = 16.sp)
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), Arrangement.spacedBy(13.dp)) {
                Column {
                    KipText(stringResource(R.string.run_saved), 36.sp, 700)
                    KipText("${if (run.counts) stringResource(R.string.streak_n, days) else stringResource(R.string.too_short)}. ${listOfNotNull(goal, pauses).joinToString()}", 17.sp, maxLines = 2)
                }
                if (percent != null) Bar(percent / 100f, height = 12.dp, back = Kip.Card3)
                RunStats(run)
                if (won != null) RecordRow(won, onRecord)
                fresh.lastOrNull()?.let { MedalRow(stringResource(R.string.new_medal, stringResource(it.look.label)), it.look.color, onMedals) }
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp), Arrangement.spacedBy(10.dp)) {
            BigPill(stringResource(R.string.go_home), onHome, height = 64.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigPill(stringResource(R.string.open_memory), onMemory, Modifier.weight(1f).tip(Tip.Memory), Kip.Card2, 56.dp)
                BigPill(stringResource(R.string.new_run), onNew, Modifier.weight(1f), Kip.Card2, 56.dp)
            }
        }
        }
    }
}

@Composable
fun RunStats(run: Run) {
    val fmt = LocalFmt.current
    val (meters, time) = fmt.units.distance(run.distanceM) to timeText(run.activeSec)
    val (rate, kcal) = fmt.units.rate(run.distanceM, run.activeSec) to fmt.whole(run.kcal)
    // The numbers of a very long run would run into each other.
    val size = if (listOf(meters, time, rate, kcal).sumOf { it.length } > 18) 18.sp else 24.sp
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Stat(KipIcons.Distance, meters, "${stringResource(R.string.distance)} ${fmt.units.distanceName}", size = size)
        Stat(KipIcons.Time, time, stringResource(R.string.time), size = size)
        Stat(KipIcons.Pace, rate, "${stringResource(if (fmt.settings.speed) R.string.speed else R.string.pace)} ${fmt.rateName}", size = size)
        Stat(KipIcons.Flame, kcal, stringResource(R.string.calories), size = size)
    }
}
