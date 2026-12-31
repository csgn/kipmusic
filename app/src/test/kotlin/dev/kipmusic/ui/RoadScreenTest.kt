package dev.kipmusic.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.Road
import dev.kipmusic.core.RoadKind
import dev.kipmusic.core.Sample
import dev.kipmusic.core.Special
import dev.kipmusic.core.Task
import dev.kipmusic.core.TaskKind
import dev.kipmusic.data.Coupon
import dev.kipmusic.data.Media
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Play
import dev.kipmusic.data.RoadEntry
import dev.kipmusic.data.Roads
import dev.kipmusic.data.Run
import dev.kipmusic.data.RunState
import dev.kipmusic.data.Walked
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RoadNow
import dev.kipmusic.device.RunNow
import dev.kipmusic.shot
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the tests of the road stand on. */
internal object RoadStand {
    private const val DAY = 86_400L
    private const val NOW = 1_798_459_200L
    private val tasks = listOf(Task(TaskKind.WarmUp), Task(TaskKind.NoStop), Task(TaskKind.NewSound))

    fun run(id: Long, ago: Int, km: Double, place: String = "beach", weather: String = "clear") = Run(
        id, NOW - ago * DAY, NOW - ago * DAY + 2_000, "UTC", km * 1000, (km * 350).toLong(), (km * 350).toLong(), 300, place, weather, 14.0, state = RunState.Finished,
    )

    fun ahead(target: Int = 1) = listOf(
        Walked(RoadEntry(target * 10L + 1, target, RoadKind.Single, 5_000.0, 0), Road(RoadKind.Single, 5_000.0, tasks.take(1)), emptyList(), emptyList()),
        Walked(RoadEntry(target * 10L + 2, target, RoadKind.Ep, 11_000.0, 0), Road(RoadKind.Ep, 11_000.0, tasks.take(2)), emptyList(), emptyList()),
        Walked(RoadEntry(target * 10L + 3, target, RoadKind.Album, 18_000.0, 0), Road(RoadKind.Album, 18_000.0, tasks), emptyList(), emptyList()),
    )

    fun taken(target: Int = 1) = ahead(target).map { if (it.road.kind != RoadKind.Album) it else it.copy(entry = it.entry.copy(chosenUtc = 5), road = it.road.copy(meters = 6_200.0, tasks = listOf(Task(TaskKind.WarmUp, 1, true), Task(TaskKind.NoStop, 1), Task(TaskKind.NewSound)))) }

    fun past(id: Long, target: Int, kind: RoadKind, runs: List<Long>, opened: Boolean, vararg samples: Sample) = Walked(
        RoadEntry(id, target, kind, 6_000.0, 0, 5, NOW - (4 - target) * 3 * DAY, if (opened) NOW else null), Road(kind, 6_000.0, tasks.take(kind.tasks).map { it.copy(done = samples.size > 1) }, 6_000.0), runs,
        samples.mapIndexed { i, it -> Coupon(id * 10 + i, id, it, NOW - (4 - target) * 3 * DAY, if (it == Sample.SportsDrink) NOW else null) },
    )

    val runs = listOf(run(1, 40, 3.0), run(2, 30, 4.2), run(3, 9, 3.1, "forest"), run(4, 6, 2.6, weather = "rain"), run(5, 3, 5.4, "road"), run(6, 1, 6.6))
    val past = listOf(
        past(3, 3, RoadKind.Album, listOf(5, 6), true, Sample.Shoes, Sample.Massage, Sample.Race),
        past(2, 2, RoadKind.Ep, listOf(4), true, Sample.Meal, Sample.Socks),
        past(1, 1, RoadKind.Single, listOf(3), true, Sample.SportsDrink),
    )
    val photo = Media(1, 6, MediaType.Photo, "none.jpg", NOW, "UTC", inMemory = true)
}

class RoadScreenTest : ScreenTestBase() {
    private val s = RoadStand
    private val said = mutableListOf<String>()
    private val does = RoadActions(
        { said += "choose $it" }, { said += "give up $it" }, { said += "start" }, { said += "open $it" }, { said += "record $it" }, { said += "coupons" }, { said += "memory $it" },
    )

    private fun map(roads: Roads, running: Boolean = false, media: List<Media> = emptyList()) = phone { RoadScreen(roads, s.runs, media, running, does) { said += "back" } }

