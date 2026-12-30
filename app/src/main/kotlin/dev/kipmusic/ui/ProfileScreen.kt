package dev.kipmusic.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Record
import dev.kipmusic.core.bestWeek
import dev.kipmusic.core.longestStreak
import dev.kipmusic.core.medals
import dev.kipmusic.core.records
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Media
import dev.kipmusic.data.Run
import dev.kipmusic.ui.scene.SelfieView
import kotlin.math.roundToInt

/** Longer names do not fit beside the picture. */
internal const val NAME_MAX = 30

/** The runner: who it is, what was reached and the collages made of it. [onNewCollage] is `null` without a run to make one of. */
@Composable
fun ProfileScreen(
    runs: List<Run>, collages: List<Media>, onName: (String) -> Unit, onBody: () -> Unit, onMedals: () -> Unit, onRun: (Long) -> Unit, onCollage: (Long) -> Unit, onNewCollage: (() -> Unit)?,
) = Box(Modifier.fillMaxSize()) {
    val fmt = LocalFmt.current
    val facts = remember(runs) { runs.sortedBy { it.startUtc }.map { it.facts } }
    var naming by rememberSaveable { mutableStateOf(false) }
    Page(gap = 12.dp) {
        Title(stringResource(R.string.profile))
        Who(facts.firstOrNull { it.counts }?.let { stringResource(R.string.first_run_on, fmt.dayYear(it.day)) }, { naming = true }, onBody)
        Totals(facts)

        Heading(stringResource(R.string.records), Modifier.padding(top = 10.dp))
        val best = remember(facts) { records(facts) }
        if (best.isEmpty()) Hint(stringResource(R.string.records_empty)) else {
            val tiles = Record.entries.mapNotNull { record ->
                val run = best[record] ?: return@mapNotNull null
                val value = when (record) {
                    Record.Longest -> fmt.distanceUnit(run.meters)
                    Record.Fastest -> fmt.rateUnit(run.meters, run.activeSec)
                    Record.LongestTime -> timeText(run.activeSec)
                    Record.MostKcal -> "${fmt.whole(run.kcal)} kcal"
                }
                Tile(stringResource(record.label), value, fmt.day(run.day)) { runs.find { it.facts == run }?.let { onRun(it.id) } }
            } + listOfNotNull(
                bestWeek(facts)?.let { Tile(stringResource(R.string.record_week), fmt.distanceUnit(it.meters), fmt.week(it.start)) },
                Tile(stringResource(R.string.record_streak), longestStreak(facts.filter { it.counts }.map { it.day }, fmt.settings.maxRest).toString(), stringResource(R.string.run_days)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (line in tiles.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (tile in line) TileCard(tile, Modifier.weight(1f)) }
            }
        }

        val all = remember(facts) { medals(facts) }
        val earned = all.filter { it.earned }
        Heading("${stringResource(R.string.medals)} ${earned.size} / ${all.size}", Modifier.padding(top = 10.dp)) { TextKey(stringResource(R.string.all), onMedals) }
        val days = remember(facts) { medalDays(facts) }
        for (line in earned.chunked(3)) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
            for (one in line) MedalCell(one, days[one.medal], Modifier.weight(1f))
            repeat(3 - line.size) { Box(Modifier.weight(1f)) }
        }
        all.filter { !it.earned }.maxByOrNull { it.percent }?.let { Hint(stringResource(R.string.next_medal, stringResource(it.medal.look.label), it.percent)) }

        Heading(stringResource(R.string.collages), Modifier.padding(top = 10.dp)) { if (onNewCollage != null) TextKey(stringResource(R.string.new_collage), onNewCollage) }
        if (collages.isEmpty()) Hint(stringResource(R.string.collages_empty)) else Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            for (one in collages) {
                val name = "${stringResource(R.string.collage)}, ${fmt.day(one.day)}"
                Box(Modifier.width(132.dp).aspectRatio(4 / 5f).key(name, RoundedCornerShape(20.dp), Kip.Card2) { onCollage(one.id) }) {
                    MediaImage(one, Modifier.fillMaxSize().photoEdge(RoundedCornerShape(20.dp)))
                }
            }
        }
    }
    Popup(naming) {
        var name by rememberSaveable { mutableStateOf(fmt.settings.name) }
        val save = { naming = false; onName(name.trim()) }
        Sheet(stringResource(R.string.edit_name), { naming = false }) {
            Field(name, { name = it.take(NAME_MAX) }, stringResource(R.string.your_name), Modifier.fillMaxWidth(), stringResource(R.string.your_name), onDone = save)
            BigPill(stringResource(R.string.save), save, Modifier.padding(top = 6.dp))
        }
    }
}

/** The face of the character in a circle. */
@Composable
internal fun Face(modifier: Modifier) = Box(modifier.clip(CircleShape).background(Kip.Card3)) { SelfieView(LocalScene.current, 1.6f, -104f, -128f, 342f, Modifier.fillMaxSize()) }

/** Leads to the profile. */
@Composable
fun FaceKey(onOpen: () -> Unit) = Box(Modifier.tip(Tip.Face).size(44.dp).key(stringResource(R.string.profile), onClick = onOpen)) { Face(Modifier.fillMaxSize()) }

@Composable
private fun Who(since: String?, onName: () -> Unit, onBody: () -> Unit) = Card(Modifier.tip(Tip.Who)) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Face(Modifier.size(92.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KipText(s.name.ifEmpty { stringResource(R.string.your_name) }, 24.sp, 700, if (s.name.isEmpty()) Kip.Dim else androidx.compose.ui.graphics.Color.White, maxLines = 2, modifier = Modifier.weight(1f), fit = true)
                IconKey(KipIcons.Pencil, stringResource(R.string.edit_name), onName, iconSize = 20.dp)
            }
            if (since != null) KipText(since, 14.sp, color = Kip.Dim, maxLines = 3)
        }
    }
    val inches = (s.heightCm / 2.54).roundToInt()
    val tall = if (s.pound) "${inches / 12}′${inches % 12}″" else "${s.heightCm} cm"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).key(null, RoundedCornerShape(18.dp), Kip.Card3, onBody).padding(horizontal = 14.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        KipText("$tall, ${fmt.units.weight(s.weightKg)}, ${stringResource(R.string.age_n, s.age)}", 16.sp, 600, modifier = Modifier.weight(1f), fit = true)
        Glyph(KipIcons.Forward, 20.dp, Kip.Dim)
    }
}

private val Record.label: Int
    get() = when (this) {
        Record.Longest -> R.string.record_longest
        Record.Fastest -> R.string.record_fastest
        Record.LongestTime -> R.string.record_time
        Record.MostKcal -> R.string.record_kcal
    }

private class Tile(val name: String, val value: String, val under: String, val onOpen: (() -> Unit)? = null)

@Composable
private fun TileCard(tile: Tile, modifier: Modifier) = Column(
    modifier.clip(RoundedCornerShape(24.dp)).background(Kip.Card2)
        .then(if (tile.onOpen == null) Modifier else Modifier.clickable(role = Role.Button, onClick = tile.onOpen).semantics(true) {}).padding(horizontal = 16.dp, vertical = 12.dp),
    Arrangement.spacedBy(2.dp),
) {
    KipText(tile.name, 14.sp, 500, Kip.Dim, fit = true)
    KipText(tile.value, 24.sp, 700, fit = true)
    KipText(tile.under, 13.sp, color = Kip.Dim, maxLines = 3)
}
