package dev.kipmusic.core

import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** The zoom at which buildings, woods and water are all in the tiles. */
private const val ZOOM = 14
private const val EXTENT = 4096

/** One square of the map, about 2 km wide. */
public data class TileAt(val x: Int, val y: Int) {
    val path: String get() = "$ZOOM/$x/$y"
}

/** Something on the map with a surface, or a point. [rings] are x and y in turn, in units of the tile. */
public class Area(public val layer: String, public val kind: String, public val sub: String?, public val ele: Int?, public val rings: List<IntArray>) {
    private val left = rings.minOfOrNull { r -> r.filterIndexed { i, _ -> i % 2 == 0 }.minOrNull() ?: 0 } ?: 0
    private val right = rings.maxOfOrNull { r -> r.filterIndexed { i, _ -> i % 2 == 0 }.maxOrNull() ?: 0 } ?: 0

    /** Whether the point is on it. One in a hole is not. */
    public fun holds(x: Double, y: Double): Boolean {
        if (x < left || x > right) return false
        var inside = false
        for (r in rings) {
            var j = r.size - 2
            for (i in r.indices step 2) {
                if (r[i + 1] > y != r[j + 1] > y && x < (r[j] - r[i]) * (y - r[i + 1]) / (r[j + 1] - r[i + 1]) + r[i]) inside = !inside
                j = i
            }
        }
        return inside
    }
}

/** Reads the fields of a protocol buffer one after another. */
private class Fields(private val bytes: ByteArray, private var at: Int = 0, private val end: Int = bytes.size) {
    val more: Boolean get() = at < end
    var field = 0
        private set
    private var type = 0

    fun next() { number().toInt().let { field = it ushr 3; type = it and 7 } }

    fun number(): Long {
        var value = 0L
        for (shift in 0..63 step 7) {
            require(at < end) { "Cut short" }
            val b = bytes[at++].toInt()
            value = value or ((b and 127).toLong() shl shift)
            if (b >= 0) return value
        }
        throw IllegalArgumentException("Not a number")
    }

    fun part(): Fields {
        val size = number()
        require(size in 0..end - at) { "Cut short" }
        return Fields(bytes, at, at + size.toInt()).also { at += size.toInt() }
    }

    fun text() = part().let { String(bytes, it.at, it.end - it.at, Charsets.UTF_8) }

    fun numbers(): IntArray {
        val part = part()
        val all = IntArray(part.end - part.at)
        var n = 0
        while (part.more) all[n++] = part.number().toInt()
        return all.copyOf(n)
    }

    fun skip() {
        when (type) {
            0 -> number()
            1 -> at += 8
            2 -> part()
            5 -> at += 4
            else -> throw IllegalArgumentException("Unknown field")
        }
    }
}

private val LAYERS = setOf("water", "landcover", "building", "mountain_peak")

/** The areas of a vector tile that say what a place looks like. */
public fun areasOf(tile: ByteArray): List<Area> = buildList {
    val all = Fields(tile)
    while (all.more) {
        all.next()
        if (all.field == 3) addAll(layerOf(all.part())) else all.skip()
    }
}

private fun layerOf(layer: Fields): List<Area> {
    var name = ""
    val shapes = mutableListOf<Fields>()
    val keys = mutableListOf<String>()
    val values = mutableListOf<Any?>()
    while (layer.more) {
        layer.next()
        when (layer.field) {
            1 -> name = layer.text()
            2 -> shapes += layer.part()
            3 -> keys += layer.text()
            4 -> values += valueOf(layer.part())
            else -> layer.skip()
        }
    }
    if (name !in LAYERS) return emptyList()
    return shapes.map { shape ->
        var tags = IntArray(0)
        var way = IntArray(0)
        while (shape.more) {
            shape.next()
            when (shape.field) {
                2 -> tags = shape.numbers()
                4 -> way = shape.numbers()
                else -> shape.skip()
            }
        }
        val about = (0 until tags.size - 1 step 2).associate { keys[tags[it]] to values[tags[it + 1]] }
        Area(name, about["class"] as? String ?: "", about["subclass"] as? String, (about["ele"] as? Long)?.toInt(), ringsOf(way))
    }
}

private fun valueOf(value: Fields): Any? {
    var found: Any? = null
    while (value.more) {
        value.next()
        when (value.field) {
            1 -> found = value.text()
            4, 5 -> found = value.number()
            6 -> found = value.number().let { it ushr 1 xor -(it and 1) }
            else -> value.skip()
        }
    }
    return found
}