    @Test
    fun `one of three roads is looked at and taken`() {
        map(Roads(s.ahead()))
        rule.shot("RoadMap")
        rule.onNodeWithContentDescription("Album, 18 km").performClick()
        rule.shot("RoadMapAlbum")
        rule.onNodeWithText("Take this road").performClick()
        rule.onNodeWithContentDescription("Single, 5 km").performClick()
        rule.onNodeWithText("Take this road").performClick()
        assertEquals(listOf("choose 13", "choose 11"), said)
        rule.onAllNodesWithText("Give up").assertCountEquals(0)
    }

    @Test
    fun `a mark on the road shows its tasks`() {
        map(Roads(s.taken()))
        rule.onNodeWithText("6.2 / 18 km").assertIsDisplayed()
        rule.shot("RoadTaken")
        rule.onNodeWithContentDescription("Show the tasks: Album, New sound").performClick()
        for (text in listOf("Album tasks", "Warm-up", "No stop", "New sound", "Song 2 of 3")) rule.onAllNodesWithText(text)[0].assertIsDisplayed()
        rule.shot("RoadTasks")
    }

    @Test
    fun `giving up asks first`() {
        map(Roads(s.taken()))
        rule.onNodeWithText("Give up").performClick()
        rule.onNodeWithText("The 6.2 km on this road go back to zero. Runs and medals stay.").assertIsDisplayed()
        rule.shot("RoadGiveUp")
        rule.onNodeWithText("Stay on it").performClick()
        assertTrue(said.isEmpty())
        rule.onNodeWithText("Give up").performClick()
        rule.onAllNodesWithText("Give up")[1].performClick()
        rule.onNodeWithText("Start run").performClick()
        assertEquals(listOf("give up 13", "start"), said)
    }

    @Test
    fun `the road under way stays during a run`() {
        map(Roads(s.taken()), running = true)
        rule.onAllNodesWithText("Give up").assertCountEquals(0)
        rule.onNodeWithText("Back to run").performClick()
        assertEquals(listOf("start"), said)
    }

    @Test
    fun `a finished record waits to be opened`() {
        map(Roads(s.ahead(4), listOf(s.past(3, 3, RoadKind.Album, listOf(5, 6), false, Sample.Shoes)) + s.past.drop(1)))
        rule.onAllNodesWithText("Album finished")[0].assertIsDisplayed()
        rule.shot("RoadWaiting")
        rule.onNodeWithText("Open the record").performClick()
        assertEquals(listOf("open 3"), said)
    }

    @Test
    fun `the way back leads past the records to the beginning`() {
        map(Roads(s.taken(4), s.past, s.runs[2].startUtc))
        val list = rule.onNode(hasScrollToNodeAction())
        list.performScrollToNode(hasText("Longest run"))
        list.performScrollToNode(hasText("Run in the rain"))
        rule.shot("RoadPast")
        rule.onNodeWithText("Run in the rain").performClick()
        list.performScrollToNode(hasText("Forest"))
        list.performScrollToNode(hasText("The beginning"))
        list.performScrollToNode(hasText("4.2 km, Beach"))
        rule.shot("RoadBeginning")
        rule.onNodeWithText("4.2 km, Beach").performClick()
        assertEquals(listOf("record 2", "memory 2"), said)
    }

    @Test
    fun `a record is named after the most special thing about it`() {
        assertEquals(Special.Longest, recordOf(s.past[0], s.runs, listOf(s.photo)).special)
        assertEquals(s.photo, recordOf(s.past[0], s.runs, listOf(s.photo)).cover)
        assertEquals(Special.Rain, recordOf(s.past[1], s.runs, emptyList()).special)
        val plain = recordOf(s.past[2], s.runs, listOf(s.photo))
        assertNull(plain.special)
        assertNull(plain.cover)
        assertEquals("forest", plain.place)
        // Its runs are all deleted.
        assertEquals("", recordOf(s.past[2].copy(runs = listOf(99)), s.runs, emptyList()).place)
    }

    @Test
    fun `a record shows its runs, songs and coupons`() {
        val plays = listOf(Play(1, 5, 1, "Morning Frost", "North Line", 5) to 2, Play(2, 6, 2, "Long Road", "Sea Collective", 6) to 1)
        phone { RecordScreen(recordOf(s.past[0], s.runs, emptyList()), plays, { said += "memory $it" }, { said += "coupons" }) { said += "back" } }
        rule.onNodeWithText("Longest run").assertIsDisplayed()
        rule.shot("Record")
        rule.onNodeWithText("6.6 km").performScrollTo().performClick()
        rule.onNodeWithText("Morning Frost").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("3 coupons").performScrollTo().performClick()
        assertEquals(listOf("memory 6", "coupons"), said)
    }

