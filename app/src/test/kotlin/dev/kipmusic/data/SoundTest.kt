package dev.kipmusic.data

import dev.kipmusic.core.Band
import dev.kipmusic.core.Flat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundTest {
    @Test
    fun `a preset is not changed, a copy without a name is`() {
        val sound = Sound(Preset.Bass.name).with(Band.Treble, 5)
        assertEquals(Sound.DRAFT, sound.chosen)
        assertEquals(listOf(7, 4, 0, 0, 5), sound.gains(sound.chosen))
        assertEquals(listOf(7, 4, 0, 0, 0), sound.gains(Preset.Bass.name))
    }

    @Test
    fun `a mix with a name changes itself`() {
        val sound = Sound(Preset.Voice.name).saved(" Hills ").with(Band.Bass, 99)
        assertEquals(listOf(OwnMix(1, "Hills", listOf(10, -1, 3, 4, 0))), sound.own)
        assertEquals("own:1", sound.chosen)
    }

    @Test
    fun `a tag decides over the general mix, the one set first over the others`() {
        val sound = Sound(Preset.Treble.name).forTag(7, Preset.Bass.name).forTag(3, Preset.Voice.name)
        assertEquals(Preset.Treble.gains, sound.forSong(emptySet()))
        assertEquals(Preset.Voice.gains, sound.forSong(setOf(3, 9)))
        assertEquals(Preset.Bass.gains, sound.forSong(setOf(3, 7)))
        assertEquals(Preset.Treble.gains, sound.forTag(3, null).forSong(setOf(3)))
    }

    @Test
    fun `a deleted mix is heard on until another is chosen, its tags let go`() {
        val sound = Sound(Preset.Energy.name).saved("Hills").forTag(3, "own:1").without("own:1")
        assertEquals(Preset.Energy.gains, sound.forSong(emptySet()))
        assertEquals(emptyMap(), sound.byTag)
        assertEquals(emptyList(), sound.own)
    }

    @Test
    fun `everything comes back after it was written, junk does not`() {
        val sound = Sound().with(Band.Mid, -4).saved("Hills").with(Band.Bass, 3).forTag(9, "own:1").forTag(2, Preset.Bass.name)
        assertEquals(sound, Sound.decode(sound.encode()))
        assertEquals(listOf(9L, 2L), Sound.decode(sound.encode()).byTag.keys.toList())
        assertEquals(Sound(), Sound.decode("{"))
        assertEquals(Sound(), Sound.decode(null))
        assertEquals(Flat, Sound("own:8").forSong(emptySet()))
    }
}
