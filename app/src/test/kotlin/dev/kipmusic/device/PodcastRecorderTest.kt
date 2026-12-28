package dev.kipmusic.device

import dev.kipmusic.data.KipDatabase
import dev.kipmusic.data.Show
import dev.kipmusic.memoryDatabase
import dev.kipmusic.song
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PodcastRecorderTest {
    @get:Rule
    val folder = TemporaryFolder()
    private lateinit var db: KipDatabase
    private val playing = MutableStateFlow(NowPlaying())
    private val said = mutableListOf<String>()
    private var broken = false
    private val voice = object : VoiceRecorder {
        override fun start(file: File) { if (broken) throw IOException(); file.writeText("sound"); said += "start" }
        override fun pause() { said += "pause" }
        override fun resume() { said += "resume" }
        override fun stop() { said += "stop" }
        override fun level() = .5f
    }

    private fun test(block: suspend TestScope.(PodcastRecorder, Long) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        db = memoryDatabase(coroutineContext)
        val show = db.podcasts().insert(Show(name = "a", color = 0))
        repeat(2) { db.songs().insert(song("s$it")) }
        try { block(PodcastRecorder(db.podcasts(), voice, folder.root, backgroundScope, playing, coroutineContext) { currentTime }, show) } finally { db.close() }
    }

    @Test
    fun `the position of the playing song is written`() = test { recorder, show ->
        playing.value = NowPlaying(1, 60_000, true)
        assertTrue(recorder.start(show, null, "Episode", 20, 1, "UTC"))
        delay(10_000)
        playing.value = NowPlaying(1, 70_000, true)
        delay(5_000)
        playing.value = NowPlaying(2, 0, true)
        delay(20_000)
        playing.value = NowPlaying(2, 20_000, false)
        delay(5_000)
        assertTrue(recorder.now.value!!.sec in 39L..40L)
        val id = recorder.finish(35)!!
        assertNull(recorder.now.value)
        val music = db.podcasts().music(id)
        assertEquals(listOf(listOf(1L, 0L, 60_000L, 15_000L), listOf(2L, 15_000L, 0L, 20_000L)), music.map { listOf(it.songId!!, it.offsetMs, it.songPositionMs, it.durationMs) })
        val episode = db.podcasts().episode(id)!!
        assertEquals(Triple(40L, 35, true), Triple(episode.durationSec, episode.musicVolume, episode.finished))
    }

    @Test
    fun `paused time is not recorded`() = test { recorder, show ->
        playing.value = NowPlaying(1, 0, true)
        recorder.start(show, null, "Episode", 20, 1, "UTC")
        delay(10_000)
        recorder.pause()
        delay(30_000)
        playing.value = NowPlaying(1, 40_000, true)
        recorder.resume()
        delay(10_000)
        val id = recorder.finish(20)!!
        assertEquals(20, db.podcasts().episode(id)!!.durationSec)
        assertEquals(listOf(0L to 10_000L, 10_000L to 10_000L), db.podcasts().music(id).map { it.offsetMs to it.durationMs })
        assertEquals(listOf("start", "pause", "resume", "stop"), said)
    }

    @Test
    fun `if the app closes the last seconds stay`() = test { recorder, show ->
        recorder.start(show, null, "Episode", 20, 1, "UTC")
        delay(23_000)
        assertEquals(20, db.podcasts().unfinished().single().durationSec)
    }

    @Test
    fun `no record stays if the microphone does not open`() = test { recorder, show ->
        broken = true
        assertFalse(recorder.start(show, null, "Episode", 20, 1, "UTC"))
        assertEquals(emptyList(), db.podcasts().episodes().first())
        assertEquals(emptyList(), folder.root.listFiles()!!.toList())
    }
}