    @Test
    fun `a touched coupon is used and goes below`() {
        var roads by mutableStateOf(Roads(emptyList(), s.past))
        phone { CouponsScreen(roads.coupons, { id, on -> said += "use $id $on" }) { said += "back" } }
        rule.onNodeWithText("5 new").assertIsDisplayed()
        rule.shot("Coupons")
        rule.onNodeWithText("Running shoes").performClick()
        rule.onNodeWithText("Sports drink").performScrollTo().performClick()
        assertEquals(listOf("use 30 true", "use 10 false"), said)
        // Nobody shall try one in a shop.
        assertEquals(6, rule.onAllNodesWithText("Sample").fetchSemanticsNodes().size)
        rule.runOnUiThread { roads = Roads() }
        rule.onNodeWithText("Open a record and its coupons come here.").assertIsDisplayed()
    }

    @Test
    fun `home leads to the road`() {
        var roads by mutableStateOf(Roads(s.ahead()))
        phone { Column { RoadCard(roads, androidx.compose.ui.Modifier) { said += "map" } } }
        rule.onNodeWithText("Choose a road to the next record").assertIsDisplayed()
        rule.runOnUiThread { roads = Roads(s.taken()) }
        rule.onNodeWithText("Album, 6.2 / 18 km").assertIsDisplayed()
        rule.shot("RoadCard")
        rule.runOnUiThread { roads = Roads(s.ahead(), listOf(s.past(3, 3, RoadKind.Album, listOf(5, 6), false, Sample.Shoes))) }
        rule.onNodeWithText("Album finished").performClick()
        assertEquals(listOf("map"), said)
    }

    @Test
    fun `the summary offers a finished record`() {
        val won = s.past(3, 3, RoadKind.Album, listOf(5, 6), false, Sample.Shoes)
        phone { SummaryScreen(s.runs[5], s.runs, emptyList(), {}, {}, {}, {}, {}, won) { said += "open" } }
        rule.shot("SummaryRecord")
        rule.onNodeWithText("Album finished").performScrollTo().performClick()
        assertEquals(listOf("open"), said)
    }

    private fun running(run: RunNow) = design {
        RunScreen(run, RunMode.Normal, PlayerUi(a, dev.kipmusic.core.ListRef.All, true, 84_000, 217_000), "All songs", SaidCommands(), "Moda", null, null, 20, RunActions(), false)
    }

    private val now = RunNow(1, Goal(GoalType.Free, null), 3420.0, 1180, 1200, kmh = 10.4)

    @Test
    fun `the run shows the road and its task`() {
        val road = s.taken()[2].road
        var run by mutableStateOf(now.copy(road = RoadNow(road)))
        design { RunScreen(run, RunMode.Normal, PlayerUi(a, dev.kipmusic.core.ListRef.All, true, 84_000, 217_000), "All songs", SaidCommands(), "Moda", null, null, 20, RunActions(), false) }
        rule.onNodeWithText("No stop").assertIsDisplayed()
        rule.onNodeWithText("Song 2 of 3").assertIsDisplayed()
        rule.shot("RunRoad")
        rule.onNodeWithText("34%").assertIsDisplayed()
        rule.onNodeWithText("Album").assertIsDisplayed()
        rule.onAllNodesWithText("Open run").assertCountEquals(0)
        rule.shot("RunRoad")
        rule.runOnUiThread { run = now.copy(road = RoadNow(road, told = TaskKind.NoStop)) }
        rule.onNodeWithText("Task done").assertIsDisplayed()
        rule.shot("RunRoadTold")
        // The first song is over, a warm-up has to wait.
        rule.runOnUiThread { run = now.copy(road = RoadNow(Road(RoadKind.Single, 5_000.0, listOf(Task(TaskKind.WarmUp))), late = true)) }
        rule.onAllNodesWithText("Warm-up").assertCountEquals(0)
        rule.runOnUiThread { run = now.copy(road = RoadNow(road.copy(meters = 18_000.0))) }
        rule.onNodeWithText("Album finished").assertIsDisplayed()
    }

