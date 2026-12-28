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
    fun `the coming hours are read`() = runTest {
        var asked = ""
        val sky = WeatherClient {
            asked = it
            """{"current":{"temperature_2m":14,"weather_code":0},"hourly":{"time":[3600,7200,10800],"temperature_2m":[14.2,null,9],"weather_code":[0,3,61]}}"""
        }.now(41.0, 29.0)
        assertEquals(listOf(SkyHour(3600, Weather.Clear, 14.2), SkyHour(10800, Weather.Rain, 9.0)), sky?.hours)
        assertTrue("hourly=temperature_2m,weather_code" in asked && "timeformat=unixtime" in asked, asked)
    }

    @Test
    fun `the next wet stretch is found`() {
        fun hours(vararg w: Weather) = w.mapIndexed { i, it -> SkyHour(i * 3600L, it, 10.0) }
        assertEquals(Wet(Weather.Rain, 3600, 10800), hours(Weather.Clear, Weather.Rain, Weather.Storm, Weather.Cloud, Weather.Snow).nextWet())
        assertNull(hours(Weather.Clear, Weather.Fog).nextWet())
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
