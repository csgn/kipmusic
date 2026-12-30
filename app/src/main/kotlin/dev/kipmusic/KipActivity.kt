package dev.kipmusic

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import dev.kipmusic.device.EXTRA_OPEN
import dev.kipmusic.device.HomeMode
import dev.kipmusic.device.OPEN_ADD
import dev.kipmusic.device.OPEN_DAY
import dev.kipmusic.device.OPEN_RUN
import dev.kipmusic.device.OPEN_UPDATE
import dev.kipmusic.device.OPEN_WATER
import dev.kipmusic.device.RunService
import dev.kipmusic.ui.Asked
import dev.kipmusic.ui.Root
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class KipActivity : ComponentActivity() {
    /** Request from a notification or another app. Becomes `null` once handled. */
    private var asked by mutableStateOf<Asked?>(null)
    private var dimming: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The phone keeps its home screen apart from the other apps. A notification or a shared link goes there instead of opening a second kipmusic.
        if (savedInstanceState == null && graph.home.on.value && !intent.hasCategory(Intent.CATEGORY_HOME)) {
            startActivity(HomeMode.door().apply { intent.extras?.let(::putExtras) })
            return finish()
        }
        // On a phone the screen stays upright when turned. A tablet turns, the app still stands upright in the middle.
        if (resources.configuration.smallestScreenWidthDp < 600) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // The background is always black, so the icons stay white even when the phone uses a light theme.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        if (savedInstanceState == null) asked = askedBy(intent)
        lifecycleScope.launch {
            graph.home.on.collect { home ->
                // The home screen stays lit and is there again over the lock screen when the screen is turned on.
                setShowWhenLocked(home)
                if (home) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                brighten()
            }
        }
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
            else -> if (intent.hasCategory(Intent.CATEGORY_HOME)) Asked.Home else null
        }
    }

    override fun onStart() {
        super.onStart()
        graph.home.refresh()
        // As the home screen and as an app it can be open twice.
        if (shown++ == 0) {
            graph.player.connect()
            graph.other.connect()
        }
        // Started again so the measuring goes on if the service was closed.
        if (graph.run.now.value != null) RunService.start(this)
    }

    override fun onStop() {
        if (--shown == 0) {
            graph.player.release()
            graph.other.release()
            if (!isChangingConfigurations) graph.icon.apply()
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        brighten()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) graph.home.refresh()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        // A fingerprint may have unlocked the phone without the app losing the screen.
        if (graph.home.locked.value) graph.home.refresh()
        brighten()
    }

    /** A home screen that is not touched for a while turns dark but does not go out. It stays bright during a run. */
    private fun brighten() {
        dimming?.cancel()
        light(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        if (graph.home.on.value) dimming = lifecycleScope.launch {
            delay(DIM_MS)
            graph.run.now.first { it == null }
            light(DIM)
        }
    }

    private fun light(value: Float) {
        if (window.attributes.screenBrightness != value) window.attributes = window.attributes.apply { screenBrightness = value }
    }

    private companion object {
        const val DIM_MS = 60_000L
        const val DIM = .03f

        /** How many of these screens are seen. */
        var shown = 0
    }
}
