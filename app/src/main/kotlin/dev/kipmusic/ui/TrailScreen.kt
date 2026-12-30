package dev.kipmusic.ui

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Checkpoint
import dev.kipmusic.core.Return
import dev.kipmusic.core.Trail
import dev.kipmusic.core.routeLine

typealias MapPoint = Pair<Double, Double>

/** What a finger can do on the map. Points are counted from the start of the route. */
class MapTouch(val add: (MapPoint) -> Unit, val pick: (Int) -> Unit, val move: (Int, MapPoint) -> Unit)

/**
 * What the map shows: the route and the runner [here]. It is [near] the runner or shows the whole route, and goes there again whenever [asked] grows.
 * Without [touch] nothing on it can be changed. A [fixed] start cannot be moved.
 */
class MapUi(val trail: Trail, val here: MapPoint?, val near: Boolean, val touch: MapTouch?, val fixed: Boolean = false, val asked: Int = 0, val onLoaded: (Boolean) -> Unit)

typealias MapView = @Composable (MapUi) -> Unit

val TrailStart = Color(0xFF1F9D55)
val TrailEnd = Color(0xFFD93A2B)

/** Finds the way along the streets between two stops, `null` when there is none. */
typealias FindWay = suspend (from: MapPoint, to: MapPoint) -> List<MapPoint>?

