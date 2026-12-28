package dev.kipmusic.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadState
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AddScreenTest : ScreenTestBase() {
    private val events = mutableListOf<String>()
    private var downloads = emptyList<Download>()
    private var shared = ""
    private fun show(vararg items: ImportItem) = rule.setContent {
        AddScreen(items.toList(), downloads, shared, { events += "download $it" }, { events += "retry $it" }, { events += "remove $it" }, { events += "pick" }, { events += "back" })
    }

    @Test
    fun `gecersiz link inmez neden yazar`() {
        show()
        rule.onNodeWithContentDescription("YouTube linki").performTextInput("https://example.com/a")
        click("İndir")
        rule.onNodeWithText("Bu bir YouTube video linki değil.").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun `paylasilan link alanda hazir gelir`() {
        shared = "Şuna bak https://youtu.be/dQw4w9WgXcQ?si=abc"
        show()
        click("İndir")
        assertEquals(1, events.size)
        assertTrue("dQw4w9WgXcQ" in events.single())
    }

    @Test
    fun `inenler durumunu yazar hatali olan yeniden denenir`() {
        downloads = listOf(
            Download(1, "https://youtu.be/a", DownloadState.Running, 62, "Gece Vardiyası"), Download(2, "https://youtu.be/b"),
            Download(3, "https://youtu.be/c", DownloadState.Failed, title = "Uzun Yol", error = "Connection"),
        )
        show()
        listOf("İniyor, %62", "Bekliyor", "İndirilemedi. Bağlantı koptu.").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.shot("EkleInen")
        click("Tekrar dene")
        rule.onNodeWithContentDescription("Listeden kaldır: Uzun Yol").performClick()
        assertEquals(listOf("retry 3", "remove 3"), events)
    }

    @Test
    fun `ekleme sonucu nedeni yazar`() {
        show(
            ImportItem.Working("Gece Vardiyası.mp3"), ImportItem.Failed("b.mp3", Reason.NotAudio), ImportItem.Added("a.wav", 1),
            ImportItem.Exists("c.mp3", 3), ImportItem.Failed("d.mp3", Reason.Unreadable), ImportItem.Failed("e.mp3", Reason.NoSpace),
        )
        listOf(
            "Ekleniyor", "Eklenemedi. Bu bir ses dosyası değil.", "Hazır", "Zaten kütüphanede",
            "Eklenemedi. Dosya okunamadı.", "Eklenemedi. Telefonda yer kalmadı.",
        ).forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        rule.onNodeWithText("Bitene kadar uygulama açık kalmalı.").assertIsDisplayed()
        rule.shot("Ekle")
    }

    @Test
    fun `dosya secme ve geri calisir`() {
        show()
        rule.onNodeWithText("Eklenenler").assertDoesNotExist()
        click("Telefondan dosya seç")
        rule.onNodeWithContentDescription("Geri").performClick()
        assertEquals(listOf("pick", "back"), events)
    }
}
