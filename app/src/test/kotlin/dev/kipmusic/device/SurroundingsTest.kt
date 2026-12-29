package dev.kipmusic.device

import android.Manifest
import android.app.Application
import android.location.Address
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import dev.kipmusic.core.Weather
import dev.kipmusic.data.Settings
import dev.kipmusic.testContext
import java.time.Instant
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SurroundingsTest {
    private var now = Instant.parse("2026-12-28T09:00:00Z")
    private var place: Pair<Double, Double>? = 41.01234 to 28.98765
    private var answer: String? = """{"current":{"temperature_2m":14.5,"weather_code":61}}"""
    private val asked = mutableListOf<String>()
    private var name: String? = "Moda, Istanbul"
    private val named = mutableListOf<Pair<Double, Double>>()

    private fun test(block: suspend TestScope.(Surroundings) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        block(Surroundings(MutableStateFlow(Settings()), backgroundScope, WeatherClient { asked += it; answer ?: throw java.io.IOException() }, { place }, { lat, lon -> named += lat to lon; name }, { now }))
    }

    @Test
    fun `the place gets its name and a new one after some hundred metres`() = test {
        it.refresh()
        assertEquals("Moda, Istanbul", it.name.value)
        // Rounded to about a hundred metres before anyone is asked.
        assertEquals(listOf(41.012 to 28.988), named)
        it.refresh()
        assertEquals(1, named.size)
        name = "Fener, Istanbul"
        it.seen(41.0163, 28.988)
        place = null
        it.refresh()
        assertEquals("Fener, Istanbul", it.name.value)
        // Without an answer the old name goes once the runner is somewhere else, and it is asked for again.
        name = null
        it.seen(41.03, 28.988)
        it.refresh()
        assertNull(it.name.value)
        name = "Bebek, Istanbul"
        it.refresh()
        assertEquals("Bebek, Istanbul", it.name.value)
    }

    @Test
    fun `an address is told by its two smallest places`() {
        fun address(sub: String?, city: String?, county: String?, state: String?) =
            Address(Locale.ROOT).apply { subLocality = sub; locality = city; subAdminArea = county; adminArea = state }
        assertEquals("Mitte, Berlin", placeText(address("Mitte", "Berlin", null, "Berlin")))
        assertEquals("Moda, Istanbul", placeText(address(null, null, "Moda", "Istanbul")))
        assertEquals("Berlin", placeText(address(null, "Berlin", "Berlin", "Berlin")))
        assertNull(placeText(address(null, null, null, " ")))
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

    @Test
    fun `whoever looks learns where the phone is`() = runTest(UnconfinedTestDispatcher()) {
        val manager = testContext.getSystemService(LocationManager::class.java)
        val phone = shadowOf(manager)
        fun at(lat: Double, accuracy: Float) = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = lat; longitude = 29.0; this.accuracy = accuracy; time = 1; elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        phone.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        val seen = mutableListOf<Pair<Double, Double>>()
        val without = backgroundScope.launch { testContext.places().collect(seen::add) }
        phone.simulateLocation(at(41.0, 5f))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(emptyList(), seen)
        without.cancel()
        shadowOf(testContext as Application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val looking = backgroundScope.launch { testContext.places().collect(seen::add) }
        phone.simulateLocation(at(41.1, 5f))
        // One that is far from exact would move the start of the route about.
        phone.simulateLocation(at(41.5, 900f))
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(41.1 to 29.0, seen.last())
        looking.cancel()
        assertEquals(emptyList(), phone.getLocationUpdateListeners())
    }
}
