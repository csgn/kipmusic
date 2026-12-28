package dev.kipmusic.device

import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.Locale

/** The service allows one question a second. */
private const val PAUSE_MS = 1_100L

/** A place farther from the next street than this is in the water or on a field. */
private const val FAR_M = 150.0

/** The service wants every program to give itself a name of its own. */
private const val AGENT = "runners-route-planner/1.0 (Android)"

/** Ways along streets and paths for walkers, from the free OpenStreetMap service of FOSSGIS. Only the two places are sent. */
class StreetClient(private val clockMs: () -> Long = SystemClock::elapsedRealtime, private val get: suspend (String) -> String = { download(it, AGENT) }) {
    private val turn = Mutex()
    private var free = Long.MIN_VALUE

    /** `null` when no street joins the places or the service does not answer. */
    suspend fun between(from: Pair<Double, Double>, to: Pair<Double, Double>): List<Pair<Double, Double>>? = turn.withLock {
        (free - clockMs()).let { if (it > 0) delay(it) }
        free = clockMs() + PAUSE_MS
        try {
            val places = listOf(from, to).joinToString(";") { "%.5f,%.5f".format(Locale.ROOT, it.second, it.first) }
            val answer = JSONObject(get("https://routing.openstreetmap.de/routed-foot/route/v1/foot/$places?overview=full&geometries=geojson"))
            val ends = answer.getJSONArray("waypoints")
            val line = answer.getJSONArray("routes").getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates")
            if ((0 until ends.length()).any { ends.getJSONObject(it).getDouble("distance") > FAR_M }) null
            else List(line.length()) { i -> line.getJSONArray(i).let { it.getDouble(1) to it.getDouble(0) } }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
