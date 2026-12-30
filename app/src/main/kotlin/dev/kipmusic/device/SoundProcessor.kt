package dev.kipmusic.device

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import dev.kipmusic.core.Equalizer
import dev.kipmusic.core.Flat
import java.nio.ByteBuffer

/** Puts the music through the [Equalizer] on its way to the speaker. It is always in the way, so a change is heard without a break. */
@OptIn(UnstableApi::class)
class SoundProcessor : BaseAudioProcessor() {
    @Volatile
    var gains: List<Int> = Flat
        set(value) {
            field = value
            equalizer?.gains = value
        }

    @Volatile
    private var equalizer: Equalizer? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val to = replaceOutputBuffer(size)
        val equalizer = equalizer
        if (equalizer == null) to.put(inputBuffer) else {
            equalizer.process(inputBuffer.asShortBuffer(), to.asShortBuffer())
            inputBuffer.position(inputBuffer.limit())
            to.position(size)
        }
        to.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        if (isActive) equalizer = Equalizer(inputAudioFormat.sampleRate, inputAudioFormat.channelCount, gains)
    }

    override fun onReset() { equalizer = null }
}

/** The usual way of the sound with [sound] in it. */
@OptIn(UnstableApi::class)
class SoundRenderers(context: Context, private val sound: SoundProcessor) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
        DefaultAudioSink.Builder(context).setAudioProcessors(arrayOf(sound)).setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams).build()
}
