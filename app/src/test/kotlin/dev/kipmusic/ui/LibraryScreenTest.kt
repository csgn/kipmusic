package dev.kipmusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.kipmusic.data.Song
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.shot
import dev.kipmusic.song
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryScreenTest : ScreenTestBase() {
    private val commands = SaidCommands()
    private var undoable by mutableStateOf<Long?>(null)
    private val events = mutableListOf<String>()
    private val songs = listOf(
        a, song("b", "Uzun Yol", "Deniz Kolektif", 254, id = 2), song("c", "Son Kilometre", "Ara Sokak", 198, id = 3),
        song("d", "Köprüden Sonra", "Mavi Perde", 231, id = 4), song("e", "Yokuş Yukarı", "Kuzey Hattı", 205, id = 5),
        song("f", "Gece Vardiyası", "Ara Sokak", 243, id = 6), song("g", "Rüzgâr Arkadan", "Mavi Perde", 226, id = 7),
    ) + List(5) { song("x$it", "Kıyı Boyu $it", "Deniz Kolektif", 200, id = 8L + it) }

    private fun show(songs: List<Song>?, playing: Song? = null) = rule.setContent {
        LibraryScreen(
            songs, undoable, PlayerUi(song = playing, playing = playing != null), commands,
            onAdd = { events += "add" }, onOpenPlayer = { events += "player" },
            onDelete = { events += "delete $it"; undoable = it }, onUndo = { events += "undo $it"; undoable = null },
            onFavorite = { id, on -> events += "favorite $id $on" },
        )
    }

    private fun openMenu(song: Song) = rule.onNodeWithContentDescription("Seçenekler: ${song.title}").performClick()

    @Test
    fun `sarki satiri ve alt calar gorunur`() {
        show(songs, playing = a)
        rule.onNodeWithText("12 şarkı, hepsi telefonda").assertIsDisplayed()
        rule.shot("Kutuphane")
        rule.onNodeWithContentDescription("Çaları aç: Sabah Ayazı").performClick()
        rule.onNodeWithContentDescription("Müziği duraklat").performClick()
        click("Uzun Yol")
        click("Müzik ekle")
        assertEquals(listOf("player", "add"), events)
        assertEquals(listOf("toggle", "play All 2"), commands.said)
    }

    @Test
    fun `kutuphane bosken yol gosterir`() {
        show(emptyList())
        rule.onNodeWithText("Henüz müzik yok.", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Müziği çal").assertDoesNotExist()
    }

    @Test
    fun `yuklenirken bos yazisi yanip sonmez`() {
        show(null)
        rule.onNodeWithText("Henüz müzik yok.", substring = true).assertDoesNotExist()
    }

    @Test
    fun `uzun ad tek satir sure yerinde`() {
        show(listOf(song("u", "Ç".repeat(120), "", id = 1)))
        rule.onNodeWithText("3:37").assertIsDisplayed()
        rule.shot("KutuphaneUzun")
    }

    @Test
    fun `silinen sarki geri alinir`() {
        show(songs)
        openMenu(a)
        rule.shot("KutuphaneSecenek")
        click("Şarkıyı sil")
        assertEquals(listOf("delete 1"), events)
        rule.onNodeWithText("Şarkı silindi").assertIsDisplayed()
        click("Geri al")
        assertEquals("undo 1", events.last())
        rule.onNodeWithText("Şarkı silindi").assertDoesNotExist()
    }

    @Test
    fun `secenekten favorilenir`() {
        show(listOf(a, a.copy(id = 2, title = "Uzun Yol", favorite = true)))
        openMenu(a)
        click("Favorile")
        rule.onNodeWithContentDescription("Seçenekler: Uzun Yol").performClick()
        click("Favoriden çıkar")
        assertEquals(listOf("favorite 1 true", "favorite 2 false"), events)
        assertTrue(commands.said.isEmpty())
    }
}
