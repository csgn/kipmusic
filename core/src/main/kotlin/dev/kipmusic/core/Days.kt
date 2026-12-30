package dev.kipmusic.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

public fun zoneOrUtc(id: String): ZoneId = runCatching { ZoneId.of(id) }.getOrDefault(ZoneOffset.UTC)

public fun localOf(epochSec: Long, zoneId: String): LocalDateTime =
    LocalDateTime.ofInstant(Instant.ofEpochSecond(epochSec), zoneOrUtc(zoneId))

/** The day of a run follows its own time zone, wherever the phone is later. */
public fun dayOf(epochSec: Long, zoneId: String): LocalDate = localOf(epochSec, zoneId).toLocalDate()

public fun weekStart(day: LocalDate, mondayFirst: Boolean): LocalDate =
    day.with(TemporalAdjusters.previousOrSame(if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY))

/** Number of days with a run. Up to [maxRest] rest days in a row do not break the streak. */
public fun streak(runDays: List<LocalDate>, today: LocalDate, maxRest: Int = 2): Int {
    val last = chains(runDays.filter { it <= today }, maxRest).lastOrNull() ?: return 0
    return if (restBetween(last.last(), today) > maxRest) 0 else last.size
}

public fun longestStreak(runDays: List<LocalDate>, maxRest: Int = 2): Int =
    chains(runDays, maxRest).maxOfOrNull { it.size } ?: 0

/** First day of the current streak. */
public fun streakStart(runDays: List<LocalDate>, today: LocalDate, maxRest: Int = 2): LocalDate? =
    if (streak(runDays, today, maxRest) == 0) null else chains(runDays.filter { it <= today }, maxRest).last().first()

private fun restBetween(a: LocalDate, b: LocalDate) = (ChronoUnit.DAYS.between(a, b) - 1).coerceAtLeast(0)

private fun chains(days: List<LocalDate>, maxRest: Int): List<List<LocalDate>> {
    val out = mutableListOf<MutableList<LocalDate>>()
    for (day in days.distinct().sorted()) {
        val current = out.lastOrNull()
        if (current != null && restBetween(current.last(), day) <= maxRest) current += day else out += mutableListOf(day)
    }
    return out
}

public data class WaterReminder(
    val on: Boolean = false,
    val everyHours: Int = 2,
    val startHour: Int = 9,
    val endHour: Int = 22,
    val afterRun: Boolean = true,
) {
    public fun hours(): List<Int> = (startHour..endHour step everyHours.coerceAtLeast(1)).toList()

    /** The first reminder after [now]. Moves to the next day once the goal is reached. */
    public fun next(now: LocalDateTime, goalMet: Boolean): LocalDateTime? {
        if (!on || hours().isEmpty()) return null
        val today = now.toLocalDate()
        return hours().map { today.atTime(it, 0) }.firstOrNull { !goalMet && it > now }
            ?: today.plusDays(1).atTime(hours().first(), 0)
    }
}

/** Records are kept in metres, °C, kg and ml. They are converted only here. */
public data class Units(
    val distance: DistanceUnit = DistanceUnit.Km,
    val speed: Boolean = false,
    val fahrenheit: Boolean = false,
    val pound: Boolean = false,
    val ounce: Boolean = false,
    val locale: Locale = Locale.ENGLISH,
) {
    val distanceName: String get() = if (distance == DistanceUnit.Km) "km" else "mi"

    /** Name of the unit of pace or speed. */
    val rateName: String
        get() = if (speed) (if (distance == DistanceUnit.Mile) "mph" else "km/h") else "/$distanceName"

    public fun distance(meters: Double, digits: Int = 2): String =
        String.format(locale, "%.${digits}f", meters / distance.meters)

    public fun rate(meters: Double, seconds: Long): String = when {
        !speed -> paceText(meters, seconds, distance)
        meters < 10 || seconds <= 0 -> "--"
        else -> String.format(locale, "%.1f", meters / distance.meters / (seconds / 3600.0))
    }

    /** Current speed, as pace or speed depending on the choice. */
    public fun rateOf(kmh: Double?): String =
        if (kmh == null || kmh < 1) (if (speed) "0" else "--:--") else rate(kmh * 1000, 3600)

    public fun temperature(celsius: Double): String =
        "${(if (fahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()}°"

    public fun weight(kg: Double): String =
        if (pound) "${(kg * 2.20462).roundToInt()} lb" else "${kg.roundToInt()} kg"

    public fun water(ml: Int): String = if (ounce) "${(ml / 29.5735).roundToInt()} fl oz" else "$ml ml"
}

