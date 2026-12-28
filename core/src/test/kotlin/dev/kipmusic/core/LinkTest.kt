package dev.kipmusic.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkTest {
    @Test
    fun `youtube adresi taninir`() {
        val short = "https://youtu.be/dQw4w9WgXcQ"
        for (text in listOf(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "https://music.youtube.com/watch?list=AB&v=dQw4w9WgXcQ&t=3",
            "Şuna bak: https://youtu.be/dQw4w9WgXcQ?si=abc güzel", "youtube.com/shorts/dQw4w9WgXcQ", short,
        )) assertEquals(short, youtubeLink(text), text)
    }

    @Test
    fun `baska adres taninmaz`() {
        for (text in listOf("", "merhaba", "https://example.com/watch?v=dQw4w9WgXcQ", "https://youtube.com/playlist?list=PL1", "https://youtu.be/kisa")) {
            assertNull(youtubeLink(text), text)
        }
    }
}
