package dev.kipmusic.device

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.kipmusic.R
import dev.kipmusic.data.Download
import dev.kipmusic.data.DownloadState
import dev.kipmusic.graph
import dev.kipmusic.localized
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/** Those still to be done. */
val List<Download>.left: List<Download> get() = filter { it.status == DownloadState.Queued || it.status == DownloadState.Running }

/** Keeps the app alive while something downloads, so it goes on with the screen off. The work itself lives in the app. */
abstract class LoadingService(private val noteId: Int, private val channel: Channel, @StringRes private val title: Int) : Service() {
    private var watching: Job? = null
    private var awake: PowerManager.WakeLock? = null

    /** Shows how far it is and returns when it is over. */
    protected abstract suspend fun watch(words: Context, show: (NotificationCompat.Builder) -> Unit)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val graph = graph
        val first = notification(this, channel, getString(title), "").setOngoing(true).setSilent(true).setProgress(0, 0, true).build()
        try {
            ServiceCompat.startForeground(this, noteId, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } catch (_: IllegalStateException) {
            // The phone allows some hours a day. The work goes on while the app is open.
            stopSelf()
            return START_NOT_STICKY
        }
        if (awake == null) awake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kipmusic:download").apply { setReferenceCounted(false); acquire(LONGEST_MS) }
        watching?.cancel()
        watching = graph.scope.launch {
            watch(localized(graph.store.settings.first().language)) { getSystemService(NotificationManager::class.java).notify(noteId, it.setOngoing(true).setSilent(true).build()) }
            stopSelf()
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
        fun start(context: Context, service: Class<out LoadingService>) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, service))
            } catch (_: IllegalStateException) {
            }
        }
    }
}

/** Songs, one after another. */
class DownloadService : LoadingService(NOTE_DOWNLOAD, Channel.Download, R.string.downloads) {
    override suspend fun watch(words: Context, show: (NotificationCompat.Builder) -> Unit) {
        graph.downloads.items.map { it.left }.distinctUntilChanged().takeWhile { it.isNotEmpty() }.collect { left ->
            val now = left.find { it.status == DownloadState.Running }
            show(
                notification(words, Channel.Download, now?.title.orEmpty().ifEmpty { words.getString(R.string.downloads) }, words.resources.getQuantityString(R.plurals.downloads_left, left.size, left.size), OPEN_ADD)
                    .setProgress(100, now?.progress ?: 0, now == null || now.progress == 0),
            )
        }
    }
}

/** The next version of the app. */
class UpdateService : LoadingService(NOTE_UPDATE_LOADING, Channel.Update, R.string.update) {
    internal var source: StateFlow<UpdateNow>? = null

    override suspend fun watch(words: Context, show: (NotificationCompat.Builder) -> Unit) {
        val locale = words.resources.configuration.locales[0]
        (source ?: graph.updates.now).takeWhile { it.stage == UpdateStage.Loading }.collect { now ->
            val release = now.release ?: return@collect
            show(
                notification(words, Channel.Update, words.getString(R.string.update_coming, release.version), words.getString(R.string.update_megabytes, megabytes(now.loaded, locale), megabytes(release.bytes, locale)), OPEN_UPDATE)
                    .setProgress(100, (now.part * 100).toInt(), now.loaded == 0L),
            )
            // The phone drops notifications that change too often.
            delay(SHOW_EVERY_MS)
        }
    }

    private companion object {
        const val SHOW_EVERY_MS = 500L
    }
}
