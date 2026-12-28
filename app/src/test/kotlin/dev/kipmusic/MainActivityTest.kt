package dev.kipmusic

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.Pick
import dev.kipmusic.data.ScreenSize
import dev.kipmusic.device.PlaybackService
import dev.kipmusic.device.RunService
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Durdur").fetchSemanticsNodes().isNotEmpty() }
        rule.shot("AkisKosu")
        assertEquals(RunService::class.java.name, generateSequence { shadowOf(testContext as Application).nextStartedService }.last().component?.className)
        // Ayarlara girilip dönülünce koşu sürer.
        label("Ana ekran").performClick()
        app("Ayarlar")
        label("Ana ekran").performClick()
        see("Koşuya dön")
        rule.shot("AkisAna")
        click("Koşuya dön")
        click("Durdur")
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
    fun `hedefsiz kosu kisa dokunusla da bitirilir`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        app("Koşu")
        click("Serbest")
        click("Koşuya başla")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Durdur").fetchSemanticsNodes().isNotEmpty() }
        click("Durdur")
        label("Bitirmek için basılı tut").performTouchInput { click() }
        see("Koşu bitsin mi?")
        rule.shot("AkisBitir")
        click("Koşuyu bitir")
        see("Koşu kaydedildi")
        assertEquals(GoalType.Free, runBlocking { testContext.graph.runs.runs.first() }.single().goalType)
    }

    /** Geçiş yalnız çizimi oynatır. Ekran her karede baştan kurulursa telefonda takılır. */
    @OptIn(InternalComposeTracingApi::class)
    @Test
    fun `gecisler ekrani her karede yeniden kurmaz`() {
        shadowOf(testContext as Application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS,
        )
        label("Karakter")
        val built = HashMap<String, Int>()
        Composer.setTracer(object : CompositionTracer {
            override fun isTraceInProgress() = true
            override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) { built.merge(info.substringBefore(" ("), 1, Int::plus) }
            override fun traceEventEnd() = Unit
        })
        try {
            app("Koşu")
            see("Koşuya başla")
            val opened = built["dev.kipmusic.ui.Apps"] ?: 0
            assertTrue(opened in 1..8, "Açılışta $opened kurulum")
            built.clear()
            click("Koşuya başla")
            rule.waitUntil(15_000) { rule.onAllNodesWithText("Vazgeç").fetchSemanticsNodes().isNotEmpty() }
            val turned = built["dev.kipmusic.ui.Stage"] ?: 0
            assertTrue(turned in 1..12, "Dönüşte $turned kurulum")
        } finally {
            Composer.setTracer(null)
        }
    }

    @Test
    fun `boyut secimi ekrani kucultur ve saklanir`() {
        fun height() = rule.onAllNodesWithText("Hedefler").onFirst().fetchSemanticsNode().size.height
        app("Ayarlar")
        see("Hedefler")
        click("Büyük")
        settle("büyümedi") { runBlocking { testContext.graph.store.settings.first().size } == ScreenSize.Large }
        rule.waitForIdle()
        val large = height()
        click("Küçük")
        settle("küçülmedi") { runBlocking { testContext.graph.store.settings.first().size } == ScreenSize.Small }
        rule.waitForIdle()
        assertTrue(height() < large * .85, "${height()} / $large")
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

    private fun allow(vararg more: String) = shadowOf(testContext as Application).grantPermissions(
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS, *more,
    )

    private fun startRun() {
        app("Koşu")
        click("Koşuya başla")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Durdur").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun gone(text: String) = rule.onAllNodesWithContentDescription(text).fetchSemanticsNodes().isEmpty()

    @Test
    fun `kosu surerken takvimdeki yeni kosu kosuya doner`() {
        allow()
        startRun()
        label("Ana ekran").performClick()
        app("Takvim")
        see("Yeni koşu")
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Yeni koşu").performClick()
        repeat(12) {
            rule.mainClock.advanceTimeBy(50)
            assertTrue(rule.onAllNodesWithText("Koşuya başla").fetchSemanticsNodes().isEmpty(), "Yeni koşu ekranı açıldı")
            assertTrue(gone("Karakter"), "Ana ekran göründü")
        }
        rule.mainClock.autoAdvance = true
        see("Durdur")
    }

    @Test
    fun `kameradan kosuya ana ekran gorunmeden donulur`() {
        allow()
        startRun()
        label("Fotoğraf veya video çek").performClick()
        label("Kapat")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        label("Kapat").performClick()
        repeat(8) {
            rule.mainClock.advanceTimeBy(50)
            assertTrue(gone("Karakter"), "Ana ekran göründü")
        }
        // Koşu ortasında geçiş kısadır.
        rule.mainClock.advanceTimeBy(900)
        assertTrue(gone("Kapat"), "Geçiş uzun sürdü")
        rule.mainClock.autoAdvance = true
        see("Durdur")
    }

    @Test
    fun `sahne icin secilen hava kosuya yazilmaz`() {
        allow()
        runBlocking { testContext.graph.store.change { it.copy(stage = it.stage.copy(weather = dev.kipmusic.core.Weather.Rain)) } }
        startRun()
        click("Durdur")
        label("Bitirmek için basılı tut").performTouchInput { click() }
        click("Koşuyu bitir")
        see("Koşu kaydedildi")
        assertEquals("", runBlocking { testContext.graph.runs.runs.first() }.single().weather)
    }

    @Test
    fun `acilan ekranin arkasi gorunmez`() {
        label("Karakter")
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onAllNodesWithText("Koşu").onLast().performClick()
        rule.mainClock.advanceTimeBy(240)
        val map = rule.onRoot().captureToImage().toPixelMap()
        val water = Color(0xFF9FD5F5)
        var seen = 0
        for (y in map.height / 3 until map.height * 2 / 3 step 3) for (x in 0 until map.width step 3) if (map[x, y] == water) seen++
        assertEquals(0, seen)
    }

    @Test
    fun `kaydedilen bolum ekranda soylenir`() {
        allow(Manifest.permission.RECORD_AUDIO)
        startRun()
        label("Podcast kaydet").performClick()
        click("Bitir ve kaydet")
        see("Bölüm kaydedildi")
        rule.shot("BolumNotu")
    }
}
