package dev.kipmusic.ui

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource

/** Free street map, no key and no account. Only pictures of the seen area are downloaded, the points stay on the phone. */
private const val STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val TRAIL = "trail"

/** GeoJSON of a drawn route: its line and its points, which are named start, end and between. */
fun trailJson(points: List<MapPoint>): String {
    fun spot(it: MapPoint) = "[${it.second},${it.first}]"
    val line = if (points.size < 2) emptyList() else listOf(
        """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[${points.joinToString(",", transform = ::spot)}]}}""",
    )
    val spots = points.mapIndexed { i, it ->
        val kind = if (i == 0) "start" else if (i == points.lastIndex) "end" else "between"
        """{"type":"Feature","properties":{"kind":"$kind"},"geometry":{"type":"Point","coordinates":${spot(it)}}}"""
    }
    return """{"type":"FeatureCollection","features":[${(line + spots).joinToString(",")}]}"""
}

/** One map on the screen. It is drawn as a texture, so it turns and is cut together with the phone in the hand. */
private class Street(context: Context, from: MapPoint, zoom: Double, points: List<MapPoint>, val touch: (MapPoint) -> Unit, loaded: (Boolean) -> Unit) {
    private var source: GeoJsonSource? = null
    private var shown = points
    private var started = false
    private var resumed = false

    val view: MapView = run {
        MapLibre.getInstance(context)
        MapView(
            context,
            MapLibreMapOptions.createFromAttributes(context).textureMode(true).compassEnabled(false).logoEnabled(false).attributionEnabled(false)
                .camera(CameraPosition.Builder().target(LatLng(from.first, from.second)).zoom(zoom).build()),
        )
    }

    init {
        view.onCreate(null)
        view.addOnDidFailLoadingMapListener { loaded(false) }
        view.getMapAsync { map ->
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            if (points.size > 1) {
                val all = LatLngBounds.Builder().includes(points.map { LatLng(it.first, it.second) }).build()
                val edge = (40 * context.resources.displayMetrics.density).toInt()
                view.post { map.moveCamera(CameraUpdateFactory.newLatLngBounds(all, edge)) }
            }
            map.addOnMapClickListener { touch(it.latitude to it.longitude); true }
            map.setStyle(Style.Builder().fromUri(STYLE)) { style ->
                val fresh = GeoJsonSource(TRAIL, trailJson(shown))
                style.addSource(fresh)
                val line = PropertyFactory.lineWidth(5f)
                style.addLayer(
                    LineLayer("$TRAIL-line", TRAIL).withProperties(
                        line, PropertyFactory.lineColor(LINE), PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    ),
                )
                val kind = Expression.get("kind")
                fun dots(name: String, size: Float, color: Int) = CircleLayer("$TRAIL-$name", TRAIL).withProperties(
                    PropertyFactory.circleRadius(size), PropertyFactory.circleColor(color), PropertyFactory.circleStrokeWidth(2.5f), PropertyFactory.circleStrokeColor(WHITE),
                ).withFilter(Expression.eq(kind, Expression.literal(name)))
                style.addLayer(dots("between", 4.5f, LINE))
                style.addLayer(dots("end", 8f, TrailEnd.toArgb()))
                style.addLayer(dots("start", 8f, TrailStart.toArgb()))
                source = fresh
                loaded(true)
            }
        }
    }

    fun show(points: List<MapPoint>) {
        if (points == shown) return
        shown = points
        source?.setGeoJson(trailJson(points))
    }

    /** The map wants to be told each step of the screen's life once and in order. */
    fun follow(state: Lifecycle.State) {
        if (state >= Lifecycle.State.STARTED && !started) { view.onStart(); started = true }
        if (state >= Lifecycle.State.RESUMED && !resumed) { view.onResume(); resumed = true }
        if (state < Lifecycle.State.RESUMED && resumed) { view.onPause(); resumed = false }
        if (state < Lifecycle.State.STARTED && started) { view.onStop(); started = false }
    }

    fun close() {
        follow(Lifecycle.State.CREATED)
        source = null
        view.onDestroy()
    }

    private companion object {
        const val LINE = 0xFF2F5BEA.toInt()
        const val WHITE = -1
    }
}

/** [from] is the middle of the map while no route is drawn, [near] says it is where the runner is. */
@Composable
fun StreetMap(from: MapPoint, near: Boolean, points: List<MapPoint>, onTouch: (MapPoint) -> Unit, onLoaded: (Boolean) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val touch by rememberUpdatedState(onTouch)
    val loaded by rememberUpdatedState(onLoaded)
    val street = remember { Street(context, points.firstOrNull() ?: from, if (near || points.isNotEmpty()) 14.5 else 10.0, points, { touch(it) }, { loaded(it) }) }
    DisposableEffect(owner) {
        val watcher = LifecycleEventObserver { _, event -> if (event != Lifecycle.Event.ON_DESTROY) street.follow(event.targetState) }
        owner.lifecycle.addObserver(watcher)
        onDispose {
            owner.lifecycle.removeObserver(watcher)
            street.close()
        }
    }
    AndroidView({ street.view }, Modifier.fillMaxSize()) { street.show(points) }
}
