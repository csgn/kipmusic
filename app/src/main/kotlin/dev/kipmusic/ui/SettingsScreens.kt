package dev.kipmusic.ui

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
import dev.kipmusic.data.Settings
import dev.kipmusic.localeOf
import java.time.Instant
import kotlin.math.roundToInt

private val LanguageNames = mapOf("tr" to "Türkçe", "en" to "English", "de" to "Deutsch", "es" to "Español")

@Composable
fun SettingsScreen(animated: Boolean, world: World, change: ((Settings) -> Settings) -> Unit, onOpen: (Screen) -> Unit) {
    val s = LocalFmt.current.settings
    Page {
        Title(stringResource(R.string.ayarlar))
        LinkRow(stringResource(R.string.birimler), listOf(if (s.mile) "mi" else "km", if (s.fahrenheit) "°F" else "°C", if (s.pound) "lb" else "kg").joinToString(), { onOpen(Screen.Units) })
        LinkRow(stringResource(R.string.saat_konum), "${worldName(world, s)}, ${stringResource(if (s.h12) R.string.saat_12 else R.string.saat_24)}", { onOpen(Screen.Time) })
        val language = LanguageNames[s.language.ifEmpty { localeOf("").language }]
        LinkRow(stringResource(R.string.dil), if (s.language.isEmpty()) "${stringResource(R.string.telefon_dili)}, $language" else language.orEmpty(), { onOpen(Screen.Language) })
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(26.dp)).background(Kip.Card2).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                KipText(stringResource(R.string.animasyonlar), 17.sp, 600)
                KipText(stringResource(if (animated) R.string.acik else R.string.kapali), 14.sp, color = Kip.Dim)
            }
            Toggle(animated, stringResource(R.string.animasyonlar)) { on -> change { it.copy(animation = on) } }
        }
        UnitRow(
            stringResource(R.string.boyut),
            listOf(ScreenSize.Small to stringResource(R.string.kucuk), ScreenSize.Medium to stringResource(R.string.orta), ScreenSize.Large to stringResource(R.string.buyuk)),
            s.size,
        ) { v -> change { it.copy(size = v) } }
        LinkRow(stringResource(R.string.karakter_tema), stringResource(R.string.karakter_tema_s), { onOpen(Screen.Wardrobe) })
        LinkRow(stringResource(R.string.hedefler), stringResource(R.string.hedefler_s), { onOpen(Screen.Goals) })
        LinkRow(stringResource(R.string.kulaklik_tuslari), stringResource(R.string.kulaklik_s), { onOpen(Screen.Headset) })
        LinkRow(stringResource(R.string.yedek), stringResource(R.string.yedek_s), { onOpen(Screen.Backup) })
    }
}

@Composable
private fun worldName(world: World, s: Settings) = s.city?.let { LocalResources.current.getStringArray(R.array.sehirler)[it.ordinal] } ?: world.name

@Composable
private fun <T> UnitRow(name: String, options: List<Pair<T, String>>, chosen: T, onChoose: (T) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 66.dp).clip(RoundedCornerShape(26.dp)).background(Kip.Card2).padding(start = 18.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    KipText(name, 17.sp, 600, maxLines = 2, modifier = Modifier.weight(1f), fit = true)
    Segments(options, chosen, onChoose, fill = false, background = Kip.Card3)
}

