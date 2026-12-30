package dev.kipmusic.core

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Writes the few parts of a vector tile that are read. */
class TileInk {
    private val layers = linkedMapOf<String, MutableList<ByteArray>>()
    private val words = mutableMapOf<String, MutableList<ByteArray>>()

    private fun ByteArrayOutputStream.number(v: Int) {
        var left = v
        while (left ushr 7 != 0) { write(left and 127 or 128); left = left ushr 7 }
        write(left)
    }

    private fun part(field: Int, bytes: ByteArray) = ByteArrayOutputStream().apply { number(field shl 3 or 2); number(bytes.size); write(bytes) }.toByteArray()
    private fun numbers(vararg v: Int) = ByteArrayOutputStream().apply { v.forEach { number(it) } }.toByteArray()
    private fun zig(v: Int) = v shl 1 xor (v shr 31)

    /** A rectangle, or a point where both corners are the same. */
    fun add(layer: String, kind: String, box: List<Int>, sub: String? = null, ele: Int? = null, hole: List<Int>? = null) = apply {
        val values = words.getOrPut(layer) { mutableListOf() }
        val tags = mutableListOf<Int>()
        fun tag(key: Int, value: ByteArray) { tags += key; tags += values.size; values += value }
        tag(0, part(1, kind.toByteArray()))
        sub?.let { tag(1, part(1, it.toByteArray())) }
        ele?.let { tag(2, ByteArrayOutputStream().apply { number(4 shl 3); number(it) }.toByteArray()) }
        val point = box[0] == box[2]
        var at = 0 to 0
        fun ring(b: List<Int>): IntArray {
            val (x0, y0, x1, y1) = b
            val start = intArrayOf(1 shl 3 or 1, zig(x0 - at.first), zig(y0 - at.second))
            if (point) return start
            at = x0 to y1
            return start + intArrayOf(3 shl 3 or 2, zig(x1 - x0), 0, 0, zig(y1 - y0), zig(x0 - x1), 0, 1 shl 3 or 7)
        }
        val shape = ring(box) + (hole?.let(::ring) ?: IntArray(0))
        layers.getOrPut(layer) { mutableListOf() } += part(2, numbers(*tags.toIntArray()).let { part(2, it) } + numbers(3 shl 3, if (point) 1 else 3) + part(4, numbers(*shape)))
    }

    fun bytes(): ByteArray = layers.entries.fold(ByteArray(0)) { all, (name, features) ->
        val keys = listOf("class", "subclass", "ele").map { part(3, it.toByteArray()) }
        all + part(3, (listOf(part(1, name.toByteArray())) + features + keys + words.getValue(name).map { part(4, it) }).fold(ByteArray(0), ByteArray::plus))
    }
}

class SurroundTest {
    /** The middle of a tile. */
    private val at = 41.0048 to 29.0149
    private val all = listOf(-64, -64, 4160, 4160)
    private fun ink() = TileInk()
    private fun seen(ink: TileInk) = placeOf(at, tilesAround(at).associateWith { areasOf(ink.bytes()) })

    @Test
    fun `the middle of a tile needs only that one`() {
        assertEquals(setOf(TileAt(9512, 6142)), tilesAround(at))
        // Close to its corner the next ones are needed too.
        assertEquals(4, tilesAround(41.0131 to 29.0039).size)
    }

    @Test
    fun `a tile is read`() {
        val areas = areasOf(ink().add("water", "ocean", listOf(0, 0, 2048, 4096)).add("landcover", "grass", all, "park").add("mountain_peak", "peak", listOf(9, 9, 9, 9), ele = 2543).add("poi", "shop", all).bytes())
        assertEquals(listOf("water ocean null null", "landcover grass park null", "mountain_peak peak null 2543"), areas.map { "${it.layer} ${it.kind} ${it.sub} ${it.ele}" })
        assertEquals(listOf(0, 0, 2048, 0, 2048, 4096, 0, 4096), areas[0].rings.single().toList())
        assertTrue(areas[0].holds(100.0, 100.0))
        assertTrue(!areas[0].holds(2100.0, 100.0))
        assertEquals(emptyList(), areasOf(ByteArray(0)))
        // Half a file does not end the run.
        val whole = ink().add("water", "ocean", all).bytes()
        for (n in 0..whole.size) runCatching { areasOf(whole.copyOf(n)) }.exceptionOrNull()?.let { assertTrue(it is IllegalArgumentException || it is IndexOutOfBoundsException, "$it") }
    }

