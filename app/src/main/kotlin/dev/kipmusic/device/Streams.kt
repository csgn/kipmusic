package dev.kipmusic.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import dev.kipmusic.core.youtubeLink
import dev.kipmusic.data.DownloadFailed
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ConcurrentHashMap

/** Why a song cannot play over the internet. */
enum class Offline { NoNetwork, Mobile, Refused }

class NoStream(val why: Offline, cause: Throwable? = null) : IOException(cause)

/** Set when the song could not come over the internet. */
@get:OptIn(UnstableApi::class)
val Throwable.offline: Offline? get() = generateSequence(this) { it.cause }.firstNotNullOfOrNull {
    when (it) {
        is NoStream -> it.why
        is HttpDataSource.InvalidResponseCodeException -> Offline.Refused
        is HttpDataSource.HttpDataSourceException -> Offline.NoNetwork
        else -> null
    }
}

/** The music stands at [songId] because it could not come over the internet. */
data class Trouble(val songId: Long, val why: Offline)

/** The connection of the phone. A [Metered] one costs the user data. */
enum class Net { None, Metered, Free }

fun Context.net(): Net {
    val manager = getSystemService(ConnectivityManager::class.java)
    return when {
        manager.activeNetwork == null -> Net.None
        manager.isActiveNetworkMetered -> Net.Metered
        else -> Net.Free
    }
}

/** Plays songs from the internet. The address of a video is asked for when it is opened, because it only works for some hours. */
@OptIn(UnstableApi::class)
class Streams(
    private val context: Context,
    private val net: () -> Net,
    /** Read on the thread that loads. */
    private val mobile: () -> Boolean,
    private val find: (String) -> SoundUrl,
) {
    private val known = ConcurrentHashMap<String, SoundUrl>()

    fun factory(): DefaultMediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(source()).setLoadErrorHandlingPolicy(Patience())

    internal fun source(): DataSource.Factory {
        // The address of a video only works for the app it was made for, so its own headers replace this one. setUserAgent would win over them.
        val web = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setDefaultRequestProperties(mapOf("User-Agent" to "kipmusic"))
        return ResolvingDataSource.Factory(DefaultDataSource.Factory(context, web), ::resolve)
    }

    /** Loads minutes ahead, so a stretch without a connection is not heard. */
    fun loadControl(): DefaultLoadControl = DefaultLoadControl.Builder().setBufferDurationsMs(AHEAD_MS, FAR_AHEAD_MS, 1_000, 2_500).build()

    /** Files on the phone pass as they are. */
    fun resolve(spec: DataSpec): DataSpec {
        val url = spec.uri.toString()
        if (!url.startsWith("http")) return spec
        when (net()) {
            Net.None -> throw NoStream(Offline.NoNetwork)
            Net.Metered -> if (!mobile()) throw NoStream(Offline.Mobile)
            Net.Free -> Unit
        }
        if (youtubeLink(url) == null) return spec
        val sound = known[url]?.takeIf { it.until > System.currentTimeMillis() } ?: try {
            find(url)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException()
        } catch (e: DownloadFailed) {
            throw NoStream(Offline.Refused, e)
        }.also { known[url] = it }
        return spec.buildUpon().setUri(Uri.parse(sound.url)).setHttpRequestHeaders(spec.httpRequestHeaders + sound.headers).build()
    }

    /** The address was turned down, the next try asks for a new one. */
    private fun forget(refused: Uri) { known.entries.removeAll { it.value.url == refused.toString() } }

    /** A runner passes places without a connection. What is loaded plays on meanwhile, so it keeps trying for a while. */
    internal inner class Patience : DefaultLoadErrorHandlingPolicy(TRIES) {
        override fun getRetryDelayMsFor(info: LoadErrorInfo): Long {
            val error = info.exception
            if (error is HttpDataSource.InvalidResponseCodeException && error.responseCode in listOf(403, 410)) forget(error.dataSpec.uri)
            // A song that has not begun yet gives way to one that is on the phone.
            if (error is NoStream) return if (error.why == Offline.NoNetwork && (info.loadEventInfo.bytesLoaded > 0 || info.loadEventInfo.dataSpec.position > 0)) AGAIN_MS else C.TIME_UNSET
            return super.getRetryDelayMsFor(info)
        }
    }

    private companion object {
        const val TRIES = 6
        const val AGAIN_MS = 4_000L
        const val AHEAD_MS = 120_000
        const val FAR_AHEAD_MS = 600_000
    }
}
