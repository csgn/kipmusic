package dev.kipmusic.core

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.tan

public enum class DayPart { Dawn, Day, Dusk, Night }

/** Place of the light in the scene and direction of the shadow. [eyeX] and [eyeY] are its place in the eye view. */
public data class Light(
    val x: Double,
    val y: Double,
    val eyeX: Double,
    val eyeY: Double,
    val sunUp: Boolean,
    val shadowX: Double,
    val shadowY: Double,
    /** Shadow falling forward, used in a selfie. */
    val frontY: Double,
    val shadow: Double,
)

/** Sunrise and sunset in local time, decimal hours. */
public data class Sun(val rise: Double, val set: Double) {
    public fun lightAt(hour: Double): Light {
        val up = hour in rise..set
        val p = if (up) (hour - rise) / (set - rise) else ((hour - set + 24) % 24) / (24 - set + rise)
        val high = 4 * p * (1 - p)
        val lean = ((1 - 2 * p) * 1.25 / (high * .9 + .25)).coerceIn(-1.15, 1.15)
        return Light(
            x = 20 + 350 * p,
            y = 176 - 126 * high,
            eyeX = 195 + (p - .5) * 300,
            eyeY = 60 - 42 * high,
            sunUp = up,
            shadowX = -lean,
            shadowY = -(.1 + .16 * high),
            frontY = -(.16 + .2 * high),
            shadow = if (up) .3 * (.45 + .55 * min(1.0, high * 3)) else .17,
        )
    }

    /** Two phases of the day and how far the change between them is. */
    public fun phase(hour: Double): Triple<DayPart, DayPart, Double> {
        val keys = listOf(
            rise - 1 to DayPart.Night, rise + .2 to DayPart.Dawn, rise + .9 to DayPart.Dawn, rise + 2 to DayPart.Day,
            set - 2 to DayPart.Day, set - .7 to DayPart.Dusk, set + .1 to DayPart.Dusk, set + 1.1 to DayPart.Night,
        )
        if (hour <= keys.first().first || hour >= keys.last().first) return Triple(DayPart.Night, DayPart.Night, 0.0)
        val i = keys.indexOfFirst { hour <= it.first }
        val (from, a) = keys[i - 1]
        val (to, b) = keys[i]
        return Triple(a, b, if (a == b || to <= from) 0.0 else (hour - from) / (to - from))
    }

    /** The hour of a phase of the day chosen by hand. */
    public fun hourOf(part: DayPart): Double = when (part) {
        DayPart.Dawn -> rise + .6
        DayPart.Day -> rise + (set - rise) * .34
        DayPart.Dusk -> set - .45
        DayPart.Night -> 23.0
    }
}

/** Path of the sun on that day. On polar days the length of the day is limited. */
public fun sunOf(day: LocalDate, zone: ZoneId, lat: Double, lon: Double): Sun {
    val offsetHours = zone.rules.getOffset(day.atTime(12, 0)).totalSeconds / 3600.0
    val tilt = -23.44 * cos(2 * PI * (day.dayOfYear + 10) / 365) * PI / 180
    val half = acos((-tan(lat * PI / 180) * tan(tilt)).coerceIn(-.98, .98)) * 12 / PI
    val noon = 12 + offsetHours - lon / 15
    return Sun(noon - half, noon + half)
}
