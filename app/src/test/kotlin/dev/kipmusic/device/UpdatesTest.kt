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

    private val updates by lazy {
        Updates(
            testContext, testContext.graph.store, "0.11.0", { busy }, ReleaseClient { answer() },
            { _, to, onPart -> to.writeBytes(file); onPart(file.size.toLong()) }, { installed += it.readBytes() },
        )
    }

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
        assertEquals(0, File(testContext.cacheDir, "update").list()!!.size, "the file is left behind")
    }

    @Test
    fun `a changed or cut file is not installed`() = runTest {
        updates.check()
        for (wrong in listOf(bytes.copyOf(4_000), bytes.clone().also { it[7] = 0 })) {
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
        assertEquals(UpdateStage.Found, stage)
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
}
