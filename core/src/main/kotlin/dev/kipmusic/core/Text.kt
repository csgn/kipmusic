package dev.kipmusic.core

import kotlin.math.pow

/** Writes a time as `0:59`, `29:18` or `1:01:01`. */
public fun timeText(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    val hours = s / 3600
    val minutes = s % 3600 / 60
    val rest = (s % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$rest" else "$minutes:$rest"
}

/** WCAG contrast ratio between two `0xRRGGBB` colours, 1-21. */
public fun contrast(a: Int, b: Int): Double {
    val (dark, light) = listOf(luminance(a), luminance(b)).sorted()
    return (light + 0.05) / (dark + 0.05)
}

/** The text colour that reads better on the background: black or white. */
public fun textOn(background: Int): Int =
    if (contrast(background, 0x000000) >= contrast(background, 0xFFFFFF)) 0x000000 else 0xFFFFFF

private fun luminance(color: Int): Double {
    fun channel(shift: Int): Double {
        val v = (color shr shift and 0xFF) / 255.0
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}
