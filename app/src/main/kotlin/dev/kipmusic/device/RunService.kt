package dev.kipmusic.device

import android.Manifest
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import dev.kipmusic.Graph
import dev.kipmusic.R
import dev.kipmusic.core.timeText
import dev.kipmusic.graph
import dev.kipmusic.localized
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fine = may(Manifest.permission.ACCESS_FINE_LOCATION)
        var type = if (fine) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        if (graph.podcast.now.value != null || intent?.getBooleanExtra(MIC, false) == true) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        if (type == 0) type = ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        try {
            ServiceCompat.startForeground(this, NOTE_RUN, note(this, ""), type)
        } catch (_: RuntimeException) {
            // The phone did not allow it in the background. Measuring goes on while the app is open and is retried on return.
            stopSelf()
            return START_NOT_STICKY
        }
        if (fine) listen()
        if (ticking == null) ticking = scope.launch {
            var words: Context = this@RunService
            var text = ""
            while (graph.run.now.value != null || graph.run.starting.value) {
                graph.run.tick()
                val now = graph.run.now.value
                if (now == null) {
                    delay(200)
                    continue
                }
                val settings = graph.store.settings.first()
                words = localized(settings.language)
                val units = settings.units(words.resources.configuration.locales[0])
                val next = "${units.distance(now.meters)} ${units.distanceName}, ${timeText(now.activeSec)}"
                // The notification is refreshed every ten seconds, not every second.
                if (text.isEmpty() || now.elapsedSec % 10 == 0L || now.paused) {
                    text = next
                    getSystemService(NotificationManager::class.java).notify(NOTE_RUN, note(words, text, now.paused))
                }
                delay(1_000)
            }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun note(words: Context, text: String, paused: Boolean = false) =
        notification(words, Channel.Run, words.getString(if (paused) R.string.run_break else R.string.run_in_progress), text, OPEN_RUN).setOngoing(true).build()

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
        super.onDestroy()
    }

    companion object {
        private const val MIC = "mic"

        /** Called while the app is visible. [mic] also keeps the microphone open for a podcast. */
        fun start(context: Context, mic: Boolean = false) {
            // If the app has just gone to the background the phone refuses, the app must not crash.
            runCatching { context.startForegroundService(Intent(context, RunService::class.java).putExtra(MIC, mic)) }
        }
    }
}
