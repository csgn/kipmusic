package dev.kipmusic.device

import dev.kipmusic.core.Weather
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class Sky(val weather: Weather, val tempC: Double)

/** Weather comes from Open-Meteo. The place is rounded to about 1 km before it is sent. */
class WeatherClient(private val get: suspend (String) -> String = ::download) {
    suspend fun now(lat: Double, lon: Double): Sky? = try {
        val place = String.format(Locale.ROOT, "latitude=%.2f&longitude=%.2f", lat, lon)
        val current = JSONObject(get("https://api.open-meteo.com/v1/forecast?$place&current=temperature_2m,weather_code")).getJSONObject("current")
        Sky(weatherOf(current.getInt("weather_code")), current.getDouble("temperature_2m"))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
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

private suspend fun download(url: String): String = withContext(Dispatchers.IO) {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    try {
        connection.inputStream.use { it.reader().readText() }
    } finally {
        connection.disconnect()
    }
}
