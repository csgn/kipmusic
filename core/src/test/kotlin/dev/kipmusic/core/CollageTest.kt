package dev.kipmusic.core

import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollageTest {
    @Test
    fun `photos fill the area without covering each other`() {
        for (style in CollageStyle.entries) for (count in 1..COLLAGE_PHOTOS) {
            val cells = collageCells(count, style)
            assertEquals(count, cells.size)
            assertEquals(1f, cells.map { it.w * it.h }.sum(), 1e-4f, "$style $count")
            for (a in cells) for (b in cells) if (a !== b) {
                val apart = a.x + a.w <= b.x + 1e-4 || b.x + b.w <= a.x + 1e-4 || a.y + a.h <= b.y + 1e-4 || b.y + b.h <= a.y + 1e-4
                assertTrue(apart, "$style $count $a $b")
            }
        }
        assertEquals(emptyList(), collageCells(0, CollageStyle.Even))
    }

    @Test
    fun `the leading photo is the largest`() {
        for (count in 2..COLLAGE_PHOTOS) {
            val sizes = collageCells(count, CollageStyle.Lead).map { it.w * it.h }
            assertTrue(sizes.drop(1).all { it < sizes[0] }, "$sizes")
        }
    }

    @Test
    fun `a photo is cut to the cell and moved inside its own edges`() {
        assertEquals(Cell(.25f, 0f, .5f, 1f), cropOf(200, 100, 1f, 0f, 0f))
        assertEquals(Cell(.5f, 0f, .5f, 1f), cropOf(200, 100, 1f, 5f, 1f))
        assertEquals(Cell(0f, 0f, 1f, .5f), cropOf(100, 200, 1f, 0f, -1f))
    }

    @Test
    fun `the line of a run keeps its proportions with north up`() {
        val line = routeLine(listOf(0.0 to 0.0, 0.01 to 0.0, 0.01 to 0.005))
        assertEquals(listOf(.25f to 1f, .25f to 0f, .75f to 0f), line.map { (x, y) -> round(x) to round(y) })
        assertEquals(emptyList(), routeLine(listOf(41.0 to 29.0, 41.00001 to 29.0)))
        assertEquals(emptyList(), routeLine(listOf(41.0 to 29.0)))
    }

    private fun round(v: Float) = if (abs(v) < 1e-3) 0f else Math.round(v * 1000) / 1000f
}
