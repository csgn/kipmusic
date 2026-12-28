package dev.kipmusic.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import dev.kipmusic.core.World
import dev.kipmusic.core.worldOf
import dev.kipmusic.data.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

fun Context.may(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** The last place the phone knows. `null` without permission. */
fun Context.lastPlace(): Pair<Double, Double>? {
    if (!may(Manifest.permission.ACCESS_COARSE_LOCATION) && !may(Manifest.permission.ACCESS_FINE_LOCATION)) return null
    val manager = getSystemService(LocationManager::class.java)
    return try {
        manager.allProviders.mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.elapsedRealtimeNanos }?.let { it.latitude to it.longitude }
    } catch (_: SecurityException) {
        null
    }
}

/** Time, sun and weather. They come from the location or the chosen city. */
class Surroundings(
    settings: Flow<Settings>, scope: CoroutineScope, private val weather: WeatherClient, private val place: () -> Pair<Double, Double>?,
    private val now: () -> Instant = Instant::now,
) {
    private val coords = MutableStateFlow<Pair<Double, Double>?>(null)
    private val phoneZone = MutableStateFlow(ZoneId.systemDefault())
    private val lock = Mutex()
    private var known: Triple<Double, Double, Instant>? = null
    private val _sky = MutableStateFlow<Sky?>(null)
    private val _asked = MutableStateFlow(false)

    val world: StateFlow<World> = combine(settings, coords, phoneZone) { s, at, zone -> worldOf(s.city, s.dst, zone, at, now()) }
        .stateIn(scope, SharingStarted.Eagerly, worldOf(null, Settings().dst, ZoneId.systemDefault(), null, now()))
    private val chosen: StateFlow<Settings> = settings.stateIn(scope, SharingStarted.Eagerly, Settings())

    /** When `null`, the weather is unknown. */
    val sky: StateFlow<Sky?> = _sky.asStateFlow()

    /** The weather was asked for at least once. */
    val asked: StateFlow<Boolean> = _asked.asStateFlow()

    fun localNow(): LocalDateTime = world.value.time(now())

    fun seen(lat: Double, lon: Double) { coords.value = lat to lon }

    /** The weather of one place is asked for every half hour. Weather older than three hours is not shown. */
    suspend fun refresh() = lock.withLock {
        phoneZone.value = ZoneId.systemDefault()
        place()?.let { coords.value = it }
        val city = chosen.value.city
        val at = city?.let { it.lat to it.lon } ?: coords.value
        val old = known
        val moved = at == null || old == null || kotlin.math.abs(old.first - at.first) > .2 || kotlin.math.abs(old.second - at.second) > .2
        val age = old?.let { now().epochSecond - it.third.epochSecond } ?: Long.MAX_VALUE
        if (moved || age > 3 * 3600) _sky.value = null
        if (at != null && (moved || age > 1800)) weather.now(at.first, at.second)?.let {
            _sky.value = it
            known = Triple(at.first, at.second, now())
        }
        _asked.value = true
    }
}
