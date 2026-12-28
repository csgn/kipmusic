package dev.kipmusic.device

import dev.kipmusic.core.Weather
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** [hours] holds the coming hours when they are known. */
data class Sky(val weather: Weather, val tempC: Double, val hours: List<SkyHour> = emptyList())

/** [at] is the start of the hour in seconds. */
data class SkyHour(val at: Long, val weather: Weather, val tempC: Double)

/** Weather comes from Open-Meteo. The place is rounded to about 1 km before it is sent. */
class WeatherClient(private val get: suspend (String) -> String = { download(it) }) {
    suspend fun now(lat: Double, lon: Double): Sky? = try {
        val place = String.format(Locale.ROOT, "latitude=%.2f&longitude=%.2f", lat, lon)
        val fields = "temperature_2m,weather_code"
        val answer = JSONObject(get("https://api.open-meteo.com/v1/forecast?$place&current=$fields&hourly=$fields&forecast_days=3&timeformat=unixtime"))
        val current = answer.getJSONObject("current")
        Sky(weatherOf(current.getInt("weather_code")), current.getDouble("temperature_2m"), answer.optJSONObject("hourly")?.let(::hoursOf).orEmpty())
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

private fun hoursOf(hourly: JSONObject): List<SkyHour> {
    val times = hourly.getJSONArray("time")
    val temps = hourly.getJSONArray("temperature_2m")
    val codes = hourly.getJSONArray("weather_code")
    // An hour without a value is left out.
    return (0 until times.length()).filter { !temps.isNull(it) && !codes.isNull(it) }.map { SkyHour(times.getLong(it), weatherOf(codes.getInt(it)), temps.getDouble(it)) }
}

/** WMO weather code. */
fun weatherOf(code: Int): Weather = when (code) {
    0, 1 -> Weather.Clear
    2, 3 -> Weather.Cloud
    45, 48 -> Weather.Fog
    in 71..77, 85, 86 -> Weather.Snow
    in 95..99 -> Weather.Storm
    else -> Weather.Rain
}

internal suspend fun download(url: String, agent: String? = null): String = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    if (agent != null) connection.setRequestProperty("User-Agent", agent)
    try {
        connection.inputStream.use { it.reader().readText() }
    } finally {
        connection.disconnect()
    }
}

/** One stretch of rain, storm or snow. [weather] is how it starts. */
data class Wet(val weather: Weather, val from: Long, val to: Long)

private val WetSky = setOf(Weather.Rain, Weather.Storm, Weather.Snow)

fun List<SkyHour>.nextWet(): Wet? {
    val rest = dropWhile { it.weather !in WetSky }
    val first = rest.firstOrNull() ?: return null
    return Wet(first.weather, first.at, rest.takeWhile { it.weather in WetSky }.last().at + 3600)
}
