package dev.kipmusic

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import java.io.File

/**
 * Opens the app anew, with every file closed in between. It lives in a process of its own: an app that ends itself right after
 * asking to be opened is often just closed by the phone.
 */
class RestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val old = intent.getIntExtra(OLD, 0)
        if (old > 0 && old != Process.myPid()) {
            Process.killProcess(old)
            var left = WAIT_MS
            while (File("/proc/$old").exists() && left > 0) { Thread.sleep(STEP_MS); left -= STEP_MS }
        }
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
        Runtime.getRuntime().exit(0)
    }

    companion object {
        /** The end of this process' name, see the manifest. */
        const val PROCESS = ":restart"
        private const val OLD = "old"
        private const val WAIT_MS = 1_000L
        private const val STEP_MS = 20L

        fun start(context: Context) = context.startActivity(
            Intent(context, RestartActivity::class.java).putExtra(OLD, Process.myPid()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    }
}
