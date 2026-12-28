package dev.kipmusic.device

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import dev.kipmusic.graph
import kotlinx.coroutines.runBlocking

/**
 * A headset key pressed while the app is closed. If a foreground service starts and plays nothing, Android treats
 * the app as crashed, so without a song to play the service is never started.
 */
@OptIn(UnstableApi::class)
class KipButtonReceiver : MediaButtonReceiver() {
    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean = canStart(context)

    fun canStart(context: Context): Boolean = runBlocking { context.graph.usableSnapshot() } != null
}
