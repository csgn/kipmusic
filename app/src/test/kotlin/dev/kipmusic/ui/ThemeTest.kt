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
    fun `colours match the design file`() {
        val ui = design("values.json").getJSONObject("interface")
        val colors = mapOf(
            "background" to Kip.Bg, "card" to Kip.Card, "card2" to Kip.PlainCard2, "card3" to Kip.PlainCard3, "dim" to Kip.Dim,
            "edge" to Kip.Edge, "accent" to Kip.Accent, "warm" to Kip.Warm, "yellow" to Kip.Yellow,
        )
        assertEquals(ui.keys().asSequence().toSet(), colors.keys)
        colors.forEach { (key, color) ->
            assertEquals(ui.getString(key), "#%06X".format(color.toArgb() and 0xFFFFFF), key)
        }
    }

    @Test
    fun `shared texts match the design in four languages`() {
        val wrong = listOf("en", "tr", "de", "es").flatMap { lang ->
            val texts = design("texts.json").getJSONObject(lang)
            val res = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }).resources
            texts.keys().asSequence().filter { it != "weathers" && it != "water_unit" }.mapNotNull { name ->
                // Sample letters in the design are placeholders in the code.
                val want = texts.getString(name).replace(Regex("\\b[XD]\\b"), "%s")
                val got = res.getString(res.getIdentifier(name, "string", context.packageName))
                if (want == got) null else "$lang $name: $want / $got"
            }
        }
        assertEquals(emptyList(), wrong)
    }
}
