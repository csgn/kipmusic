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
import dev.kipmusic.device.RunService
import dev.kipmusic.ui.Asked
import dev.kipmusic.ui.Root

class MainActivity : ComponentActivity() {
    /** Bildirimden veya başka uygulamadan gelen istek. Yerine getirilince `null` olur. */
    private var asked by mutableStateOf<Asked?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Telefon yan çevrilince ekran dik kalır. Tablet çevrilir, uygulama ortada yine dik durur.
        if (resources.configuration.smallestScreenWidthDp < 600) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Zemin hep siyah, telefonun teması açık olsa da simgeler beyaz kalır.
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
        intent.action == Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(Asked::Add)
        else -> when (intent.getStringExtra(EXTRA_OPEN)) {
            "kosu" -> Asked.Run
            "su" -> Asked.Water
            else -> null
        }
    }

    override fun onStart() {
        super.onStart()
        graph.player.connect()
        // Servis kapatılmışsa ölçüm sürsün diye yeniden açılır.
        if (graph.run.now.value != null) RunService.start(this)
    }

    override fun onStop() {
        graph.player.release()
        super.onStop()
    }
}
