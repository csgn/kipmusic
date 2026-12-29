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
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import dev.kipmusic.Graph
import dev.kipmusic.R
import dev.kipmusic.core.timeText
import dev.kipmusic.data.Settings
import dev.kipmusic.graph
import dev.kipmusic.localized
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The keys of the run notification. */
enum class RunKey(@StringRes val label: Int) {
    Pause(R.string.pause_run),
    Resume(R.string.resume_run),
    PauseMusic(R.string.pause_music),
    PlayMusic(R.string.play_music),
    Next(R.string.next_song),
}

/** Distance, time, pace, goal and the song, with keys for the run and the [music]. */
fun runNote(words: Context, settings: Settings, now: RunNow, music: PlayerUi): NotificationCompat.Builder {
    val units = settings.units(words.resources.configuration.locales[0])
    val percent = now.percent
    val title = "${units.distance(now.meters)} ${units.distanceName}, ${timeText(now.activeSec)}"
    val rate = listOfNotNull("${units.rate(now.meters, now.activeSec)} ${units.rateName}", percent?.let { words.getString(R.string.percent, it) }).joinToString()
    val song = music.song?.let { listOf(it.title.ifEmpty { words.getString(R.string.music) }, it.artist).filter(String::isNotEmpty).joinToString() }
    val keys = listOf(if (now.paused) RunKey.Resume else RunKey.Pause) +
        if (song == null) emptyList() else listOf(if (music.playing) RunKey.PauseMusic else RunKey.PlayMusic, RunKey.Next)
    return notification(words, Channel.Run, title, rate, OPEN_RUN)
        .setSubText(words.getString(if (now.paused) R.string.run_break else R.string.run_in_progress))
        .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(rate, song).joinToString("\n")))
        .setOngoing(true)
        .apply {
            if (percent != null) setProgress(100, percent.coerceAtMost(100), false)
            for (key in keys) {
                val press = Intent(words, RunService::class.java).setAction(key.name)
                addAction(0, words.getString(key.label), PendingIntent.getService(words, 0, press, PendingIntent.FLAG_IMMUTABLE))
            }
        }
}

/** Stays open during a run and gets the location with the screen off. Without the permission only time is measured. */
class RunService : Service() {
    private val scope = MainScope()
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
    private data class Look(val paused: Boolean?, val own: Pair<Long?, Boolean>, val other: Pair<Long?, Boolean>)

    private fun look() = Look(
        graph.run.now.value?.paused,
        graph.player.ui.value.run { song?.id to playing },
        graph.other.now.value.ui.run { song?.id to playing },
    )

    /** A key pressed on a notification that outlived its run does nothing. */
    private fun pressed(key: RunKey) {
        when {
            ticking == null -> stopSelf()
            key == RunKey.Pause -> if (graph.run.now.value?.paused == false) graph.run.pause()
            key == RunKey.Resume -> graph.run.resume()
            else -> scope.launch {
                val music = if (otherHeard(graph.store.settings.first().otherApp, graph.player.ui.value)) graph.other else graph.player
                if (key == RunKey.Next) music.next() else music.toggle()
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

    private suspend fun follow() {
        // The keys of the notification also work while the app is out of sight.
        graph.player.connect(USER)
        graph.other.connect(USER)
        val screen = getSystemService(PowerManager::class.java)
        var last: Look? = null
        var at = 0L
        while (graph.run.now.value != null || graph.run.starting.value) {
            graph.run.tick()
            val now = graph.run.now.value
            if (now == null) {
                delay(200)
                continue
            }
            val look = look()
            // With the screen off every ten seconds are enough.
            if (look != last || now.elapsedSec - at >= 10 || (screen.isInteractive && !now.paused)) {
                last = look
                at = now.elapsedSec
                val settings = graph.store.settings.first()
                val own = graph.player.ui.value
                val music = if (otherHeard(settings.otherApp, own)) graph.other.now.value.ui else own
                shown = runNote(localized(settings.language), settings, now, music).build().also {
                    getSystemService(NotificationManager::class.java).notify(NOTE_RUN, it)
                }
            }
            withTimeoutOrNull(1_000) { combine(graph.run.now, graph.player.ui, graph.other.now) { _, _, _ -> look() }.first { it != last } }
        }
        stopSelf()
    }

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