/** The pen moves by differences: 1 begins a ring, 2 draws a line, 7 closes the ring. */
private fun ringsOf(way: IntArray): List<IntArray> {
    val rings = mutableListOf<MutableList<Int>>()
    var i = 0
    var x = 0
    var y = 0
    while (i < way.size) {
        val command = way[i] and 7
        val times = way[i++] ushr 3
        if (command == 7) continue
        repeat(times) {
            x += way[i].let { it ushr 1 xor -(it and 1) }
            y += way[i + 1].let { it ushr 1 xor -(it and 1) }
            i += 2
            if (command == 1) rings += mutableListOf<Int>()
            rings.last().let { it += x; it += y }
        }
    }
    return rings.map { it.toIntArray() }
}

/** How far around the runner the map is looked at. */
private const val NEAR_M = 250.0
private const val PEAK_M = 1_000.0
private const val HIGH_M = 1_000

/** Where on the map a place is, in tiles. */
private fun Pair<Double, Double>.onMap(): Pair<Double, Double> {
    val n = 1 shl ZOOM
    return (second + 180) / 360 * n to (1 - asinh(tan(Math.toRadians(first))) / PI) / 2 * n
}

private fun tileMeters(lat: Double) = 40_075_016.0 * cos(Math.toRadians(lat)) / (1 shl ZOOM)

/** Points spread evenly over the ground around. */
private fun spotsAround(at: Pair<Double, Double>): List<Pair<Double, Double>> {
    val (x, y) = at.onMap()
    val step = NEAR_M / tileMeters(at.first) / RINGS
    return listOf(x to y) + (1..RINGS).flatMap { r -> List(6 * r) { (2 * PI * it / (6 * r)).let { a -> x + r * step * cos(a) to y + r * step * sin(a) } } }
}

private const val RINGS = 6

/** The squares of the map needed to tell what is around. */
public fun tilesAround(at: Pair<Double, Double>): Set<TileAt> = spotsAround(at).mapTo(LinkedHashSet()) { (x, y) -> TileAt(floor(x).toInt(), floor(y).toInt()) }

/** The scene that looks most like the surroundings of the runner. */
public fun placeOf(at: Pair<Double, Double>, tiles: Map<TileAt, List<Area>>): Place {
    val spots = spotsAround(at)
    fun share(fits: (Area) -> Boolean): Double {
        val areas = tiles.mapValues { (_, all) -> all.filter(fits) }
        return spots.count { (x, y) ->
            val tile = TileAt(floor(x).toInt(), floor(y).toInt())
            areas[tile].orEmpty().any { it.holds((x - tile.x) * EXTENT, (y - tile.y) * EXTENT) }
        } / spots.size.toDouble()
    }
    fun ground(vararg kinds: String) = share { it.layer == "landcover" && it.kind in kinds }
    val water = share { it.layer == "water" && (it.kind == "ocean" || it.kind == "lake") }
    if (water >= .15) return Place.Beach
    if (ground("sand") >= .4) return Place.Desert
    val built = share { it.layer == "building" }
    if (built < .1 && (ground("rock", "ice") >= .25 || peakNear(at, tiles))) return Place.Mount
    if (share { it.layer == "landcover" && (it.kind == "wood" || it.sub == "park") } >= .4) return Place.Forest
    return when {
        // The road of the scenery runs along the sea.
        water >= .04 -> Place.Road
        built >= .06 -> Place.City
        ground("wood", "grass", "farmland", "wetland") >= .4 -> Place.Forest
        else -> Place.Road
    }
}

private fun peakNear(at: Pair<Double, Double>, tiles: Map<TileAt, List<Area>>): Boolean {
    val (x, y) = at.onMap()
    val reach = PEAK_M / tileMeters(at.first)
    return tiles.any { (tile, areas) ->
        areas.any { it.layer == "mountain_peak" && (it.ele ?: 0) >= HIGH_M && it.rings.any { p -> hypot(tile.x + p[0] / EXTENT.toDouble() - x, tile.y + p[1] / EXTENT.toDouble() - y) <= reach } }
    }
}

/** Keeps the scene calm: a new place counts only when it was found several times in a row and the last change is a while ago. */
public class PlaceKeeper {
    private var place: Place? = null
    private var changedAt = 0L
    private var next: Place? = null
    private var times = 0

    /** The new place, or `null` while the scene stays. The first one counts at once. */
    public fun see(found: Place, sec: Long): Place? {
        if (found != next) { next = found; times = 0 }
        times++
        if (place != null && (found == place || times < SURE || sec - changedAt < CALM_SEC)) return null
        place = found
        changedAt = sec
        return found
    }

    private companion object {
        const val SURE = 3
        const val CALM_SEC = 60
    }
}