@Composable
fun UnitsScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val s = LocalFmt.current.settings
    Page {
        Title(stringResource(R.string.birimler), onBack)
        UnitRow(stringResource(R.string.mesafe), listOf(false to "km", true to "mi"), s.mile) { v -> change { it.copy(mile = v) } }
        UnitRow(stringResource(R.string.kosu_ekraninda), listOf(false to stringResource(R.string.tempo), true to stringResource(R.string.hiz)), s.speed) { v -> change { it.copy(speed = v) } }
        UnitRow(stringResource(R.string.sicaklik), listOf(false to "°C", true to "°F"), s.fahrenheit) { v -> change { it.copy(fahrenheit = v) } }
        UnitRow(stringResource(R.string.agirlik), listOf(false to "kg", true to "lb"), s.pound) { v -> change { it.copy(pound = v) } }
        UnitRow(stringResource(R.string.su), listOf(false to "ml", true to "fl oz"), s.ounce) { v -> change { it.copy(ounce = v) } }
        Hint(stringResource(R.string.birim_not), Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

/** [located] konum izni verildiyse `true`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeScreen(world: World, at: Instant, located: Boolean, onAllow: () -> Unit, change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    Page {
        Title(stringResource(R.string.saat_konum), onBack)
        Column(Modifier.padding(horizontal = 8.dp)) {
            KipText(fmt.clock(fmt.now), 48.sp, 700)
            KipText("${worldName(world, s)}, UTC${world.offsetText(at)}", 15.sp, color = Kip.Dim)
            val sun = world.sun(at)
            KipText("${stringResource(R.string.dogus)} ${fmt.clock(sun.rise)}, ${stringResource(R.string.batis)} ${fmt.clock(sun.set)}", 15.sp, color = Kip.Dim)
        }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    KipText(stringResource(R.string.konuma_gore), 17.sp, 600)
                    KipText(stringResource(R.string.konuma_gore_s), 14.sp, color = Kip.Dim, maxLines = 3)
                }
                Toggle(s.city == null, stringResource(R.string.konuma_gore)) { on -> change { it.copy(city = if (on) null else City.Istanbul) } }
            }
            if (s.city == null && !located) {
                KipText(stringResource(R.string.konum_izin), 14.sp, color = Kip.Dim, maxLines = 4)
                BigPill(stringResource(R.string.izin_ver), onAllow, background = Kip.Card3, height = 50.dp)
            }
        }
        if (s.city != null) Card {
            KipText(stringResource(R.string.sehir), 17.sp, 600)
            val names = LocalResources.current.getStringArray(R.array.sehirler)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                City.entries.forEach { city -> Chip(names[city.ordinal], s.city == city, background = Kip.Card3) { change { it.copy(city = city) } } }
            }
        }
        Card {
            KipText(stringResource(R.string.yaz_saati), 17.sp, 600)
            if (world.hasDst) Segments(
                listOf(Dst.Auto to stringResource(R.string.otomatik), Dst.On to stringResource(R.string.acik), Dst.Off to stringResource(R.string.kapali)),
                s.dst, { v -> change { it.copy(dst = v) } }, background = Kip.Card3,
            )
            val shift = nextShift(world.zone, at)
            KipText(
                when {
                    !world.hasDst -> stringResource(R.string.yaz_yok)
                    s.dst != Dst.Auto -> stringResource(R.string.elle)
                    shift == null -> stringResource(R.string.yaz_yok)
                    else -> stringResource(if (shift.second) R.string.saat_ileri else R.string.saat_geri, fmt.dayYear(shift.first))
                }, 14.sp, color = Kip.Dim, maxLines = 3,
            )
        }
        Card {
            KipText(stringResource(R.string.saat_bicimi), 17.sp, 600)
            Segments(listOf(false to stringResource(R.string.saat_24), true to stringResource(R.string.saat_12)), s.h12, { v -> change { it.copy(h12 = v) } }, background = Kip.Card3)
        }
        Card {
            KipText(stringResource(R.string.hafta_ilk), 17.sp, 600)
            Segments(listOf(false to stringResource(R.string.pazartesi), true to stringResource(R.string.pazar)), s.sundayFirst, { v -> change { it.copy(sundayFirst = v) } }, background = Kip.Card3)
        }
        Hint(stringResource(R.string.hava_kaynak))
    }
}

@Composable
fun LanguageScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val s = LocalFmt.current.settings
    Page {
        Title(stringResource(R.string.dil), onBack)
        val phone = LanguageNames.getValue(localeOf("").language)
        (listOf(Triple("", stringResource(R.string.telefon_dili), phone)) + LanguageNames.map { Triple(it.key, it.value, "") }).forEach { (code, name, text) ->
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

/** Mesafe hedefini seçilen birimde bir adım değiştirir. */
fun stepMeters(meters: Double, by: Int, unit: Double, step: Double, range: ClosedRange<Double>): Double =
    ((meters / unit / step).roundToInt() + by).times(step).coerceIn(range) * unit

@Composable
fun GoalsScreen(change: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    val unit = fmt.units.distance.meters
    Page {
        Title(stringResource(R.string.hedefler), onBack)
        Card(gap = 2.dp) {
            StepRow(stringResource(R.string.gunluk_mesafe), fmt.distance(s.dayMeters), fmt.units.distanceName) { by -> change { it.copy(dayMeters = stepMeters(it.dayMeters, by, unit, .5, 1.0..50.0)) } }
            StepRow(stringResource(R.string.haftalik_mesafe), fmt.distance(s.weekMeters), fmt.units.distanceName) { by -> change { it.copy(weekMeters = stepMeters(it.weekMeters, by, unit, 1.0, 1.0..300.0)) } }
            StepRow(stringResource(R.string.kosu_sayisi), s.weekRuns.toString(), "", s.weekRuns > 1, s.weekRuns < 14) { by -> change { it.copy(weekRuns = it.weekRuns + by) } }
        }
        Card(gap = 2.dp) {
            StepRow(stringResource(R.string.dinlenme_siniri), s.maxRest.toString(), stringResource(R.string.gun_sozu), s.maxRest > 0, s.maxRest < 7) { by -> change { it.copy(maxRest = it.maxRest + by) } }
            KipText(stringResource(R.string.hedef_not), 14.sp, color = Kip.Dim, maxLines = 3)
        }
        Card(gap = 2.dp) {
            val (number, name) = fmt.units.weight(s.weightKg).split(' ')
            val one = if (s.pound) 1 / 2.20462 else 1.0
            StepRow(stringResource(R.string.agirlik), number, name, s.weightKg > 30, s.weightKg < 250) { by -> change { it.copy(weightKg = ((it.weightKg / one).roundToInt() + by) * one) } }
            KipText(stringResource(R.string.kilo_not), 14.sp, color = Kip.Dim, maxLines = 3)
        }
    }
}

enum class BackupState { Idle, Writing, Written, Reading, WriteFailed, Broken }

@Composable
fun BackupScreen(state: BackupState, running: Boolean, onWrite: () -> Unit, onRestore: () -> Unit, onBack: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    val busy = state == BackupState.Writing || state == BackupState.Reading
    Page(gap = 12.dp) {
        Title(stringResource(R.string.yedek), onBack)
        Hint(stringResource(R.string.yedek_aciklama))
        BigPill(stringResource(R.string.yedek_al), { if (!busy) onWrite() })
        BigPill(stringResource(R.string.yedek_yukle), { if (!busy && !running) asking = true }, background = Kip.Card2)
        val text = when (state) {
            BackupState.Idle -> null
            BackupState.Writing -> R.string.yedek_yaziliyor
            BackupState.Written -> R.string.yedek_hazir
            BackupState.Reading -> R.string.yedek_okunuyor
            BackupState.WriteFailed -> R.string.yedek_hata
            BackupState.Broken -> R.string.yedek_bozuk
        }
        val bad = state == BackupState.WriteFailed || state == BackupState.Broken
        if (text != null) KipText(
            stringResource(text), 16.sp, 600, if (bad) Kip.Error else androidx.compose.ui.graphics.Color.White, 4,
            Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (busy) Hint(stringResource(R.string.acik_kalmali))
        if (running) Hint(stringResource(R.string.yedek_kosu))
    }
    if (asking) Sheet(stringResource(R.string.yedek_yukle), { asking = false }) {
        Hint(stringResource(R.string.yedek_soru))
        BigPill(stringResource(R.string.yedek_degistir), { asking = false; onRestore() }, background = Kip.Error)
        BigPill(stringResource(R.string.vazgec), { asking = false }, background = Kip.Card3)
    }
}
