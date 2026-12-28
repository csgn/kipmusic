package dev.kipmusic.ui.scene

import dev.kipmusic.core.Body
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Dye
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.Look
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Place
import dev.kipmusic.core.Sun
import dev.kipmusic.core.Weather
import dev.kipmusic.core.contrast
import dev.kipmusic.core.textOn
import kotlin.math.roundToInt

// The colour maths comes from palOf and sv1 in the design.

fun mix(a: Int, b: Int, k: Double): Int = channels { shift -> ((a ushr shift) and 255) * (1 - k) + ((b ushr shift) and 255) * k }

private inline fun channels(of: (Int) -> Double): Int {
    var out = 0xFF
    for (shift in intArrayOf(16, 8, 0)) out = (out shl 8) or of(shift).coerceIn(0.0, 255.0).roundToInt()
    return out
}

private fun wet(c: Int, night: Boolean): Int {
    val sheen = mapOf(16 to 20, 8 to 32, 0 to 52)
    return channels { ((c ushr it) and 255) * (if (night) .86 else .78) + sheen.getValue(it) * .2 }
}

private val SNOW = 0xFFF4F8FC.toInt()
private fun dark(rgb: Int) = mix(rgb, 0xFF101020.toInt(), .32)
private const val EMPTY = "empty"
private val Sleeves = listOf(1, 0, 2, 2, 3, 1, 0, 2, 2, 4)
private val Loose = listOf(3, 4, 8, 9)

/** Every value of the scene and the character. Two phases of the day mix between hours. */
fun World.vals(look: Look, theme: KeyTheme, place: Place, weather: Weather, sun: Sun, hour: Double, body: Body = Body()): Vals {
    val (a, b, t) = sun.phase(hour)
    val out = scene(place, weather, a)
    if (t > 0) {
        val next = scene(place, weather, b)
        next.colors.forEach { (k, v) -> out.colors[k] = mix(out.color(k), v, t) }
        next.nums.forEach { (k, v) -> out.nums[k] = (out.num(k) + (v - out.num(k)) * t).toFloat() }
    }
    val light = sun.lightAt(hour)
    out.nums += mapOf(
        "mx" to light.x.toFloat(), "my" to light.y.toFloat(), "sunX" to light.eyeX.toFloat(), "sunY" to light.eyeY.toFloat(),
        "dSun" to if (light.sunUp) 1f else 0f, "dMoon" to if (light.sunUp) 0f else 1f,
        "shA" to light.shadowX.toFloat(), "shB" to light.shadowY.toFloat(), "shC" to -light.shadowX.toFloat(), "shD" to light.frontY.toFloat(),
        "shBx" to -light.shadowX.toFloat() * 20, "shO" to (light.shadow * out.num("oCel")).toFloat(),
    )
    dress(out, look)
    shape(out, body)
    out.colors["acc"] = accentOn(theme.accent)
    out.colors["accIc"] = accentOn(theme.accent)
    out.colors["pBg"] = theme.main or 0xFF000000.toInt()
    out.colors["sBg"] = theme.side or 0xFF000000.toInt()
    out.colors["pFg"] = ink(theme.main)
    out.colors["sFg"] = ink(theme.side)
    return out
}

/** An accent colour that cannot be seen on black turns white. */
fun accentOn(rgb: Int): Int = 0xFF000000.toInt() or if (contrast(rgb and 0xFFFFFF, 0) < 3) 0xFFFFFF else rgb

private fun ink(rgb: Int) = 0xFF000000.toInt() or textOn(rgb and 0xFFFFFF)

