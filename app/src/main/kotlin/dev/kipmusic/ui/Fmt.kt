package dev.kipmusic.ui

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.runtime.staticCompositionLocalOf
import dev.kipmusic.R
import dev.kipmusic.core.Units
import dev.kipmusic.core.Weather
import dev.kipmusic.core.clockText
import dev.kipmusic.core.weekStart
import dev.kipmusic.data.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Kayıtları seçilen dil ve birimle yazıya çevirir. */
class Fmt(val res: Resources, val settings: Settings, val now: LocalDateTime) {
    val locale: Locale = res.configuration.locales[0]
    val units: Units = settings.units(locale)
    val today: LocalDate = now.toLocalDate()
    val thisWeek: LocalDate get() = weekStart(today, !settings.sundayFirst)

    private fun pattern(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    fun clock(at: LocalDateTime): String = clockText(at.hour + at.minute / 60.0, settings.h12)
    fun clock(hour: Double): String = clockText(hour, settings.h12)

    /** `28 Aralık Pazartesi`. */
    fun longDay(day: LocalDate): String = pattern("EEEEdMMMM").format(day)

    /** `28 Aralık`. Başka yılsa yıl da yazılır. */
    fun day(day: LocalDate): String = pattern(if (day.year == today.year) "dMMMM" else "dMMMMyyyy").format(day)
    fun dayYear(day: LocalDate): String = pattern("dMMMMyyyy").format(day)
    fun dayOrToday(day: LocalDate): String = if (day == today) res.getString(R.string.bugun) else day(day)
    fun month(month: YearMonth): String = pattern("MMMMyyyy").format(month.atDay(1))
    fun monthName(month: YearMonth): String = pattern("LLLL").format(month.atDay(1))

    fun week(start: LocalDate): String {
        val end = start.plusDays(6)
        val whole = if (start.month == end.month) "${start.dayOfMonth} - ${day(end)}" else "${day(start)} - ${day(end)}"
        // Ay önce yazılan dillerde kısaltılan ilk gün anlaşılmazdı.
        return if (day(end).first().isDigit()) whole else "${day(start)} - ${day(end)}"
    }

    fun weekday(day: LocalDate): String = res.getStringArray(R.array.gunler_kisa)[day.dayOfWeek.value - 1]

    fun whole(n: Number): String = String.format(locale, "%,d", n.toLong())

    /** Gereksiz sıfırı olmayan mesafe: `6`, `6,4`. */
    fun distance(meters: Double): String {
        val text = units.distance(meters, 1)
        return if (text.endsWith('0')) text.dropLast(2) else text
    }

    fun distanceUnit(meters: Double): String = "${distance(meters)} ${units.distanceName}"
    fun rateUnit(meters: Double, sec: Long): String = "${units.rate(meters, sec)} ${units.rateName}"

    fun duration(sec: Long): String {
        val minutes = sec / 60
        return when {
            minutes < 60 -> res.getString(R.string.dk, minutes)
            minutes % 60 == 0L -> res.getString(R.string.sa, minutes / 60)
            else -> res.getString(R.string.sa_dk, minutes / 60, minutes % 60)
        }
    }

    /** Su miktarı, birimsiz: `0,95` veya `32`. */
    fun water(ml: Int): String = if (settings.ounce) units.water(ml).substringBefore(' ')
    else String.format(locale, "%.2f", ml / 1000.0).trimEnd('0').trimEnd(',', '.')
    val waterUnit: String get() = if (settings.ounce) "fl oz" else res.getString(R.string.litre)

    fun place(key: String): String = res.getStringArray(R.array.yerler).getOrElse(dev.kipmusic.core.Place.entries.indexOfFirst { it.key == key }) { key }
    fun weather(weather: Weather): String = res.getStringArray(R.array.havalar)[weather.ordinal]
    fun weather(key: String): String = Weather.entries.find { it.name.equals(key, true) }?.let(::weather) ?: res.getString(R.string.hava_yok)
}

val LocalFmt = staticCompositionLocalOf<Fmt> { error("Fmt verilmedi") }