/** The map with its makers, and a word instead of it when it cannot be loaded. */
@Composable
fun MapCard(map: MapView, trail: Trail, here: MapPoint?, near: Boolean, modifier: Modifier = Modifier, touch: MapTouch? = null, fixed: Boolean = false, onLocate: (() -> Unit)? = null, onNear: (Boolean) -> Unit) {
    val links = LocalUriHandler.current
    var loaded by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    var asked by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Kip.Card2)) {
        key(attempt) { map(MapUi(trail, here, near, touch, fixed, asked) { loaded = it }) }
        if (!loaded) Column(
            Modifier.fillMaxSize().background(Kip.Card2).padding(20.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            KipText(stringResource(R.string.no_map), 17.sp, 600, maxLines = 3)
            Pill(stringResource(R.string.try_again), { loaded = true; attempt++ }, background = Color.White, size = 16.sp)
        }
        else {
            val out = near && trail.stops.size > 1
            if (here != null) IconKey(
                if (out) KipIcons.Full else KipIcons.Target, stringResource(if (out) R.string.whole_route else R.string.zoom_to_me), { asked++; onNear(!out) },
                Modifier.align(Alignment.TopEnd).padding(10.dp).size(48.dp), background = Kip.Card,
            )
            // It is always said why the runner is not on the map.
            else if (onLocate != null) Pill(stringResource(R.string.location_off), onLocate, Modifier.align(Alignment.TopStart).padding(10.dp), Kip.Error, KipIcons.Distance, size = 15.sp)
            else KipText(
                stringResource(R.string.finding_you), 15.sp, 600,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(CircleShape).background(Kip.Card).padding(horizontal = 14.dp, vertical = 9.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
            // The makers of the map ask to be named on it.
            KipText(
                "OpenFreeMap © OpenMapTiles © OpenStreetMap", 11.sp, 500, Color.Black,
                modifier = Modifier.align(Alignment.BottomEnd).clip(RoundedCornerShape(topStart = 10.dp)).background(Color.White.copy(alpha = .85f))
                    .clickable(role = Role.Button) { runCatching { links.openUri("https://www.openstreetmap.org/copyright") } }.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * The route starts where the runner is [here], every touch adds a point and the last one is the finish. The way between follows the streets.
 * Until the place is [exact] the first touch is the start. [onLocate] is given while the location is off.
 */
@Composable
fun TrailScreen(old: Trail, here: MapPoint?, map: MapView, find: FindWay, onBack: () -> Unit, onLocate: (() -> Unit)? = null, exact: Boolean = true, onUse: (Trail) -> Unit) {
    val fmt = LocalFmt.current
    var text by rememberSaveable { mutableStateOf(old.text()) }
    var near by rememberSaveable { mutableStateOf(old.stops.size < 2) }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val trail = remember(text) { Trail.of(text) }
    val count = trail.stops.size
    fun change(to: Trail.() -> Trail) { text = Trail.of(text).to().text() }
    // About the right place is enough for a new route, but it does not change a drawn one.
    LaunchedEffect(here, exact) { if (here != null && (exact || trail.stops.isEmpty())) change { from(here) } }
    // One way is asked for at a time. A stop that is added meanwhile does not disturb it.
    LaunchedEffect(trail.waiting) {
        val ends = trail.waiting ?: return@LaunchedEffect
        val way = find(ends.first, ends.second)
        change { led(ends, way) }
    }
    val fixed = here != null && exact
    val first = if (fixed) 1 else 0
    val touch = MapTouch({ change { this + it } }, { if (it > 0) picked = it }) { index, to -> if (index >= first) change { moved(index, to) } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().ground().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
            Title(stringResource(R.string.trail), onBack, 30.sp)
            MapCard(map, trail, here, near, Modifier.weight(1f).tip(Tip.Map), touch, fixed, onLocate) { near = it }
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                val say = when {
                    count > 1 -> "${fmt.units.distance(trail.meters)} ${fmt.units.distanceName}"
                    count == 1 -> stringResource(R.string.touch_next)
                    else -> stringResource(R.string.touch_start)
                }
                KipText(say, if (count < 2) 17.sp else 30.sp, if (count < 2) 600 else 700, maxLines = 2, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                if (count > if (here == null) 0 else 1) {
                    IconKey(KipIcons.Undo, stringResource(R.string.undo), { change { back() } }, Modifier.size(48.dp), background = Kip.Card2)
                    IconKey(KipIcons.Trash, stringResource(R.string.clear_trail), { text = (if (here == null) Trail() else Trail().from(here)).text() }, Modifier.size(48.dp), background = Kip.Card2)
                }
            }
            if (count > 1) Segments(
                listOf(Return.None to stringResource(R.string.one_way), Return.Same to stringResource(R.string.there_and_back), Return.Round to stringResource(R.string.round_way)),
                trail.home, { change { by(it) } }, Modifier.fillMaxWidth(),
            )
            if (count > 1 && trail.waiting == null && trail.straight) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                KipText(stringResource(R.string.no_street), 15.sp, 600, maxLines = 3, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
                Pill(stringResource(R.string.try_again), { change { again() } }, background = Kip.Card2, size = 15.sp)
            }
            else if (count > 1 && trail.notes.isEmpty()) Hint(stringResource(R.string.point_help))
            when {
                count < 2 -> Hint(stringResource(R.string.trail_lines))
                // The length is not known before the streets are.
                trail.waiting != null -> Box(Modifier.fillMaxWidth().heightIn(min = 62.dp), Alignment.Center) { KipText(stringResource(R.string.finding_streets), 17.sp, 600) }
                else -> BigPill(stringResource(R.string.use_trail), { onUse(trail) }, height = 62.dp)
            }
        }
        Popup(picked?.let { index -> trail.checkpoints.find { it.number == index } }) { point ->
            PointSheet(point, { note -> change { noted(point.number, note) }; picked = null }) { change { without(point.number) }; picked = null }
        }
    }
}

/** What the runner calls a checkpoint. */
internal fun Checkpoint.name(words: Resources): String = when {
    note.isNotEmpty() -> note
    finish -> words.getString(R.string.finish_point)
    else -> words.getString(R.string.checkpoint, number)
}

private const val NOTE_LENGTH = 60

/** The plan for one point of the route. It is kept however the panel is closed. */
@Composable
fun PointSheet(point: Checkpoint, onDone: (String) -> Unit, onDelete: () -> Unit) {
    var note by rememberSaveable(point.number) { mutableStateOf(point.note) }
    val plan = stringResource(R.string.point_note)
    Sheet(point.copy(note = "").name(LocalResources.current), { onDone(note) }, footer = { BigPill(stringResource(R.string.done), { onDone(note) }) }) {
        Field(note, { note = it.take(NOTE_LENGTH) }, plan, Modifier.fillMaxWidth(), plan, onDone = { onDone(note) })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stringArrayResource(R.array.point_plans).forEach { Chip(it, note == it, background = Kip.Card3) { note = it } }
        }
        BigPill(stringResource(R.string.delete_point), onDelete, background = Kip.Card3, height = 52.dp, icon = KipIcons.Trash)
    }
}

/** The shape of a drawn route, north up. */
@Composable
fun TrailShape(points: List<MapPoint>, size: Dp, modifier: Modifier = Modifier) {
    val line = remember(points) { routeLine(points) }
    val ink = Kip.Accent
    Canvas(modifier.size(size)) {
        if (line.isEmpty()) return@Canvas
        val edge = 5.dp.toPx()
        fun at(point: Pair<Float, Float>) = Offset(edge + point.first * (this.size.width - 2 * edge), edge + point.second * (this.size.height - 2 * edge))
        val path = Path().apply { line.forEachIndexed { i, it -> at(it).run { if (i == 0) moveTo(x, y) else lineTo(x, y) } } }
        drawPath(path, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(TrailStart, 4.dp.toPx(), at(line.first()))
        drawCircle(TrailEnd, 4.dp.toPx(), at(line.last()))
    }
}
