package dev.kipmusic.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

public enum class City(public val zone: String, public val lat: Double, public val lon: Double) {
    Istanbul("Europe/Istanbul", 41.0, 29.0),
    London("Europe/London", 51.5, -0.1),
    Berlin("Europe/Berlin", 52.5, 13.4),
    NewYork("America/New_York", 40.7, -74.0),
    Tokyo("Asia/Tokyo", 35.7, 139.7),
    Sydney("Australia/Sydney", -33.9, 151.2),
}

public enum class Dst { Auto, On, Off }

/** Time and place of the app. [name] is the zone's name when it comes from the location, unused for a chosen city. */
public data class World(val name: String, val zone: ZoneId, val lat: Double, val lon: Double, val hasDst: Boolean) {
    public fun time(at: Instant): LocalDateTime = LocalDateTime.ofInstant(at, zone)
    public fun hour(at: Instant): Double = time(at).toLocalTime().toSecondOfDay() / 3600.0
    public fun sun(at: Instant): Sun = sunOf(time(at).toLocalDate(), zone, lat, lon)

    /** `+3`, `-3:30`. */
    public fun offsetText(at: Instant): String {
        val minutes = zone.rules.getOffset(at).totalSeconds / 60
        val rest = abs(minutes) % 60
        return (if (minutes < 0) "-" else "+") + abs(minutes) / 60 + if (rest == 0) "" else ":%02d".format(Locale.ROOT, rest)
    }
}

public fun worldOf(city: City?, dst: Dst, phoneZone: ZoneId, coords: Pair<Double, Double>?, now: Instant): World {
    val zone = city?.let { ZoneId.of(it.zone) } ?: phoneZone
    val rules = zone.rules
    val year = now.atZone(zone).year
    val jan = rules.getOffset(Instant.parse("$year-01-01T00:00:00Z")).totalSeconds
    val jul = rules.getOffset(Instant.parse("$year-07-01T00:00:00Z")).totalSeconds
    val winter = minOf(jan, jul)
    val fixed = when {
        jan == jul || dst == Dst.Auto -> zone
        dst == Dst.On -> ZoneOffset.ofTotalSeconds(winter + 3600)
        else -> ZoneOffset.ofTotalSeconds(winter)
    }
    return World(
        name = zone.id.substringAfterLast('/').replace('_', ' '),
        zone = fixed,
        lat = city?.lat ?: coords?.first ?: 41.0,
        // Without a location the longitude is taken as the middle of the zone.
        lon = city?.lon ?: coords?.second ?: (winter / 240.0),
        hasDst = jan != jul,
    )
}

/** The next clock change: its day and whether the clock goes forward. */
public fun nextShift(zone: ZoneId, now: Instant): Pair<LocalDate, Boolean>? {
    val next = zone.rules.nextTransition(now) ?: return null
    if (Duration.between(now, next.instant).toDays() > 370) return null
    return next.dateTimeBefore.toLocalDate() to next.isGap
}

public fun clockText(hour: Double, h12: Boolean): String {
    val minutes = (hour * 60).roundToInt().mod(1440)
    val h = minutes / 60
    val m = "%02d".format(Locale.ROOT, minutes % 60)
    return if (h12) "${(h + 11) % 12 + 1}:$m ${if (h < 12) "AM" else "PM"}" else "%02d:%s".format(Locale.ROOT, h, m)
}

/** Total of seven days. [days] is metres per day. */
public data class Week(val start: LocalDate, val runs: List<RunFacts>, val days: List<Double>) {
    val meters: Double get() = days.sum()
    val count: Int get() = runs.size
    val seconds: Long get() = runs.sumOf { it.activeSec }
    val kcal: Int get() = runs.sumOf { it.kcal }

    /** Index of the day with the longest distance. */
    val best: Int? get() = days.indices.maxByOrNull { days[it] }?.takeIf { days[it] > 0 }
}

public fun weekOf(runs: List<RunFacts>, start: LocalDate): Week {
    val days = List(7) { start.plusDays(it.toLong()) }
    val inside = runs.filter { it.day in days }
    return Week(start, inside, days.map { day -> inside.filter { it.day == day }.sumOf { it.meters } })
}
