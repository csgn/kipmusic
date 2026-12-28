package dev.kipmusic.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import dev.kipmusic.R
import dev.kipmusic.core.Medal

/** Madalyanın adı, rengi, simgesi ve üstündeki sayı. */
class MedalLook(@StringRes val label: Int, val color: Color, val number: String? = null, val icon: ImageVector? = null)

private val Looks = mapOf(
    Medal.Total1000 to MedalLook(R.string.ma_1000, Color(0xFFFFD23F), "1000"),
    Medal.Total500 to MedalLook(R.string.ma_500, Color(0xFFFF8A65), "500"),
    Medal.Total100 to MedalLook(R.string.ma_100, Color(0xFF7DA2FF), "100"),
    Medal.Single10 to MedalLook(R.string.ma_10, Color(0xFF5CC8A8), "10"),
    Medal.Week4 to MedalLook(R.string.ma_4, Color(0xFFF58CC0), "4"),
    Medal.Snow to MedalLook(R.string.ma_kar, Color(0xFFDCE9F5), icon = KipIcons.Snow),
    Medal.Night to MedalLook(R.string.ma_gece, Color(0xFFA99BFF), icon = KipIcons.Moon),
    Medal.Rain to MedalLook(R.string.ma_yagmur, Color(0xFF6CC6F0), icon = KipIcons.Rain),
    Medal.FirstRun to MedalLook(R.string.ma_ilk, Color(0xFFF2C14E), icon = KipIcons.Shoe),
    Medal.SingleHalf to MedalLook(R.string.ma_yari, Color(0xFF5CC8A8), "21"),
    Medal.Kcal100k to MedalLook(R.string.ma_100b, Color(0xFFFF8A65), icon = KipIcons.Flame),
    Medal.Runs200 to MedalLook(R.string.ma_200, Color(0xFFF58CC0), "200"),
)

val Medal.look: MedalLook get() = Looks.getValue(this)
