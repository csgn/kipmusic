package dev.kipmusic

import android.app.Application
import android.content.ComponentName
import android.content.pm.ApplicationInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.view.WindowCompat
import dev.kipmusic.device.PlaybackService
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
}
