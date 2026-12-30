package dev.kipmusic.device

import dev.kipmusic.core.Area
import dev.kipmusic.core.Place
import dev.kipmusic.core.PlaceKeeper
import dev.kipmusic.core.TileAt
import dev.kipmusic.core.areasOf
import dev.kipmusic.core.metersBetween
import dev.kipmusic.core.placeOf
import dev.kipmusic.core.tilesAround
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.coroutines.CoroutineContext

private const val MAP = "https://tiles.openfreemap.org/planet"
private const val TILE_LIMIT = 8_000_000

/** Without internet the map is asked for again after this time. */
private const val RETRY_MS = 60_000L

/** The surroundings are looked at again after this way. */
private const val STEP_M = 40.0

/** Tells from the map what it looks like around the runner. Only the squares of the map are asked for, the place itself stays on the phone. */
class PlaceFinder(
    private val clockMs: () -> Long, private val work: CoroutineContext = Dispatchers.Default, private val get: suspend (String) -> ByteArray = { readWeb(it, TILE_LIMIT) },
) {
    /** The address of the tiles changes with every new map. */
    private var address: String? = null
    private var failedAt: Long? = null
    private val known = object : LinkedHashMap<TileAt, List<Area>>(16, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<TileAt, List<Area>>) = size > KEPT
    }

    private suspend fun tile(at: TileAt): List<Area> = known[at] ?: run {
        val url = address ?: JSONObject(String(get(MAP))).getJSONArray("tiles").getString(0).also { address = it }
        val bytes = get(url.replace("{z}/{x}/{y}", at.path))
        withContext(work) { areasOf(bytes) }.also { known[at] = it }
    }

    /** `null` when the map cannot be had now. */
    suspend fun at(place: Pair<Double, Double>): Place? {
        failedAt?.let { if (clockMs() - it < RETRY_MS) return null }
        return try {
            val tiles = tilesAround(place).associateWith { tile(it) }
            failedAt = null
            withContext(work) { placeOf(place, tiles) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            address = null
            failedAt = clockMs()
            null
        }
    }

    /** Tells every new place of the [run] while [auto] is on. */
    suspend fun follow(run: Flow<RunNow?>, auto: Flow<Boolean>, onPlace: suspend (Place) -> Unit) {
        var id: Long? = null
        var keeper = PlaceKeeper()
        var last: Pair<Double, Double>? = null
        combine(run, auto) { now, on -> now?.takeIf { on } }.distinctUntilChanged { a, b -> a?.id == b?.id && a?.at == b?.at }.conflate().collect { now ->
            if (now?.id != id) {
                id = now?.id
                keeper = PlaceKeeper()
                last = null
            }
            val at = now?.at ?: return@collect
            if (last?.let { metersBetween(it.first, it.second, at.first, at.second) < STEP_M } == true) return@collect
            val found = at(at) ?: return@collect
            last = at
            keeper.see(found, now.elapsedSec)?.let { onPlace(it) }
        }
    }

    private companion object {
        /** The runner may turn back soon. */
        const val KEPT = 6
    }
}
