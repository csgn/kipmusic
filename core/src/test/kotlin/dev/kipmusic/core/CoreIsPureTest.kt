package dev.kipmusic.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CoreIsPureTest {
    @Test
    fun `the core does not see android`() {
        assertFailsWith<ClassNotFoundException> { Class.forName("android.content.Context") }
        val sources = File("src/main").walk().filter { it.extension == "kt" }
        assertTrue(sources.none { file -> file.readLines().any { it.startsWith("import android") } })
    }
}