private fun World.scene(place: Place, weather: Weather, part: DayPart): Vals {
    val o = Vals()
    val tk = part.name.lowercase()
    val time = times.getValue(tk)
    val w = weathers.getValue(weather.name.lowercase())
    val gray = time.getValue("gray")
    val night = part == DayPart.Night
    val rain = weather == Weather.Rain || weather == Weather.Storm
    val snow = weather == Weather.Snow
    val c = o.colors
    for (k in listOf("sky", "sky2", "hill", "sea1", "sea2", "sea3", "foam", "wet", "sand", "peb", "cel", "trunk", "frond")) {
        c[k] = mix(time.getValue(k), gray, w.gray * if (k == "cel" || k == "foam") .3 else 1.0)
    }
    c["cloud"] = mix(time.getValue("cloud"), gray, if (rain) .75 else .1)
    if (snow) {
        val white = mix(SNOW, gray, if (night) .35 else .05)
        for ((k, cover) in listOf("sand" to .85, "wet" to .45, "hill" to .5, "frond" to .45)) c[k] = mix(c.getValue(k), white, cover)
        c["peb"] = white
    }
    val beach = place == Place.Beach
    val key = if (beach) "forest" else place.key
    val map = places[place.key]
    val road = map?.road == true
    ground(c, key, part, gray, w.gray, snow, rain)
    if (rain) for (k in listOf("sand", "wet")) c[k] = wet(c.getValue(k), night)

    var puddle = mix(mix(time.getValue("sky2"), gray, w.gray * .6), if (night) 0xFF5F7FA8.toInt() else -1, if (night) .3 else .22)
    if (night) puddle = mix(puddle, if (place == Place.City) 0xFFD8A75C.toInt() else 0xFF86A6D2.toInt(), .42)
    c["pud"] = puddle
    c["trk"] = when {
        road -> mix(channels { s -> ((0x5B616E ushr s) and 255) * tints.getValue(tk).multiply[0] }, gray, .25)
        beach -> mix(c.getValue("sand"), 0xFF5A6A80.toInt(), .38)
        else -> mix(c.getValue("g5"), 0xFF5A6A80.toInt(), .42)
    }
    fun on(b: Boolean) = if (b) 1f else 0f
    o.nums += mapOf(
        // Light of lamps and cars: at its source and on the ground.
        "oLit" to when (part) { DayPart.Night -> .9f; DayPart.Dusk -> .6f; else -> 0f },
        "oBeam" to when (part) { DayPart.Night -> .5f; DayPart.Dusk -> .3f; else -> 0f },
        "oPud" to if (rain) .78f else 0f,
        "oTrk" to if (snow) .8f else 0f,
        "dBeach" to on(beach), "dSea" to on(beach || map?.sea == true), "dOth" to on(!beach), "dCar" to on(road),
        "oStar" to (stars2.getValue(tk) * if (weather == Weather.Clear) 1.0 else .15).toFloat(),
        "oCel" to w.sun.toFloat(), "oGl" to (.75 * w.sun).toFloat(), "oCloud" to w.cloud.toFloat(),
        "oRain" to when (weather) { Weather.Rain -> .75f; Weather.Storm -> 1f; else -> 0f },
        "oSnow" to on(snow), "oQuiet" to on(snow || rain),
        "oFog" to if (weather == Weather.Fog) .4f else 0f, "oFog2" to if (weather == Weather.Fog) .3f else 0f,
    )
    for (k in listOf("1", "2", "7", "8", "5", "6", "b")) o.parts["p$k"] = "pl-$key-$k"
    for (k in listOf("5", "6", "7")) o.parts["w$k"] = "wt-${if (road) "road" else "trail"}-$k"
    return o
}

private fun World.ground(c: MutableMap<String, Int>, key: String, part: DayPart, gray: Int, grayness: Double, snow: Boolean, rain: Boolean) {
    val tint = tints.getValue(part.name.lowercase())
    val night = part == DayPart.Night
    val white = mix(SNOW, gray, if (night) .35 else .05)
    for ((k, swatch) in swatches.getValue(key) + common) {
        var x = channels { s -> ((swatch.color ushr s) and 255) * tint.multiply[(16 - s) / 8] }
        x = mix(mix(x, tint.add, tint.amount), gray, grayness)
        if (snow) x = mix(x, white, swatch.snow)
        if (rain && k in wetGrounds.getValue(key)) x = wet(x, night)
        c[k] = x
        c[k + "d"] = mix(x, 0xFF0A0C18.toInt(), .2)
    }
    c["gl"] = mix(0xFFD9ECF7.toInt(), 0xFFFFD98A.toInt(), tint.lit)
    c["gr"] = mix(0xFFC93A36.toInt(), 0xFFFF5145.toInt(), tint.lit)
    if (key == "mount" && night) c["gb"] = 0xFFB9C6E4.toInt()
}

