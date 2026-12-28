package dev.kipmusic.device

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import dev.kipmusic.graph
import kotlinx.coroutines.runBlocking

/**
 * Uygulama kapalıyken basılan kulaklık tuşu. Ön plan servisi başlayıp çalmazsa Android uygulamayı
 * çökmüş sayar, bu yüzden çalacak şarkı yoksa servis hiç başlatılmaz.
 */
@OptIn(UnstableApi::class)
class KipButtonReceiver : MediaButtonReceiver() {
    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean = canStart(context)

    fun canStart(context: Context): Boolean = runBlocking { context.graph.usableSnapshot() } != null
}
