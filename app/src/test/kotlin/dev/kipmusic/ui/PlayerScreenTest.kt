package dev.kipmusic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Repeat
import dev.kipmusic.data.Song
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.shot
import org.junit.Test
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerScreenTest : ScreenTestBase() {
    private val commands = SaidCommands()
    private val events = mutableListOf<String>()
    private var empty = false
    private var ui by mutableStateOf(PlayerUi())

    private fun ui(song: Song) = PlayerUi(song, ListRef.All, true, 84_000, song.durationSec * 1000)

    private fun show(first: PlayerUi = ui(a)) {
        ui = first
        design { PlayerScreen(ui, "Tüm şarkılar", commands, { events += "library" }, { events += "headset" }, empty) { events += "add" } }
    }

    private fun key(label: String) = rule.onNodeWithContentDescription(label)

    @Test
    fun `calar dizayndaki gibi`() {
        show()
        rule.onNodeWithText("1:24").assertIsDisplayed()
        rule.onNodeWithText("3:37").assertIsDisplayed()
        rule.shot("Calar")
    }

    @Test
    fun `cok uzun ad tuslari kaydirmaz`() {
        show()
        val before = key("Müziği duraklat").getUnclippedBoundsInRoot().top
        ui = ui(a.copy(title = "Köprüden Sonra ".repeat(20), artist = ""))
        rule.waitForIdle()
        assertEquals(before, key("Müziği duraklat").getUnclippedBoundsInRoot().top)
        rule.shot("CalarUzun")
    }

    @Test
    fun `bir saati gecen kayit okunur`() {
        show(ui(a.copy(durationSec = 3661)))
        rule.onNodeWithText("1:01:01").assertIsDisplayed()
    }

    @Test
    fun `surukleme birakinca bir kez gider`() {
        show()
        key("Şarkı konumu").performTouchInput { swipeRight() }
        assertEquals(1, commands.said.size)
        assertTrue(commands.said.single().removePrefix("seek ").toLong() > 200_000)
    }

    @Test
    fun `konum ekran okuyucuyla da degisir`() {
        show()
        key("Şarkı konumu").performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        assertEquals(listOf("seek 108500"), commands.said)
    }

    @Test
    fun `tekrar uc durumu soyler`() {
        show()
        for ((now, name, next) in listOf(
            Triple(Repeat.Off, "Kapalı", Repeat.All), Triple(Repeat.All, "Liste", Repeat.One), Triple(Repeat.One, "Şarkı", Repeat.Off),
        )) {
            ui = ui.copy(repeat = now)
            key("Tekrarla").assert(hasStateDescription(name)).performClick()
            assertEquals("repeat $next", commands.said.last())
        }
        ui = ui.copy(shuffle = true, repeat = Repeat.One)
        rule.shot("CalarTekrar")
    }

    @Test
    fun `tuslar komutunu yollar`() {
        show()
        listOf("Müziği duraklat", "Sonraki şarkı", "Önceki şarkı", "Karıştır", "Favorile").forEach { key(it).performClick() }
        assertEquals(listOf("toggle", "next", "previous", "shuffle true", "favorite"), commands.said)
        key("Kütüphaneyi aç, çalan liste: Tüm şarkılar").performClick()
        click("Kulaklık tuşları")
        assertEquals(listOf("library", "headset"), events)
    }

    @Test
    fun `calan sarki yokken cikis acik`() {
        show(PlayerUi())
        key("Kütüphaneyi aç, çalan liste: Tüm şarkılar").performClick()
        assertEquals(listOf("library"), events)
    }

    @Test
    fun `hic muzik yokken tek yol muzik eklemektir`() {
        empty = true
        show(PlayerUi())
        rule.shot("CalarBos")
        key("Müziği çal").assertDoesNotExist()
        click("Müzik ekle")
        assertEquals(listOf("add"), events)
    }

    @Test
    @Config(qualifiers = "tr-rTR-w844dp-h390dp-land-xhdpi")
    fun `yatayda en alttaki tusa ulasilir`() {
        show()
        rule.onNodeWithText("Kulaklık tuşları").performScrollTo().assertIsDisplayed()
    }
}
