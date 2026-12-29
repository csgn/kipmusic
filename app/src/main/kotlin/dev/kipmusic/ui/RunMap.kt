package dev.kipmusic.ui

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Units
import dev.kipmusic.device.RunNow

/** What is told about the checkpoints and the distance to the next one. `null` without a route and after its end. */
internal fun RunNow.stop(words: Resources, units: Units): Pair<String, String?>? = when {
    reached?.finish == true -> words.getString(R.string.route_done) to null
    reached != null -> words.getString(R.string.point_reached, reached.name(words)) to null
    next != null -> next.name(words) to "${units.distance(nextMeters)} ${units.distanceName}"
    else -> null
}

/** The next checkpoint and the way to it. One that was just reached is told first, with the plan for it. */
@Composable
internal fun NextStop(run: RunNow, ink: Color, modifier: Modifier = Modifier) {
    val reached = run.reached
    val next = run.next
    val (text, far) = run.stop(LocalResources.current, LocalFmt.current.units) ?: return
    val finish = (reached ?: next)?.finish == true
    Row(modifier.heightIn(min = 32.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Glyph(if (reached != null && !finish) KipIcons.Check else KipIcons.Flag, 20.dp, ink)
        // A long plan gets the whole width below the distance.
        Column(Modifier.weight(1f, false)) {
            if (far != null) KipText(far, 16.sp, 700, ink)
            KipText(text, 16.sp, 600, ink, maxLines = 4, fit = true, modifier = Modifier.semantics { if (reached != null) liveRegion = LiveRegionMode.Polite })
        }
    }
}

/** The same over the scenery, where trees and clouds pass behind it. */
@Composable
internal fun NextPill(run: RunNow, modifier: Modifier = Modifier) {
    if (run.next != null || run.reached != null) NextStop(run, readableOn(Kip.Side), modifier.clip(Kip.KeyShape).background(Kip.Side).padding(horizontal = 14.dp, vertical = 4.dp))
}

/** The route of the run and the runner on it. Here it is only looked at, nothing on it can be changed. */
@Composable
internal fun RunMap(run: RunNow, map: MapView, top: Dp = 12.dp, bottom: Dp = 0.dp, onClose: () -> Unit) {
    val trail = run.trail ?: return
    var near by rememberSaveable { mutableStateOf(true) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(Kip.Card).padding(start = 12.dp, end = 12.dp, top = top, bottom = bottom + 14.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            KipText(stringResource(R.string.trail), 30.sp, 700, modifier = Modifier.weight(1f))
            IconKey(KipIcons.Close, stringResource(R.string.close), onClose, Modifier.size(52.dp), background = Kip.Card3)
        }
        MapCard(map, trail, run.at, near, Modifier.weight(1f)) { near = it }
        NextStop(run, Color.White, Modifier.padding(horizontal = 6.dp))
        Row(Modifier.fillMaxWidth()) { RunNumbers(run, Color.White, Kip.Accent, 25) }
    }
}
