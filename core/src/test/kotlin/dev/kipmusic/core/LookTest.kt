package dev.kipmusic.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LookTest {
    @Test
    fun `gorunum yaziya cevrilip geri okunur`() {
        val look = Look().with(Pick.Top, 8).with(Dye.Top, 0x2FA39A).with(Pick.Jewel, 5)
        val back = Look.decode(look.encode())
        assertEquals(look, back)
        assertEquals(8, back[Pick.Top])
        assertEquals(0x2FA39A, back[Dye.Top])
    }

    @Test
    fun `bozuk veya taninmayan deger varsayilana doner`() {
        assertEquals(Look(), Look.decode(null))
        assertEquals(Look(), Look.decode("Top=99;Hat=3;;x"))
        assertEquals(3, Look.decode("Top=99;Bottom=3")[Pick.Bottom])
    }

    @Test
    fun `desen ve baglanti yalniz uygun parcada secilir`() {
        assertTrue(Look().allows(Pick.Pattern))
        assertFalse(Look().with(Pick.Top, 8).allows(Pick.Pattern))
        assertTrue(Look().allows(Pick.Wire))
        assertFalse(Look().with(Pick.Phone, 5).allows(Pick.Wire))
    }

    @Test
    fun `tema ve sahne geri okunur`() {
        val theme = KeyTheme(0xFFD23F, 0x7A1F42, 0xFFD23F, 2)
        assertEquals(theme, KeyTheme.decode(theme.encode()))
        assertEquals(KeyTheme(), KeyTheme.decode("abc"))
        val stage = Stage(Place.City, Weather.Snow, DayPart.Dusk)
        assertEquals(stage, Stage.decode(stage.encode()))
        assertEquals(Stage(), Stage.decode("Mars,,"))
        assertEquals(Stage(Place.Forest), Stage.decode(Stage(Place.Forest).encode()))
    }
}
