package dev.kipmusic.device

import kotlinx.coroutines.async
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StreetClientTest {
    private val from = 41.0 to 29.0
    private val to = 41.01 to 29.01

    private fun answer(offStart: Double = 12.0) =
        """{"code":"Ok","routes":[{"geometry":{"type":"LineString","coordinates":[[29.0001,41.0],[29.004,41.005],[29.01,41.0101]]},"distance":1500.2}],"waypoints":[{"distance":$offStart},{"distance":3.1}]}"""

    @Test
    fun `the streets between two places are asked for walkers and read`() = runTest {
        var asked = ""
        val way = StreetClient { asked = it; answer() }.between(from, to)
        assertEquals(listOf(41.0 to 29.0001, 41.005 to 29.004, 41.0101 to 29.01), way)
        // The service wants the longitude first.
        assertEquals("https://routing.openstreetmap.de/routed-foot/route/v1/foot/29.00000,41.00000;29.01000,41.01000?overview=full&geometries=geojson", asked)
    }

    @Test
    fun `a place far from any street has no way`() = runTest {
        assertNull(StreetClient { answer(offStart = 900.0) }.between(from, to))
    }

    @Test
    fun `without internet or with a broken answer there is no way`() = runTest {
        assertNull(StreetClient { throw IOException() }.between(from, to))
        for (bad in listOf("<html>", """{"code":"NoRoute"}""", """{"code":"Ok","routes":[]}""")) assertNull(StreetClient { bad }.between(from, to), bad)
    }

    @Test
    fun `the first question does not wait`() = runTest {
        // The clock of a phone counts from its last start, it never stands at zero.
        val way = StreetClient(clockMs = { 86_400_000 + currentTime }) { answer() }.between(from, to)
        assertEquals(3, way?.size)
        assertEquals(0, currentTime)
    }

    @Test
    fun `the service is asked at most once a second`() = runTest {
        val at = mutableListOf<Long>()
        val client = StreetClient(clockMs = { currentTime }) { at += currentTime; answer() }
        List(3) { async { client.between(from, to) } }.forEach { it.await() }
        assertEquals(listOf(0L, 1_100L, 2_200L), at)
    }
}
