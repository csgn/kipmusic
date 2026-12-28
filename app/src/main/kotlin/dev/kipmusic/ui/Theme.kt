package dev.kipmusic.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import dev.kipmusic.ui.scene.accentOn

/** `design/degerler.json` içindeki arayüz renkleri. Eşitliği ThemeTest denetler. */
object Kip {
    val Bg = Color(0xFF000000)
    val Card = Color(0xFF121317)
    val Card2 = Color(0xFF1A1C21)
    val Card3 = Color(0xFF24272E)
    val Dim = Color(0xFFC3C7CF)
    val Edge = Color(0xFF6B707C)
    private val DefaultAccent = Color(0xFF6E97FF)
    private var chosen by mutableStateOf(KeyTheme())

    /** Seçilen temanın vurgu rengi, siyah üstünde okunur olanı. */
    val Accent: Color get() = if (chosen.accent == KeyTheme().accent) DefaultAccent else Color(accentOn(chosen.accent))
    val Main: Color get() = Color(0xFF000000.toInt() or chosen.main)
    val Side: Color get() = Color(0xFF000000.toInt() or chosen.side)

    /** Koşu ekranındaki büyük ve küçük tuşların köşesi. */
    val BigCorner: Dp get() = listOf(44.dp, 22.dp, 4.dp)[chosen.corner]
    val SmallCorner: Dp get() = listOf(26.dp, 14.dp, 3.dp)[chosen.corner]

    /** Shape of the smaller keys and panels of the run screen. */
    val KeyShape: Shape get() = if (chosen.corner == 0) CircleShape else RoundedCornerShape(SmallCorner)
    val PanelShape: Shape get() = RoundedCornerShape(minOf(BigCorner, 34.dp))

    fun apply(theme: KeyTheme) { chosen = theme }

    val Warm = Color(0xFFFF7A59)
    val Yellow = Color(0xFFF2C14E)

    /** Kapalı duran karıştır ve tekrar simgesi. */
    val Off = Color(0xFF8E929B)

    /** Hata yazısı, siyah üstünde okunur kırmızı. */
    val Error = Color(0xFFFFB3A8)
}

@OptIn(ExperimentalTextApi::class)
val Geist = FontFamily(
    listOf(400, 500, 600, 700).map {
        Font(R.font.geist, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
    },
)
