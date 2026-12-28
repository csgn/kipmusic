package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import dev.kipmusic.R
import dev.kipmusic.core.Medal

/** Name, colour, icon and number of a medal. */
class MedalLook(@StringRes val label: Int, val color: Color, val number: String? = null, val icon: ImageVector? = null)

private val Looks = mapOf(
    Medal.Total1000 to MedalLook(R.string.medal_1000km, Color(0xFFFFD23F), "1000"),
    Medal.Total500 to MedalLook(R.string.medal_500km, Color(0xFFFF8A65), "500"),
    Medal.Total100 to MedalLook(R.string.medal_100km, Color(0xFF7DA2FF), "100"),
    Medal.Single10 to MedalLook(R.string.medal_10km, Color(0xFF5CC8A8), "10"),
    Medal.Week4 to MedalLook(R.string.medal_week4, Color(0xFFF58CC0), "4"),
    Medal.Snow to MedalLook(R.string.medal_snow, Color(0xFFDCE9F5), icon = KipIcons.Snow),
    Medal.Night to MedalLook(R.string.medal_night, Color(0xFFA99BFF), icon = KipIcons.Moon),
    Medal.Rain to MedalLook(R.string.medal_rain, Color(0xFF6CC6F0), icon = KipIcons.Rain),
    Medal.FirstRun to MedalLook(R.string.medal_first, Color(0xFFF2C14E), icon = KipIcons.Shoe),
    Medal.SingleHalf to MedalLook(R.string.medal_half, Color(0xFF5CC8A8), "21"),
    Medal.Kcal100k to MedalLook(R.string.medal_100k_kcal, Color(0xFFFF8A65), icon = KipIcons.Flame),
    Medal.Runs200 to MedalLook(R.string.medal_200runs, Color(0xFFF58CC0), "200"),
)

val Medal.look: MedalLook get() = Looks.getValue(this)
