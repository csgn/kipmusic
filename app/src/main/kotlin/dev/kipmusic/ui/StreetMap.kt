package dev.kipmusic.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PointF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.kipmusic.core.Return
import dev.kipmusic.core.Trail
import kotlin.math.hypot
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

/** Free street map, no key and no account. Only pictures of the seen area are downloaded. */
private const val STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val TRAIL = "trail"

private const val ME = "me"

/** The glyphs of the map style. */
private const val FONT = "Noto Sans Bold"
private const val NEAR_ZOOM = 15.5

private fun spot(it: MapPoint) = "[${it.second},${it.first}]"

private fun feature(kind: String, more: String, at: MapPoint) = """{"type":"Feature","properties":{"kind":"$kind"$more},"geometry":{"type":"Point","coordinates":${spot(at)}}}"""

private fun collection(features: List<String>) = """{"type":"FeatureCollection","features":[${features.joinToString(",")}]}"""

/** GeoJSON of a drawn route: its line, its start and its checkpoints, the last of which is the end. */
fun trailJson(trail: Trail): String {
    val line = if (trail.line.size < 2) emptyList() else listOf(
        """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[${trail.line.joinToString(",", transform = ::spot)}]}}""",
    )
    return collection(line + trail.stops.take(1).map { feature("start", "", it) } + trail.checkpoints.map {
        feature(if (it.finish) "end" else "between", ""","icon":"${it.number}","note":${JSONObject.quote(it.note)}""", it.at)
    })
}

/** One map on the screen. It is drawn as a texture, so it turns and is cut together with the phone in the hand. */
private class Street(context: Context, from: MapPoint, zoom: Double, first: MapUi) {
    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var ui = first

    /** What is drawn now, also while a point hangs on the finger. */
    private var drawn: Trail? = null
    private var me: MapPoint? = null

