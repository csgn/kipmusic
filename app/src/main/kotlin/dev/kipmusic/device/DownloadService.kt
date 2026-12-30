package dev.kipmusic.device

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.kipmusic.R
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadState
import dev.kipmusic.graph
import dev.kipmusic.localized
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Those still to be done. */
val List<Download>.left: List<Download> get() = filter { it.status == DownloadState.Queued || it.status == DownloadState.Running }

/** Keeps the app alive while songs download, so a long playlist goes on with the screen off. The queue itself lives in the app. */
class DownloadService : Service() {
    private var watching: Job? = null
    private var awake: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val graph = graph
        val first = notification(this, Channel.Download, getString(R.string.downloads), "").setOngoing(true).setProgress(0, 0, true).build()
        try {
            ServiceCompat.startForeground(this, NOTE_DOWNLOAD, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (_: IllegalStateException) {
            // The phone allows some hours a day. The queue goes on while the app is open.
            stopSelf()
            return START_NOT_STICKY
        }
        if (awake == null) awake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kipmusic:download").apply { setReferenceCounted(false); acquire(LONGEST_MS) }
        watching?.cancel()
        watching = graph.scope.launch {
            val words = localized(graph.store.settings.first().language)
            combine(graph.downloads.items, graph.store.settings) { items, _ -> items.left }.distinctUntilChanged().collect { left ->
                if (left.isEmpty()) return@collect stopSelf()
                val now = left.find { it.status == DownloadState.Running }
                val note = notification(words, Channel.Download, now?.title.orEmpty().ifEmpty { words.getString(R.string.downloads) }, words.resources.getQuantityString(R.plurals.downloads_left, left.size, left.size), OPEN_ADD)
                    .setOngoing(true).setProgress(100, now?.progress ?: 0, now == null || now.progress == 0).build()
                getSystemService(NotificationManager::class.java).notify(NOTE_DOWNLOAD, note)
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    override fun onDestroy() {
        watching?.cancel()
        awake?.release()
        super.onDestroy()
    }

    companion object {
        private const val LONGEST_MS = 6 * 3_600_000L

        /** From the background it may be refused, the download then goes on as long as the app lives. */
        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
            } catch (_: IllegalStateException) {
            }
        }
    }
}