/** The character is as wide and as tall as the runner. The feet stay on the ground, 86 units below the hip. */
private fun shape(o: Vals, body: Body) {
    val k = body.girth.toFloat()
    o.nums += mapOf("wa" to 13 * k, "wb" to 18.5f * k, "wc" to 14.5f * k, "wd" to 10.5f * k, "we" to 9 * k, "wf" to 16.5f * k, "bx" to k)
    o.nums["bh"] = body.tall.toFloat()
    o.nums["bhy"] = (86 * (1 - body.tall)).toFloat()
}

private fun dress(o: Vals, look: Look) {
    val opaque = 0xFF000000.toInt()
    fun color(name: String, dye: Dye, shaded: Boolean = false) {
        val rgb = look[dye] or opaque
        o.colors[name] = rgb
        if (shaded) o.colors[name + "D"] = dark(rgb)
    }
    color("skin", Dye.Skin, true)
    color("top", Dye.Top, true)
    color("bot", Dye.Bottom, true)
    color("shoe", Dye.Shoe, true)
    color("hair", Dye.Hair)
    color("head", Dye.Head, true)
    color("phone", Dye.Phone, true)
    color("sock", Dye.Sock, true)
    color("glove", Dye.Glove, true)
    color("bag", Dye.Bag, true)
    color("glass", Dye.Glass)
    color("jew", Dye.Jewel)
    val t = look[Dye.Top]
    val lightTop = .3 * (t ushr 16 and 255) + .59 * (t ushr 8 and 255) + .11 * (t and 255) > 190
    o.colors["pat"] = if (lightTop) 0xFF23304F.toInt() else -1
    o.colors["capGap"] = o.color(if (look[Pick.Hair] != 0) "hair" else "skin")

    val covered = look[Pick.Head] == 4
    val top = look[Pick.Top]
    val bag = look[Pick.Bag]
    val skirt = look[Pick.Bottom] == 9
    fun part(name: String, value: Any) { o.parts["z_$name"] = value.toString() }
    part("sx", look[Pick.Sex])
    part("bt", look[Pick.Bottom])
    part("sk", look[Pick.Sock])
    part("sh", look[Pick.Shoe])
    part("sl", Sleeves[top])
    part("gv", look[Pick.Glove])
    part("hr", if (covered) 0 else look[Pick.Hair])
    part("be", look[Pick.Beard])
    part("gg", look[Pick.Glass])
    part("hh", look[Pick.Head])
    part("wr", if (look.allows(Pick.Wire)) look[Pick.Wire] else 0)
    part("pn", look[Pick.Phone])
    part("bb", bag)
    part("tp", top)
    part("pt", if (look.allows(Pick.Pattern)) "${look[Pick.Pattern]}${if (top in Loose) "L" else "T"}" else "1T")
    part("ff", if (top in Loose) "L" else "T")
    part("ab", if (bag == 4) "ab" else EMPTY)
    part("fA", if (bag == 4) "fab" else EMPTY)
    part("skt", if (skirt) "skirt" else EMPTY)
    part("fskt", if (skirt) "fskirt" else EMPTY)
    for ((letter, id, bit) in listOf(Triple("W", "watch", 1), Triple("B", "brac", 2), Triple("N", "neckl", 4), Triple("E", "ear", 8))) {
        val on = look[Pick.Jewel] and bit != 0 && !(covered && bit > 2)
        part("j$letter", if (on) id else EMPTY)
        part("f$letter", if (on) "fj$letter" else EMPTY)
    }
}
