package dev.kipmusic.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.kipmusic.device.ImportItem
import dev.kipmusic.device.Reason
import dev.kipmusic.shot
import org.junit.Test
import kotlin.test.assertEquals

class AddScreenTest : ScreenTestBase() {
    private val events = mutableListOf<String>()
    private fun show(vararg items: ImportItem) =
        rule.setContent { AddScreen(items.toList(), { events += "pick" }, { events += "back" }) }

    @Test
    fun `ekleme sonucu nedeni yazar`() {
        show(
            ImportItem.Working("Gece Vardiyası.mp3"), ImportItem.Failed("b.mp3", Reason.NotAudio), ImportItem.Added("a.wav", 1),
            ImportItem.Exists("c.mp3"), ImportItem.Failed("d.mp3", Reason.Unreadable), ImportItem.Failed("e.mp3", Reason.NoSpace),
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
