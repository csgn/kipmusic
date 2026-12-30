package dev.kipmusic.device

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import dev.kipmusic.R
import dev.kipmusic.data.Episode
import dev.kipmusic.data.EpisodeMusic
import dev.kipmusic.data.PodcastRepository
import dev.kipmusic.data.Song
import dev.kipmusic.data.missing
import dev.kipmusic.data.SongRepository
import dev.kipmusic.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

data class EpisodeUi(
    val id: Long, val playing: Boolean = false, val positionMs: Long = 0, val durationMs: Long = 0, val volume: Int = 0,
    /** The song playing in the background at this moment. */
    val song: String? = null,
    val title: String = "",
)

/** The song playing at [ms] of the episode and the position inside it. */
fun List<EpisodeMusic>.at(ms: Long): Pair<EpisodeMusic, Long>? =
    lastOrNull { ms >= it.offsetMs && ms < it.offsetMs + it.durationMs }?.let { it to it.songPositionMs + ms - it.offsetMs }

/** Plays the episode together with the music behind it. The voice is the clock, the music follows it. */
@OptIn(UnstableApi::class)
class EpisodePlayer(
    private val context: Context, private val podcasts: PodcastRepository, private val songs: SongRepository, private val scope: CoroutineScope,
) {
    private val state = MutableStateFlow<EpisodeUi?>(null)
    val now: StateFlow<EpisodeUi?> = state.asStateFlow()
    private var voice: ExoPlayer? = null
    private var back: ExoPlayer? = null
    private var pieces = emptyList<EpisodeMusic>()
    private var library = emptyMap<Long, Song>()
    private var ticking: Job? = null
    private var loaded: Long? = null

    suspend fun open(episode: Episode) {
        if (state.value?.id == episode.id) return
        close()
        pieces = podcasts.music(episode.id)
        library = songs.byIds(pieces.mapNotNull { it.songId })
        val speech = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build()
        val voice = ExoPlayer.Builder(context)
            // The recording is a plain stream, length and seeking are computed from its constant rate.
            .setMediaSourceFactory(DefaultMediaSourceFactory(context, DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)))
            .setAudioAttributes(speech, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        voice.setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(podcasts.fileOf(episode))))
        voice.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) = follow()
        })
        voice.prepare()
        this.voice = voice
        back = ExoPlayer.Builder(context).build()
        state.value = EpisodeUi(episode.id, durationMs = episode.durationSec * 1000, volume = episode.musicVolume, title = episode.title)
        follow()
    }

    fun toggle() {
        val voice = voice ?: return
        if (voice.isPlaying) return voice.pause()
        if (voice.playbackState == Player.STATE_ENDED) voice.seekTo(0)
        voice.play()
        runCatching { context.startForegroundService(Intent(context, EpisodeService::class.java)) }
    }

    fun seekTo(ms: Long) {
        val ui = state.value ?: return
        voice?.seekTo(0, ms.coerceIn(0, ui.durationMs))
        follow()
    }

    fun setVolume(volume: Int) {
        state.value = state.value?.copy(volume = volume)
        follow()
    }

    fun close() {
        ticking?.cancel()
        voice?.release()
        back?.release()
        voice = null
        back = null
        loaded = null
        state.value = null
    }

    private fun follow() {
        val voice = voice ?: return
        val back = back ?: return
        val ui = state.value ?: return
        val ms = voice.currentPosition.coerceIn(0, ui.durationMs)
        val piece = pieces.at(ms)?.takeIf { it.first.songId in library }
        val song = piece?.first?.songId?.let(library::get)?.takeIf { !it.missing }
        back.volume = ui.volume / 100f
        if (song == null) {
            back.pause()
        } else {
            if (loaded != song.id) {
                loaded = song.id
                back.setMediaItem(MediaItem.fromUri(songs.fileOf(song).toUri()), piece.second)
                back.prepare()
            } else if (abs(back.currentPosition - piece.second) > DRIFT_MS) {
                back.seekTo(0, piece.second)
            }
            back.playWhenReady = voice.isPlaying && ui.volume > 0
        }
        state.value = ui.copy(playing = voice.isPlaying, positionMs = ms, song = song?.title)
        if (voice.isPlaying && ticking?.isActive != true) ticking = scope.launch {
            while (this@EpisodePlayer.voice?.isPlaying == true) {
                delay(TICK_MS)
                follow()
            }
        }
    }

    private companion object {
        const val TICK_MS = 250L
        const val DRIFT_MS = 700L
    }
}

/** Held while playing so the episode does not go silent when the screen turns off. */
class EpisodeService : Service() {
    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val graph = graph
        val title = graph.episodes.now.value?.title.orEmpty()
        val note = notification(this, Channel.Playing, title, getString(R.string.podcast)).setOngoing(true).build()
        ServiceCompat.startForeground(this, NOTE_EPISODE, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        watching?.cancel()
        watching = graph.scope.launch {
            graph.episodes.now.collect {
                if (it?.playing != true) {
                    // Seeking looks like a short stop.
                    delay(1_500)
                    if (graph.episodes.now.value?.playing != true) stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        watching?.cancel()
        super.onDestroy()
    }
}
