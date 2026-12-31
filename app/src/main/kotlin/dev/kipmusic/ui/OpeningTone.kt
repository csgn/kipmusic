package dev.kipmusic.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

internal const val TONE_RATE = 22_050

/** The notes of a chord in half tones, over and over higher. */
private val Chord = listOf(0, 4, 7, 12)

/** The sound of an opening with [count] pictures: quick notes that climb, a bell for each picture that stops and a chord at the flash. */
internal fun openingTone(count: Int): ShortArray {
    val out = FloatArray(TONE_RATE * 59 / 10)
    fun note(atMs: Float, half: Int, loud: Float, sec: Float) {
        val from = (atMs / 1000 * TONE_RATE).toInt()
        val step = 2 * PI * 261.63 * 2.0.pow(half / 12.0) / TONE_RATE
        for (n in 0 until min((sec * TONE_RATE).toInt(), out.size - from)) {
            val t = n.toFloat() / TONE_RATE
            // A soft beginning keeps it from clicking, a soft end too.
            val shape = min(1f, t * 220) * exp(-4f * t / sec) * min(1f, (sec - t) * 40)
            out[from + n] += (loud * shape * (sin(step * n) + .3 * sin(2 * step * n))).toFloat()
        }
    }
    var at = 350f
    var i = 0
    while (at < FLASH - 80) {
        note(at, i / 8 * 2 + Chord[i % 4], .16f, .16f)
        at += 125f - 50f * at / FLASH
        i++
    }
    for (one in 0 until count) for (half in listOf(24, 31)) note(stopOf(one, count), half + one * 2, .14f, .5f)
    for (half in listOf(0, 7, 12, 16, 19, 24)) note(FLASH, half + 12, .13f, 1.4f)
    return ShortArray(out.size) { (out[it].coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort() }
}

/** Plays the opening beside the music. A phone that is set to silent stays silent. */
class OpeningPlayer(context: Context, private val count: Int, private val scope: CoroutineScope) : OpeningSound {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var track: AudioTrack? = null
    private var job: Job? = null

    override fun play() {
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        job = scope.launch(Dispatchers.Default) {
            val pcm = openingTone(count)
            // Without its sound the record opens all the same.
            runCatching {
                val made = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(TONE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                made.write(pcm, 0, pcm.size)
                synchronized(this@OpeningPlayer) {
                    if (job?.isCancelled == true) made.release() else { track = made; made.play() }
                }
            }
        }
    }

    override fun stop() = synchronized(this) {
        job?.cancel()
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }
}
