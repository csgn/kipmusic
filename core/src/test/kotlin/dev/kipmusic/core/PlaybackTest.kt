package dev.kipmusic.core

import dev.kipmusic.core.ListRef.All
import dev.kipmusic.core.ListRef.Favorites
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PlaybackTest {
    private val saved = PlaybackSnapshot(
        All, listOf(3, 5, 9, 4), index = 2, positionMs = 84_000, shuffleOrder = listOf(2, 0, 3, 1), repeat = Repeat.All,
    )

    @Test
    fun `liste gecisi basa sarar`() {
        assertEquals(Favorites, neighborList(All, listOf(All, Favorites), 1))
        assertEquals(All, neighborList(Favorites, listOf(All, Favorites), 1))
        assertEquals(Favorites, neighborList(All, listOf(All, Favorites), -1))
        assertNull(neighborList(All, listOf(All), 1))
        assertNull(neighborList(All, emptyList(), 1))
    }

    @Test
    fun `bosalan listeden dolu listeye gecilir`() {
        assertEquals(All, neighborList(Favorites, listOf(All), 1))
    }

    @Test
    fun `album ve kip de gecise girer`() {
        val lists = listOf(All, ListRef.Album(4), ListRef.Kip(4))
        assertEquals(ListRef.Kip(4), neighborList(ListRef.Album(4), lists, 1))
        assertEquals(ListRef.Kip(4), neighborList(All, lists, -1))
        val text = saved.copy(list = ListRef.Album(12)).encode()
        assertEquals(ListRef.Album(12), PlaybackSnapshot.decode(text)?.list)
        assertNull(ListRef.of("Album:x"))
        assertNull(ListRef.of(null))
    }

    @Test
    fun `tekrar uc durum arasinda doner`() {
        assertEquals(listOf(Repeat.All, Repeat.One, Repeat.Off), Repeat.entries.map { it.next() })
    }

    @Test
    fun `silinen sarki siradan cikar kalinan korunur`() {
        assertEquals(
            PlaybackSnapshot(All, listOf(5, 9, 4), 1, 84_000, listOf(1, 2, 0), Repeat.All),
            saved.keepOnly(setOf(5, 9, 4)),
        )
    }

    @Test
    fun `kalinan sarki silindiyse yerine gecen bastan baslar`() {
        val kept = assertNotNull(saved.keepOnly(setOf(3, 5, 4)))
        assertEquals(4L, kept.queue[kept.index])
        assertEquals(0, kept.positionMs)
    }

    @Test
    fun `sondaki kalinan sarki silindiyse ilk sarkiya doner`() {
        val kept = assertNotNull(saved.copy(index = 3).keepOnly(setOf(3, 5, 9)))
        assertEquals(3L, kept.queue[kept.index])
    }

    @Test
    fun `hepsi silindiyse sira yok`() = assertNull(saved.keepOnly(emptySet()))

    @Test
    fun `saklanan metin geri okunur`() {
        assertEquals(saved, PlaybackSnapshot.decode(saved.encode()))
        val plain = saved.copy(shuffleOrder = null)
        assertEquals(plain, PlaybackSnapshot.decode(plain.encode()))
    }

    @Test
    fun `bozuk metin yok sayilir`() {
        val text = saved.encode()
        listOf("", "bozuk;;x", text.substringBeforeLast(';'), text.replace("84000", "x"), "All;3,5;7;0;;Off", "All;3,5;0;0;0,0;Off", "All;;0;0;;Off")
            .forEach { assertNull(PlaybackSnapshot.decode(it), it) }
    }
}
