package dev.kipmusic.core

import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EqualizerTest {
    private val rate = 44_100

    private fun tone(hz: Int, loud: Double = .1, rate: Int = this.rate) = ShortArray(rate) { (loud * 32_767 * sin(2 * PI * hz * it / rate)).toInt().toShort() }

    private fun Equalizer.run(from: ShortArray): ShortArray = ShortArray(from.size).also { process(ShortBuffer.wrap(from), ShortBuffer.wrap(it)) }

    /** How much louder the second half is, in dB. */
    private fun change(gains: List<Int>, hz: Int, rate: Int = this.rate): Double {
        val from = tone(hz, rate = rate)
        val to = Equalizer(rate, 1, gains).run(from)
        fun rms(all: ShortArray) = sqrt(all.drop(all.size / 2).sumOf { it.toDouble() * it })
        return 20 * log10(rms(to) / rms(from))
    }

    @Test
    fun `nothing is touched while every band stands at zero`() {
        val from = tone(440)
        assertContentEquals(from, Equalizer(rate, 1, Flat).run(from))
    }

    @Test
    fun `each band moves its own part of the sound`() {
        val far = mapOf(Band.Bass to 8_000, Band.Low to 8_000, Band.Mid to 60, Band.High to 60, Band.Treble to 100)
        for (band in Band.entries) {
            val up = Flat.toMutableList().also { it[band.ordinal] = 8 }
            val down = up.map { -it }
            val own = if (band == Band.Bass) 40 else if (band == Band.Treble) 15_000 else band.hz
            // What is raised is compared with the rest, all of it is turned down a little to leave room.
            assertEquals(8.0, change(up, own) - change(up, far.getValue(band)), 1.2, "$band up")
            assertEquals(-8.0, change(down, own) - change(down, far.getValue(band)), 1.2, "$band down")
        }
    }

    @Test
    fun `the loudest sound with everything raised does not crackle`() {
        val from = tone(60, 1.0)
        val to = Equalizer(rate, 1, List(5) { MAX_GAIN }).run(from)
        // Beyond the largest value the sound would jump to the other end.
        for (i in 1 until to.size) assertTrue(abs(to[i] - to[i - 1]) < 3_000, "$i")
        assertTrue(to.drop(rate / 2).max() > 25_000)
    }

    @Test
    fun `the bands move without a click while a song plays`() {
        val all = Equalizer(rate, 1, Flat)
        val from = tone(45)
        val part = from.size / 2
        val to = all.run(from.copyOfRange(0, part)).toMutableList()
        all.gains = listOf(10, 0, 0, 0, 0)
        to += all.run(from.copyOfRange(part, from.size)).toList()
        for (i in 1 until to.size) assertTrue(abs(to[i] - to[i - 1]) < 250, "$i: ${to[i] - to[i - 1]}")
        assertTrue(to.drop(from.size * 3 / 4).max() > from.max() * 1.3)
    }

    @Test
    fun `left and right stay apart`() {
        val one = tone(80)
        val both = ShortArray(one.size * 2) { if (it % 2 == 0) one[it / 2] else 0 }
        val to = Equalizer(rate, 2, listOf(9, 0, 0, 0, 0)).run(both)
        assertTrue(to.filterIndexed { i, _ -> i % 2 == 1 }.all { it.toInt() == 0 })
        assertTrue(to.filterIndexed { i, _ -> i % 2 == 0 }.max() > one.max())
    }

    @Test
    fun `a poor recording works too`() {
        assertTrue(change(listOf(0, 0, 0, 0, 10), 440, 8_000) in -12.0..12.0)
    }
}
