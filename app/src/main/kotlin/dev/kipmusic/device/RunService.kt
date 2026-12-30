package dev.kipmusic.device

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings.Global
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import dev.kipmusic.Graph
import dev.kipmusic.R
import dev.kipmusic.core.Weather
import dev.kipmusic.core.textOn
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Settings
import dev.kipmusic.graph
import dev.kipmusic.localized
import dev.kipmusic.ui.scene.NoteArt
import dev.kipmusic.ui.scene.accentOn
import dev.kipmusic.ui.stop
import java.time.Instant
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The keys of the run notification. */
enum class RunKey(@StringRes val label: Int) {
    Pause(R.string.pause_run),
    Resume(R.string.resume_run),
    PauseMusic(R.string.pause_music),
    PlayMusic(R.string.play_music),
    Previous(R.string.previous_song),
    Next(R.string.next_song),
}

private val Steps = listOf(R.id.note_step0, R.id.note_step1, R.id.note_step2, R.id.note_step3, R.id.note_step4, R.id.note_step5, R.id.note_step6, R.id.note_step7)

/** The time from which the clock of the notification counts, so that it shows the time of the run without the breaks. */
private fun RunNow.begun() = SystemClock.elapsedRealtime() - activeSec * 1000

/**
 * Distance, time, pace, goal and the song in the scenery of the run, with keys for the run and the [music].
 * The runner of [art] crosses the picture with the goal and runs while [moving].
 */
fun runNote(
    words: Context, settings: Settings, now: RunNow, music: PlayerUi, art: NoteArt?, moving: Boolean = true, begun: Long = now.begun(),
): NotificationCompat.Builder {
    val units = settings.units(words.resources.configuration.locales[0])
    val percent = now.percent
    val distance = "${units.distance(now.meters)} ${units.distanceName}"
    val rate = listOfNotNull("${units.rate(now.meters, now.activeSec)} ${units.rateName}", percent?.let { words.getString(R.string.percent, it) }).joinToString()
    val song = music.song?.let { listOf(it.title.ifEmpty { words.getString(R.string.music) }, it.artist).filter(String::isNotEmpty).joinToString() }

    fun RemoteViews.key(id: Int, key: RunKey, icon: Int? = null) {
        val press = Intent(words, RunService::class.java).setAction(key.name)
        setOnClickPendingIntent(id, PendingIntent.getService(words, 0, press, PendingIntent.FLAG_IMMUTABLE))
        setContentDescription(id, words.getString(key.label))
        icon?.let { setImageViewResource(id, it) }
    }

    fun RemoteViews.show(id: Int, on: Boolean) = setViewVisibility(id, if (on) View.VISIBLE else View.GONE)

    val stop = now.stop(words.resources, units)?.let { (text, far) -> listOfNotNull(far, text).joinToString() }

    val hold = if (now.paused) RunKey.Resume else RunKey.Pause

    val accent = accentOn(settings.theme.accent)

    /** What the open and the closed form have in common. */
    fun form(@LayoutRes layout: Int) = RemoteViews(words.packageName, layout).apply {
        setTextViewText(R.id.note_distance, distance)
        setTextViewText(R.id.note_rate, rate)
        setTextViewText(R.id.note_stop, stop.orEmpty())
        show(R.id.note_stop_row, stop != null)
        setChronometer(R.id.note_time, begun, null, !now.paused)
        key(R.id.note_hold, hold)
        setImageViewResource(R.id.note_hold_icon, if (now.paused) R.drawable.note_go else R.drawable.note_hold)
        setInt(R.id.note_hold_back, "setColorFilter", accent)
        setInt(R.id.note_hold_icon, "setColorFilter", 0xFF000000.toInt() or textOn(accent and 0xFFFFFF))
        show(R.id.note_play, song != null)
        if (music.playing) key(R.id.note_play, RunKey.PauseMusic, R.drawable.note_pause) else key(R.id.note_play, RunKey.PlayMusic, R.drawable.note_play)
    }

    // There is only one line beside the time. On a route the checkpoint is needed more than the pace.
    val closed = form(R.layout.note_run_small).apply { show(R.id.note_rate, stop == null) }
    val open = form(R.layout.note_run).apply {
        for (id in listOf(R.id.note_song, R.id.note_previous, R.id.note_next)) show(id, song != null)
        setTextViewText(R.id.note_song, song.orEmpty())
        key(R.id.note_previous, RunKey.Previous)
        key(R.id.note_next, RunKey.Next)

        val part = percent?.let { (it / 100f).coerceIn(0f, 1f) }
        // The room before the runner is one part of this many.
        setFloat(R.id.note_track, "setWeightSum", 1 / (part ?: .5f).coerceAtLeast(.001f))
        val runs = moving && !now.paused
        show(R.id.note_runner, art != null && runs)
        show(R.id.note_still, art != null && !runs)
        if (art != null) {
            setImageViewBitmap(R.id.note_scene, art.road(part))
            if (runs) Steps.forEachIndexed { i, id -> setImageViewBitmap(id, art.steps[i]) }
            else setImageViewBitmap(R.id.note_still, if (now.paused) art.still else art.steps[0])
            setInt(R.id.note_runner, "setFlipInterval", NoteArt.FRAME_MS)
        }
    }
    // A watch and the like show the plain texts.
    return notification(words, Channel.Run, "$distance, ${timeText(now.activeSec)}", stop ?: rate, OPEN_RUN)
        .setSubText(words.getString(if (now.paused) R.string.run_break else R.string.run_in_progress))
        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
        .setCustomContentView(closed)
        .setCustomBigContentView(open)
        .setOngoing(true)
}

