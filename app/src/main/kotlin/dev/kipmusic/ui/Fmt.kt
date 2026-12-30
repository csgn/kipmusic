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

/** Turns records into text in the chosen language and units. */
class Fmt(val res: Resources, val settings: Settings, val now: LocalDateTime) {
    val locale: Locale = res.configuration.locales[0]
    val units: Units = settings.units(locale)
    val today: LocalDate = now.toLocalDate()
    val thisWeek: LocalDate get() = weekStart(today, !settings.sundayFirst)

    private fun pattern(skeleton: String) = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    fun clock(at: LocalDateTime): String = clockText(at.hour + at.minute / 60.0, settings.h12)
    fun clock(hour: Double): String = clockText(hour, settings.h12)

    /** `Monday 28 December`. */
    fun longDay(day: LocalDate): String = pattern("EEEEdMMMM").format(day)

    /** `28 December`. The year is added when it differs. */
    fun day(day: LocalDate): String = pattern(if (day.year == today.year) "dMMMM" else "dMMMMyyyy").format(day)
    fun dayYear(day: LocalDate): String = pattern("dMMMMyyyy").format(day)
    /** The day of a moment, with the year if it is not this one. */
    fun dayAt(utc: Long): String = java.time.Instant.ofEpochSecond(utc).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        .let { if (it.year == today.year) dayOrToday(it) else pattern("dMMMyyyy").format(it) }

    fun dayOrToday(day: LocalDate): String = if (day == today) res.getString(R.string.today) else day(day)
    fun month(month: YearMonth): String = pattern("MMMMyyyy").format(month.atDay(1))
    fun monthName(month: YearMonth): String = pattern("LLLL").format(month.atDay(1))

    fun week(start: LocalDate): String {
        val end = start.plusDays(6)
        val whole = if (start.month == end.month) "${start.dayOfMonth} - ${day(end)}" else "${day(start)} - ${day(end)}"
        // In languages that put the month first a shortened first day would be unclear.
        return if (day(end).first().isDigit()) whole else "${day(start)} - ${day(end)}"
    }

    fun weekday(day: LocalDate): String = res.getStringArray(R.array.weekdays_short)[day.dayOfWeek.value - 1]

    fun whole(n: Number): String = String.format(locale, "%,d", n.toLong())

    /** Distance without a needless zero: `6`, `6.4`. */
    fun distance(meters: Double): String {
        val text = units.distance(meters, 1)
        return if (text.endsWith('0')) text.dropLast(2) else text
    }

    fun distanceUnit(meters: Double): String = "${distance(meters)} ${units.distanceName}"
    val rateName: String get() = if (units.speed && !settings.mile) res.getString(R.string.kmh) else units.rateName
    fun rateUnit(meters: Double, sec: Long): String = "${units.rate(meters, sec)} $rateName"

    fun duration(sec: Long): String {
        val minutes = sec / 60
        return when {
            minutes < 60 -> res.getString(R.string.minutes_n, minutes)
            minutes % 60 == 0L -> res.getString(R.string.hours_n, minutes / 60)
            else -> res.getString(R.string.hours_minutes, minutes / 60, minutes % 60)
        }
    }

    /** Amount of water without the unit: `0.95` or `32`. */
    fun water(ml: Int): String = if (settings.ounce) units.water(ml).substringBefore(' ')
    else String.format(locale, "%.2f", ml / 1000.0).trimEnd('0').trimEnd(',', '.')
    val waterUnit: String get() = if (settings.ounce) "fl oz" else res.getString(R.string.litres)

    fun place(key: String): String = res.getStringArray(R.array.places).getOrElse(dev.kipmusic.core.Place.entries.indexOfFirst { it.key == key }) { key }
    fun weather(weather: Weather): String = res.getStringArray(R.array.weathers)[weather.ordinal]
    fun weather(key: String): String = Weather.entries.find { it.name.equals(key, true) }?.let(::weather) ?: res.getString(R.string.weather_unknown)
}

val LocalFmt = staticCompositionLocalOf<Fmt> { error("No Fmt provided") }
