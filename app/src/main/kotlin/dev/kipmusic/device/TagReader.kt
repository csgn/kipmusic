package dev.kipmusic.device

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.inspector.MetadataRetriever
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.guava.await
import java.io.File
import kotlin.math.roundToLong

class Tags(val title: String?, val artist: String?, val durationSec: Long, val cover: ByteArray?)

/** Dosyayı çaların kendi okuyucusuyla açar. Burada açılamayan dosya çalınamaz da. */
@OptIn(UnstableApi::class)
class TagReader(private val context: Context) {
    /** Ses içermeyen dosyada `null`. */
    suspend fun read(file: File): Tags? = try {
        MetadataRetriever.Builder(context, MediaItem.fromUri(Uri.fromFile(file))).build().use { retriever ->
            val groups = retriever.retrieveTrackGroups().await()
            val formats = (0 until groups.length).flatMap { g -> List(groups[g].length) { groups[g].getFormat(it) } }
            if (formats.none { MimeTypes.isAudio(it.sampleMimeType) }) return null
            val metadata = MediaMetadata.Builder()
                .apply { formats.forEach { format -> format.metadata?.let(::populateFromMetadata) } }
                .build()
            val durationUs = retriever.retrieveDurationUs().await()
            Tags(
                title = metadata.title.clean(),
                artist = (metadata.artist ?: metadata.albumArtist).clean(),
                durationSec = if (durationUs == C.TIME_UNSET) 0 else (durationUs / 1e6).roundToLong(),
                cover = metadata.artworkData,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun CharSequence?.clean(): String? = this?.toString()?.trim()?.takeIf { it.isNotEmpty() }
}
