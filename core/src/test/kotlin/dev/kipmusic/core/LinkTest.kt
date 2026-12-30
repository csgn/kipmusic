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

    @Test
    fun `a playlist or an album is recognised`() {
        val list = "https://www.youtube.com/playlist?list=PLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq"
        for (text in listOf(
            "https://music.youtube.com/playlist?list=PLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq&si=x", "Listen: https://www.youtube.com/playlist?si=a&list=PLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq now",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq&index=2", "https://youtu.be/dQw4w9WgXcQ?list=PLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq",
            "https://music.youtube.com/browse/VLPLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq",
        )) assertEquals(list, playlistLink(text), text)
        assertEquals("https://music.youtube.com/browse/MPREb_gTAcphH99wE", playlistLink("https://music.youtube.com/browse/MPREb_gTAcphH99wE"))
        assertEquals("https://www.youtube.com/playlist?list=RDCLAK5uy_kmPRjHDECIcuVwnKsx", playlistLink("https://music.youtube.com/playlist?list=RDCLAK5uy_kmPRjHDECIcuVwnKsx"))
    }

    @Test
    fun `an endless mix and a private list are no playlist`() {
        for (text in listOf("", "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=RDdQw4w9WgXcQ", "https://music.youtube.com/playlist?list=LM", "https://www.youtube.com/playlist?list=WL", "https://example.com/playlist?list=PLRBp0Fe2GpgmgoscNFLxNyBVSFVdYmFkq"))
            assertNull(playlistLink(text), text)
    }

    @Test
    fun `any other address may hold a podcast`() {
        assertEquals("https://example.com/feed.xml?a=1", webLink("My show https://example.com/feed.xml?a=1 listen"))
        assertEquals("https://example.com/feed", webLink("http://example.com/feed"))
        assertEquals("https://example.com/feed", webLink("feed://example.com/feed"))
        for (text in listOf("", "hello", "https://youtu.be/dQw4w9WgXcQ", "https://www.youtube.com/@name", "ftp://example.com")) assertNull(webLink(text), text)
    }
}
