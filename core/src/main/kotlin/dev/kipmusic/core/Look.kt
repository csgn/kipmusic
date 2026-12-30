package dev.kipmusic.core

/** The chosen parts of the character. The order is that of the part numbers in the design. */
public enum class Pick(public val default: Int, public val options: List<Int>) {
    Sex(2, listOf(0, 1, 2)),
    Hair(1, listOf(0, 1, 6, 2, 3, 7, 4, 5)),
    Beard(0, listOf(0, 3, 1, 2)),
    Top(0, listOf(0, 4, 5, 1, 6, 2, 7, 8, 9, 3)),
    Pattern(0, listOf(1, 0, 2, 3, 4, 5)),
    Bottom(0, listOf(0, 3, 4, 5, 6, 7, 1, 2, 8, 9)),
    Shoe(0, listOf(0, 1, 2)),
    Sock(0, listOf(0, 1, 2)),
    Glove(0, listOf(0, 1, 2)),
    Head(1, listOf(0, 1, 5, 6, 8, 7, 2, 3, 9, 4)),
    Phone(0, listOf(2, 0, 1, 3, 4, 5)),
    Wire(0, listOf(0, 1)),
    Glass(0, listOf(0, 1, 2, 3)),
    Bag(0, listOf(0, 1, 2, 3, 4)),

    /** Several pieces of jewellery can be chosen: watch 1, bracelet 2, necklace 4, earrings 8. */
    Jewel(0, (0..15).toList()),
}

/** The chosen colours of the character. */
public enum class Dye(public val default: Int) {
    Skin(0xD79A6C), Hair(0x2A1A14), Top(0xFF7A59), Bottom(0x6E97FF), Shoe(0xFFFFFF), Sock(0xFFFFFF),
    Glove(0x8E95A3), Head(0xFFFFFF), Phone(0x6E97FF), Glass(0x1A1C21), Bag(0x2FA39A), Jewel(0xF2C14E),
}

public class Look private constructor(private val picks: Map<Pick, Int>, private val dyes: Map<Dye, Int>) {
    public constructor() : this(emptyMap(), emptyMap())

    public operator fun get(pick: Pick): Int = picks[pick] ?: pick.default
    public operator fun get(dye: Dye): Int = dyes[dye] ?: dye.default

    public fun with(pick: Pick, value: Int): Look = Look(if (value in pick.options) picks + (pick to value) else picks, dyes)
    public fun with(dye: Dye, rgb: Int): Look = Look(picks, dyes + (dye to (rgb and 0xFFFFFF)))

    /** The character is drawn as the runner. Without a sex it is neutral. */
    public fun of(sex: Sex): Look = with(Pick.Sex, when (sex) { Sex.Female -> 0; Sex.Male -> 1; Sex.Unsaid -> 2 })

    /** A pattern is only for plain tops, a wire only for headphones that can have one. */
    public fun allows(pick: Pick): Boolean = when (pick) {
        Pick.Pattern -> this[Pick.Top] in listOf(0, 1, 2, 4, 5)
        Pick.Wire -> this[Pick.Phone] < 2
        else -> true
    }

    public fun encode(): String =
        (Pick.entries.map { "${it.name}=${this[it]}" } + Dye.entries.map { "c${it.name}=${this[it].toString(16)}" }).joinToString(";")

    override fun equals(other: Any?): Boolean =
        other is Look && Pick.entries.all { this[it] == other[it] } && Dye.entries.all { this[it] == other[it] }

    override fun hashCode(): Int = encode().hashCode()
    override fun toString(): String = encode()

    public companion object {
        public fun decode(text: String?): Look = text.orEmpty().split(';').fold(Look()) { look, part ->
            val key = part.substringBefore('=')
            val value = part.substringAfter('=', "")
            val pick = Pick.entries.find { it.name == key }
            val dye = Dye.entries.find { "c${it.name}" == key }
            when {
                pick != null -> value.toIntOrNull()?.let { look.with(pick, it) } ?: look
                dye != null -> value.toIntOrNull(16)?.let { look.with(dye, it) } ?: look
                else -> look
            }
        }
    }
}

/** Colours and corners of the keys. Corner: 0 round, 1 soft, 2 square. */
public data class KeyTheme(
    val main: Int = 0xFFFFFF,
    val side: Int = 0x1A1C21,
    val accent: Int = 0x6E97FF,
    val corner: Int = 0,
) {
    public fun encode(): String = "$main,$side,$accent,$corner"

    public companion object {
        public val Ready: List<KeyTheme> = listOf(
            KeyTheme(),
            KeyTheme(0x6E97FF, 0xFFFFFF, 0x6E97FF),
            KeyTheme(0xFFD23F, 0x7A1F42, 0xFFD23F),
            KeyTheme(0xFF7A59, 0x1A1C21, 0xFF7A59),
        )

        public fun decode(text: String?): KeyTheme {
            val n = text.orEmpty().split(',').mapNotNull { it.toIntOrNull() }
            if (n.size != 4 || n.take(3).any { it !in 0..0xFFFFFF } || n[3] !in 0..2) return KeyTheme()
            return KeyTheme(n[0], n[1], n[2], n[3])
        }
    }
}

public enum class Place(public val key: String) {
    Beach("beach"), Road("road"), Forest("forest"), Mount("mount"), City("city"), Desert("desert"),
}

public enum class Weather { Clear, Cloud, Rain, Storm, Snow, Fog }

/** The chosen scene. When `null`, weather and day follow the real weather and time. With [auto] the place follows the run, [place] is then the last one. */
public data class Stage(val place: Place = Place.Beach, val weather: Weather? = null, val part: DayPart? = null, val auto: Boolean = false) {
    public fun encode(): String = "${place.name},${weather?.name.orEmpty()},${part?.name.orEmpty()}${if (auto) ",auto" else ""}"

    public companion object {
        public fun decode(text: String?): Stage {
            val n = text.orEmpty().split(',')
            return Stage(
                Place.entries.find { it.name == n[0] } ?: Place.Beach,
                Weather.entries.find { it.name == n.getOrNull(1) },
                DayPart.entries.find { it.name == n.getOrNull(2) },
                n.getOrNull(3) == "auto",
            )
        }
    }
}
