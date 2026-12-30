package dev.kipmusic.ui

import androidx.compose.ui.graphics.Color
import dev.kipmusic.data.TurnPace
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import dev.kipmusic.core.City
import dev.kipmusic.core.Dst
import dev.kipmusic.core.World
import dev.kipmusic.core.nextShift
import dev.kipmusic.data.ScreenSize
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Backdrop
import dev.kipmusic.data.Features
import dev.kipmusic.data.Settings
import dev.kipmusic.localeOf
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt

/** A language under its own name. */
fun languageName(code: String): String {
    val own = Locale.forLanguageTag(code)
    return own.getDisplayLanguage(own).replaceFirstChar { it.titlecase(own) }
}

private val LanguageNames = Settings.Languages.associateWith(::languageName)

@Composable
fun SettingsScreen(animated: Boolean, world: World, change: ((Settings) -> Settings) -> Unit, onOpen: (Screen) -> Unit, isHome: Boolean = false, onHome: (Boolean) -> Unit = {}, onReset: () -> Unit = {}, onDeleteAll: () -> Unit = {}) {
    val s = LocalFmt.current.settings
    var asking by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Page {
        Title(stringResource(R.string.settings))
        Group(stringResource(R.string.group_run)) {
            LinkRow(stringResource(R.string.goals), stringResource(R.string.goals_sub), { onOpen(Screen.Goals) })
            LinkRow(stringResource(R.string.headset_keys), stringResource(R.string.headset_keys_sub), { onOpen(Screen.Headset) })
        }
        Group(stringResource(R.string.music)) {
            ToggleRow(stringResource(R.string.mobile_stream), stringResource(if (s.mobileData) R.string.mobile_stream_on else R.string.mobile_stream_off), s.mobileData) { on -> change { it.copy(mobileData = on) } }
        }
        Group(stringResource(R.string.group_look)) {
            if (Features.phoneLook) StyleRow(s.style, isHome) { v -> change { it.copy(style = v) } }
            if (s.classic) UnitRow(
                stringResource(R.string.backdrop), listOf(Backdrop.Vivid to stringResource(R.string.vivid), Backdrop.Calm to stringResource(R.string.calm)), s.backdrop,
            ) { v -> change { it.copy(backdrop = v) } }
            LinkRow(stringResource(R.string.character_theme), stringResource(R.string.character_theme_sub), { onOpen(Screen.Wardrobe) })
            UnitRow(
                stringResource(R.string.size),
                listOf(ScreenSize.Small to stringResource(R.string.small), ScreenSize.Medium to stringResource(R.string.medium), ScreenSize.Large to stringResource(R.string.large)),
                s.size,
            ) { v -> change { it.copy(size = v) } }
            if (!s.classic) ToggleRow(stringResource(R.string.first_person), stringResource(if (s.firstPerson) R.string.first_person_on else R.string.first_person_off), s.firstPerson) { on ->
                change { it.copy(firstPerson = on) }
            }
            TipsRow(s, change)
            ToggleRow(stringResource(R.string.animations), stringResource(if (animated) R.string.on else R.string.off), animated) { on -> change { it.copy(animation = on) } }
            // Without animations there is no turn to set.
            if (animated) UnitRow(
                stringResource(R.string.turn_pace),
                listOf(TurnPace.Slow to stringResource(R.string.slow), TurnPace.Normal to stringResource(R.string.normal), TurnPace.Fast to stringResource(R.string.fast)),
                s.turnPace,
            ) { v -> change { it.copy(turnPace = v) } }
        }
        Group(stringResource(R.string.group_region)) {
            val language = LanguageNames[s.language.ifEmpty { localeOf("").language }]
            LinkRow(stringResource(R.string.language), if (s.language.isEmpty()) "${stringResource(R.string.phone_language)}, $language" else language.orEmpty(), { onOpen(Screen.Language) })
            LinkRow(stringResource(R.string.time_place), "${worldName(world, s)}, ${stringResource(if (s.h12) R.string.clock_12 else R.string.clock_24)}", { onOpen(Screen.Time) })
            LinkRow(stringResource(R.string.units), listOf(if (s.mile) "mi" else "km", if (s.fahrenheit) "°F" else "°C", if (s.pound) "lb" else "kg").joinToString(), { onOpen(Screen.Units) })
        }
        // Only the icons can be the home screen of the phone.
        if (!s.classic) Group(stringResource(R.string.group_phone)) {
            ToggleRow(stringResource(R.string.home_mode), stringResource(if (isHome) R.string.home_mode_on else R.string.home_mode_off), isHome, onHome)
        }
        Group(stringResource(R.string.group_data)) {
            LinkRow(stringResource(R.string.update), stringResource(R.string.update_tell_sub), { onOpen(Screen.Update) })
            LinkRow(stringResource(R.string.backup), stringResource(R.string.backup_sub), { onOpen(Screen.Backup) })
            LinkRow(stringResource(R.string.reset_settings), stringResource(R.string.reset_settings_sub), { asking = true })
            LinkRow(stringResource(R.string.delete_all), stringResource(R.string.delete_all_sub), { deleting = true })
        }
    }
    Popup(asking) { ResetSheet({ asking = false }) { asking = false; onReset() } }
    Popup(deleting) { DeleteAllSheet({ deleting = false }, { deleting = false; onOpen(Screen.Backup) }) { deleting = false; onDeleteAll() } }
}

