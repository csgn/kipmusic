package dev.kipmusic.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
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
    fun `ortak metinler dort dilde dizaynla ayni`() {
        val keys = JSONObject(File("src/test/resources/ortak-metinler.json").readText())
        val wrong = listOf("tr", "en", "de", "es").flatMap { lang ->
            val texts = design("metinler.json").getJSONObject(lang)
            val res = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }).resources
            keys.keys().asSequence().mapNotNull { name ->
                // Dizayndaki örnek harfler kodda yer tutucudur.
                val want = texts.getString(keys.getString(name)).replace(Regex("\\b[XD]\\b"), "%s")
                val got = res.getString(res.getIdentifier(name, "string", context.packageName))
                if (want == got) null else "$lang $name: $want / $got"
            }
        }
        assertEquals(emptyList(), wrong)
    }
}
