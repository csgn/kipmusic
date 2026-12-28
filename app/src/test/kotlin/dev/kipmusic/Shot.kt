package dev.kipmusic

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import java.io.File

/** Writes the screen to `app/build/shots/<name>.png`, to be compared with the design by eye. */
fun ComposeContentTestRule.shot(name: String) {
    val bitmap = onRoot().captureToImage().asAndroidBitmap()
    val file = File("build/shots/$name.png").apply { parentFile!!.mkdirs() }
    file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

const val PHONE = "en-rUS-w390dp-h844dp-xhdpi"