/** What medals and the review need from a run. */
public data class RunFacts(
    val day: LocalDate,
    val hour: Int,
    val meters: Double,
    val activeSec: Long,
    val kcal: Int,
    val weather: String,
) {
    /** A record that ended before any real running is kept, but earns no streak day and no medal. */
    val counts: Boolean get() = meters >= 100 || activeSec >= 300
}

public enum class Medal {
    FirstRun, Total100, Total500, Total1000, Single10, SingleHalf, Week4, Runs200, Kcal100k, Rain, Snow, Night
}

public data class MedalState(val medal: Medal, val percent: Int) {
    val earned: Boolean get() = percent >= 100
}

public fun medals(all: List<RunFacts>): List<MedalState> {
    val runs = all.filter { it.counts }
    val total = runs.sumOf { it.meters }
    val longest = runs.maxOfOrNull { it.meters } ?: 0.0
    val bestWeek = runs.groupingBy { weekStart(it.day, true) }.eachCount().values.maxOrNull() ?: 0
    fun part(have: Double, need: Double) = floorPercent(have, need)
    fun any(test: (RunFacts) -> Boolean) = if (runs.any(test)) 100 else 0
    return Medal.entries.map {
        MedalState(
            it,
            when (it) {
                Medal.FirstRun -> if (runs.isEmpty()) 0 else 100
                Medal.Total100 -> part(total, 100_000.0)
                Medal.Total500 -> part(total, 500_000.0)
                Medal.Total1000 -> part(total, 1_000_000.0)
                Medal.Single10 -> part(longest, 10_000.0)
                Medal.SingleHalf -> part(longest, 21_100.0)
                Medal.Week4 -> part(bestWeek.toDouble(), 4.0)
                Medal.Runs200 -> part(runs.size.toDouble(), 200.0)
                Medal.Kcal100k -> part(runs.sumOf { r -> r.kcal }.toDouble(), 100_000.0)
                Medal.Rain -> any { r -> r.weather == "rain" || r.weather == "storm" }
                Medal.Snow -> any { r -> r.weather == "snow" }
                Medal.Night -> any { r -> r.hour >= 19 }
            },
        )
    }
}

public enum class Record { Longest, Fastest, LongestTime, MostKcal }

/** Over a shorter distance the location is not exact enough for a pace. */
internal const val PACE_M = 1_000.0

/** The run that holds each record, empty before the first run. A record belongs to the first who reached it. */
public fun records(all: List<RunFacts>): Map<Record, RunFacts> {
    val runs = all.filter { it.counts }.sortedBy { it.day }
    return buildMap {
        runs.filter { it.meters > 0 }.maxByOrNull { it.meters }?.let { put(Record.Longest, it) }
        runs.filter { it.meters >= PACE_M && it.activeSec > 0 }.maxByOrNull { it.meters / it.activeSec }?.let { put(Record.Fastest, it) }
        runs.maxByOrNull { it.activeSec }?.let { put(Record.LongestTime, it) }
        runs.filter { it.kcal > 0 }.maxByOrNull { it.kcal }?.let { put(Record.MostKcal, it) }
    }
}

/** The week with the longest distance. */
public fun bestWeek(all: List<RunFacts>): Week? =
    all.filter { it.counts }.groupBy { weekStart(it.day, true) }.toSortedMap().map { (start, runs) -> weekOf(runs, start) }.maxByOrNull { it.meters }?.takeIf { it.meters > 0 }

public fun newMedals(before: List<RunFacts>, after: List<RunFacts>): List<Medal> {
    val had = medals(before).filter { it.earned }.mapTo(HashSet()) { it.medal }
    return medals(after).filter { it.earned && it.medal !in had }.map { it.medal }
}

private fun floorPercent(have: Double, need: Double) = (have / need * 100 + 1e-9).toInt().coerceIn(0, 100)
