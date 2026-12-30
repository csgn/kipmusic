package dev.kipmusic.core.figure

import dev.kipmusic.core.Dye
import dev.kipmusic.core.Look
import dev.kipmusic.core.Pick
import kotlin.math.pow

/** What the right hand does. */
public enum class Hand { Fist, Greeting }

/** The way the eyes look: at whoever sees the face, or to the side they are seen from. */
public enum class Gaze(internal val part: String) { Ahead("eyes0"), Right("eyes1"), Left("eyes2") }

/** The parts of the model that a look consists of. */
public fun dress(look: Look, hand: Hand, gaze: Gaze): List<String> = buildList {
    val hat = look[Pick.Head]
    val covered = hat == 4
    // These hats close over the top of the hair, a visor and a band do not.
    val closed = hat != 0 && hat != 3 && hat != 6
    val glass = look[Pick.Glass]
    add("head${look[Pick.Sex]}")
    add(gaze.part)
    add("neck")
    if (look[Pick.Sex] == 0 && glass != 1 && glass != 2) add("lash")
    if (look[Pick.Hair] != 0 && !covered) add("hair${look[Pick.Hair]}${if (closed) "u" else ""}")
    if (look[Pick.Beard] != 0) add("beard${look[Pick.Beard]}")
    if (hat != 0) add("hat$hat")
    val phone = look[Pick.Phone]
    if (phone != 2) add(if (phone == 0 && closed) "phone0u" else "phone$phone")
    if (look.allows(Pick.Wire) && look[Pick.Wire] == 1) add("wire$phone")
    if (glass != 0) add("glass$glass")

    val jewel = look[Pick.Jewel]
    if (jewel and 1 != 0) add("watch")
    if (jewel and 2 != 0) add("brac")
    if (jewel and 4 != 0 && !covered) add("neckl")
    if (jewel and 8 != 0 && !covered) add("ring")

    val top = look[Pick.Top]
    add("top$top")
    if (top in Sleeveless) add("trunk")
    addAll(listOf("arm0", "arm1", "fist1", if (hand == Hand.Greeting) "sign0" else "fist0"))
    if (look[Pick.Bag] != 0) add("bag${look[Pick.Bag]}")

    val bottom = look[Pick.Bottom]
    add("bot$bottom")
    // Tights below shorts.
    if (bottom == 5) add("bot0")
    val sock = look[Pick.Sock]
    for (s in 0..1) {
        add("leg$s")
        if (sock != 0) add("sock$sock$s")
        add("shoe${look[Pick.Shoe]}$s")
    }
}

private val Sleeveless = listOf(1, 6, 9)

/** The materials in the order of the numbers in the model file. */
private enum class Paint {
    Skin, SkinDark, Top, Bottom, Shoe, Sole, Rubber, Sock, Hair, Hat, HatDark, Phone, PhoneDark, White, Black, Mouth, Accent, Lace, Teeth, Trim, Glass,
    Bag, BagDark, Tongue, Cheek, HatMark, TopDark, BottomDark, GloveDark, Shine,
}

/** Cloth that a pattern can paint: the bits of the number say which patterns do. */
private const val PATTERNS = 32
private const val PALM = 64
private const val FINGER = 65
private const val CUFF = 66
private const val JEWEL = 67
private const val SHOE_MARK = 68
private const val SOCK_MARK = 69
public const val PAINTS: Int = 80