    @Test
    fun `a run with a goal keeps its own bar`() {
        running(now.copy(meters = 3_600.0, goal = Goal(GoalType.Distance, 6_000.0), road = RoadNow(s.taken()[2].road)))
        rule.onNodeWithText("60%").assertIsDisplayed()
        rule.onAllNodesWithText("34%").assertCountEquals(0)
    }

    private val won = s.past(3, 3, RoadKind.Album, listOf(5, 6), false, Sample.Shoes, Sample.Massage, Sample.Race)

    @Test
    fun `without animations the coupons are there at once`() {
        phone(bare = true) { OpeningScreen(won, null, { said += "touched" }) { said += "done" } }
        rule.shot("OpeningClosed")
        rule.onNodeWithText("Open the record").performClick()
        rule.onNodeWithText("3 coupons").assertIsDisplayed()
        for (name in listOf("Running shoes", "Massage", "Fun run")) rule.onNodeWithText(name).assertIsDisplayed()
        rule.shot("OpeningDone")
        rule.onNodeWithText("Keep the coupons").performClick()
        assertEquals(listOf("touched", "done"), said)
    }

    @Test
    fun `the opening takes five seconds and can be skipped`() {
        rule.mainClock.autoAdvance = false
        val sound = object : OpeningSound { override fun play() { said += "sound" }; override fun stop() { said += "silence" } }
        rule.setContent { Dressed(dev.kipmusic.data.Settings()) { CompositionLocalProvider(LocalAnimated provides true) { AppFrame(null, {}, null) { OpeningScreen(won, sound, { said += "touched" }) { said += "done" } } } } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Open the record").performClick()
        rule.mainClock.advanceTimeByFrame()
        for (at in listOf(400, 1_000, 1_800, 3_000, 4_350, 4_700)) {
            while (rule.mainClock.currentTime < 500 + at) rule.mainClock.advanceTimeByFrame()
            rule.shot("Opening$at")
        }
        rule.onAllNodesWithText("Keep the coupons").assertCountEquals(0)
        rule.mainClock.advanceTimeBy(1_500)
        rule.onNodeWithText("Keep the coupons").assertIsDisplayed()
        rule.shot("OpeningEnd")
        assertEquals(listOf("touched", "sound"), said)
    }

    @Test
    fun `skipping shows the coupons and ends the sound`() {
        rule.mainClock.autoAdvance = false
        val sound = object : OpeningSound { override fun play() { said += "sound" }; override fun stop() { said += "silence" } }
        rule.setContent { Dressed(dev.kipmusic.data.Settings()) { CompositionLocalProvider(LocalAnimated provides true) { OpeningScreen(won, sound, { said += "touched" }) { said += "done" } } } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Open the record").performClick()
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithText("Skip").performClick()
        rule.mainClock.advanceTimeBy(100)
        rule.onNodeWithText("Keep the coupons").assertIsDisplayed()
        assertEquals(listOf("touched", "sound", "silence"), said)
    }

    @Test
    fun `the pictures stop one after another on what was won`() {
        for (count in 1..4) {
            val stops = List(count) { stopOf(it, count) }
            assertEquals(stops.sorted().distinct(), stops)
            assertTrue(stops.first() >= 2_000 && stops.last() <= 4_300)
            for (i in 0 until count) {
                assertEquals(REEL.toFloat(), reelAt(stops[i], i, count))
                assertEquals(REEL.toFloat(), reelAt(6_000f, i, count))
                assertTrue(reelAt(stops[i] - 400, i, count) < REEL)
            }
        }
    }

    @Test
    fun `the sound rises and ends`() {
        val pcm = openingTone(3)
        assertTrue(pcm.size in TONE_RATE * 4..TONE_RATE * 7)
        // Crossings of zero tell how high it is.
        fun height(from: Double) = (from * TONE_RATE).toInt().let { at -> (at until at + TONE_RATE / 2).count { (pcm[it] < 0) != (pcm[it + 1] < 0) } }
        assertTrue(height(3.4) > height(1.0))
        assertTrue(pcm.takeLast(50).all { abs(it.toInt()) < 400 })
    }

    @Test
    fun `the road belongs to home`() {
        for (screen in listOf(Screen.Road, Screen.Record, Screen.Opening, Screen.Coupons)) assertEquals(Tab.Home, BackStack(listOf(Route(screen, 1))).tab)
    }
}
