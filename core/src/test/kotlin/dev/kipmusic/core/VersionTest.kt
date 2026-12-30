package dev.kipmusic.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VersionTest {
    @Test
    fun `versions are compared number by number`() {
        assertTrue(isNewer("0.10.0", "0.9.9"))
        assertTrue(isNewer("v1.0", "0.99.99"))
        assertTrue(isNewer("0.11.0.1", "0.11"))
        assertFalse(isNewer("0.11.0", "0.11"))
        assertFalse(isNewer("0.9.9", "0.10.0"))
    }

    @Test
    fun `other names are never newer`() {
        for (name in listOf("", "nightly", "1.x", "v")) assertFalse(isNewer(name, "0.1"), name)
    }
}