    /** The runner moved the map by hand, it does not run away from the finger. */
    private var free = false
    private val pins = HashSet<String>()
    private var started = false
    private var resumed = false
    private val density = context.resources.displayMetrics.density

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
        view.addOnDidFailLoadingMapListener { ui.onLoaded(false) }
        view.getMapAsync { map ->
            this.map = map
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            // The place may have been known before the map was.
            view.post { if (!ui.near) whole(false) else ui.here?.let { map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(it.first, it.second), NEAR_ZOOM)) } }
            map.addOnMapClickListener { at -> ui.touch?.add(at.latitude to at.longitude); true }
            map.addOnCameraMoveStartedListener { if (it == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) free = true }
            map.setStyle(Style.Builder().fromUri(STYLE)) { style ->
                style.addSource(GeoJsonSource(TRAIL, collection(emptyList())))
                style.addSource(GeoJsonSource(ME, collection(emptyList())))
                layers(style)
                this.style = style
                draw(ui.trail)
                place()
                ui.onLoaded(true)
            }
        }
        view.setOnTouchListener(Finger())
    }

    private fun layers(style: Style) {
        style.addLayer(
            LineLayer("$TRAIL-line", TRAIL).withProperties(
                PropertyFactory.lineWidth(5f), PropertyFactory.lineColor(TRAIL_LINE), PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
        fun only(name: String) = Expression.eq(Expression.get("kind"), Expression.literal(name))
        fun dot(id: String, source: String, size: Float, color: Int, edge: Float) = CircleLayer(id, source).withProperties(
            PropertyFactory.circleRadius(size), PropertyFactory.circleColor(color), PropertyFactory.circleStrokeWidth(edge), PropertyFactory.circleStrokeColor(-1),
        )
        style.addLayer(dot("$TRAIL-start", TRAIL, 8f, TrailStart.toArgb(), 2.5f).withFilter(only("start")))
        style.addLayer(dot("$ME-halo", ME, 20f, HERE, 0f).withProperties(PropertyFactory.circleOpacity(.22f)))
        style.addLayer(dot("$ME-dot", ME, 7f, HERE, 3f))
        style.addImage(FLAG_PIN, flagPin(density))
        fun pins(name: String, below: Float) = SymbolLayer("$TRAIL-$name", TRAIL).withProperties(
            PropertyFactory.iconAllowOverlap(true), PropertyFactory.iconIgnorePlacement(true),
            // The plan stands below its point and gives way where there is no room.
            PropertyFactory.textField(Expression.get("note")), PropertyFactory.textFont(arrayOf(FONT)), PropertyFactory.textSize(13f), PropertyFactory.textOptional(true),
            PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP), PropertyFactory.textOffset(arrayOf(0f, below)),
            PropertyFactory.textColor(0xFF10131A.toInt()), PropertyFactory.textHaloColor(-1), PropertyFactory.textHaloWidth(1.8f),
        ).withFilter(only(name))
        style.addLayer(pins("between", 1.4f).withProperties(PropertyFactory.iconImage(Expression.get("icon"))))
        style.addLayer(pins("end", .4f).withProperties(PropertyFactory.iconImage(FLAG_PIN), PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM)))
    }

    private fun draw(trail: Trail) {
        val style = style ?: return
        if (trail == drawn) return
        drawn = trail
        for (point in trail.checkpoints) if (!point.finish && pins.add("${point.number}")) style.addImage("${point.number}", numberPin("${point.number}", density))
        style.getSourceAs<GeoJsonSource>(TRAIL)?.setGeoJson(trailJson(trail))
    }

    /** Draws the runner. */
    private fun place() {
        val style = style ?: return
        val here = ui.here
        if (here == me) return
        me = here
        style.getSourceAs<GeoJsonSource>(ME)?.setGeoJson(collection(listOfNotNull(here?.let { feature(ME, "", it) })))
    }

    private fun whole(slow: Boolean) {
        val map = map ?: return
        val all = (ui.trail.line + listOfNotNull(ui.here)).distinct()
        if (ui.trail.line.isEmpty() || all.size < 2) return
        val edge = (52 * density).toInt()
        val to = CameraUpdateFactory.newLatLngBounds(LatLngBounds.Builder().includes(all.map { LatLng(it.first, it.second) }).build(), edge)
        if (slow) map.animateCamera(to) else map.moveCamera(to)
    }

    fun show(next: MapUi) {
        val old = ui
        ui = next
        // The answer of the streets does not take the point off the finger.
        if (held == null) draw(next.trail)
        place()
        val here = next.here
        val asked = next.near != old.near || next.asked != old.asked
        if (asked) free = false
        val found = here != null && (old.here == null || next.fixed && !old.fixed)
        when {
            !next.near -> if (asked || found && !free) whole(true)
            here == null || free -> Unit
            // While a route is drawn the map comes to the runner once, during a run it stays with the runner.
            asked || found -> map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(here.first, here.second), NEAR_ZOOM))
            next.touch == null && here != old.here -> map?.animateCamera(CameraUpdateFactory.newLatLng(LatLng(here.first, here.second)))
        }
    }

    /** The point under the finger. */
    private var held: Int? = null

    /** A touch on a point picks it, dragging moves it. Everywhere else the finger moves the map. */
    private inner class Finger : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var moving = false
        private val slop = ViewConfiguration.get(view.context).scaledTouchSlop

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: View, event: MotionEvent): Boolean {
            val map = map ?: return false
            val touch = ui.touch ?: return false
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val points = ui.trail.stops.mapIndexed { i, it ->
                    val at = map.projection.toScreenLocation(LatLng(it.first, it.second))
                    // The finish is touched at its flag, above the place it stands on.
                    at.x to if (i == ui.trail.stops.lastIndex && ui.trail.home == Return.None) at.y - 22 * density else at.y
                }
                held = grabbed(points, event.x, event.y, 28 * density, if (ui.fixed) 1 else 0)
                downX = event.x
                downY = event.y
                moving = false
                if (held != null) v.parent?.requestDisallowInterceptTouchEvent(true)
                return held != null
            }
            val index = held ?: return false
            val stop = ui.trail.stops.getOrNull(index)
            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(event.x - downX, event.y - downY) > slop) moving = true
                    if (moving && stop != null) draw(ui.trail.moved(index, under(map, stop, event)))
                }
                MotionEvent.ACTION_UP -> {
                    held = null
                    if (!moving) touch.pick(index) else if (stop != null) touch.move(index, under(map, stop, event))
                }
                MotionEvent.ACTION_CANCEL -> { held = null; draw(ui.trail) }
            }
            return true
        }

        /** The point keeps its distance to the finger, it does not jump under it. */
        private fun under(map: MapLibreMap, stop: MapPoint, event: MotionEvent): MapPoint {
            val was = map.projection.toScreenLocation(LatLng(stop.first, stop.second))
            return map.projection.fromScreenLocation(PointF(was.x + event.x - downX, was.y + event.y - downY)).let { it.latitude to it.longitude }
        }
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
        style = null
        map = null
        view.onDestroy()
    }

    private companion object {
        const val HERE = 0xFF0A84FF.toInt()
        const val FLAG_PIN = "finish"
    }
}

/** [from] is the middle of the map while neither a route nor the runner is known, [sure] says it is about where the runner is. */
@Composable
fun StreetMap(from: MapPoint, sure: Boolean, ui: MapUi) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val street = remember {
        val middle = if (ui.near) ui.here else ui.trail.stops.firstOrNull()
        Street(context, middle ?: ui.trail.stops.firstOrNull() ?: from, if (ui.near && ui.here != null) NEAR_ZOOM else if (sure || ui.trail.stops.isNotEmpty()) 14.5 else 10.0, ui)
    }
    DisposableEffect(owner) {
        val watcher = LifecycleEventObserver { _, event -> if (event != Lifecycle.Event.ON_DESTROY) street.follow(event.targetState) }
        owner.lifecycle.addObserver(watcher)
        onDispose {
            owner.lifecycle.removeObserver(watcher)
            street.close()
        }
    }
    AndroidView({ street.view }, Modifier.fillMaxSize()) { street.show(ui) }
}
