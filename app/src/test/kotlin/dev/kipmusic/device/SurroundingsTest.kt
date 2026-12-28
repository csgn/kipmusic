package dev.kipmusic.device

import dev.kipmusic.core.Weather
import dev.kipmusic.data.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SurroundingsTest {
    private var now = Instant.parse("2026-12-28T09:00:00Z")
    private var place: Pair<Double, Double>? = 41.01234 to 28.98765
    private var answer: String? = """{"current":{"temperature_2m":14.5,"weather_code":61}}"""
    private val asked = mutableListOf<String>()

    private fun test(block: suspend TestScope.(Surroundings) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        block(Surroundings(MutableStateFlow(Settings()), backgroundScope, WeatherClient { asked += it; answer ?: throw java.io.IOException() }, { place }, { now }))
    }

    @Test
    fun `weather is asked every half hour with a rough location`() = test { it ->
        it.refresh()
        assertEquals(Sky(Weather.Rain, 14.5), it.sky.value)
        it.refresh()
        assertEquals(1, asked.size)
        assertTrue("latitude=41.01&longitude=28.99&" in asked[0], asked[0])
        now = now.plusSeconds(1900)
        it.refresh()
        assertEquals(2, asked.size)
    }

    @Test
    fun `without internet old weather shows for three hours`() = test {
        it.refresh()
        answer = null
        now = now.plusSeconds(2 * 3600)
        it.refresh()
        assertEquals(Weather.Rain, it.sky.value?.weather)
        now = now.plusSeconds(2 * 3600)
        it.refresh()
        assertNull(it.sky.value)
    }

    @Test
    fun `without a location nothing is sent`() = test {
        place = null
        it.refresh()
        assertNull(it.sky.value)
        assertTrue(it.asked.value)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun `old weather does not stay after moving to another city`() = test {
        it.refresh()
        answer = null
        place = 39.9 to 32.8
        it.refresh()
        assertNull(it.sky.value)
    }
}
