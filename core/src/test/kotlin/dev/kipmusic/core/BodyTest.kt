package dev.kipmusic.core

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BodyTest {
    @Test
    fun `the shape follows height and weight`() {
        assertEquals(1.0, Body(172, 70.0).girth, 1e-9)
        val byWeight = listOf(45.0, 55.0, 70.0, 85.0, 100.0, 120.0).map { Body(172, it).girth }
        assertEquals(byWeight.sorted(), byWeight)
        assertTrue(byWeight.first() < .9 && byWeight.last() > 1.3, "$byWeight")
        // The same weight looks slimmer on a taller body.
        assertTrue(Body(190, 90.0).girth < Body(165, 90.0).girth)
        val byHeight = listOf(140, 160, 172, 190, 210).map { Body(it, 70.0).tall }
        assertEquals(byHeight.sorted(), byHeight)
        assertEquals(1.0, byHeight[2], 1e-9)
        // No entry breaks the drawing.
        for (cm in listOf(120, 220)) for (kg in listOf(20.0, 300.0)) Body(cm, kg).run { assertTrue(girth in .75.. 1.5 && tall in .85..1.12, "$cm $kg") }
    }

    @Test
    fun `calories of a day come from the body and the runs`() {
        // Mifflin-St Jeor: 10 kg + 6.25 cm - 5 years, then 5 for a man and -161 for a woman.
        assertEquals(1675.0, Body(180, 70.0, 26, Sex.Male).let { it.restKcal }, 25.0)
        assertEquals(166.0, Body(sex = Sex.Male).restKcal - Body(sex = Sex.Female).restKcal, 1e-9)
        assertEquals(83.0, Body(sex = Sex.Male).restKcal - Body().restKcal, 1e-9)
        val body = Body(180, 80.0, 30, Sex.Male)
        assertEquals(1780.0, body.restKcal, 1e-9)
        assertEquals(2450, body.dayKcal)
    }
}
