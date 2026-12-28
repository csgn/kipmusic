package dev.kipmusic.ui

import dev.kipmusic.device.DAY_REPORT_HOUR
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.Body
import dev.kipmusic.core.Sex
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Run
import dev.kipmusic.data.Settings
import dev.kipmusic.ui.scene.SideView
import java.time.LocalDate
import kotlin.math.roundToInt

/** What was run on [day], the calories used and needed, and the water. [runs] and [waterMl] are those of the day. */
@Composable
fun DayScreen(day: LocalDate, runs: List<Run>, waterMl: Int, remind: Boolean, onRemind: (Boolean) -> Unit, onBody: () -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    val meters = runs.sumOf { it.distanceM }
    val burned = runs.sumOf { it.kcal }
    Page {
        Title(stringResource(R.string.day_report), onBack)
        Hint(fmt.longDay(day))
        Card {
            Lead(KipIcons.Flame, stringResource(R.string.calories_needed))
            KipText("${fmt.whole(s.body.dayKcal + burned)} kcal", 40.sp, 700)
            Sum(stringResource(R.string.body_and_day), s.body.dayKcal)
            Sum(stringResource(R.string.burned_running), burned)
            KipText(stringResource(R.string.calories_note), 14.sp, color = Kip.Dim, maxLines = 4)
            Pill(stringResource(R.string.body), onBody, background = Kip.Card3, size = 16.sp)
        }
        Card {
            Lead(KipIcons.Distance, stringResource(R.string.run))
            if (runs.isEmpty()) KipText(stringResource(R.string.no_runs), 17.sp, 600)
            else {
                KipText("${fmt.distance(meters)} / ${fmt.distanceUnit(s.dayMeters)}", 24.sp, 700)
                Bar((meters / s.dayMeters).toFloat(), height = 10.dp, back = Kip.Card3)
                KipText("${stringResource(R.string.time)} ${timeText(runs.sumOf { it.activeSec })}", 15.sp, color = Kip.Dim)
            }
        }
        Card {
            Lead(KipIcons.Glass, stringResource(R.string.water))
            KipText("${fmt.units.water(waterMl)} / ${fmt.units.water(s.waterGoal)}", 24.sp, 700)
            Bar(waterMl.toFloat() / s.waterGoal, height = 10.dp, back = Kip.Card3)
        }
        val evening = fmt.clock(day.atTime(DAY_REPORT_HOUR, 0))
        ToggleRow(stringResource(R.string.evening_note), if (remind) stringResource(R.string.every_day_at, evening) else stringResource(R.string.off), remind, onRemind)
    }
}

@Composable
private fun Lead(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Glyph(icon, 22.dp, Kip.Accent)
    KipText(text, 16.sp, 600)
}

@Composable
private fun Sum(text: String, kcal: Int) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
    KipText(text, 16.sp, modifier = Modifier.weight(1f))
    KipText("${LocalFmt.current.whole(kcal)} kcal", 16.sp, 600)
}

/** The runner's measures. The character changes with them at once. */
@Composable
fun BodyScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    Page {
        Title(stringResource(R.string.body), onBack, 28.sp)
        Box(Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(26.dp)).background(Kip.Card2)) {
            SideView(LocalScene.current, -72f, Modifier.fillMaxWidth().height(230.dp))
        }
        Card(gap = 2.dp) {
            BodySteps(s.body, s.pound) { body -> change { it.copy(heightCm = body.heightCm, weightKg = body.weightKg) } }
            StepRow(stringResource(R.string.age), s.age.toString(), "", s.age > 10, s.age < 100) { by -> change { it.copy(age = (it.age + by).coerceIn(10, 100)) } }
            KipText(stringResource(R.string.sex_for_kcal), 16.sp, 600, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
            Segments(
                listOf(Sex.Female to stringResource(R.string.female), Sex.Male to stringResource(R.string.male), Sex.Unsaid to stringResource(R.string.unsaid)),
                s.sex, { v -> change { it.copy(sex = v) } }, background = Kip.Card3,
            )
        }
        Card {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                KipText(stringResource(R.string.kcal_without_run), 16.sp, 600, maxLines = 2, modifier = Modifier.weight(1f))
                KipText("${fmt.whole(s.body.dayKcal)} kcal", 20.sp, 700)
            }
            KipText(stringResource(R.string.calories_note), 14.sp, color = Kip.Dim, maxLines = 4)
        }
    }
}

/** Height and weight in the units of the runner. */
@Composable
fun BodySteps(body: Body, pound: Boolean, onChange: (Body) -> Unit) {
    val fmt = LocalFmt.current
    val inches = (body.heightCm / 2.54).roundToInt()
    StepRow(
        stringResource(R.string.height), if (pound) "${inches / 12}′${inches % 12}″" else body.heightCm.toString(), if (pound) "" else "cm", body.heightCm > 120, body.heightCm < 220,
    ) { by -> onChange(body.copy(heightCm = (if (pound) ((inches + by) * 2.54).roundToInt() else body.heightCm + by).coerceIn(120, 220))) }
    val (number, unit) = fmt.units.weight(body.weightKg).split(' ')
    val one = if (pound) 1 / 2.20462 else 1.0
    StepRow(stringResource(R.string.weight), number, unit, body.weightKg > 30, body.weightKg < 250) { by ->
        onChange(body.copy(weightKg = (((body.weightKg / one).roundToInt() + by) * one).coerceIn(30.0, 250.0)))
    }
}

/** In the evening Home offers the report of the day once. [kcal] is what the day needs. */
@Composable
fun DayBanner(kcal: Int, onOpen: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 60.dp).key(null, RoundedCornerShape(26.dp), Kip.Card2, onOpen).padding(horizontal = 16.dp, vertical = 8.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Glyph(KipIcons.Flame, 26.dp, Kip.Accent)
    Column(Modifier.weight(1f)) {
        KipText(stringResource(R.string.day_report_ready), 17.sp, 700)
        KipText(stringResource(R.string.needs_kcal, LocalFmt.current.whole(kcal)), 14.sp, color = Kip.Dim)
    }
    Glyph(KipIcons.Forward, 22.dp, Kip.Dim)
}
