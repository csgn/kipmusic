package dev.kipmusic.device

import dev.kipmusic.R
import android.widget.FrameLayout
import android.view.View
import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.os.SystemClock
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.WaterReminder
import dev.kipmusic.data.EpisodeMusic
import dev.kipmusic.data.Settings
import dev.kipmusic.graph
import dev.kipmusic.song
import dev.kipmusic.testContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-rUS")
class ServicesTest {
    private val graph get() = testContext.graph
    private val zone = ZoneId.of("Europe/Istanbul")
    private val notes get() = shadowOf(testContext.getSystemService(NotificationManager::class.java))
    private val alarms get() = shadowOf(testContext.getSystemService(AlarmManager::class.java))

    /** Robolectric does not start the service by itself. The connection is tested in PlayerClientTest. */
    @Before
    fun noPlayer() = shadowOf(testContext as Application).declareComponentUnbindable(ComponentName(testContext, PlaybackService::class.java))

    /** Moves the main thread and gives file and database work time to finish. */
    private fun until(what: String, done: () -> Boolean) {
        repeat(200) {
            if (done()) return
            Thread.sleep(10)
            ShadowLooper.idleMainLooper()
        }
        throw AssertionError(what)
    }

    /** A picture still being drawn would break in the middle of a later test. */
    private fun close(service: ServiceController<RunService>) {
        service.destroy()
        until("still works") { service.get().ended }
    }

    private fun startRun(): ServiceController<RunService> {
        var started = false
        graph.scope.launch {
            graph.run.start(Goal(GoalType.Distance, 5000.0), "beach", "clear", null, zone.id)
            started = true
        }
        until("the run did not start") { started }
        return Robolectric.buildService(RunService::class.java, Intent()).create().startCommand(0, 1)
    }

    @Test
    fun `with location permission distance is measured and the service closes after the run`() {
        shadowOf(testContext as Application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val service = startRun()
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION, service.get().foregroundServiceType)
        val manager = shadowOf(testContext.getSystemService(LocationManager::class.java))
        repeat(30) {
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
            manager.simulateLocation(Location(LocationManager.GPS_PROVIDER).apply {
                latitude = 41 + it * 3 / 111_195.0
                longitude = 29.0
                accuracy = 4f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            })
            ShadowLooper.idleMainLooper()
        }
        assertTrue(graph.run.now.value!!.meters in 60.0..100.0, "${graph.run.now.value}")
        until("no notification") { notes.getNotification(NOTE_RUN) != null }
        var id: Long? = null
        graph.scope.launch { id = graph.run.finish() }
        until("did not finish") { id != null }
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        until("the service did not close") { shadowOf(service.get()).isStoppedBySelf }
        close(service)
    }

