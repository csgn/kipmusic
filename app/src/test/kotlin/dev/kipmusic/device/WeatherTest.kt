package dev.kipmusic.device

import dev.kipmusic.core.Weather
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WeatherTest {
    @Test
    fun `weather is read and the location is sent roughly`() = runTest {
        var asked = ""
        val sky = WeatherClient { asked = it; """{"current":{"temperature_2m":-3.4,"weather_code":73}}""" }.now(41.03891, 28.98765)
        assertEquals(Sky(Weather.Snow, -3.4), sky)
        assertTrue("latitude=41.04&longitude=28.99&" in asked, asked)
    }

    @Test
    fun `without internet or with a broken answer the weather is unknown`() = runTest {
        assertNull(WeatherClient { throw IOException() }.now(41.0, 29.0))
        assertNull(WeatherClient { "<html>" }.now(41.0, 29.0))
        assertNull(WeatherClient { """{"current":{}}""" }.now(41.0, 29.0))
    }

    @Test
    fun `weather codes`() {
        val codes = mapOf(
            0 to Weather.Clear, 1 to Weather.Clear, 2 to Weather.Cloud, 3 to Weather.Cloud, 45 to Weather.Fog, 48 to Weather.Fog,
            51 to Weather.Rain, 67 to Weather.Rain, 80 to Weather.Rain, 71 to Weather.Snow, 77 to Weather.Snow, 86 to Weather.Snow, 95 to Weather.Storm, 99 to Weather.Storm,
        )
        codes.forEach { (code, weather) -> assertEquals(weather, weatherOf(code), "$code") }
    }
}
