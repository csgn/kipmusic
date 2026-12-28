package dev.kipmusic

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowCompat
import dev.kipmusic.core.Pick
import dev.kipmusic.device.PlaybackService
import dev.kipmusic.device.RunService
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {
    /** Robolectric servisi kendisi başlatmaz. Bağlantı PlayerClientTest'te denenir. */
    @get:Rule(order = 0)
    val noService = object : ExternalResource() {
        override fun before() = shadowOf(testContext as Application)
            .declareComponentUnbindable(ComponentName(testContext, PlaybackService::class.java))
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private fun see(text: String) = rule.waitUntil(8_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun label(text: String): SemanticsNodeInteraction {
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isNotEmpty() }
        return rule.onNodeWithContentDescription(text)
    }

    private fun click(text: String) {
        see(text)
        rule.onNodeWithText(text).performClick()
    }

    /** Hem çizim saatini hem ana döngüyü ilerletir. */
    private fun settle(what: String, done: () -> Boolean) = pumpUntil(what) {
        rule.mainClock.advanceTimeBy(50)
        done()
    }

    /** Ana ekrandaki simge. Aynı yazı sayfada da geçebilir, simge sondadır. */
    private fun app(name: String) {
        label("Karakter")
        rule.onAllNodesWithText(name).onLast().performClick()
        rule.waitUntil(8_000) { rule.onAllNodesWithContentDescription("Karakter").fetchSemanticsNodes().isEmpty() }
    }

    private fun back() = rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    private fun openMusic() {
        app("Müzik")
        see("Müzik ekle")
    }

    @Test
    fun `acilista ana ekran gelir her simge acilir`() {
        val ids = listOf("Koşu", "Müzik", "Çalar", "Takvim", "Galeri", "Başarımlar", "Podcast", "Su", "Ayarlar")
        for (name in ids) {
            app(name)
            rule.onNodeWithContentDescription("Karakter").assertDoesNotExist()
            label("Ana ekran").performClick()
            label("Karakter").assertExists()
        }
    }

    @Test
    fun `dondurunce acik ekran korunur`() {
        openMusic()
        click("Müzik ekle")
        see("Telefondan dosya seç")
        rule.activityRule.scenario.recreate()
        see("Telefondan dosya seç")
        back()
        see("Müzik")
    }

    @Test
    fun `veri buluta yedeklenmez`() {
        assertEquals(0, rule.activity.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun `acik temada da durum cubugu okunur`() {
        val window = rule.activity.window
        assertFalse(WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars)
    }

    private fun addSongs(count: Int) {
        runBlocking { repeat(count) { testContext.graph.songs.add(song("s$it", "Şarkı %03d".format(it))) } }
        see("Şarkı 000")
    }

    @Test
    fun `baska ekrana gidilse de silme geri alinir`() {
        openMusic()
        addSongs(2)
        label("Seçenekler: Şarkı 000").performClick()
        click("Şarkıyı sil")
        click("Müzik ekle")
        label("Geri").performClick()
        click("Geri al")
        see("Şarkı 000")
    }

    @Test
    fun `donunce listede ayni yer gorunur`() {
        openMusic()
        addSongs(60)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        click("Müzik ekle")
        label("Geri").performClick()
        see("Şarkı 040")
    }

    @Test
    fun `kosu baslar mola verir biter ve takvimde gorunur`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Koşu")
        click("Koşuya başla")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Mola").fetchSemanticsNodes().isNotEmpty() }
        rule.shot("AkisKosu")
        assertEquals(RunService::class.java.name, generateSequence { shadowOf(testContext as Application).nextStartedService }.last().component?.className)
        // Ayarlara girilip dönülünce koşu sürer.
        label("Ana ekran").performClick()
        app("Ayarlar")
        label("Ana ekran").performClick()
        see("Koşuya dön")
        rule.shot("AkisAna")
        click("Koşuya dön")
        click("Mola")
        label("Bitirmek için basılı tut").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onRoot().performTouchInput { up() }
        see("Koşu kaydedildi")
        rule.shot("AkisOzet")
        label("Ana ekran").performClick()
        app("Takvim")
        rule.waitForIdle()
        assertEquals(1, runBlocking { testContext.graph.runs.runs.first() }.size)
    }

    @Test
    fun `geri tusu geri sayimi keser kosu baslamaz`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Koşu")
        click("Koşuya başla")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Vazgeç").fetchSemanticsNodes().isNotEmpty() }
        back()
        see("Koşuya başla")
        assertNull(testContext.graph.run.now.value)
    }

    @Test
    fun `geri sayimda ekran kapansa da kosu baslar`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Koşu")
        click("Koşuya başla")
        // Arka plandan servis açılamaz, bu yüzden tuşa basıldığı an açılır.
        rule.waitUntil(8_000) { shadowOf(testContext as Application).peekNextStartedService()?.component?.className == RunService::class.java.name }
        assertNull(testContext.graph.run.now.value)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        // Ekran kapalıyken çizim durur, süre akar.
        settle("koşu başlamadı") { testContext.graph.run.now.value != null }
        assertFalse(testContext.graph.run.starting.value)
    }

    @Test
    fun `dil degisince butun yazilar degisir`() {
        app("Ayarlar")
        click("Dil")
        click("English")
        see("Language")
    }

    @Test
    fun `vazgecilen karakter eski haline doner secilen saklanir`() {
        val before = runBlocking { testContext.graph.store.settings.first().look }
        val other = rule.activity.resources.getStringArray(R.array.o_Sex)[(Pick.Sex.options.indexOf(before[Pick.Sex]) + 1) % 3]
        label("Karakter").performClick()
        click(other)
        click("Vazgeç")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Vazgeç").fetchSemanticsNodes().isEmpty() }
        label("Karakter").performClick()
        see("Vazgeç")
        assertEquals(before, runBlocking { testContext.graph.store.settings.first().look })
        click(other)
        label("Kaydet").performClick()
        rule.waitForIdle()
        settle("karakter saklanmadı") { runBlocking { testContext.graph.store.settings.first().look } != before }
    }

    @Test
    fun `su eklenir ve silinir`() {
        app("Su")
        rule.waitUntil(8_000) { rule.onAllNodesWithText("Bardak", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Bardak", substring = true).performClick()
        settle("su eklenmedi") { runBlocking { testContext.graph.water.all.first() }.size == 1 }
        see("Su eklendi")
    }
}
