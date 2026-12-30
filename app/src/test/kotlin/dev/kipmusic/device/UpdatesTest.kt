package dev.kipmusic.device

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageInstaller
import dev.kipmusic.data.Settings
import dev.kipmusic.graph
import dev.kipmusic.testContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdatesTest {
    private val bytes = ByteArray(5_000) { it.toByte() }
    private val sum = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    private var answer: () -> String = { said() }
    private var file = bytes
    private var busy = false
    private val installed = mutableListOf<ByteArray>()

    private fun said(tag: String = "v0.12.0", url: String = "https://github.com/csgn/kipmusic/releases/download/v0.12.0/kipmusic-0.12.0.apk") =
        """{"tag_name":"$tag","html_url":"https://github.com/csgn/kipmusic/releases/tag/$tag","assets":[{"name":"notes.txt","browser_download_url":"x","size":1},
        {"name":"kipmusic.apk","browser_download_url":"$url","size":${bytes.size},"digest":"sha256:$sum"}]}"""

    private var cutAt = 0
    private val asked = mutableListOf<Long>()
    private fun made(version: String = "0.11.0") = Updates(
        testContext, testContext.graph.store, version, { busy }, ReleaseClient { answer() },
        { _, to, onPart ->
            // Goes on after the part that is here, as the real one does.
            asked += to.length()
            to.appendBytes(file.copyOfRange(to.length().toInt(), if (cutAt > 0) cutAt else file.size))
            onPart(to.length())
            if (cutAt > 0) throw IOException()
        },
        { installed += it.readBytes() },
    ).apply { seen = true }
    private val updates by lazy { made() }
    private val dir = File(testContext.cacheDir, "update")

    private val stage get() = updates.now.value.stage
    private val notes = testContext.getSystemService(NotificationManager::class.java)
    private fun note() = shadowOf(notes).getNotification(NOTE_UPDATE)

    @Test
    fun `the newest release is read`() = runTest {
        var asked = ""
        val release = ReleaseClient { asked = it; said() }.latest()
        assertEquals("https://api.github.com/repos/csgn/kipmusic/releases/latest", asked)
        assertEquals(Release("0.12.0", "https://github.com/csgn/kipmusic/releases/download/v0.12.0/kipmusic-0.12.0.apk", 5_000, sum, "https://github.com/csgn/kipmusic/releases/tag/v0.12.0"), release)
        // Nothing was released so far.
        assertNull(ReleaseClient { throw FileNotFoundException() }.latest())
        assertNull(ReleaseClient { """{"tag_name":"v1","assets":[]}""" }.latest())
        assertNull(ReleaseClient { said(url = "https://example.com/kipmusic.apk") }.latest(), "a file from elsewhere")
        assertFailsWith<IOException> { ReleaseClient { "<html>" }.latest() }
    }

    @Test
    fun `only a newer version is offered`() = runTest {
        updates.check()
        assertEquals(UpdateStage.Found to "0.12.0", stage to updates.now.value.release?.version)
        answer = { said("v0.11.0") }
        updates.check()
        assertEquals(UpdateStage.Current to null, stage to updates.now.value.release)
        answer = { throw IOException() }
        updates.check()
        assertEquals(UpdateStage.Offline, stage)
    }

    @Test
    fun `without internet a found version stays`() = runTest {
        updates.check()
        answer = { throw IOException() }
        updates.check()
        assertEquals(UpdateStage.Found, stage)
    }

    @Test
    fun `the whole file goes to the phone`() = runTest {
        updates.check()
        updates.install()
        assertEquals(UpdateStage.Installing, stage)
        assertTrue(installed.single().contentEquals(bytes))
        assertEquals("0.12.0", testContext.graph.store.settings.first().updating)
    }

    @Test
    fun `a file that arrived is not fetched again`() = runTest {
        updates.check()
        updates.install()
        updates.answered(PackageInstaller.STATUS_FAILURE_ABORTED, null)
        assertEquals(UpdateStage.Loaded, stage)
        updates.install()
        assertEquals(2 to 1, installed.size to asked.size)
        // Nor after the app was closed.
        val later = made()
        later.check()
        assertEquals(UpdateStage.Loaded, later.now.value.stage)
        later.install()
        assertEquals(3 to 1, installed.size to asked.size)
    }

    @Test
    fun `a broken download goes on where it stopped`() = runTest {
        updates.check()
        cutAt = 2_000
        updates.install()
        assertEquals(UpdateStage.Broken, stage)
        assertEquals(0, installed.size)
        cutAt = 0
        asked.clear()
        val later = made()
        later.check()
        later.install()
        assertEquals(listOf(2_000L), asked)
        assertTrue(installed.single().contentEquals(bytes))
    }

    @Test
    fun `the file goes once it is installed or a newer version is out`() = runTest {
        updates.check()
        updates.install()
        assertEquals(1, dir.list()!!.size)
        answer = { said("v0.13.0") }
        val later = made()
        later.check()
        assertEquals(UpdateStage.Found, later.now.value.stage)
        assertEquals(0, dir.list()!!.size, "the file of the old version is left behind")
        later.install()
        made("0.13.0").check()
        assertEquals(0, dir.list()!!.size, "the installed file is left behind")
    }

    @Test
    fun `out of sight the file waits and a notification leads to it`() = runTest {
        updates.check()
        updates.seen = false
        updates.install()
        assertEquals(UpdateStage.Loaded, stage)
        assertEquals(0, installed.size)
        assertEquals("Version 0.12.0 is downloaded", assertNotNull(note()).extras.getString(Notification.EXTRA_TITLE))
        assertEquals(OPEN_UPDATE, shadowOf(note().contentIntent).savedIntent.getStringExtra(EXTRA_OPEN))
        updates.seen = true
        updates.install()
        assertEquals(1 to 1, installed.size to asked.size)
        assertNull(note(), "it still offers what is being installed")
    }

    @Test
    fun `out of sight a broken download is told`() = runTest {
        updates.check()
        updates.seen = false
        cutAt = 10
        updates.install()
        assertEquals("The download of version 0.12.0 stopped", assertNotNull(note()).extras.getString(Notification.EXTRA_TITLE))
    }

    @Test
    fun `looking again does not disturb a download or hide what went wrong`() = runTest {
        updates.check()
        cutAt = 10
        updates.install()
        updates.check()
        assertEquals(UpdateStage.Broken, stage)
        cutAt = 0
        // The answer arrives after the download began.
        answer = { kotlinx.coroutines.runBlocking { updates.install() }; said() }
        updates.check()
        assertEquals(UpdateStage.Installing, stage)
    }

    @Test
    fun `coming back to the app looks for a version once in a while`() = runTest {
        var times = 0
        var clock = 10_000_000L
        answer = { times++; said() }
        updates.look(clock)
        updates.look(clock + 60_000)
        assertEquals(1, times)
        updates.look(clock + 2 * 3600_000)
        assertEquals(2, times)
        testContext.graph.store.change { it.copy(updates = false) }
        updates.look(clock + 9 * 3600_000)
        assertEquals(2, times)
    }

    @Test
    fun `the progress is a notification that ends with the download`() {
        val state = kotlinx.coroutines.flow.MutableStateFlow(UpdateNow(UpdateStage.Loading, Release("0.12.0", "f", 40_000_000, null, "p"), 10_000_000))
        val service = org.robolectric.Robolectric.buildService(UpdateService::class.java).create()
        service.get().source = state
        service.startCommand(0, 1)
        fun shown() = shadowOf(notes).getNotification(NOTE_UPDATE_LOADING)
        dev.kipmusic.pumpUntil("no progress") { shown()?.extras?.getInt(Notification.EXTRA_PROGRESS) == 25 }
        assertEquals("Version 0.12.0 is downloading", shown().extras.getString(Notification.EXTRA_TITLE))
        assertEquals("10 of 40 MB", shown().extras.getString(Notification.EXTRA_TEXT))
        assertEquals(OPEN_UPDATE, shadowOf(shown().contentIntent).savedIntent.getStringExtra(EXTRA_OPEN))
        state.value = state.value.copy(stage = UpdateStage.Installing)
        dev.kipmusic.pumpUntil("it goes on") { shadowOf(service.get()).isStoppedBySelf }
    }

    @Test
    fun `a changed or cut file is not installed`() = runTest {
        updates.check()
        for (wrong in listOf(bytes.clone().also { it[7] = 0 }, bytes.copyOf(4_000))) {
            file = wrong
            updates.install()
            assertEquals(UpdateStage.Broken, stage)
        }
        assertEquals(0, installed.size)
        file = bytes
        updates.install()
        assertEquals(1, installed.size)
    }

    @Test
    fun `nothing is installed during a run`() = runTest {
        updates.check()
        busy = true
        updates.install()
        assertEquals(UpdateStage.Found, stage)
        assertEquals(0, installed.size)
    }

    @Test
    fun `the answer of the phone is told`() = runTest {
        updates.check()
        updates.install()
        updates.answered(PackageInstaller.STATUS_PENDING_USER_ACTION, Intent("confirm"))
        assertEquals(UpdateStage.Asking, stage)
        assertEquals("confirm", shadowOf(testContext as android.app.Application).nextStartedActivity.action)
        updates.answered(PackageInstaller.STATUS_FAILURE_ABORTED, null)
        assertEquals(UpdateStage.Loaded, stage)
        updates.answered(PackageInstaller.STATUS_FAILURE_CONFLICT, null)
        assertEquals(UpdateStage.Refused, stage)
        updates.answered(PackageInstaller.STATUS_FAILURE_STORAGE, null)
        assertEquals(UpdateStage.NoSpace, stage)
    }

    @Test
    fun `each new version is announced once`() = runBlocking {
        updates.tell()
        assertEquals("Version 0.12.0 is ready", assertNotNull(note()).extras.getString(Notification.EXTRA_TITLE))
        assertEquals(OPEN_UPDATE, shadowOf(note().contentIntent).savedIntent.getStringExtra(EXTRA_OPEN))
        notes.cancelAll()
        updates.tell()
        assertNull(note())
        answer = { said("v0.13.0") }
        updates.tell()
        assertNotNull(note())
        Unit
    }

    @Test
    fun `nothing is announced during a run or when switched off`() = runBlocking {
        busy = true
        updates.tell()
        assertNull(note())
        busy = false
        testContext.graph.store.change { it.copy(updates = false) }
        updates.tell()
        assertNull(note())
        testContext.graph.store.change { it.copy(updates = true) }
        updates.tell()
        assertNotNull(note())
        Unit
    }

    @Test
    fun `after the update a notification opens the app again`() = runBlocking {
        updates.replaced()
        assertNull(note(), "it was installed by hand")
        testContext.graph.store.change { it.copy(updating = "0.11.0") }
        updates.replaced()
        assertEquals("Version 0.11.0 is installed", assertNotNull(note()).extras.getString(Notification.EXTRA_TITLE))
        assertEquals("", testContext.graph.store.settings.first().updating)
    }

    @Test
    fun `the phone gets the file through its own installer`() = runBlocking {
        val apk = File(testContext.cacheDir, "one.apk").apply { writeBytes(bytes) }
        PhoneInstaller(testContext)(apk)
        val session = testContext.packageManager.packageInstaller.mySessions.single()
        assertEquals(testContext.packageName, session.appPackageName)
    }

    @Test
    fun `it is looked for while the app is closed`() {
        val jobs = testContext.getSystemService(android.app.job.JobScheduler::class.java)
        UpdateJob.plan(testContext, true)
        val job = assertNotNull(jobs.getPendingJob(UpdateJob.ID))
        assertTrue(job.isPeriodic && job.isPersisted)
        assertNotNull(job.requiredNetwork)
        UpdateJob.plan(testContext, false)
        assertNull(jobs.getPendingJob(UpdateJob.ID))
    }

    @Test
    fun `the settings keep what was said`() {
        val s = Settings(updates = false, toldVersion = "0.12.0", updating = "0.12.0")
        assertEquals(s, Settings.decode(s.copy(welcomed = true).encode()).copy(welcomed = false))
        assertEquals("0.12.0", s.reset().toldVersion)
        assertFalse(Settings.decode(s.encode()).updates)
    }

    @Test
    fun `only the missing part is asked of the server`() = runBlocking {
        val asked = mutableListOf<String?>()
        var parts = true
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { call ->
            val range = call.requestHeaders.getFirst("Range").also { asked += it }
            val from = if (parts && range != null) range.removePrefix("bytes=").removeSuffix("-").toInt() else 0
            call.sendResponseHeaders(if (from > 0) 206 else 200, bytes.size - from.toLong())
            call.responseBody.use { it.write(bytes, from, bytes.size - from) }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/k.apk"
            val file = File(testContext.cacheDir, "k.part")
            fetchFile(url, file) {}
            assertTrue(file.readBytes().contentEquals(bytes))
            file.writeBytes(bytes.copyOf(1_200))
            fetchFile(url, file) {}
            assertTrue(file.readBytes().contentEquals(bytes))
            parts = false
            file.writeBytes(bytes.copyOf(1_200))
            fetchFile(url, file) {}
            assertTrue(file.readBytes().contentEquals(bytes), "a server without parts")
            assertEquals(listOf(null, "bytes=1200-", "bytes=1200-"), asked)
        } finally {
            server.stop(0)
        }
    }
}
