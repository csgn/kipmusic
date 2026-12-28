package dev.kipmusic.ui

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import dev.kipmusic.R
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun design(file: String) = JSONObject(File("../design/$file").readText())

    @Test
    fun `renkler dizayn dosyasiyla ayni`() {
        val ui = design("degerler.json").getJSONObject("arayuz")
        val colors = mapOf(
            "zemin" to Kip.Bg, "kart" to Kip.Card, "kart2" to Kip.Card2, "kart3" to Kip.Card3, "soluk" to Kip.Dim,
            "kenar" to Kip.Edge, "vurgu" to Kip.Accent, "sicak" to Kip.Warm, "sari" to Kip.Yellow,
        )
        assertEquals(ui.keys().asSequence().toSet(), colors.keys)
        colors.forEach { (key, color) ->
            assertEquals(ui.getString(key), "#%06X".format(color.toArgb() and 0xFFFFFF), key)
        }
    }

    @Test
    fun `ortak metinler dizaynla ayni`() {
        val tr = design("metinler.json").getJSONObject("tr")
        mapOf(
            "muzik" to R.string.muzik, "kl" to R.string.kulaklik_tuslari, "play" to R.string.muzigi_cal,
            "pause" to R.string.muzigi_duraklat, "back" to R.string.geri,
        ).forEach { (key, id) -> assertEquals(tr.getString(key), context.getString(id), key) }
    }
}
