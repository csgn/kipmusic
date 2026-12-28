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

/** Koşunun günü kendi saat dilimine göredir, telefon sonra nerede olursa olsun. */
public fun dayOf(epochSec: Long, zoneId: String): LocalDate = localOf(epochSec, zoneId).toLocalDate()

public fun weekStart(day: LocalDate, mondayFirst: Boolean): LocalDate =
    day.with(TemporalAdjusters.previousOrSame(if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY))

/** Koşu yapılan gün sayısı. Art arda en fazla [maxRest] dinlenme günü seriyi bozmaz. */
public fun streak(runDays: List<LocalDate>, today: LocalDate, maxRest: Int = 2): Int {
    val last = chains(runDays.filter { it <= today }, maxRest).lastOrNull() ?: return 0
    return if (restBetween(last.last(), today) > maxRest) 0 else last.size
}

public fun longestStreak(runDays: List<LocalDate>, maxRest: Int = 2): Int =
    chains(runDays, maxRest).maxOfOrNull { it.size } ?: 0

/** Süren serinin ilk günü. */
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

    /** [now] anından sonraki ilk hatırlatma. Hedef dolduysa ertesi güne kalır. */
    public fun next(now: LocalDateTime, goalMet: Boolean): LocalDateTime? {
        if (!on || hours().isEmpty()) return null
        val today = now.toLocalDate()
        return hours().map { today.atTime(it, 0) }.firstOrNull { !goalMet && it > now }
            ?: today.plusDays(1).atTime(hours().first(), 0)
    }
}

/** Kayıtlar metre, °C, kg ve ml tutar. Çevrim yalnız burada yapılır. */
public data class Units(
    val distance: DistanceUnit = DistanceUnit.Km,
    val speed: Boolean = false,
    val fahrenheit: Boolean = false,
    val pound: Boolean = false,
    val ounce: Boolean = false,
    val locale: Locale = Locale.forLanguageTag("tr"),
) {
    val distanceName: String get() = if (distance == DistanceUnit.Km) "km" else "mi"

    /** Tempo veya hız biriminin adı. */
    val rateName: String
        get() = if (speed) (if (distance == DistanceUnit.Mile) "mph" else if (locale.language == "tr") "km/sa" else "km/h") else "/$distanceName"

    public fun distance(meters: Double, digits: Int = 2): String =
        String.format(locale, "%.${digits}f", meters / distance.meters)

    public fun rate(meters: Double, seconds: Long): String = when {
        !speed -> paceText(meters, seconds, distance)
        meters < 10 || seconds <= 0 -> "--"
        else -> String.format(locale, "%.1f", meters / distance.meters / (seconds / 3600.0))
    }

    /** Anlık hız, seçime göre tempo veya hız olarak. */
    public fun rateOf(kmh: Double?): String =
        if (kmh == null || kmh < 1) (if (speed) "0" else "--:--") else rate(kmh * 1000, 3600)

    public fun temperature(celsius: Double): String =
        "${(if (fahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()}°"

    public fun weight(kg: Double): String =
        if (pound) "${(kg * 2.20462).roundToInt()} lb" else "${kg.roundToInt()} kg"

    public fun water(ml: Int): String = if (ounce) "${(ml / 29.5735).roundToInt()} fl oz" else "$ml ml"
}

/** Madalya ve özet için koşunun gereken yanı. */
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

public fun newMedals(before: List<RunFacts>, after: List<RunFacts>): List<Medal> {
    val had = medals(before).filter { it.earned }.mapTo(HashSet()) { it.medal }
    return medals(after).filter { it.earned && it.medal !in had }.map { it.medal }
}

private fun floorPercent(have: Double, need: Double) = (have / need * 100 + 1e-9).toInt().coerceIn(0, 100)
