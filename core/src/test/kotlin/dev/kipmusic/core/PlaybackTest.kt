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
    fun `the next list wraps around`() {
        assertEquals(Favorites, neighborList(All, listOf(All, Favorites), 1))
        assertEquals(All, neighborList(Favorites, listOf(All, Favorites), 1))
        assertEquals(Favorites, neighborList(All, listOf(All, Favorites), -1))
        assertNull(neighborList(All, listOf(All), 1))
        assertNull(neighborList(All, emptyList(), 1))
    }

    @Test
    fun `an emptied list moves to a filled one`() {
        assertEquals(All, neighborList(Favorites, listOf(All), 1))
    }

    @Test
    fun `albums and moods take part in switching`() {
        val lists = listOf(All, ListRef.Album(4), ListRef.Mood(4))
        assertEquals(ListRef.Mood(4), neighborList(ListRef.Album(4), lists, 1))
        assertEquals(ListRef.Mood(4), neighborList(All, lists, -1))
        val text = saved.copy(list = ListRef.Album(12)).encode()
        assertEquals(ListRef.Album(12), PlaybackSnapshot.decode(text)?.list)
        assertNull(ListRef.of("Album:x"))
        assertNull(ListRef.of(null))
    }

    @Test
    fun `repeat cycles through three states`() {
        assertEquals(listOf(Repeat.All, Repeat.One, Repeat.Off), Repeat.entries.map { it.next() })
    }

    @Test
    fun `a deleted song leaves the queue and the current one stays`() {
        assertEquals(
            PlaybackSnapshot(All, listOf(5, 9, 4), 1, 84_000, listOf(1, 2, 0), Repeat.All),
            saved.keepOnly(setOf(5, 9, 4)),
        )
    }

    @Test
    fun `if the current song is deleted the one in its place starts from the beginning`() {
        val kept = assertNotNull(saved.keepOnly(setOf(3, 5, 4)))
        assertEquals(4L, kept.queue[kept.index])
        assertEquals(0, kept.positionMs)
    }

    @Test
    fun `if the last current song is deleted it returns to the first`() {
        val kept = assertNotNull(saved.copy(index = 3).keepOnly(setOf(3, 5, 9)))
        assertEquals(3L, kept.queue[kept.index])
    }

    @Test
    fun `with all deleted there is no queue`() = assertNull(saved.keepOnly(emptySet()))

    @Test
    fun `saved text is read back`() {
        assertEquals(saved, PlaybackSnapshot.decode(saved.encode()))
        val plain = saved.copy(shuffleOrder = null)
        assertEquals(plain, PlaybackSnapshot.decode(plain.encode()))
    }

    @Test
    fun `broken text is ignored`() {
        val text = saved.encode()
        listOf("", "broken;;x", text.substringBeforeLast(';'), text.replace("84000", "x"), "All;3,5;7;0;;Off", "All;3,5;0;0;0,0;Off", "All;;0;0;;Off")
            .forEach { assertNull(PlaybackSnapshot.decode(it), it) }
    }
}
