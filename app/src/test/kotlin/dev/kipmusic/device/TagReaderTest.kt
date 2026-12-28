package dev.kipmusic.device

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.ShadowMediaCodecConfig
import dev.kipmusic.junk
import dev.kipmusic.mp3
import dev.kipmusic.pump
import dev.kipmusic.testContext
import dev.kipmusic.wav
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TagReaderTest {
    @get:Rule
    val codecs = ShadowMediaCodecConfig.withAllDefaultSupportedCodecs()

    @get:Rule
    val folder = TemporaryFolder()
    private val dir get() = folder.root
    private fun read(file: File) = pump { TagReader(testContext).read(file) }

    @Test
    fun `mp3 tag and cover are read`() {
        val cover = byteArrayOf(1, 2, 3, 4)
        val tags = assertNotNull(read(mp3(dir, "a.mp3", "Long Road", "Light Call", cover)))
        assertEquals("Long Road", tags.title)
        assertEquals("Light Call", tags.artist)
        assertContentEquals(cover, tags.cover)
        assertEquals(10, tags.durationSec)
    }

    @Test
    fun `an empty tag is ignored`() {
        val tags = assertNotNull(read(mp3(dir, "a.mp3", " ", null, null)))
        assertNull(tags.title)
        assertNull(tags.artist)
        assertNull(tags.cover)
    }

    @Test
    fun `a wav without extension is read`() = assertEquals(3, read(wav(dir, "a", 3))?.durationSec)

    @Test
    fun `a file without sound gives null`() {
        assertNull(read(junk(dir, "b.mp3")))
        assertNull(read(File(dir, "empty.mp3").apply { createNewFile() }))
    }
}