/** While kipmusic [isHome] of the phone the style stays as it is. */
@Composable
private fun StyleRow(style: AppStyle, isHome: Boolean, onChoose: (AppStyle) -> Unit) = Column(
    Modifier.fillMaxWidth().clip(LocalRowShape.current).background(Kip.Card2).padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp),
) {
    KipText(stringResource(R.string.app_style), 17.sp, 600, maxLines = 2)
    val phone = stringResource(R.string.style_phone)
    if (isHome) KipText(phone, 16.sp) else Segments(listOf(AppStyle.Classic to stringResource(R.string.style_classic), AppStyle.Phone to phone), style, onChoose, Modifier.fillMaxWidth(), background = Kip.Card3)
    KipText(
        stringResource(if (isHome) R.string.style_fixed else if (style == AppStyle.Classic) R.string.style_classic_text else R.string.style_phone_text),
        14.sp, color = Kip.Dim, maxLines = 5,
    )
}

/** A reset cannot be taken back, so it says what goes and what stays. */
@Composable
fun ResetSheet(onCancel: () -> Unit, onReset: () -> Unit) = Sheet(stringResource(R.string.ask_reset), onCancel) {
    KipText(stringResource(R.string.reset_text), 17.sp, maxLines = 12)
    BigPill(stringResource(R.string.reset_settings), onReset, Modifier.padding(top = 6.dp))
    BigPill(stringResource(R.string.cancel), onCancel, background = Kip.Card3)
}

/** Nothing stays of what the app holds, so a backup is offered first. */
@Composable
fun DeleteAllSheet(onCancel: () -> Unit, onBackup: () -> Unit, onDelete: () -> Unit) = Sheet(stringResource(R.string.ask_delete_all), onCancel) {
    KipText(stringResource(R.string.delete_all_text), 17.sp, maxLines = 16)
    BigPill(stringResource(R.string.backup_first), onBackup, Modifier.padding(top = 6.dp), background = Color.White)
    BigPill(stringResource(R.string.delete_all), onDelete, background = Kip.Warm)
    BigPill(stringResource(R.string.cancel), onCancel, background = Kip.Card3)
}

@Composable
fun worldName(world: World, s: Settings) = s.city?.let { LocalResources.current.getStringArray(R.array.cities)[it.ordinal] } ?: City.entries.find { it.zone == world.zone.id }?.let { LocalResources.current.getStringArray(R.array.cities)[it.ordinal] } ?: world.name

@Composable
fun ToggleRow(name: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(LocalRowShape.current).background(Kip.Card2).padding(horizontal = 18.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        KipText(name, 17.sp, 600, maxLines = 2)
        KipText(text, 14.sp, color = Kip.Dim, maxLines = 2)
    }
    Toggle(on, name, onChange)
}

