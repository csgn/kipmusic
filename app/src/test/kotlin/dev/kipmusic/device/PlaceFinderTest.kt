package dev.kipmusic.device

import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.Place
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val WATER = "1a2f0a0577617465721216120200001803220e097f7f1a804200008042ff41000f1a05636c61737322070a056f6365616e"
private const val WOOD = "1a320a096c616e64636f7665721216120200001803220e097f7f1a804200008042ff41000f1a05636c61737322060a04776f6f64"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaceFinderTest {
    /** The middle of the tile 9512/6142. */
    private val home = 41.0048 to 29.0149
    private val asked = mutableListOf<String>()
    private var offline = false

    /** The sea begins east of the first tile. */
    private suspend fun answer(url: String): ByteArray {
        asked += url.removePrefix("https://tiles.openfreemap.org/")
        if (offline) throw IOException()
        delay(500)
        return if (url.endsWith("/planet")) """{"tiles":["https://tiles.openfreemap.org/planet/v1/{z}/{x}/{y}.pbf"]}""".toByteArray()
        else (if ("/9512/" in url) WOOD else WATER).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    private fun TestScope.finder() = PlaceFinder({ currentTime }, EmptyCoroutineContext, ::answer)

    @Test
    fun `only the square of the map is asked for and only once`() = runTest {
        val finder = finder()
        assertEquals(Place.Forest, finder.at(home))
        assertEquals(Place.Forest, finder.at(home.first + .0005 to home.second))
        assertEquals(listOf("planet", "planet/v1/14/9512/6142.pbf"), asked)
    }

    @Test
    fun `without internet nothing is known and it is tried again a minute later`() = runTest {
        val finder = finder()
        offline = true
        assertNull(finder.at(home))
        offline = false
        assertNull(finder.at(home))
        assertEquals(1, asked.size)
        delay(61_000)
        assertEquals(Place.Forest, finder.at(home))
    }

    @Test
    fun `a broken map does not end the run`() = runTest {
        for (bad in listOf("<html>", "{}", """{"tiles":[]}""")) assertNull(PlaceFinder({ currentTime }, EmptyCoroutineContext) { bad.toByteArray() }.at(home), bad)
        assertNull(PlaceFinder({ currentTime }, EmptyCoroutineContext) { if (it.endsWith("planet")) answer(it) else byteArrayOf(26, 90, 1) }.at(home))
    }

    @Test
    fun `the scene follows the run and only while it is wanted`() = runTest {
        val run = MutableStateFlow<RunNow?>(null)
        val auto = MutableStateFlow(false)
        val found = mutableListOf<Place>()
        backgroundScope.launch { finder().follow(run, auto) { found += it } }
        fun at(sec: Int) { run.value = RunNow(1, Goal(GoalType.Free, 0.0), elapsedSec = sec.toLong(), at = home.first to home.second + sec * 3 / 84_000.0) }
        at(0)
        advanceTimeBy(5_000)
        assertEquals(emptyList(), asked)
        auto.value = true
        advanceTimeBy(5_000)
        assertEquals(listOf(Place.Forest), found)
        // The edge of the wood is about 840 metres away.
        for (sec in 1..400) { at(sec); advanceTimeBy(1_000) }
        assertEquals(listOf(Place.Forest, Place.Beach), found)
        assertEquals(asked.toSet().size, asked.size)
        run.value = null
        advanceTimeBy(1_000)
        // The next run is looked at anew.
        run.value = RunNow(2, Goal(GoalType.Free, 0.0), at = home)
        advanceTimeBy(5_000)
        assertEquals(Place.Forest, found.last())
    }
}
