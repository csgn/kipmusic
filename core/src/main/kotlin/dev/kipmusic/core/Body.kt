package dev.kipmusic.core

import kotlin.math.pow
import kotlin.math.roundToInt

/** Only for the calories. The look of the character is chosen apart from it. */
public enum class Sex { Unsaid, Female, Male }

/** The runner's own measures. */
public data class Body(val heightCm: Int = 172, val weightKg: Double = 70.0, val age: Int = 30, val sex: Sex = Sex.Unsaid) {
    /** How wide the character is drawn, 1 is the drawing itself. */
    public val girth: Double
        get() {
            val index = weightKg / (heightCm / 100.0).pow(2)
            val (low, high) = Shape.zipWithNext().firstOrNull { (_, b) -> index <= b.first } ?: return Shape.last().second
            return low.second + (high.second - low.second) * ((index - low.first) / (high.first - low.first)).coerceIn(0.0, 1.0)
        }

    /** How tall the character is drawn. It differs less than in life, so the runner stays in the picture. */
    public val tall: Double get() = (1 + (heightCm - 172) / 172.0 * .6).coerceIn(.86, 1.1)

    /** Calories a resting body uses in a day, by Mifflin and St Jeor. Without a sex the middle of both is taken. */
    public val restKcal: Double
        get() = 10 * weightKg + 6.25 * heightCm - 5 * age + when (sex) { Sex.Male -> 5; Sex.Female -> -161; Sex.Unsaid -> -78 }

    /** Calories of a day with light movement and no run, to the nearest ten. */
    public val dayKcal: Int get() = (restKcal.coerceAtLeast(0.0) * 1.375 / 10).roundToInt() * 10

    private companion object {
        /** Weight for the height against the width of the drawing. */
        val Shape = listOf(15.0 to .78, 18.5 to .88, 22.0 to 1.0, 25.0 to 1.0, 30.0 to 1.2, 40.0 to 1.45)
    }
}
