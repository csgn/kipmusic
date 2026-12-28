package dev.kipmusic.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Trail
import dev.kipmusic.core.routeLine

typealias MapPoint = Pair<Double, Double>

/** Draws the map with the points on it. It tells where it was touched and whether it could be loaded. */
typealias MapView = @Composable (trail: Trail, onTouch: (MapPoint) -> Unit, onLoaded: (Boolean) -> Unit) -> Unit

val TrailStart = Color(0xFF1F9D55)
val TrailEnd = Color(0xFFD93A2B)

/** Finds the way along the streets between two stops, `null` when there is none. */
typealias FindWay = suspend (from: MapPoint, to: MapPoint) -> List<MapPoint>?

/** The runner touches the map where the run starts, where it passes and where it ends. The way between follows the streets. */
@Composable
fun TrailScreen(old: Trail, map: MapView, find: FindWay, onBack: () -> Unit, onUse: (Trail) -> Unit) {
    val fmt = LocalFmt.current
    val links = LocalUriHandler.current
    var text by rememberSaveable { mutableStateOf(old.text()) }
    var loaded by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    val trail = remember(text) { Trail.of(text) }
    val count = trail.stops.size
    // One way is asked for at a time. A stop that is added meanwhile does not disturb it.
    LaunchedEffect(trail.waiting) {
        val ends = trail.waiting ?: return@LaunchedEffect
        val way = find(ends.first, ends.second)
        text = Trail.of(text).led(ends, way).text()
    }
    Column(Modifier.fillMaxSize().ground().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 10.dp), Arrangement.spacedBy(10.dp)) {
        Title(stringResource(R.string.trail), onBack, 30.sp)
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Kip.Card2)) {
            androidx.compose.runtime.key(attempt) {
                map(trail, { text = (Trail.of(text) + it).text() }, { loaded = it })
            }
            if (!loaded) Column(
                Modifier.fillMaxSize().background(Kip.Card2).padding(20.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                KipText(stringResource(R.string.no_map), 17.sp, 600, maxLines = 3)
                Pill(stringResource(R.string.try_again), { loaded = true; attempt++ }, background = Color.White, size = 16.sp)
            }
            // The makers of the map ask to be named on it.
            else KipText(
                "OpenFreeMap © OpenMapTiles © OpenStreetMap", 11.sp, 500, Color.Black,
                modifier = Modifier.align(Alignment.BottomEnd).clip(RoundedCornerShape(topStart = 10.dp)).background(Color.White.copy(alpha = .85f))
                    .clickable(role = Role.Button) { runCatching { links.openUri("https://www.openstreetmap.org/copyright") } }.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            val say = when (count) {
                0 -> stringResource(R.string.touch_start)
                1 -> stringResource(R.string.touch_next)
                else -> "${fmt.units.distance(trail.meters)} ${fmt.units.distanceName}"
            }
            KipText(say, if (count < 2) 17.sp else 30.sp, if (count < 2) 600 else 700, maxLines = 2, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
            if (count > 0) {
                IconKey(KipIcons.Undo, stringResource(R.string.undo), { text = trail.back().text() }, Modifier.size(48.dp), background = Kip.Card2)
                IconKey(KipIcons.Trash, stringResource(R.string.clear_trail), { text = "" }, Modifier.size(48.dp), background = Kip.Card2)
            }
        }
        if (count > 1 && trail.waiting == null && trail.straight) Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            KipText(stringResource(R.string.no_street), 15.sp, 600, maxLines = 3, modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
            Pill(stringResource(R.string.try_again), { text = trail.again().text() }, background = Kip.Card2, size = 15.sp)
        }
        when {
            count < 2 -> Hint(stringResource(R.string.trail_lines))
            // The length is not known before the streets are.
            trail.waiting != null -> Box(Modifier.fillMaxWidth().heightIn(min = 62.dp), Alignment.Center) { KipText(stringResource(R.string.finding_streets), 17.sp, 600) }
            else -> BigPill(stringResource(R.string.use_trail), { onUse(trail) }, height = 62.dp)
        }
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
