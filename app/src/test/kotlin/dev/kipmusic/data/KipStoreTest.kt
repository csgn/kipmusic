package dev.kipmusic.data

import dev.kipmusic.core.Sex
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kipmusic.core.HeadsetAction
import dev.kipmusic.core.City
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Dst
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.Look
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Place
import dev.kipmusic.core.Stage
import dev.kipmusic.core.WaterReminder
import dev.kipmusic.core.Weather
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.PlaybackSnapshot
import dev.kipmusic.core.Repeat
import dev.kipmusic.openStore
import dev.kipmusic.testContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import dev.kipmusic.PhoneLook
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import dev.kipmusic.core.Trail
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KipStoreTest {
    @get:Rule
    val look = PhoneLook(false)

    private suspend fun TestScope.session(block: suspend (KipStore) -> Unit) {
        val scope = CoroutineScope(coroutineContext + Job())
        block(openStore(scope))
        scope.coroutineContext.job.cancelAndJoin()
    }

    /** The receiver of the headset keys waits for the store on the thread of the screens, while a change made there may be under way. */
    @Test
    fun `a change under way never waits for the thread that made it`() {
        val disk = CoroutineScope(Dispatchers.IO + Job())
        val screens = Executors.newSingleThreadExecutor()
        val store = openStore(disk)
        try {
            repeat(200) { i ->
                val done = screens.submit {
                    CoroutineScope(screens.asCoroutineDispatcher()).launch(start = CoroutineStart.UNDISPATCHED) { store.change { it.copy(name = "a$i") } }
                    runBlocking { store.change { it.copy(weightKg = 50.0 + i) } }
                }
                done.get(5, TimeUnit.SECONDS)
            }
        } finally {
            screens.shutdownNow()
            disk.cancel()
        }
    }

    @Test
    fun `a sex once chosen for the character counts for the calories too`() {
        fun old(look: Int, sex: Sex) = Settings.decode(Settings(look = Look().with(Pick.Sex, look), sex = sex).encode())
        assertEquals(Sex.Female, old(0, Sex.Unsaid).sex)
        assertEquals(1, old(0, Sex.Male).look[Pick.Sex])
        assertEquals(Sex.Unsaid, old(2, Sex.Unsaid).sex)
    }

    @Test
    fun `settings survive a restart`() = runTest {
        session { it.setHeadset(HeadsetMap(double = HeadsetAction.Forward15)) }
        session { assertEquals(HeadsetMap(double = HeadsetAction.Forward15), it.headset.first()) }
    }

    @Test
    fun `the queue survives a restart`() = runTest {
        val saved = PlaybackSnapshot(ListRef.Favorites, listOf(3, 5), 1, 84_000, listOf(1, 0), Repeat.One)
        session { it.setSnapshot(saved) }
        session { assertEquals(saved, it.snapshot.first()) }
        session { it.setSnapshot(null) }
        session { assertNull(it.snapshot.first()) }
    }

    @Test
    fun `a broken setting falls back to the default`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val raw = PreferenceDataStoreFactory.create(scope = scope) { File(testContext.filesDir, "raw.preferences_pb") }
        raw.edit { it[stringPreferencesKey("headsetDouble")] = "no_such"; it[stringPreferencesKey("snapshot")] = "x" }
        assertEquals(HeadsetMap(), KipStore(raw).headset.first())
        assertNull(KipStore(raw).snapshot.first())
        scope.coroutineContext.job.cancelAndJoin()
    }

    @Test
    fun `choices survive a restart`() = runTest {
        val chosen = Settings(
            mile = true, language = "de", h12 = true, city = City.Tokyo, dst = Dst.On, animation = false, weightKg = 82.5, heightCm = 181, age = 41, sex = Sex.Female, seenDay = "2026-12-27", toldDay = "2026-12-26", dayReport = false, weekMeters = 30_000.0,
            reminder = WaterReminder(true, 3, 8, 20, false), look = Look().with(Pick.Hair, 4).of(Sex.Female), theme = KeyTheme.Ready[2],
            stage = Stage(Place.City, Weather.Snow, DayPart.Night), goal = Goal(GoalType.Time, 1800.0), seenWeek = "2026-12-21", toldWeek = "2026-12-14", turnPace = TurnPace.Fast, firstPerson = true, welcomed = true, tips = false, toured = setOf("Home", "Library"), style = AppStyle.Classic, backdrop = Backdrop.Calm, runFolded = true, otherApp = true, trail = (Trail() + (41.0 to 29.0) + (41.01 to 29.02)).led((41.0 to 29.0) to (41.01 to 29.02), listOf(41.0 to 29.0, 41.004 to 29.03, 41.01 to 29.02)), duck = 0,
        )
        session { store -> store.change { chosen } }
        session { assertEquals(chosen, it.settings.first()) }
    }

    @Test
    fun `the look of a phone is switched off whatever was chosen before`() {
        val s = Settings.decode("""{"style":"Phone","firstPerson":true}""")
        assertTrue(s.classic)
        assertFalse(s.held)
    }

    @Test
    fun `the first person view belongs to the phone style`() {
        Features.phoneLook = true
        assertEquals(AppStyle.Classic, Settings().style)
        val s = Settings(style = AppStyle.Phone, firstPerson = true)
        assertTrue(s.held)
        assertFalse(s.copy(style = AppStyle.Classic).held)
        // The choice is kept for the way back.
        assertTrue(s.copy(style = AppStyle.Classic).copy(style = AppStyle.Phone).held)
        assertEquals(AppStyle.Classic, Settings.decode("""{"style":"no_such"}""").style)
        assertEquals(Backdrop.Vivid, Settings.decode("""{"backdrop":"no_such"}""").backdrop)
    }

    @Test
    fun `a reset brings back the first settings and keeps what was made`() = runTest {
        val trail = Trail() + (41.0 to 29.0) + (41.01 to 29.02)
        val goal = Goal(GoalType.Distance, trail.meters)
        val queue = PlaybackSnapshot(ListRef.Favorites, listOf(3, 5), 1, 84_000, listOf(1, 0), Repeat.One)
        session { store ->
            store.change {
                Settings(mile = true, name = "Ada", language = "de", animation = false, weightKg = 82.5, theme = KeyTheme.Ready[2], firstPerson = true, waterGoal = 3_000,
                    reminder = WaterReminder(true), goal = goal, trail = trail, seenWeek = "2026-12-21", toldWeek = "2026-12-14", seenDay = "2026-12-27", toldDay = "2026-12-26", otherApp = true)
            }
            store.setHeadset(HeadsetMap(double = HeadsetAction.Forward15))
            store.setSnapshot(queue)
            store.reset()
        }
        session {
            // Without the seen days the old reports would be announced again.
            assertEquals(Settings(name = "Ada", goal = goal, trail = trail, seenWeek = "2026-12-21", toldWeek = "2026-12-14", seenDay = "2026-12-27", toldDay = "2026-12-26", otherApp = true), it.settings.first())
            assertEquals(HeadsetMap(), it.headset.first())
            assertEquals(queue, it.snapshot.first())
        }
    }

    @Test
    fun `the setup opens for a new app and after a reset, not after an update`() {
        assertFalse(Settings.decode(null).welcomed)
        assertTrue(Settings.decode("""{"h12":true}""").welcomed, "an older version wrote these")
        assertFalse(Settings.decode(Settings(mile = true).encode()).welcomed, "left in the middle of it")
        assertTrue(Settings.decode(Settings(welcomed = true).encode()).welcomed)
        assertFalse(Settings(welcomed = true).reset().welcomed)
    }

    @Test
    fun `the guide remembers what it has told`() {
        assertTrue(Settings.decode("""{"h12":true}""").tips)
        val told = Settings(tips = false, toured = setOf("Home", "Run"))
        assertEquals(told, Settings.decode(told.encode()))
        assertEquals(emptySet(), Settings().toured)
        assertEquals(emptySet(), told.reset().toured)
    }

    @Test
    fun `a broken choice falls back to its own default only`() {
        val read = Settings.decode("""{"h12":true,"city":"Mars","waterGoal":-5,"remindFrom":20,"remindTo":9,"goalType":"Free","look":"x=9"}""")
        assertEquals(Settings(h12 = true, reminder = WaterReminder(startHour = 20), goal = Goal(GoalType.Free, null), welcomed = true), read)
        assertEquals(Settings(), Settings.decode("broken"))
        assertEquals(Settings(), Settings.decode(null))
    }
}
