package dev.kipmusic

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.kipmusic.device.EXTRA_OPEN
import dev.kipmusic.device.OPEN_ADD
import dev.kipmusic.device.OPEN_DAY
import dev.kipmusic.device.OPEN_RUN
import dev.kipmusic.device.OPEN_UPDATE
import dev.kipmusic.device.OPEN_WATER
import dev.kipmusic.device.RunService
import dev.kipmusic.ui.Asked
import dev.kipmusic.ui.Root

class KipActivity : ComponentActivity() {
    /** Request from a notification or another app. Becomes `null` once handled. */
    private var asked by mutableStateOf<Asked?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // On a phone the screen stays upright when turned. A tablet turns, the app still stands upright in the middle.
        if (resources.configuration.smallestScreenWidthDp < 600) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // The background is always black, so the icons stay white even when the phone uses a light theme.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        if (savedInstanceState == null) asked = askedBy(intent)
        setContent { Root(graph, asked) { asked = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        askedBy(intent)?.let { asked = it }
    }

    private fun askedBy(intent: Intent): Asked? = when {
        intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0 -> null
        intent.hasExtra(Intent.EXTRA_TEXT) -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(Asked::Add)
        else -> when (intent.getStringExtra(EXTRA_OPEN)) {
            OPEN_RUN -> Asked.Run
            OPEN_WATER -> Asked.Water
            OPEN_DAY -> Asked.Day
            OPEN_UPDATE -> Asked.Update
            OPEN_ADD -> Asked.Add("")
            else -> null
        }
    }

    override fun onStart() {
        super.onStart()
        graph.player.connect()
        graph.other.connect()
        // Started again so the measuring goes on if the service was closed.
        if (graph.run.now.value != null) RunService.start(this)
    }

    override fun onStop() {
        graph.player.release()
        graph.other.release()
        if (!isChangingConfigurations) graph.icon.apply()
        super.onStop()
    }
}