/** Four numbers for each material: the light it gives back and how it shines. What belongs to the face has 1 more and gets softer shade. */
public fun palette(look: Look): FloatArray {
    val out = FloatArray(PAINTS * 4)
    fun set(i: Int, c: P3, shine: Float = 0f) { out[i * 4] = c.x; out[i * 4 + 1] = c.y; out[i * 4 + 2] = c.z; out[i * 4 + 3] = shine }
    fun set(p: Paint, c: P3, shine: Float = 0f) = set(p.ordinal, c, shine)
    fun of(dye: Dye) = light(look[dye])
    fun P3.by(x: Float, y: Float, z: Float) = P3(this.x * x, this.y * y, this.z * z)

    val skin = of(Dye.Skin)
    val top = of(Dye.Top)
    val hat = of(Dye.Head)
    set(Paint.Skin, skin, 1f)
    set(Paint.SkinDark, skin.by(.51f, .40f, .36f))
    set(Paint.Cheek, skin.by(1.05f, .72f, .75f), 1f)
    set(Paint.Hair, of(Dye.Hair))
    set(Paint.Top, top)
    set(Paint.TopDark, top * .62f)
    set(Paint.Bottom, of(Dye.Bottom))
    set(Paint.BottomDark, of(Dye.Bottom).by(.55f, .55f, .62f))
    set(Paint.Shoe, of(Dye.Shoe) * .94f)
    set(Paint.Sole, light(0xFFFFFF))
    set(Paint.Rubber, light(0x22252E))
    set(Paint.Lace, light(0xE9ECF3))
    set(Paint.Sock, of(Dye.Sock))
    set(Paint.Hat, hat * .94f)
    set(Paint.HatDark, hat.by(.55f, .57f, .63f))
    // The mark has the colour of the top. On a hat of the same colour it is white or dark.
    set(Paint.HatMark, if (far(look[Dye.Head], look[Dye.Top])) top else trim(look[Dye.Head]))
    set(Paint.Phone, of(Dye.Phone), .42f)
    set(Paint.PhoneDark, light(0x262A38), .16f)
    set(Paint.Accent, light(0xFFD23F))
    set(Paint.Glass, of(Dye.Glass), .16f)
    set(Paint.Shine, of(Dye.Glass) * .5f + P3(.35f, .35f, .35f))
    set(Paint.Bag, of(Dye.Bag))
    set(Paint.BagDark, of(Dye.Bag).by(.42f, .40f, .45f))
    set(Paint.White, light(0xFFFFFF), 1f)
    set(Paint.Teeth, light(0xFFFFFF), 1f)
    set(Paint.Black, light(0x17110F), 1f)
    set(Paint.Mouth, light(0x7A2230), 1f)
    set(Paint.Tongue, light(0xF07A78), 1f)

    val trim = trim(look[Dye.Top])
    set(Paint.Trim, trim)
    val bit = if (look.allows(Pick.Pattern)) when (look[Pick.Pattern]) { 0 -> 1; 2 -> 2; 3 -> 4; 4 -> 8; 5 -> 16; else -> 0 } else 0
    for (i in 0 until 32) set(PATTERNS + i, if (i and bit != 0) trim else top)

    val glove = of(Dye.Glove)
    val on = look[Pick.Glove]
    set(PALM, if (on != 0) glove else skin, if (on != 0) 0f else 1f)
    set(CUFF, if (on != 0) glove * .6f else skin, if (on != 0) 0f else 1f)
    set(FINGER, if (on == 1) glove else skin, if (on == 1) 0f else 1f)
    set(JEWEL, of(Dye.Jewel), .42f)
    set(SHOE_MARK, if (far(look[Dye.Shoe], look[Dye.Top])) top else trim(look[Dye.Shoe]))
    set(SOCK_MARK, if (far(look[Dye.Sock], look[Dye.Top])) top else trim(look[Dye.Sock]))
    return out
}

private fun channels(rgb: Int) = listOf(16, 8, 0).map { rgb ushr it and 255 }
private fun far(a: Int, b: Int) = channels(a).zip(channels(b)).sumOf { (x, y) -> kotlin.math.abs(x - y) } > 90

/** White, or dark on something light. */
private fun trim(rgb: Int): P3 = channels(rgb).let { (r, g, b) -> light(if (.3 * r + .59 * g + .11 * b > 190) 0x23304F else 0xFFFFFF) }

private fun light(rgb: Int): P3 = channels(rgb).map { (it / 255f).pow(2.2f) }.let { (r, g, b) -> P3(r, g, b) }
