package dev.kipmusic.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kipmusic.R
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.ui.scene.LocalAir
import dev.kipmusic.ui.scene.accentOn

/** Interface colours from the design's value file. ThemeTest checks that they match. */
object Kip {
    val Bg = Color(0xFF000000)
    val Card = Color(0xFF121317)

    /** A card on the screen and what lies on that card. In the classic style they take on the colour of the weather. */
    val Card2: Color @Composable @ReadOnlyComposable get() = LocalAir.current?.card ?: PlainCard2
    val Card3: Color @Composable @ReadOnlyComposable get() = LocalAir.current?.inner ?: PlainCard3
    val PlainCard2 = Color(0xFF1A1C21)
    val PlainCard3 = Color(0xFF24272E)
    val Dim = Color(0xFFC3C7CF)
    val Edge = Color(0xFF6B707C)
    private val DefaultAccent = Color(0xFF6E97FF)
    private var chosen by mutableStateOf(KeyTheme())

    /** Accent colour of the chosen theme, in a form readable on black. */
    val Accent: Color get() = if (chosen.accent == KeyTheme().accent) DefaultAccent else Color(accentOn(chosen.accent))
    /** The accent for texts right on the ground. A coloured sky leaves only white readable. */
    val OnGround: Color @Composable @ReadOnlyComposable get() = if (LocalAir.current == null) Accent else Color.White
    val Main: Color get() = Color(0xFF000000.toInt() or chosen.main)
    val Side: Color get() = Color(0xFF000000.toInt() or chosen.side)

    /** Corners of the large and small keys on the run screen. */
    val BigCorner: Dp get() = listOf(44.dp, 22.dp, 4.dp)[chosen.corner]
    val SmallCorner: Dp get() = listOf(26.dp, 14.dp, 3.dp)[chosen.corner]

    /** Shape of the smaller keys and panels of the run screen. */
    val KeyShape: Shape get() = if (chosen.corner == 0) CircleShape else RoundedCornerShape(SmallCorner)
    val PanelShape: Shape get() = RoundedCornerShape(minOf(BigCorner, 34.dp))

    fun apply(theme: KeyTheme) { chosen = theme }

    val Warm = Color(0xFFFF7A59)
    val Yellow = Color(0xFFF2C14E)

    /** The shuffle and repeat icons when off. */
    val Off: Color @Composable @ReadOnlyComposable get() = Color(if (LocalAir.current == null) 0xFF8E929B else 0xFFB9BFCB)

    /** Error text, a red readable on black. */
    val Error = Color(0xFFFFB3A8)
}

@OptIn(ExperimentalTextApi::class)
val Geist = FontFamily(
    listOf(400, 500, 600, 700).map {
        Font(R.font.geist, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)
