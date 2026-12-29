package dev.kipmusic.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import dev.kipmusic.core.World
import dev.kipmusic.core.worldOf
import dev.kipmusic.data.Settings
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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

/** A place the phone was at. Only an [exact] one is good enough for the start of a route, any other tells about where it is. */
data class Here(val at: Pair<Double, Double>, val exact: Boolean)

/** A last place older than this may be another one by now. */
private const val FRESH_NS = 120_000_000_000L

/** An exact place is not replaced by a rough one for this long. */
private const val KEEP_NS = 30_000_000_000L
internal const val EXACT_M = 50f

/** Where the phone is, as long as somebody looks. The first answer may be old or rough, better ones follow. Nothing comes without permission. */
fun Context.places(): Flow<Here> = callbackFlow {
    val manager = getSystemService(LocationManager::class.java)
    var last: Location? = null
    fun Location.off() = if (hasAccuracy()) accuracy else Float.MAX_VALUE
    val listener = LocationListenerCompat { new ->
        val age = SystemClock.elapsedRealtimeNanos() - new.elapsedRealtimeNanos
        val old = last
        val better = old == null || new.off() <= maxOf(EXACT_M, old.off()) || new.elapsedRealtimeNanos - old.elapsedRealtimeNanos > KEEP_NS
        if (better) {
            last = new
            trySend(Here(new.latitude to new.longitude, new.off() <= EXACT_M && age < FRESH_NS))
        }
    }
    if (may(Manifest.permission.ACCESS_COARSE_LOCATION) || may(Manifest.permission.ACCESS_FINE_LOCATION)) {
        // Each of them may be silent: satellites indoors, the others on a phone without the services for them.
        val providers = listOf("fused", LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in manager.allProviders }
        val known = providers.mapNotNull { try { manager.getLastKnownLocation(it) } catch (_: SecurityException) { null } }
        known.maxByOrNull { it.elapsedRealtimeNanos }?.let(listener::onLocationChanged)
        val request = LocationRequestCompat.Builder(2_000).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build()
        for (provider in providers) try {
            LocationManagerCompat.requestLocationUpdates(manager, provider, request, listener, Looper.getMainLooper())
        } catch (_: SecurityException) {
            // Satellites are not for an approximate permission.
        }
    }
    awaitClose { manager.removeUpdates(listener) }
}

/** Time, sun and weather. They come from the location or the chosen city. */
class Surroundings(
    settings: Flow<Settings>, scope: CoroutineScope, private val weather: WeatherClient, private val place: () -> Pair<Double, Double>?,
    private val nameOf: suspend (Double, Double) -> String?,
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

    private var named: Pair<Double, Double>? = null
    private val _name = MutableStateFlow<String?>(null)

    /** What the place is called. `null` when nobody could tell. */
    val name: StateFlow<String?> = _name.asStateFlow()

    /** The weather was asked for at least once. */
    val asked: StateFlow<Boolean> = _asked.asStateFlow()

    fun localNow(): LocalDateTime = world.value.time(now())

    fun seen(lat: Double, lon: Double) { coords.value = lat to lon }

    /** Asks what the place of the runner is called after about 300 metres. A chosen city does not count here, the runner is where the phone is. */
    private suspend fun name() {
        val at = coords.value ?: return
        val old = named
        if (old != null && abs(old.first - at.first) < .003 && abs(old.second - at.second) < .003) return
        fun rough(v: Double) = Math.round(v * 1000) / 1000.0
        _name.value = nameOf(rough(at.first), rough(at.second))
        named = at.takeIf { _name.value != null }
    }

    /** The weather of one place is asked for every half hour. Weather older than three hours is not shown. */
    suspend fun refresh() = lock.withLock {
        phoneZone.value = ZoneId.systemDefault()
        place()?.let { coords.value = it }
        val city = chosen.value.city
        val at = city?.let { it.lat to it.lon } ?: coords.value
        val old = known
        val moved = at == null || old == null || abs(old.first - at.first) > .2 || abs(old.second - at.second) > .2
        val age = old?.let { now().epochSecond - it.third.epochSecond } ?: Long.MAX_VALUE
        if (moved || age > 3 * 3600) _sky.value = null
        if (at != null && (moved || age > 1800)) weather.now(at.first, at.second)?.let {
            _sky.value = it
            known = Triple(at.first, at.second, now())
        }
        _asked.value = true
        name()
    }
}

/** The two smallest places of an address, such as a district and its city. */
fun placeText(at: Address): String? =
    listOfNotNull(at.subLocality, at.locality, at.subAdminArea, at.adminArea).filter { it.isNotBlank() }.distinct().take(2).joinToString().ifEmpty { null }

/** Asks the phone's own address service, which may ask its maker's server. `null` when there is none or it does not answer. */
suspend fun Context.placeName(lat: Double, lon: Double): String? {
    if (!Geocoder.isPresent()) return null
    val coder = Geocoder(this, Locale.getDefault())
    val found = withTimeoutOrNull(10_000) {
        if (Build.VERSION.SDK_INT >= 33) suspendCancellableCoroutine { wait ->
            coder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { if (wait.isActive) wait.resume(addresses.firstOrNull()) }
                override fun onError(errorMessage: String?) { if (wait.isActive) wait.resume(null) }
            })
        } else withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            try { coder.getFromLocation(lat, lon, 1)?.firstOrNull() } catch (_: IOException) { null }
        }
    }
    return found?.let(::placeText)
}