    @Test
    fun `without location permission time is still measured`() {
        val service = startRun()
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH, service.get().foregroundServiceType)
        repeat(12) { ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS); Thread.sleep(5); ShadowLooper.idleMainLooper() }
        until("time did not move") { graph.run.now.value!!.activeSec >= 5 }
        assertEquals(0.0, graph.run.now.value!!.meters)
        close(service)
    }

    @Test
    fun `the service waits for the countdown and closes on cancel`() {
        graph.run.starting.value = true
        val service = Robolectric.buildService(RunService::class.java, Intent()).create().startCommand(0, 1)
        repeat(3) { ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS) }
        assertTrue(!shadowOf(service.get()).isStoppedBySelf)
        graph.run.starting.value = false
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        until("the service did not close") { shadowOf(service.get()).isStoppedBySelf }
        close(service)
    }

    private fun note() = notes.getNotification(NOTE_RUN)

    @Suppress("DEPRECATION")
    private fun open(note: Notification) = note.bigContentView?.apply(testContext, FrameLayout(testContext))
    private val ids = listOf(R.id.note_hold, R.id.note_previous, R.id.note_play, R.id.note_next)

    /** Names of the keys in the notification. */
    private fun keys(note: Notification? = note()): List<String> {
        val view = note?.let(::open) ?: return emptyList()
        return ids.map { view.findViewById<View>(it) }.filter { it.visibility == View.VISIBLE }.map { it.contentDescription.toString() }
    }

    /** What the phone does when a key of the notification is pressed. */
    private fun press(service: ServiceController<RunService>, key: String) {
        val app = shadowOf(testContext as Application)
        app.clearStartedServices()
        val view = open(note())!!
        ids.map { view.findViewById<View>(it) }.single { it.contentDescription == key }.performClick()
        service.get().onStartCommand(app.nextStartedService, 0, 2)
    }

    @Test
    fun `the run is paused and resumed from its notification`() {
        val service = startRun()
        until("no pause key") { ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS); keys() == listOf("Pause run") }
        press(service, "Pause run")
        assertTrue(graph.run.now.value!!.paused)
        until("no resume key") { keys() == listOf("Resume run") }
        assertEquals("Break", note().extras.getString(Notification.EXTRA_SUB_TEXT))
        press(service, "Resume run")
        assertTrue(!graph.run.now.value!!.paused)
        until("no pause key again") { keys() == listOf("Pause run") }
        close(service)
    }

    @Test
    fun `the notification shows how the run goes and what plays`() {
        val now = RunNow(1, Goal(GoalType.Distance, 5000.0), meters = 2140.0, activeSec = 750)
        val song = PlayerUi(song("Night road").copy(artist = "Kip"), playing = true)
        val shown = runNote(testContext, Settings(), now, song, null).build()
        assertEquals("2.14 km, 12:30", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("5:50 /km, 42%", shown.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(listOf("Pause run", "Previous song", "Pause music", "Next song"), keys(shown))
        val still = runNote(testContext, Settings(), now.copy(paused = true), song.copy(playing = false), null).build()
        assertEquals(listOf("Resume run", "Previous song", "Play music", "Next song"), keys(still))
    }

    @Test
    fun `the keys of the notification reach the music with the app out of sight`() {
        runBlocking { graph.store.change { it.copy(otherApp = true) } }
        val audio = testContext.getSystemService(AudioManager::class.java)
        shadowOf(audio).setIsMusicActive(true)
        val service = startRun()
        // The app was open and goes out of sight.
        graph.other.connect("screen")
        graph.other.release("screen")
        until("no music keys") { ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS); keys() == listOf("Pause run", "Previous song", "Pause music", "Next song") }
        press(service, "Pause music")
        until("the music did not stop") { keys() == listOf("Pause run", "Previous song", "Play music", "Next song") }
        close(service)
    }

    @Test
    fun `a key of an old notification starts nothing`() {
        val service = Robolectric.buildService(RunService::class.java, Intent()).create()
        service.get().onStartCommand(Intent(RunKey.Pause.name), 0, 1)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        close(service)
    }

    private fun remindEvery(hours: Int) = runBlocking { graph.store.change { it.copy(reminder = WaterReminder(on = true, everyHours = hours)) } }
    private fun at(hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 12, 28, hour, minute)
    private fun millis(time: LocalDateTime) = time.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `the water reminder is set for the next time and moves to tomorrow once the goal is reached`() = runBlocking {
        remindEvery(2)
        WaterAlarm.schedule(testContext, at(10, 30), zone)
        assertEquals(millis(at(11)), alarms.peekNextScheduledAlarm()?.triggerAtMs)
        graph.water.add(2500, at(10, 40).atZone(zone).toEpochSecond(), zone.id)
        WaterAlarm.schedule(testContext, at(10, 45), zone)
        assertEquals(millis(at(9).plusDays(1)), alarms.peekNextScheduledAlarm()?.triggerAtMs)
        graph.store.change { it.copy(reminder = it.reminder.copy(on = false)) }
        WaterAlarm.schedule(testContext, at(10, 50), zone)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    fun `no notification at night or once the goal is reached`() = runBlocking {
        remindEvery(1)
        WaterAlarm.remind(testContext, at(3))
        assertNull(notes.getNotification(NOTE_WATER))
        WaterAlarm.remind(testContext, at(15))
        val note = assertNotNull(notes.getNotification(NOTE_WATER))
        assertEquals("2500 ml left", note.extras.getString(Notification.EXTRA_TEXT))
        testContext.getSystemService(NotificationManager::class.java).cancelAll()
        graph.water.add(2500, at(15).atZone(zone).toEpochSecond(), zone.id)
        WaterAlarm.remind(testContext, at(16))
        assertNull(notes.getNotification(NOTE_WATER))
    }

    private val dayNote get() = notes.getNotification(NOTE_DAY)

    @Test
    fun `the day report is announced once in the evening`() = runBlocking {
        DayAlarm.schedule(testContext, at(10, 30), zone)
        assertEquals(millis(at(20)), alarms.peekNextScheduledAlarm()?.triggerAtMs)
        DayAlarm.remind(testContext, at(19, 59))
        assertNull(dayNote)
        DayAlarm.remind(testContext, at(20))
        assertEquals("Today needs 2,130 kcal", assertNotNull(dayNote).extras.getString(Notification.EXTRA_TEXT))
        assertEquals(OPEN_DAY, shadowOf(dayNote!!.contentIntent).savedIntent.getStringExtra(EXTRA_OPEN))
        testContext.getSystemService(NotificationManager::class.java).cancelAll()
        DayAlarm.remind(testContext, at(20, 5))
        assertNull(dayNote)
        DayAlarm.schedule(testContext, at(20, 5), zone)
        assertEquals(millis(at(20).plusDays(1)), alarms.peekNextScheduledAlarm()?.triggerAtMs)
    }

    @Test
    fun `an opened or switched off day report is not announced`() = runBlocking {
        graph.store.change { it.copy(seenDay = "2026-12-28") }
        DayAlarm.remind(testContext, at(21))
        assertNull(dayNote)
        graph.store.change { it.copy(seenDay = "", dayReport = false) }
        DayAlarm.remind(testContext, at(21))
        assertNull(dayNote)
        DayAlarm.schedule(testContext, at(10), zone)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    fun `the day report waits for the end of a run`() {
        val service = startRun()
        until("the run is not on") { graph.run.now.value != null }
        runBlocking {
            DayAlarm.remind(testContext, at(20))
            assertNull(dayNote)
            DayAlarm.schedule(testContext, at(20), zone)
        }
        assertEquals(millis(at(20, 15)), alarms.peekNextScheduledAlarm()?.triggerAtMs)
        close(service)
    }

    @Test
    fun `the song playing in an episode is found`() {
        val pieces = listOf(EpisodeMusic(episodeId = 1, songId = 7, offsetMs = 1000, durationMs = 5000, songPositionMs = 60_000), EpisodeMusic(episodeId = 1, songId = 8, offsetMs = 9000, durationMs = 1000, songPositionMs = 0))
        assertNull(pieces.at(500))
        assertEquals(7L to 61_500L, pieces.at(2500)!!.let { it.first.songId to it.second })
        assertNull(pieces.at(7000))
        assertEquals(8L, pieces.at(9000)!!.first.songId)
    }
}
