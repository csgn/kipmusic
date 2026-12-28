package dev.kipmusic.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import dev.kipmusic.R

/** `design/degerler.json` içindeki arayüz renkleri. Eşitliği ThemeTest denetler. */
object Kip {
    val Bg = Color(0xFF000000)
    val Card = Color(0xFF121317)
    val Card2 = Color(0xFF1A1C21)
    val Card3 = Color(0xFF24272E)
    val Dim = Color(0xFFC3C7CF)
    val Edge = Color(0xFF6B707C)
    val Accent = Color(0xFF6E97FF)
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