    @Test
    fun `what lies around tells the scene`() {
        assertEquals(Place.Road, seen(ink()))
        // The road of the scenery runs along the sea, so it is for places close to the water.
        assertEquals(Place.Road, seen(ink().add("water", "ocean", listOf(2480, -64, 4160, 4160)).add("building", "", all)))
        assertEquals(Place.City, seen(ink().add("water", "ocean", listOf(2700, -64, 4160, 4160)).add("building", "", all)))
        assertEquals(Place.Forest, seen(ink().add("landcover", "farmland", all)))
        assertEquals(Place.Beach, seen(ink().add("water", "ocean", listOf(2250, -64, 4160, 4160)).add("building", "", all)))
        assertEquals(Place.Road, seen(ink().add("water", "swimming_pool", all)))
        assertEquals(Place.Forest, seen(ink().add("landcover", "wood", all, "forest")))
        assertEquals(Place.Forest, seen(ink().add("landcover", "grass", all, "park")))
        assertEquals(Place.Forest, seen(ink().add("landcover", "grass", all, "meadow")))
        assertEquals(Place.City, seen(ink().add("landcover", "grass", all, "meadow").add("building", "", listOf(1800, 1800, 2100, 2100))))
        assertEquals(Place.Desert, seen(ink().add("landcover", "sand", all, "sand")))
        assertEquals(Place.Beach, seen(ink().add("landcover", "sand", all, "beach").add("water", "lake", listOf(2100, -64, 4160, 4160))))
        assertEquals(Place.City, seen(ink().add("building", "", listOf(1700, 1700, 2100, 2100))))
        assertEquals(Place.Mount, seen(ink().add("landcover", "rock", all, "scree").add("landcover", "wood", listOf(0, 0, 2048, 4096))))
    }

    @Test
    fun `a high peak makes a mountain but a hill in a town does not`() {
        val near = listOf(2500, 2500, 2500, 2500)
        assertEquals(Place.Mount, seen(ink().add("mountain_peak", "peak", near, ele = 2543).add("landcover", "wood", all)))
        assertEquals(Place.Road, seen(ink().add("mountain_peak", "peak", near, ele = 260)))
        assertEquals(Place.City, seen(ink().add("mountain_peak", "peak", near, ele = 1200).add("building", "", all)))
    }

    @Test
    fun `a hole is not part of an area`() {
        assertEquals(Place.Road, seen(ink().add("landcover", "wood", all, "forest", hole = listOf(1000, 1000, 3000, 3000))))
    }

    @Test
    fun `the scene stays until the new place is sure`() {
        val keeper = PlaceKeeper()
        assertEquals(Place.City, keeper.see(Place.City, 5))
        assertNull(keeper.see(Place.Beach, 100))
        assertNull(keeper.see(Place.Beach, 110))
        assertNull(keeper.see(Place.City, 120))
        assertNull(keeper.see(Place.Beach, 130))
        assertNull(keeper.see(Place.Beach, 140))
        assertEquals(Place.Beach, keeper.see(Place.Beach, 150))
        assertNull(keeper.see(Place.Beach, 160))
        // It does not flicker either.
        for (sec in 170L..200L step 10) assertNull(keeper.see(Place.Forest, sec))
        assertEquals(Place.Forest, keeper.see(Place.Forest, 210))
    }

    @Test
    fun `the automatic scene is kept with the last place`() {
        val stage = Stage(Place.City, auto = true)
        assertEquals(stage, Stage.decode(stage.encode()))
        assertEquals(false, Stage.decode("City,,").auto)
    }
}
