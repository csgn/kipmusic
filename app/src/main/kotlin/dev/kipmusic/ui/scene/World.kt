package dev.kipmusic.ui.scene

import org.json.JSONArray
import org.json.JSONObject

/** A polygon: x0, y0, x1, y1, ... */
typealias Poly = DoubleArray

class Sprite(val color: String, val points: Poly, val width: Double)
class Thing(val name: String, val layer: Int, val x: Double, val y: Double, val scale: Double)
class Decal(val layer: Int, val color: String, val points: Poly, val opacity: String?)
class Ridge(val color: String, val layer: Int, val points: Poly)
class Band(val y: Double, val color: String)
class Far(val name: String, val azimuth: Double, val scale: Double)
class Near(val name: String, val x: Double, val z: Double, val scale: Double)
class Wall(val from: Double, val to: Double, val z: Double, val low: Double, val high: Double, val color: String)
class Puddle(val layer: Int, val x: Double, val y: Double, val r: Double, val r2: Double)

class PlaceMap(
    val ground: String,
    val sea: Boolean,
    val road: Boolean,
    val azimuth: Double,
    val ridges: List<Ridge>,
    val bands: List<Band>,
    val far: List<Far>,
    val side: List<Thing>,
    val decals: List<Decal>,
    val roadDecals: List<Decal>,
    val near: List<Near>,
    val walls: List<Wall>,
    val facades: Boolean,
)

class Swatch(val color: Int, val snow: Double)
class Tint(val multiply: DoubleArray, val add: Int, val amount: Double, val lit: Double)
class WeatherLook(val gray: Double, val sun: Double, val cloud: Double)

/** `assets/scene/world.json`: map and colours of the places. Both cameras read it. */
class World(json: String) {
    private val root = JSONObject(json)

    val sprites: Map<String, List<Sprite>> = root.getJSONObject("SPR").entries { it.jsonArray { s ->
        Sprite(s.getString(0), s.getJSONArray(1).poly(), s.optDouble(2, 0.0))
    } }
    val shadows: Map<String, Poly> = root.getJSONObject("SHD").entries { (it as JSONArray).poly() }
    val palm: List<Poly> = root.getJSONArray("PALM").map { (it as JSONArray).poly() }
    val cloud = poly("CLOUD")
    val hills = listOf(poly("HILL"), poly("HILL2"))
    val stars = listOf(poly("STAR"), poly("STAR2"))
    val tracks: List<DoubleArray> = root.getJSONArray("TRK").map { (it as JSONArray).doubles() }
    val steps: List<DoubleArray> = root.getJSONArray("FOOT").map { (it as JSONArray).doubles() }
    private val city = root.getJSONArray("CITY").jsonArray { Wall(it.getDouble(0), it.getDouble(1), it.getDouble(2), 0.0, it.getDouble(3), it.getString(4)) }

    val places: Map<String, PlaceMap> = root.getJSONObject("PLACES").entries { value ->
        val p = value as JSONObject
        val wall = p.optJSONArray("wall")
        val facades = wall != null && wall.getJSONArray(0).length() == 5
        PlaceMap(
            ground = p.getString("ground"),
            sea = p.optInt("sea") == 1,
            road = p.optInt("car") == 1,
            azimuth = p.optDouble("az", 1.05),
            ridges = p.list("prof") { Ridge(it.getString(0), it.getInt(1), it.getJSONArray(2).poly()) },
            bands = p.list("bands") { Band(it.getDouble(0), it.getString(1)) },
            far = p.list("sky") { Far(it.getString(0), it.getDouble(1), it.getDouble(2)) },
            side = p.list("side") { Thing(it.getString(0), it.getInt(1), it.getDouble(2), it.getDouble(3), it.getDouble(4)) },
            decals = p.list("dec") { Decal(it.getInt(0), it.getString(1), it.getJSONArray(2).poly(), it.optString(3).ifEmpty { null }) },
            roadDecals = p.list("pdec") { Decal(0, it.getString(0), it.getJSONArray(1).poly(), null) },
            near = p.list("pov") { Near(it.getString(0), it.getDouble(1), it.getDouble(2), it.getDouble(3)) },
            walls = when {
                facades -> city
                else -> p.list("wall") { Wall(it.getDouble(0), it.getDouble(1), it.getDouble(2), it.getDouble(3), it.getDouble(4), it.getString(5)) }
            },
            facades = facades,
        )
    }
    val sidePuddles: Map<String, List<Puddle>> = root.getJSONObject("PUDS").entries { it.jsonArray { p ->
        Puddle(p.getInt(0), p.getDouble(1), p.getDouble(2), p.getDouble(3), p.getDouble(3) * .16)
    } }
    val eyePuddles: Map<String, List<Puddle>> = root.getJSONObject("PUDP").entries { it.jsonArray { p ->
        Puddle(0, p.getDouble(0), p.getDouble(1), p.getDouble(2), p.getDouble(3))
    } }

    val swatches: Map<String, Map<String, Swatch>> = root.getJSONObject("PAL").entries { swatches(it) }
    val common: Map<String, Swatch> = swatches(root.getJSONObject("PALX"))
    val tints: Map<String, Tint> = root.getJSONObject("TINT").entries {
        it as JSONArray
        Tint(it.getJSONArray(0).doubles(), it.getString(1).rgb(), it.getDouble(2), it.getDouble(3))
    }
    val wetGrounds: Map<String, List<String>> = root.getJSONObject("WETK").entries { v -> (v as JSONArray).map { it as String } }

    /** Colours of a phase of the day. `star` is a number. */
    val times: Map<String, Map<String, Int>> = root.getJSONObject("TIMES").entries { v ->
        (v as JSONObject).entries { it as? String }.mapNotNull { (k, c) -> c?.let { k to it.rgb() } }.toMap()
    }
    val stars2: Map<String, Double> = root.getJSONObject("TIMES").entries { (it as JSONObject).getDouble("star") }
    val weathers: Map<String, WeatherLook> = root.getJSONObject("WX").entries {
        it as JSONArray
        WeatherLook(it.getDouble(1), it.getDouble(2), it.getDouble(3))
    }

    private fun poly(key: String) = root.getJSONArray(key).poly()

    private companion object {
        fun swatches(value: Any): Map<String, Swatch> = (value as JSONObject).entries {
            it as JSONArray
            Swatch(it.getString(0).rgb(), it.getDouble(1))
        }

        fun <T> JSONObject.entries(read: (Any) -> T): Map<String, T> = keys().asSequence().associateWith { read(get(it)) }
        fun <T> JSONArray.map(read: (Any) -> T): List<T> = List(length()) { read(get(it)) }
        fun <T> Any.jsonArray(read: (JSONArray) -> T): List<T> = (this as JSONArray).map { read(it as JSONArray) }
        fun <T> JSONObject.list(key: String, read: (JSONArray) -> T): List<T> = optJSONArray(key)?.jsonArray(read).orEmpty()
        fun JSONArray.doubles() = DoubleArray(length()) { getDouble(it) }
        fun JSONArray.poly(): Poly = DoubleArray(length() * 2) { getJSONArray(it / 2).getDouble(it % 2) }
        fun String.rgb(): Int = 0xFF000000.toInt() or removePrefix("#").toInt(16)
    }
}