@Composable
internal fun <T> UnitRow(name: String, options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit) = if (options.size > 2) Column(
    Modifier.fillMaxWidth().clip(LocalRowShape.current).background(Kip.Card2).padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp),
) {
    // Three choices leave no room for the name beside them.
    KipText(name, 17.sp, 600, maxLines = 2)
    Segments(options, chosen, onChoose, Modifier.fillMaxWidth(), background = Kip.Card3)
} else Row(
    Modifier.fillMaxWidth().heightIn(min = 66.dp).clip(LocalRowShape.current).background(Kip.Card2).padding(start = 18.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    KipText(name, 17.sp, 600, maxLines = 2, modifier = Modifier.weight(1f), fit = true)
    Segments(options, chosen, onChoose, fill = false, background = Kip.Card3)
}

@Composable
fun UnitsScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val s = LocalFmt.current.settings
    Page {
        Title(stringResource(R.string.units), onBack)
        UnitRow(stringResource(R.string.distance), listOf(false to "km", true to "mi"), s.mile) { v -> change { it.copy(mile = v) } }
        UnitRow(stringResource(R.string.on_run_screen), listOf(false to stringResource(R.string.pace), true to stringResource(R.string.speed)), s.speed) { v -> change { it.copy(speed = v) } }
        UnitRow(stringResource(R.string.temperature), listOf(false to "°C", true to "°F"), s.fahrenheit) { v -> change { it.copy(fahrenheit = v) } }
        UnitRow(stringResource(R.string.weight), listOf(false to "kg", true to "lb"), s.pound) { v -> change { it.copy(pound = v) } }
        UnitRow(stringResource(R.string.water), listOf(false to "ml", true to "fl oz"), s.ounce) { v -> change { it.copy(ounce = v) } }
        Hint(stringResource(R.string.units_note), Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

/** [located] is `true` when the location permission is given. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeScreen(world: World, at: Instant, located: Boolean, onAllow: () -> Unit, change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    Page {
        Title(stringResource(R.string.time_place), onBack)
        Column(Modifier.padding(horizontal = 8.dp)) {
            KipText(fmt.clock(fmt.now), 48.sp, 700)
            KipText("${worldName(world, s)}, UTC${world.offsetText(at)}", 15.sp, color = Kip.Dim)
            val sun = world.sun(at)
            KipText("${stringResource(R.string.sunrise)} ${fmt.clock(sun.rise)}, ${stringResource(R.string.sunset)} ${fmt.clock(sun.set)}", 15.sp, color = Kip.Dim)
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    KipText(stringResource(R.string.by_location), 17.sp, 600)
                    KipText(stringResource(R.string.by_location_sub), 14.sp, color = Kip.Dim, maxLines = 3)
                }
                Toggle(s.city == null, stringResource(R.string.by_location)) { on -> change { it.copy(city = if (on) null else City.Istanbul) } }
            }
            if (s.city == null && !located) {
                KipText(stringResource(R.string.location_blocked), 14.sp, color = Kip.Dim, maxLines = 4)
                BigPill(stringResource(R.string.allow), onAllow, background = Kip.Card3, height = 50.dp)
            }
        }
        if (s.city != null) Card {
            KipText(stringResource(R.string.city), 17.sp, 600)
            val names = LocalResources.current.getStringArray(R.array.cities)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                City.entries.forEach { city -> Chip(names[city.ordinal], s.city == city, background = Kip.Card3) { change { it.copy(city = city) } } }
            }
        }
        Card {
            KipText(stringResource(R.string.daylight_saving), 17.sp, 600)
            if (world.hasDst) Segments(
                listOf(Dst.Auto to stringResource(R.string.automatic), Dst.On to stringResource(R.string.on), Dst.Off to stringResource(R.string.off)),
                s.dst, { v -> change { it.copy(dst = v) } }, background = Kip.Card3,
            )
            val shift = nextShift(world.zone, at)
            KipText(
                when {
                    !world.hasDst -> stringResource(R.string.no_clock_change)
                    s.dst != Dst.Auto -> stringResource(R.string.set_by_hand)
                    shift == null -> stringResource(R.string.no_clock_change)
                    else -> stringResource(if (shift.second) R.string.clocks_forward else R.string.clocks_back, fmt.dayYear(shift.first))
                }, 14.sp, color = Kip.Dim, maxLines = 3,
            )
        }
        Card {
            KipText(stringResource(R.string.clock_format), 17.sp, 600)
            Segments(listOf(false to stringResource(R.string.clock_24), true to stringResource(R.string.clock_12)), s.h12, { v -> change { it.copy(h12 = v) } }, background = Kip.Card3)
        }
        Card {
            KipText(stringResource(R.string.first_weekday), 17.sp, 600)
            Segments(listOf(false to stringResource(R.string.monday), true to stringResource(R.string.sunday)), s.sundayFirst, { v -> change { it.copy(sundayFirst = v) } }, background = Kip.Card3)
        }
        Hint(stringResource(R.string.weather_source))
    }
}

@Composable
fun LanguageScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val s = LocalFmt.current.settings
    Page {
        Title(stringResource(R.string.language), onBack)
        val phone = LanguageNames.getValue(localeOf("").language)
        (listOf(Triple("", stringResource(R.string.phone_language), phone)) + LanguageNames.map { Triple(it.key, it.value, "") }).forEach { (code, name, text) ->
            val on = s.language == code
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(26.dp)).background(Kip.Card2)
                    .clickable(role = Role.RadioButton) { change { it.copy(language = code) } }.semantics(true) { selected = on }.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    KipText(name, 17.sp, 600)
                    if (text.isNotEmpty()) KipText(text, 14.sp, color = Kip.Dim)
                }
                Box(Modifier.size(26.dp).border(2.dp, if (on) Kip.Accent else Kip.Edge, CircleShape), Alignment.Center) {
                    if (on) Box(Modifier.size(14.dp).clip(CircleShape).background(Kip.Accent))
                }
            }
        }
    }
}

/** Changes the distance goal by one step in the chosen unit. */
fun stepMeters(meters: Double, by: Int, unit: Double, step: Double, range: ClosedRange<Double>): Double =
    ((meters / unit / step).roundToInt() + by).times(step).coerceIn(range) * unit

@Composable
fun GoalsScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    val unit = fmt.units.distance.meters
    Page {
        Title(stringResource(R.string.goals), onBack)
        Card(gap = 2.dp) {
            StepRow(stringResource(R.string.daily_distance), fmt.distance(s.dayMeters), fmt.units.distanceName) { by -> change { it.copy(dayMeters = stepMeters(it.dayMeters, by, unit, .5, 1.0..50.0)) } }
            StepRow(stringResource(R.string.weekly_distance), fmt.distance(s.weekMeters), fmt.units.distanceName) { by -> change { it.copy(weekMeters = stepMeters(it.weekMeters, by, unit, 1.0, 1.0..300.0)) } }
            StepRow(stringResource(R.string.run_count), s.weekRuns.toString(), "", s.weekRuns > 1, s.weekRuns < 14) { by -> change { it.copy(weekRuns = it.weekRuns + by) } }
        }
        Card(gap = 2.dp) {
            StepRow(stringResource(R.string.rest_limit), s.maxRest.toString(), stringResource(R.string.days_word), s.maxRest > 0, s.maxRest < 7) { by -> change { it.copy(maxRest = it.maxRest + by) } }
            KipText(stringResource(R.string.rest_note), 14.sp, color = Kip.Dim, maxLines = 3)
        }
    }
}

enum class BackupState { Idle, Writing, Written, Reading, WriteFailed, Broken }

@Composable
fun BackupScreen(state: BackupState, running: Boolean, onWrite: () -> Unit, onRestore: () -> Unit, onBack: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    val busy = state == BackupState.Writing || state == BackupState.Reading
    Page(gap = 12.dp) {
        Title(stringResource(R.string.backup), onBack)
        Hint(stringResource(R.string.backup_intro))
        BigPill(stringResource(R.string.create_backup), { if (!busy) onWrite() })
        BigPill(stringResource(R.string.restore_backup), { if (!busy && !running) asking = true }, background = Kip.Card2)
        val text = when (state) {
            BackupState.Idle -> null
            BackupState.Writing -> R.string.writing_backup
            BackupState.Written -> R.string.backup_ready
            BackupState.Reading -> R.string.reading_backup
            BackupState.WriteFailed -> R.string.backup_failed
            BackupState.Broken -> R.string.backup_broken
        }
        val bad = state == BackupState.WriteFailed || state == BackupState.Broken
        if (text != null) KipText(
            stringResource(text), 16.sp, 600, if (bad) Kip.Error else androidx.compose.ui.graphics.Color.White, 4,
            Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (busy) Hint(stringResource(R.string.keep_app_open))
        if (running) Hint(stringResource(R.string.not_during_run))
    }
    Popup(asking) { Sheet(stringResource(R.string.restore_backup), { asking = false }) {
        Hint(stringResource(R.string.restore_question))
        BigPill(stringResource(R.string.replace_restore), { asking = false; onRestore() }, background = Kip.Error)
        BigPill(stringResource(R.string.cancel), { asking = false }, background = Kip.Card3)
    } }
}
