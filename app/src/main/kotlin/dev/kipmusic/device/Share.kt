package dev.kipmusic.device

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import java.io.File

/** Writes the picture where other apps may read it and returns the request that offers it to them. */
fun Context.shareIntent(picture: Bitmap, name: String): Intent {
    val dir = File(cacheDir, "shared").apply { mkdirs() }
    // Another app may still be reading the last one. Older ones are not needed any more.
    val old = System.currentTimeMillis() - 24 * 3600_000L
    dir.listFiles()?.filter { it.lastModified() < old }?.forEach { it.delete() }
    val file = File(dir, "$name-${System.currentTimeMillis()}.jpg")
    file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    val uri = FileProvider.getUriForFile(this, "$packageName.share", file)
    val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    return Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
