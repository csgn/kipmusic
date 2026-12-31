package dev.kipmusic.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Coupon
import dev.kipmusic.data.Play

/** A finished record: the runs it took, what played and what it held. [songs] come with the number of runs they played in. */
@Composable
fun RecordScreen(record: Record, songs: List<Pair<Play, Int>>, onRun: (Long) -> Unit, onCoupons: () -> Unit, onBack: () -> Unit) = Page(gap = 10.dp) {
    val fmt = LocalFmt.current
    val road = record.walked.road
    Title(road.kind.label(), onBack, 30.sp)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // The sleeve is the middle, not the record that looks out of it.
        RecordSleeve(record, 176.dp, Modifier.offset(x = 23.dp))
        KipText(record.title(), 27.sp, 700, maxLines = 2, align = TextAlign.Center, modifier = Modifier.padding(top = 14.dp).semantics { heading() })
        KipText(counted(R.plurals.runs_distance, record.walked.runs.size, fmt.distanceUnit(road.length)), 16.sp, 500, align = TextAlign.Center)
    }
    if (record.runs.isNotEmpty()) Column(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(26.dp)), Arrangement.spacedBy(2.dp)) {
        for (run in record.runs) Row(
            Modifier.fillMaxWidth().heightIn(min = 62.dp).key(null, RoundedCornerShape(4.dp), Kip.Card2) { onRun(run.id) }.padding(start = 18.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                KipText(fmt.day(run.day), 17.sp, 600)
                KipText("${timeText(run.activeSec)}, ${fmt.place(run.place)}", 14.sp, color = Kip.Dim)
            }
            KipText(fmt.distanceUnit(run.distanceM), 17.sp, 700)
            Glyph(KipIcons.Forward, 22.dp)
        }
    }
    if (songs.isNotEmpty()) {
        Heading(stringResource(R.string.played_songs), Modifier.padding(top = 6.dp))
        Card(gap = 12.dp) {
            for ((play, times) in songs) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    KipText(play.title, 16.sp, 600)
                    if (play.artist.isNotEmpty()) KipText(play.artist, 14.sp, color = Kip.Dim)
                }
                if (times > 1) Side(counted(R.plurals.n_runs, times))
            }
        }
    }
    LinkRow(counted(R.plurals.coupons_n, record.walked.coupons.size), if (road.tasks.isEmpty()) "" else stringResource(R.string.tasks_of, road.done, road.tasks.size), onCoupons)
}

/** What the opened records held. */
@Composable
fun CouponsScreen(coupons: List<Coupon>, onUse: (Long, Boolean) -> Unit, onBack: () -> Unit) = Page(gap = 12.dp) {
    val (fresh, used) = coupons.partition { it.usedUtc == null }
    Title(stringResource(R.string.coupons), onBack, 30.sp) { if (fresh.isNotEmpty()) KipText(counted(R.plurals.coupons_new, fresh.size), 16.sp, 600, modifier = Modifier.padding(end = 8.dp)) }
    if (coupons.isEmpty()) return@Page KipText(stringResource(R.string.coupons_empty), 17.sp, maxLines = 5, modifier = Modifier.padding(horizontal = 4.dp))
    for (one in fresh) Ticket(one.sample, false) { onUse(one.id, true) }
    if (used.isNotEmpty()) Heading(stringResource(R.string.coupons_used), Modifier.padding(top = 8.dp))
    for (one in used) Ticket(one.sample, true) { onUse(one.id, false) }
    KipText(stringResource(R.string.coupons_note), 15.sp, maxLines = 6, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
}
