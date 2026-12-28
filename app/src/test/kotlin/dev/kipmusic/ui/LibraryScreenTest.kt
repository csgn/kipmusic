package dev.kipmusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Album
import dev.kipmusic.data.AlbumSong
import dev.kipmusic.data.Kip
import dev.kipmusic.data.KipTag
import dev.kipmusic.data.Lists
import dev.kipmusic.data.Music
import dev.kipmusic.data.Song
import dev.kipmusic.data.SongTag
import dev.kipmusic.data.Tag
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.shot
import dev.kipmusic.song
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LibraryScreenTest : ScreenTestBase() {
    private val commands = SaidCommands()
    private var lists = Lists()
    private var undoable by mutableStateOf<Long?>(null)
    private val events = mutableListOf<String>()
    private val songs = listOf(
        a, song("b", "Uzun Yol", "Deniz Kolektif", 254, id = 2), song("c", "Son Kilometre", "Ara Sokak", 198, id = 3),
        song("d", "Köprüden Sonra", "Mavi Perde", 231, id = 4), song("e", "Yokuş Yukarı", "Kuzey Hattı", 205, id = 5),
        song("f", "Gece Vardiyası", "Ara Sokak", 243, id = 6), song("g", "Rüzgâr Arkadan", "Mavi Perde", 226, id = 7),
    ) + List(5) { song("x$it", "Kıyı Boyu $it", "Deniz Kolektif", 200, id = 8L + it) }

    private fun show(songs: List<Song>?, playing: Song? = null) = rule.setContent {
        LibraryScreen(
            songs?.let { Music(it, lists) }, undoable, PlayerUi(song = playing, playing = playing != null), commands,
            LibraryActions(
                add = { events += "add" }, openPlayer = { events += "player" }, openList = { events += "open ${it.name}" },
                delete = { events += "delete $it"; undoable = it }, undo = { events += "undo $it"; undoable = null },
                favorite = { id, on -> events += "favorite $id $on" }, setTag = { song, tag, on -> events += "tag $song $tag $on" },
                newTag = { song, name -> events += "newtag $song $name" }, setAlbum = { song, album, on -> events += "album $song $album $on" },
                newAlbum = { name, _, song -> events += "newalbum $name $song" }, newKip = { name, _, tags -> events += "newkip $name $tags" },
            ),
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
        rule.onNodeWithContentDescription("Kapat").performTouchInput { click(topCenter) }
        rule.onNodeWithContentDescription("Seçenekler: Uzun Yol").performClick()
        click("Favoriden çıkar")
        assertEquals(listOf("favorite 1 true", "favorite 2 false"), events)
        assertTrue(commands.said.isEmpty())
    }

    private val full = Lists(
        listOf(Tag(1, "Tempo"), Tag(2, "Uzun koşu")), listOf(SongTag(1, 1), SongTag(3, 1), SongTag(2, 2)),
        listOf(Album(1, "Kıyı yolu", 0xFF7A59), Album(2, "Pazar uzunu", 0x6E97FF)), listOf(AlbumSong(1, 1, 0), AlbumSong(2, 1, 0), AlbumSong(1, 2, 1)),
        listOf(Kip(1, "Interval", 0xFFD23F)), listOf(KipTag(1, 1)),
    )

    @Test
    fun `etiket secilince yalniz o sarkilar kalir`() {
        lists = full
        show(songs)
        click("Tempo")
        rule.onNodeWithText("Son Kilometre").assertIsDisplayed()
        rule.onNodeWithText("Uzun Yol").assertDoesNotExist()
        rule.onNodeWithText("Kuzey Hattı. Tempo").assertIsDisplayed()
    }

    @Test
    fun `bir sarki iki albumde gorunur birinden cikarilir`() {
        lists = full
        show(songs)
        openMenu(a)
        rule.shot("Sarki")
        rule.onNodeWithText("Pazar uzunu").assertIsSelected().performClick()
        assertEquals("album 1 2 false", events.last())
        rule.onAllNodesWithText("Uzun koşu").onLast().assertIsNotSelected().performClick()
        assertEquals("tag 1 2 true", events.last())
    }

    @Test
    fun `yeni etiket tamamla da eklenir`() {
        show(songs)
        openMenu(a)
        rule.onNodeWithContentDescription("Yeni etiket").performTextInput("Yokuş")
        click("Tamam")
        assertEquals(listOf("newtag 1 Yokuş"), events)
    }

    @Test
    fun `albumler ve yeni album`() {
        lists = full
        show(songs)
        click("Albümler")
        rule.shot("Album")
        click("Kıyı yolu")
        assertEquals("open ${ListRef.Album(1).name}", events.last())
        click("Yeni albüm")
        click("Oluştur")
        rule.onNodeWithContentDescription("Adı").performTextInput("Gece")
        click("Oluştur")
        assertEquals("newalbum Gece null", events.last())
        assertEquals(2, events.size)
    }

    @Test
    fun `yeni kip eslesen sarkilari sayar`() {
        lists = full
        show(songs)
        click("Kipler")
        rule.shot("Kip")
        click("Yeni kip")
        rule.onNodeWithContentDescription("Adı").performTextInput("Hızlı")
        rule.onAllNodesWithText("Tempo").onLast().performClick()
        rule.onNodeWithText("2 şarkı eşleşti, 7 dk").assertIsDisplayed()
        rule.shot("YeniKip")
        rule.onNodeWithText("Oluştur").performScrollTo().performClick()
        assertEquals("newkip Hızlı [1]", events.last())
    }
}
