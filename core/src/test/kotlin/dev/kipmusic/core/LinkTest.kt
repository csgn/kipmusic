package dev.kipmusic.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkTest {
    @Test
    fun `a youtube address is recognised`() {
        val short = "https://youtu.be/dQw4w9WgXcQ"
        for (text in listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "https://music.youtube.com/watch?list=AB&v=dQw4w9WgXcQ&t=3",
            "Look at this: https://youtu.be/dQw4w9WgXcQ?si=abc nice", "youtube.com/shorts/dQw4w9WgXcQ", short,
        )) assertEquals(short, youtubeLink(text), text)
    }

    @Test
    fun `another address is not`() {
        for (text in listOf("", "hello", "https://example.com/watch?v=dQw4w9WgXcQ", "https://youtube.com/playlist?list=PL1", "https://youtu.be/short")) {
            assertNull(youtubeLink(text), text)
        }
    }
}