/** Stays open during a run and gets the location with the screen off. Without the permission only time is measured. */
class RunService : Service() {
    private val scope = MainScope()

    /** Nothing of the closed service works on, the picture being drawn included. */
    internal val ended get() = scope.coroutineContext.job.isCompleted
    private lateinit var graph: Graph
    private var ticking: Job? = null
    private var listening = false
    private val listener = LocationListenerCompat {
        graph.run.fix(it.latitude, it.longitude, if (it.hasAccuracy()) it.accuracy else Float.MAX_VALUE)
        graph.surroundings.seen(it.latitude, it.longitude)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        graph = (this as Context).graph
    }

    /** The last notification, shown again when the service is started once more. */
    private var shown: Notification? = null

    /** What the notification has to follow at once. */
    private data class Look(val paused: Boolean?, val next: Int?, val reached: Int?, val own: Pair<Long?, Boolean>, val other: Pair<Long?, Boolean>, val art: NoteArt?)

    private fun look() = Look(
        graph.run.now.value?.paused,
        graph.run.now.value?.next?.number,
        graph.run.now.value?.reached?.number,
        graph.player.ui.value.run { song?.id to playing },
        graph.other.now.value.ui.run { song?.id to playing },
        art.value,
    )

    /** A key pressed on a notification that outlived its run does nothing. */
    private fun pressed(key: RunKey) {
        when {
            ticking == null -> stopSelf()
            key == RunKey.Pause -> if (graph.run.now.value?.paused == false) graph.run.pause()
            key == RunKey.Resume -> graph.run.resume()
            else -> scope.launch {
                val music = if (otherHeard(graph.store.settings.first().otherApp, graph.player.ui.value)) graph.other else graph.player
                when (key) {
                    RunKey.Next -> music.next()
                    RunKey.Previous -> music.previous()
                    else -> music.toggle()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        RunKey.entries.find { it.name == intent?.action }?.let {
            pressed(it)
            return START_NOT_STICKY
        }
        val fine = may(Manifest.permission.ACCESS_FINE_LOCATION)
        var type = if (fine) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        if (graph.podcast.now.value != null || intent?.getBooleanExtra(MIC, false) == true) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (type == 0) type = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        try {
            ServiceCompat.startForeground(this, NOTE_RUN, shown ?: notification(this, Channel.Run, getString(R.string.run_in_progress), "", OPEN_RUN).setOngoing(true).build(), type)
        } catch (_: RuntimeException) {
            // The phone did not allow it in the background. Measuring goes on while the app is open and is retried on return.
            stopSelf()
            return START_NOT_STICKY
        }
        if (fine) listen()
        if (ticking == null) ticking = scope.launch { follow() }
        return START_NOT_STICKY
    }

    /** What the pictures are made of. The hour counts in quarters, the light does not change much in between. */
    private data class Scenery(val look: Any, val theme: Any, val stage: Any, val body: Any, val weather: Weather, val quarter: Int)

    private var scenery: Scenery? = null
    private var drawing: Job? = null
    private val art = MutableStateFlow<NoteArt?>(null)

    /** The pictures are drawn again only when the runner, the place or the weather has changed. The run does not wait for them. */
    private fun draw(settings: Settings) {
        val world = graph.surroundings.world.value
        val at = Instant.now()
        val hour = world.hour(at)
        val weather = graph.surroundings.sky.value?.weather ?: Weather.Clear
        val next = Scenery(settings.look, settings.theme, settings.stage, settings.body, weather, (hour * 4).toInt())
        if (next == scenery) return
        scenery = next
        drawing?.cancel()
        drawing = scope.launch {
            val kit = graph.scenes.await()
            art.value = withContext(Dispatchers.Default) { NoteArt.draw(kit, settings, weather, world.sun(at), hour) { ensureActive() } }
        }
    }

    private suspend fun follow() {
        // The keys of the notification also work while the app is out of sight.
        graph.player.connect(USER)
        graph.other.connect(USER)
        val screen = getSystemService(PowerManager::class.java)
        var last: Look? = null
        var at = 0L
        var begun = 0L
        while (graph.run.now.value != null || graph.run.starting.value) {
            graph.run.tick()
            val now = graph.run.now.value
            if (now == null) {
                delay(200)
                continue
            }
            val look = look()
            // The clock of the notification runs by itself. The rest is renewed every few seconds, with the screen off less often.
            if (look != last || now.elapsedSec - at >= if (screen.isInteractive && !now.paused) 4 else 10) {
                // The measured time comes in whole seconds. The clock is set only when it is really off, or it would jump.
                if (abs(now.begun() - begun) > 1_500 || now.paused) begun = now.begun()
                last = look
                at = now.elapsedSec
                val settings = graph.store.settings.first()
                draw(settings)
                val own = graph.player.ui.value
                val music = if (otherHeard(settings.otherApp, own)) graph.other.now.value.ui else own
                shown = runNote(localized(settings.language), settings, now, music, art.value, moving(settings), begun).build().also {
                    getSystemService(NotificationManager::class.java).notify(NOTE_RUN, it)
                }
            }
            withTimeoutOrNull(1_000) { combine(graph.run.now, graph.player.ui, graph.other.now, art) { _, _, _, _ -> look() }.first { it != last } }
        }
        stopSelf()
    }

    private fun moving(settings: Settings) =
        settings.animation ?: (Global.getFloat(contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) != 0f)

    private fun listen() {
        if (listening) return
        val manager = getSystemService(LocationManager::class.java)
        val provider = listOf("fused", LocationManager.GPS_PROVIDER).firstOrNull { it in manager.allProviders } ?: return
        val request = LocationRequestCompat.Builder(1_000).setQuality(LocationRequestCompat.QUALITY_HIGH_ACCURACY).build()
        try {
            LocationManagerCompat.requestLocationUpdates(manager, provider, request, listener, Looper.getMainLooper())
            listening = true
        } catch (_: SecurityException) {
            // The permission may have just been taken back, the time is still measured.
        }
    }

    override fun onDestroy() {
        getSystemService(LocationManager::class.java).removeUpdates(listener)
        scope.cancel()
        graph.player.release(USER)
        graph.other.release(USER)
        super.onDestroy()
    }

    companion object {
        private const val MIC = "mic"
        private const val USER = "run"

        /** Called while the app is visible. [mic] also keeps the microphone open for a podcast. */
        fun start(context: Context, mic: Boolean = false) {
            // If the app has just gone to the background the phone refuses, the app must not crash.
            runCatching { context.startForegroundService(Intent(context, RunService::class.java).putExtra(MIC, mic)) }
        }
    }
}
