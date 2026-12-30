package dev.kipmusic.data

// An icon of a phone app is fixed when the app is built, so there is a ready one for every pair of these colours.
// design/source/app_icons.py reads this file and writes them. The names are part of what phones remember: they may not change.

/**
 * The colours of the shoes. [main] is the shoe, [deep] its inside, [shade] its shadow. The [leg] turns from white into its colour.
 * [lace] is the colour of the laces, [stripe] the one on the sock. [name12] is the place of its name in `R.array.colors`.
 */
enum class IconShoe(val main: Int, val deep: Int, val shade: Int, val leg: Int, val lace: Int, val stripe: Int, val name12: Int) {
    Blue(0x6E97FF, 0x22357A, 0x2F4FA8, 0x6E97FF, 0xFFFFFF, 0x6E97FF, 1),
    Teal(0x2FC4B5, 0x0B4B46, 0x0F766E, 0x2FC4B5, 0xFFFFFF, 0x2FC4B5, 3),
    Green(0x5ED06A, 0x155222, 0x1F7E33, 0x5ED06A, 0xFFFFFF, 0x5ED06A, 11),
    Yellow(0xFFCE45, 0x7A5200, 0xBC7A08, 0xFFCE45, 0xFFFFFF, 0xFFCE45, 2),
    Coral(0xFF7A59, 0x7A2417, 0xB03A1E, 0xFF7A59, 0xFFFFFF, 0xFF7A59, 0),
    Red(0xF0443E, 0x6B1210, 0x9E1D1A, 0xF0443E, 0xFFFFFF, 0xF0443E, 8),
    Pink(0xFF6FA5, 0x7A1B45, 0xB52C66, 0xFF6FA5, 0xFFFFFF, 0xFF6FA5, 9),
    Purple(0xA67CFF, 0x3D2286, 0x5B34B8, 0xA67CFF, 0xFFFFFF, 0xA67CFF, 10),
    Navy(0x3A4FB8, 0x0E1540, 0x17216A, 0x9FB0F5, 0xFFFFFF, 0x3A4FB8, 5),
    White(0xF4F6FB, 0x4A5064, 0x8A93AB, 0xC9CFDD, 0x5A6178, 0x8A93AB, 4),
    Grey(0x9AA1B2, 0x343946, 0x565D70, 0xB4BAC8, 0xFFFFFF, 0x9AA1B2, 7),
    Black(0x3A3E4B, 0x0B0C10, 0x14161C, 0xAEB4C4, 0xFFFFFF, 0x3A3E4B, 6),
}

/** The colours behind the note, from the upper left to the lower right corner. */
enum class IconBack(val from: Int, val to: Int, val name12: Int) {
    Black(0x2A2D3A, 0x07080C, 6),
    Blue(0x5B82FF, 0x2B3FC4, 1),
    Teal(0x2FB8AC, 0x0B6B72, 3),
    Green(0x4CC46A, 0x127A48, 11),
    Coral(0xFF9A62, 0xF0503C, 0),
    Red(0xF0505A, 0xA3122E, 8),
    Pink(0xFF86B4, 0xD8337A, 9),
    Purple(0x9B6BFF, 0x5326B5, 10),
}

/** The look of the app icon. */
data class IconLook(val shoe: IconShoe = IconShoe.Blue, val back: IconBack = IconBack.Black) {
    /** The entry of the manifest that carries this icon. The first one has the name every version had, or it would vanish from the home screen of the phone with an update. */
    val door: String get() = if (this == IconLook()) "dev.kipmusic.MainActivity" else "dev.kipmusic.Icon$shoe$back"

    companion object {
        val All = IconShoe.entries.flatMap { shoe -> IconBack.entries.map { IconLook(shoe, it) } }
    }
}
