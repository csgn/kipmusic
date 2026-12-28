package dev.kipmusic

import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.core.view.WindowCompat
import dev.kipmusic.device.PlaybackService
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityTest {
    /** Robolectric servisi kendisi başlatmaz. Bağlantı PlayerClientTest'te denenir. */
    @get:Rule(order = 0)
    val noService = object : ExternalResource() {
        override fun before() = shadowOf(testContext as Application)
            .declareComponentUnbindable(ComponentName(testContext, PlaybackService::class.java))
    }

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `acilista muzik ekrani gelir`() {
        rule.onNodeWithText("Müzik").assertIsDisplayed()
    }

    @Test
    fun `dondurunce acik ekran korunur`() {
        rule.onNodeWithText("Müzik ekle").performClick()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Telefondan dosya seç").assertIsDisplayed()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Müzik").assertIsDisplayed()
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
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Şarkı 000").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `baska ekrana gidilse de silme geri alinir`() {
        addSongs(2)
        rule.onNodeWithContentDescription("Seçenekler: Şarkı 000").performClick()
        rule.onNodeWithText("Şarkıyı sil").performClick()
        rule.onNodeWithText("Müzik ekle").performClick()
        rule.onNodeWithContentDescription("Geri").performClick()
        rule.onNodeWithText("Geri al").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Şarkı 000").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `donunce listede ayni yer gorunur`() {
        addSongs(60)
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(40)
        rule.onNodeWithText("Müzik ekle").performClick()
        rule.onNodeWithContentDescription("Geri").performClick()
        rule.onNodeWithText("Şarkı 040").assertIsDisplayed()
    }
}
