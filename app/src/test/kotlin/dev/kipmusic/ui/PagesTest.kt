package dev.kipmusic.ui

import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Features
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import dev.kipmusic.core.Trail
import dev.kipmusic.core.Body
import dev.kipmusic.ui.scene.EyeView
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.graphics.toPixelMap
import dev.kipmusic.core.Sex
import dev.kipmusic.core.Stage
import dev.kipmusic.core.Place
import androidx.compose.foundation.background
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performTextReplacement
import kotlin.test.assertNotNull
import android.content.Intent
import dev.kipmusic.device.shareIntent
import dev.kipmusic.core.routeLine
import dev.kipmusic.device.SkyHour
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import dev.kipmusic.core.contrast
import dev.kipmusic.core.DayPart
import androidx.compose.ui.test.percentOffset
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.KeyTheme
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Pick
import dev.kipmusic.core.Dst
import dev.kipmusic.core.WaterReminder
import dev.kipmusic.core.Weather
import dev.kipmusic.core.weekOf
import dev.kipmusic.core.worldOf
import dev.kipmusic.data.Breather
import dev.kipmusic.data.Episode
import dev.kipmusic.data.Lists
import dev.kipmusic.data.Media
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Music
import dev.kipmusic.data.Play
import dev.kipmusic.data.Run
import dev.kipmusic.data.RunState
import dev.kipmusic.data.Settings
import dev.kipmusic.data.Show
import dev.kipmusic.data.Water
import dev.kipmusic.device.EpisodeUi
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.PodcastNow
import dev.kipmusic.device.RunNow
import dev.kipmusic.device.Sky
import dev.kipmusic.shot
import dev.kipmusic.song
import dev.kipmusic.testContext
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ZONE = "Europe/Istanbul"

/** Every screen opens with sample records, its picture is written and its main job is tried. */
class PagesTest : ScreenTestBase() {
    private fun utc(day: Int, hour: Int, month: Int = 12) = LocalDate.of(2026, month, day).atTime(hour, 5).atZone(ZoneId.of(ZONE)).toEpochSecond()

    private fun run(id: Long, day: Int, meters: Double, hour: Int = 7, place: String = "beach", month: Int = 12) = Run(
        id, utc(day, hour, month), utc(day, hour, month) + 2434, ZONE, meters, (meters * .338).toLong(), (meters * .36).toLong(), (meters * .072).toInt(), place, "clear", 14.0,
        GoalType.Distance, 6000.0, state = RunState.Finished,
    )

    private val runs = listOf(
        run(1, 28, 7200.0), run(2, 26, 6400.0, 18, "road"), run(3, 24, 10_200.0, 7, "forest"), run(4, 22, 5100.0), run(5, 20, 8000.0, 21, "city"),
        run(6, 17, 6000.0), run(7, 15, 5000.0), run(8, 28, 9000.0, month = 11), run(9, 3, 4000.0, month = 6),
    )
    private val media: List<Media> by lazy {
        val dir = File(testContext.filesDir, "media").apply { mkdirs() }
        listOf(0xFF6E97FF, 0xFFFF7A59, 0xFF2FA39A).forEachIndexed { i, color ->
            val bitmap = Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toInt()) }
            File(dir, "$i.jpg").outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        listOf(
            Media(1, 1, MediaType.Photo, "0.jpg", utc(28, 7) + 600, ZONE, inMemory = true), Media(2, 1, MediaType.Video, "1.jpg", utc(28, 7) + 900, ZONE, 14),
            Media(3, 3, MediaType.Photo, "2.jpg", utc(24, 7) + 600, ZONE, inMemory = true), Media(4, null, MediaType.Photo, "0.jpg", utc(23, 12), ZONE),
        )
    }
    private val songs = listOf(a, song("b", "Long Road", "Sea Collective", 254, id = 2), song("c", "Last Mile", "Side Street", 198, id = 3))
    private val music = Music(songs, Lists())
    private val player = PlayerUi(a, ListRef.All, true, 84_000, 217_000)
    private val sky = Sky(Weather.Clear, 14.0)
    private val shows = listOf(Show(1, "Running thoughts", 0xFF7A59), Show(2, "Sunday long run", 0x6E97FF))
    private val episodes = listOf(
        Episode(1, 1, 1, "When the rain stops", "a.aac", 754, 25, utc(28, 7) + 300, ZONE, true), Episode(2, 2, 3, "Ten kilometres", "b.aac", 420, 25, utc(24, 7) + 300, ZONE, true),
    )
    private val plays = listOf(Play(1, 1, 1, "Morning Frost", "North Line", utc(28, 7)), Play(2, 1, 2, "Long Road", "Sea Collective", utc(28, 7) + 217))
    private val said = mutableListOf<String>()
    private fun label(text: String) = rule.onNodeWithContentDescription(text)

    @Test
    fun `home screen`() {
        phone(bare = true) { HomeScreen(5, sky, HERE, null, weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21)), player, { screen, _ -> said += screen.name }, { said += "toggle" }) }
        rule.shot("Main")
        rule.onNodeWithText("18:40").assertIsDisplayed()
        // The recap shows what is in it.
        rule.onNodeWithText("21.7 km", substring = true).assertIsDisplayed()
        click("Weekly recap is ready")
        click("Gallery")
        assertEquals(listOf("WeekStory", "Gallery"), said)
    }

    @Test
    fun `a waiting run says so on home`() {
        phone(bare = true) { HomeScreen(5, null, HERE, now.copy(paused = true), null, PlayerUi(), { _, _ -> }, {}) }
        rule.shot("MainRunPaused")
        rule.onNodeWithText("Time paused", substring = true).assertExists()
    }

    /** Left, top, right and bottom of the white letters in the middle of the song card on home. */
    private fun letters(title: String): List<Int> {
        val card = label("Open player: $title").fetchSemanticsNode().boundsInRoot
        val all = rule.onRoot().captureToImage().asAndroidBitmap()
        val points = buildList {
            for (y in card.top.toInt() + 4 until card.bottom.toInt() - 4) for (x in (card.left + card.width * .27f).toInt() until card.right.toInt()) {
                val c = all.getPixel(x, y)
                if (android.graphics.Color.red(c) > 200 && android.graphics.Color.green(c) > 200) add(x to y)
            }
        }
        return listOf(points.minOf { it.first }, points.minOf { it.second }, points.maxOf { it.first }, points.maxOf { it.second }, points.hashCode(), ((card.top + card.bottom) / 2).toInt())
    }

    private fun songCard(title: String, artist: String) {
        val one = player.copy(song = player.song!!.copy(title = title, artist = artist))
        phone(bare = true) { androidx.compose.runtime.CompositionLocalProvider(LocalAnimated provides true) { HomeScreen(5, null, HERE, null, null, one, { _, _ -> }, {}) } }
    }

    @Test
    fun `a song without an artist stands in the middle of its card`() {
        songCard("nnnnnn", "")
        val (_, top, _, bottom) = letters("nnnnnn")
        assertEquals(letters("nnnnnn")[5].toFloat(), (top + bottom) / 2f, 5f)
    }

    @Test
    fun `a long song title moves until all of it was seen`() {
        rule.mainClock.autoAdvance = false
        val title = "Lena_Raine_-_Celeste_game_-_First_Steps_(mp3.pm)"
        songCard(title, "North Line")
        rule.mainClock.advanceTimeBy(500)
        rule.shot("LongTitle")
        val before = letters(title)
        rule.mainClock.advanceTimeBy(5_000)
        rule.shot("LongTitleMoved")
        assertTrue(before[4] != letters(title)[4], "the title stands still")
    }

    @Test
    fun `a short song title stands still`() {
        rule.mainClock.autoAdvance = false
        songCard("Frost", "North Line")
        rule.mainClock.advanceTimeBy(500)
        val before = letters("Frost")
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(before, letters("Frost"))
    }

    @Test
    fun `home leads back to the run in progress`() {
        phone(bare = true) { HomeScreen(5, sky, HERE, now, null, player, { screen, _ -> said += screen.name }, {}) }
        rule.shot("MainRun")
        // The run leaves the icons on the screen.
        rule.onNodeWithText("Settings").assertIsDisplayed()
        rule.onNodeWithText("Back to run", substring = true).performClick()
        assertEquals(listOf("Run"), said)
    }

    @Test
    fun `the music of another app can be chosen for a run`() {
        phone {
            SetupScreen(
                Goal(GoalType.Distance, 6000.0), "14°C Clear", music, ListRef.All, KeyTheme.Ready.first(), {}, {}, {},
                other = OtherMusic(listOf("com.spotify.music" to "Spotify"), { said += it }),
            ) { said += "start ${it?.name}" }
        }
        click("Music")
        click("Another app")
        rule.onNodeWithText("Open Spotify").performScrollTo().performClick()
        rule.shot("OtherOpen")
        click("Done")
        rule.waitForIdle()
        rule.onNodeWithText("Another app").assertIsDisplayed()
        rule.onNodeWithText("Start run").performClick()
        assertEquals(listOf("com.spotify.music", "start Other"), said)
    }

    @Test
    fun `another app has its keys without a song`() {
        running(playing = PlayerUi(dev.kipmusic.data.Song(-1, "", "Spotify", "", 0, addedAt = 0), ListRef.Other, true))
        rule.shot("RunOtherPlays")
        rule.onNodeWithText("Spotify").assertIsDisplayed()
        rule.onNodeWithText("left", substring = true).assertDoesNotExist()
        listOf("Previous song", "Pause music", "Next song").forEach { label(it).performClick() }
        assertEquals(listOf("previous", "toggle", "next"), commands.said)
    }

    @Test
    fun `a run waits for the song of another app`() {
        running(playing = PlayerUi(list = ListRef.Other))
        rule.shot("RunOther")
        label("Open music app").performClick()
        assertEquals(listOf("music"), said)
    }

    private var map: MapUi? = null
    private val paper: MapView = { map = it; Box(Modifier.fillMaxSize().background(Color(0xFFE8E4D8))) }

    private fun onMap(what: MapTouch.() -> Unit) { rule.runOnUiThread { map!!.touch!!.what() }; rule.waitForIdle() }

    @Test
    fun `a route is drawn on the map and its length is told`() {
        val asked = mutableListOf<MapPoint>()
        var used = Trail()
        var way by mutableStateOf<List<MapPoint>?>(null)
        var known by mutableStateOf(false)
        val find: FindWay = { from, to -> asked += listOf(from, to); snapshotFlow { known }.first { it }; way }
        phone { TrailScreen(Trail(), null, paper, find, { said += "back" }, { said += "locate" }) { used = it } }
        rule.shot("TrailEmpty")
        // Without a location the first touch is the start.
        click("Location off")
        assertEquals(listOf("locate"), said)
        rule.onNodeWithText("Use route").assertDoesNotExist()
        onMap { add(41.0 to 29.0) }
        rule.onNodeWithText("Use route").assertDoesNotExist()
        onMap { add(41.01 to 29.0) }
        // The length waits for the streets.
        rule.onNodeWithText("Finding the way").assertIsDisplayed()
        rule.onNodeWithText("Use route").assertDoesNotExist()
        rule.shot("TrailWaiting")
        way = listOf(41.0 to 29.0, 41.005 to 29.006, 41.01 to 29.0)
        known = true
        rule.waitForIdle()
        rule.onNodeWithText("1.50 km").assertIsDisplayed()
        rule.shot("TrailDrawn")
        assertEquals(listOf(41.0 to 29.0, 41.01 to 29.0), asked)
        // Where no street is found the line is straight, and it can be asked again.
        way = null
        onMap { add(41.01 to 29.01) }
        rule.onNodeWithText("2.34 km").assertIsDisplayed()
        rule.onNodeWithText("No way was found, a straight line is used.").assertIsDisplayed()
        rule.shot("TrailStraight")
        way = listOf(41.01 to 29.0, 41.012 to 29.005, 41.01 to 29.01)
        click("Try again")
        rule.onNodeWithText("No way was found, a straight line is used.").assertDoesNotExist()
        label("Undo").performClick()
        rule.onNodeWithText("1.50 km").assertIsDisplayed()
        assertEquals(6, asked.size)
        click("Use route")
        assertEquals(map!!.trail, used)
        label("Clear route").performClick()
        rule.waitForIdle()
        assertEquals(Trail(), map!!.trail)
        rule.runOnUiThread { map!!.onLoaded(false) }
        rule.shot("TrailNoMap")
        click("Try again")
        rule.onNodeWithText("Try again").assertDoesNotExist()
    }

    @Test
    fun `a route starts at the runner and its points can be moved`() {
        var here by mutableStateOf<MapPoint?>(null)
        phone { TrailScreen(Trail(), here, paper, { from, to -> listOf(from, from, to) }, {}) {} }
        rule.onNodeWithText("Finding your location").assertIsDisplayed()
        here = 41.0 to 29.0
        rule.waitForIdle()
        rule.onNodeWithText("Finding your location").assertDoesNotExist()
        assertEquals(here, map!!.here)
        assertEquals(listOf(41.0 to 29.0), map!!.trail.stops)
        // The start is the runner, there is nothing to take back yet.
        rule.onNodeWithContentDescription("Undo").assertDoesNotExist()
        onMap { add(41.01 to 29.0) }
        rule.onNodeWithText("1.11 km").assertIsDisplayed()
        onMap { move(1, 41.02 to 29.0) }
        rule.onNodeWithText("2.22 km").assertIsDisplayed()
        onMap { move(0, 41.5 to 29.0) }
        assertEquals(41.0 to 29.0, map!!.trail.stops[0])
        here = 41.01 to 29.0
        rule.onNodeWithText("1.11 km").assertIsDisplayed()
        label("Clear route").performClick()
        rule.waitForIdle()
        assertEquals(listOf(41.01 to 29.0), map!!.trail.stops)
    }

    @Test
    fun `a rough place is on the map but does not change a drawn route`() {
        val old = Trail() + (41.0 to 29.0) + (41.01 to 29.0)
        var here by mutableStateOf<MapPoint?>(null)
        var exact by mutableStateOf(false)
        phone { TrailScreen(old, here, paper, { from, to -> listOf(from, from, to) }, {}, exact = exact) {} }
        // With a route on the map it is also said why the runner is missing.
        rule.onNodeWithText("Finding your location").assertIsDisplayed()
        here = 41.002 to 29.0
        rule.waitForIdle()
        assertEquals(here, map!!.here)
        assertEquals(old.stops, map!!.trail.stops)
        assertFalse(map!!.fixed)
        exact = true
        rule.waitForIdle()
        assertEquals(here, map!!.trail.stops[0])
        assertTrue(map!!.fixed)
    }

    @Test
    fun `the map can always go back to the runner`() {
        phone { TrailScreen(Trail(), 41.0 to 29.0, paper, { _, _ -> null }, {}) {} }
        val before = map!!.asked
        label("Zoom to me").performClick()
        rule.waitForIdle()
        assertTrue(map!!.near && map!!.asked > before)
    }

    @Test
    fun `a route comes back by the same way or in a round`() {
        phone { TrailScreen(Trail() + (41.0 to 29.0) + (41.01 to 29.0) + (41.01 to 29.01), 41.0 to 29.0, paper, { from, to -> listOf(from, from, to) }, {}) {} }
        rule.onNodeWithText("1.95 km").assertIsDisplayed()
        click("Out and back")
        rule.onNodeWithText("3.90 km").assertIsDisplayed()
        rule.shot("TrailBack")
        click("Loop")
        rule.onNodeWithText("3.34 km").assertIsDisplayed()
        click("One way")
        rule.onNodeWithText("1.95 km").assertIsDisplayed()
    }

    @Test
    fun `a point of the route gets a note`() {
        var used = Trail()
        phone { TrailScreen(Trail() + (41.0 to 29.0) + (41.01 to 29.0) + (41.02 to 29.0), 41.0 to 29.0, paper, { from, to -> listOf(from, from, to) }, {}) { used = it } }
        onMap { pick(1) }
        rule.onNodeWithText("Checkpoint 1").assertIsDisplayed()
        rule.shot("TrailPoint")
        label("What is the plan here?").performTextInput("Meet the ")
        label("What is the plan here?").performTextInput("others")
        click("Done")
        rule.waitForIdle()
        assertEquals("Meet the others", map!!.trail.noteOf(1))
        onMap { pick(2) }
        rule.onNodeWithText("Finish").assertIsDisplayed()
        click("Drink water")
        click("Done")
        click("Use route")
        assertEquals("Drink water", used.noteOf(2))
        onMap { pick(1) }
        click("Delete point")
        rule.waitForIdle()
        assertEquals(listOf(41.0 to 29.0, 41.02 to 29.0), map!!.trail.stops)
        assertEquals("Drink water", map!!.trail.noteOf(1))
        // The start belongs to the runner.
        onMap { pick(0) }
        rule.onNodeWithText("Delete point").assertDoesNotExist()
    }

    @Test
    fun `the run shows its route but does not let it be changed`() {
        val trail = (Trail() + (41.0 to 29.0) + (41.01 to 29.0) + (41.02 to 29.0)).noted(1, "Rest here")
        val on = now.copy(trail = trail, next = trail.checkpoints[0], nextMeters = 450.0, at = 41.006 to 29.0)
        var run by mutableStateOf(on)
        scene.motion.snap(10.6)
        design { RunScreen(run, RunMode.Normal, player, "All songs", commands, "Moda, Istanbul", null, null, 20, RunActions(), map = paper) }
        rule.onNodeWithText("Rest here").assertIsDisplayed()
        rule.onNodeWithText("0.45 km").assertIsDisplayed()
        rule.shot("RunRoute")
        label("Open map").performClick()
        rule.waitForIdle()
        assertEquals(trail, map!!.trail)
        assertEquals(41.006 to 29.0, map!!.here)
        assertNull(map!!.touch)
        assertTrue(map!!.near)
        rule.shot("RunMap")
        label("Whole route").performClick()
        rule.waitForIdle()
        assertFalse(map!!.near)
        label("Close").performClick()
        rule.waitForIdle()
        label("Open map").assertIsDisplayed()
        run = on.copy(next = trail.checkpoints[1], nextMeters = 1100.0, reached = trail.checkpoints[0])
        rule.onNodeWithText("Rest here reached").assertIsDisplayed()
        run = on.copy(next = null, reached = trail.checkpoints[1])
        rule.onNodeWithText("Route completed").assertIsDisplayed()
        run = now
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Open map").assertDoesNotExist()
    }

    @Test
    fun `the pins of the map`() {
        design {
            androidx.compose.foundation.layout.Row(Modifier.background(Color(0xFFE8E4D8))) {
                for (pin in listOf(flagPin(3f), numberPin("1", 3f), numberPin("12", 3f), numberPin("128", 3f))) androidx.compose.foundation.Image(pin.asImageBitmap(), null)
            }
        }
        rule.shot("MapPins")
        val pin = flagPin(1f)
        // Its tip stands on the finish.
        assertNotEquals(0, pin.getPixel(pin.width / 2, pin.height - 4))
        assertEquals(0, pin.getPixel(2, pin.height - 2))
    }

    @Test
    fun `a finger takes the nearest point of the map`() {
        val points = listOf(100f to 100f, 200f to 100f, 210f to 100f)
        assertEquals(1, grabbed(points, 190f, 110f, 30f))
        assertEquals(2, grabbed(points, 215f, 90f, 30f))
        assertNull(grabbed(points, 150f, 160f, 30f))
        // The start is not taken.
        assertNull(grabbed(points, 100f, 100f, 30f))
        assertEquals(0, grabbed(points, 100f, 100f, 30f, from = 0))
    }

    @Test
    fun `a route sets the distance and cannot be mixed with a typed one`() {
        var trail by mutableStateOf(emptyList<MapPoint>())
        var goal by mutableStateOf(Goal(GoalType.Distance, 6000.0))
        phone {
            SetupScreen(goal, "14°C Clear", music, ListRef.All, KeyTheme.Ready.first(), { goal = it }, {}, {}, trail = trail, onTrail = { said += "map" }) {}
        }
        // Nothing is drawn yet: the map opens and the goal stays.
        click("Route")
        assertEquals(listOf("map"), said)
        assertEquals(6000.0, goal.value)
        rule.runOnUiThread { trail = listOf(41.0 to 29.0, 41.01 to 29.0, 41.012 to 29.012); goal = Goal(GoalType.Distance, dev.kipmusic.core.trailMeters(trail)) }
        rule.onNodeWithText("2.14").assertIsDisplayed()
        rule.onNodeWithContentDescription("Increase").assertDoesNotExist()
        rule.shot("NewRunTrail")
        label("Change route").performClick()
        assertEquals(listOf("map", "map"), said)
        // A typed distance replaces it, the drawing is kept for the way back.
        click("Distance")
        assertEquals(6000.0, goal.value)
        rule.onNodeWithText("2.14").assertDoesNotExist()
        label("Increase").assertIsDisplayed()
        click("Route")
        rule.onNodeWithText("2.14").assertIsDisplayed()
        assertEquals(2, said.size)
    }

    @Test
    fun `the apps of the phone are found and opened`() {
        fun app(name: String) = PhoneApp(name, android.content.ComponentName("some.app", name))
        val red = ImageBitmap(8, 8).also { androidx.compose.ui.graphics.Canvas(it).drawRect(0f, 0f, 8f, 8f, androidx.compose.ui.graphics.Paint().apply { color = Color.Red }) }
        phone { AppsScreen(listOf(app("Calendar"), app("Camera"), app("Messages")), { red }, {}) { said += it.name } }
        rule.shot("Apps")
        label("Find an app").performTextInput("me")
        rule.onNodeWithText("Calendar").assertDoesNotExist()
        rule.onNodeWithText("Camera").assertIsDisplayed()
        click("Messages")
        assertEquals(listOf("Messages"), said)
        label("Find an app").performTextInput("xyz")
        rule.onNodeWithText("There is no app with this name.").assertIsDisplayed()
    }

    @Test
    fun `the map gets the line and its named points`() {
        val features = org.json.JSONObject(trailJson(Trail.of("41.0,29.0;41.2,29.2").copy(ways = listOf(listOf(41.0 to 29.0, 41.1 to 29.1, 41.2 to 29.2))))).getJSONArray("features")
        val all = (0 until features.length()).map { features.getJSONObject(it) }
        // GeoJSON writes the longitude first.
        assertEquals("[[29,41],[29.1,41.1],[29.2,41.2]]", all[0].getJSONObject("geometry").getJSONArray("coordinates").toString().replace("29.0,41.0", "29,41"))
        // Only what was touched is a point, the bends of the streets are not.
        assertEquals(listOf("start", "end"), all.drop(1).map { it.getJSONObject("properties").getString("kind") })
        assertEquals(1, org.json.JSONObject(trailJson(Trail() + (41.0 to 29.0))).getJSONArray("features").length())
    }

    @Test
    fun `whoever comes back finds the finish at the start`() {
        val trail = (Trail() + (41.0 to 29.0) + (41.1 to 29.0) + (41.2 to 29.0)).noted(1, "Say \"hi\"").by(dev.kipmusic.core.Return.Same)
        val spots = org.json.JSONObject(trailJson(trail)).getJSONArray("features").let { all -> (1 until all.length()).map { all.getJSONObject(it) } }
        assertEquals(listOf("start", "between", "between", "end"), spots.map { it.getJSONObject("properties").getString("kind") })
        assertEquals(41.0, spots.last().getJSONObject("geometry").getJSONArray("coordinates").getDouble(1))
        assertEquals(listOf("1", "2"), spots.subList(1, 3).map { it.getJSONObject("properties").getString("icon") })
        assertEquals("Say \"hi\"", spots[1].getJSONObject("properties").getString("note"))
    }

    @Test
    fun `the report of a day tells the calories used and needed`() {
        val own = Settings(style = AppStyle.Phone, firstPerson = true, heightCm = 180, weightKg = 80.0, age = 30, sex = Sex.Male, waterGoal = 2_500)
        phone(own) { DayScreen(LocalDate.of(2026, 12, 28), listOf(runs[0]), 750, true, { said += "remind $it" }, { said += "body" }, { said += "back" }) }
        rule.shot("Day")
        // 2450 for the body and light movement, 518 for the run.
        rule.onNodeWithText("2,968 kcal").assertIsDisplayed()
        rule.onNodeWithText("2,450 kcal").assertIsDisplayed()
        rule.onNodeWithText("518 kcal").assertIsDisplayed()
        rule.onNodeWithText("750 ml / 2500 ml").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Height, weight, calories").performScrollTo().performClick()
        label("Evening notification").performScrollTo().performClick()
        assertEquals(listOf("body", "remind false"), said)
    }

    @Test
    fun `the measures are entered in the character editor and change its shape`() {
        var own by mutableStateOf(Settings(style = AppStyle.Phone, firstPerson = true))
        rule.setContent {
            CompositionLocalProvider(LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(LocalResources.current, own, today)) {
                DesignSize { PhoneFrame(null, false) { WardrobeScreen(WardrobeMode.Body, false, {}, {}) } }
            }
        }
        fun picture() = rule.onRoot().captureToImage().toPixelMap().buffer.copyOf()
        rule.waitForIdle()
        rule.shot("Measures")
        val before = picture()
        label("Increase: Height").performScrollTo().performClick()
        assertEquals(173, scene.body.heightCm)
        // A held key goes on.
        label("Increase: Weight").performScrollTo().performTouchInput { down(center); advanceEventTime(2_000) }
        rule.mainClock.advanceTimeBy(2_000)
        label("Increase: Weight").performTouchInput { up() }
        rule.waitForIdle()
        assertTrue(scene.body.weightKg in 80.0..95.0, "${scene.body.weightKg}")
        label("Increase: Age").performScrollTo().performClick()
        assertEquals(31, scene.body.age)
        rule.onNodeWithText("Male").performScrollTo().performClick()
        assertEquals(Sex.Male, scene.body.sex)
        assertEquals(1, scene.look[Pick.Sex], "the character is not drawn as chosen")
        // The only place to choose it.
        click("Face")
        rule.onNodeWithText("Female").assertDoesNotExist()
        click("Body")
        rule.runOnUiThread { scene.body = scene.body.copy(weightKg = 110.0) }
        rule.waitForIdle()
        rule.shot("MeasuresBroad")
        assertTrue(picture().zip(before).count { (a, b) -> a != b } > 3_000)
        rule.runOnUiThread { own = own.copy(pound = true); scene.body = scene.body.copy(weightKg = 48.0, heightCm = 160) }
        rule.onNodeWithText("5′3″").performScrollTo().assertIsDisplayed()
        rule.shot("MeasuresSlim")
        // The height shows in the picture of the front camera too.
        val small = picture()
        rule.runOnUiThread { scene.body = scene.body.copy(heightCm = 200, weightKg = 75.0) }
        rule.waitForIdle()
        rule.shot("MeasuresTall")
        assertTrue(picture().zip(small).count { (a, b) -> a != b } > 20_000)
    }

    @Test
    fun `the profile tells who runs and what was reached`() {
        val dir = File(testContext.filesDir, "media").apply { mkdirs() }
        File(dir, "k.jpg").outputStream().use { Bitmap.createBitmap(108, 135, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF2FA39A.toInt()) }.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        var own by mutableStateOf(Settings(style = AppStyle.Phone, firstPerson = true, heightCm = 181, weightKg = 77.0, age = 41))
        val collage = Media(30, 1, MediaType.Collage, "k.jpg", utc(28, 9), ZONE)
        rule.setContent {
            CompositionLocalProvider(LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(LocalResources.current, own, today)) {
                DesignSize {
                    PhoneFrame({}) { ProfileScreen(runs, listOf(collage), { own = own.copy(name = it) }, { said += "body" }, { said += "medals" }, { said += "run $it" }, { said += "collage $it" }) { said += "new" } }
                }
            }
        }
        rule.onNodeWithText("181 cm, 77 kg, Age 41").assertIsDisplayed().performClick()
        label("Edit name").performClick()
        label("Your name").performTextReplacement("  Ada ")
        click("Save")
        rule.waitForIdle()
        rule.onNodeWithText("Ada").assertIsDisplayed()
        rule.shot("Profile")
        val long = runs.maxBy { it.distanceM }
        rule.onNodeWithText("Longest run").performScrollTo().performClick()
        rule.onNodeWithText("Best week").performScrollTo()
        // Only what was earned is shown, the rest is behind the key.
        rule.onNodeWithContentDescription("First run", substring = true).performScrollTo()
        rule.onNodeWithContentDescription("1000 km", substring = true).assertDoesNotExist()
        rule.onNodeWithText("All").performScrollTo().performClick()
        rule.onNodeWithText("New collage").performScrollTo().performClick()
        // The strip scrolls sideways, the page is brought up by hand.
        rule.onNodeWithText("New collage").performTouchInput { swipe(center, center - Offset(0f, 900f)) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Collage, December 28").assertIsDisplayed().performClick()
        rule.shot("ProfileEnd")
        assertEquals(listOf("body", "run ${long.id}", "medals", "new", "collage 30"), said)
    }

    @Test
    fun `a new profile says how it fills`() {
        phone { ProfileScreen(emptyList(), emptyList(), {}, {}, {}, {}, {}, null) }
        rule.shot("ProfileEmpty")
        for (text in listOf("Your name", "Records appear after the first run.", "Shared collages are kept here.")) rule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("New collage").assertDoesNotExist()
    }

    @Test
    fun `all data is deleted only after a question that offers a backup`() {
        phone { SettingsScreen(true, worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH), {}, { said += it.name }, onDeleteAll = { said += "deleted" }) }
        fun ask() { rule.onNodeWithText("Delete all data").performScrollTo().performClick(); rule.waitForIdle() }
        ask()
        rule.onNodeWithText("Delete all data?").assertIsDisplayed()
        rule.shot("SettingsDeleteAll")
        click("Cancel")
        rule.waitForIdle()
        rule.onNodeWithText("Delete all data?").assertDoesNotExist()
        ask()
        click("Back up first")
        rule.waitForIdle()
        assertEquals(listOf("Backup"), said)
        ask()
        rule.onAllNodesWithText("Delete all data").onLast().performClick()
        rule.waitForIdle()
        assertEquals(listOf("Backup", "deleted"), said)
    }

    @Test
    fun `the settings are reset only after a question`() {
        phone { SettingsScreen(true, worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH), {}, {}, onReset = { said += "reset" }) }
        fun ask() { rule.onNodeWithText("Reset settings").performScrollTo().performClick(); rule.waitForIdle() }
        ask()
        rule.onNodeWithText("Reset the settings?").assertIsDisplayed()
        rule.shot("SettingsReset")
        click("Cancel")
        rule.waitForIdle()
        rule.onNodeWithText("Reset the settings?").assertDoesNotExist()
        assertEquals(emptyList(), said)
        ask()
        rule.onAllNodesWithText("Reset settings").onLast().performClick()
        rule.waitForIdle()
        assertEquals(listOf("reset"), said)
        rule.onNodeWithText("Reset the settings?").assertDoesNotExist()
    }

    @Test
    fun `the settings offer no other look`() {
        Features.phoneLook = false
        phone(Settings(style = AppStyle.Phone, firstPerson = true)) { SettingsScreen(true, worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH), {}, {}) }
        rule.onNodeWithText("Weather background").assertExists()
        rule.onNodeWithText("App style").assertDoesNotExist()
        rule.onNodeWithContentDescription("First person view").assertDoesNotExist()
        rule.onNodeWithContentDescription("Home screen mode").assertDoesNotExist()
    }

    @Test
    fun `the classic style has no first person view and no home screen mode`() {
        var own by mutableStateOf(Settings(style = AppStyle.Phone))
        var isHome by mutableStateOf(false)
        rule.setContent {
            CompositionLocalProvider(LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(LocalResources.current, own, today)) {
                DesignSize { PhoneFrame(null) { SettingsScreen(true, worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH), { own = it(own) }, {}, isHome) } }
            }
        }
        rule.onNodeWithText("Classic").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(AppStyle.Classic, own.style)
        rule.onNodeWithContentDescription("First person view").assertDoesNotExist()
        rule.onNodeWithContentDescription("Home screen mode").assertDoesNotExist()
        rule.onNodeWithText("Phone").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(AppStyle.Phone, own.style)
        rule.onNodeWithContentDescription("First person view").assertExists()
        rule.onNodeWithContentDescription("Home screen mode").assertExists()
        // The style stays as it is while the phone has kipmusic as its home screen.
        isHome = true
        rule.waitForIdle()
        rule.onNodeWithText("Classic").assertDoesNotExist()
        rule.onNodeWithText("Cannot be changed while home screen mode is on").assertExists()
    }

    @Test
    fun `the settings lie in groups`() {
        phone { SettingsScreen(true, worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH), {}, { said += it.name }) }
        rule.waitForIdle()
        rule.shot("SettingsGroups")
        val order = listOf("Run and headset", "Goals", "Headphone buttons", "Sound", "Appearance", "Character and theme", "Size", "Language and region", "Language", "Units", "Data", "Backup")
        // Scrolling moves the page, so each is compared with the one right after it.
        order.zipWithNext().forEach { (a, b) ->
            rule.onNodeWithText(b).performScrollTo()
            fun at(text: String) = rule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y
            assertTrue(at(a) < at(b), "$a $b")
        }
        assertEquals(0, rule.onAllNodesWithText("Height, weight, calories").fetchSemanticsNodes().size)
    }

    @Test
    fun `a tall and broad runner stays inside the run screen`() {
        scene.body = Body(200, 125.0)
        running()
        rule.shot("RunBroad")
        rule.runOnUiThread { scene.body = Body(150, 42.0) }
        rule.waitForIdle()
        rule.shot("RunSlim")
    }

    @Test
    fun `home offers the report in the evening`() {
        phone(bare = true) { HomeScreen(5, sky, HERE, null, null, player, { screen, _ -> said += screen.name }, {}, dayKcal = 2_690) }
        rule.shot("MainDay")
        click("Day report is ready")
        assertEquals(listOf("Day"), said)
    }

    @Test
    fun `new run`() {
        var goal by mutableStateOf(Goal(GoalType.Distance, 6000.0))
        phone { SetupScreen(goal, "14°C Clear", music, ListRef.All, KeyTheme.Ready.first(), { goal = it }, { said += "scene" }, { said += "look" }) { said += "start ${it?.name}" } }
        rule.shot("NewRun")
        // The weather is a picture, a bare word there says nothing about what the key does.
        rule.onNodeWithText("14°C Clear").assertDoesNotExist()
        label("Choose place, weather and time: 14°C Clear").performClick()
        assertEquals(listOf("scene"), said)
        said.clear()
        label("Increase").performClick()
        assertTrue(goal.value!! > 6000)
        click("Time")
        rule.shot("NewRunTime")
        click("Free")
        rule.shot("NewRunFree")
        assertEquals(GoalType.Free, goal.type)
        click("Look")
        assertEquals("look", said.removeAt(0))
        rule.onNodeWithText("Start run").performClick()
        assertEquals(listOf("start ${ListRef.All.name}"), said)
    }

    private val now = RunNow(1, Goal(GoalType.Distance, 6000.0), 3420.0, 1180, 1200, kmh = 10.4)

    private fun running(
        run: RunNow = now, mode: RunMode = RunMode.Normal, fix: String? = null, voice: PodcastNow? = null, playing: PlayerUi = player, folded: Boolean = false,
    ) {
        scene.speed = 10.6
        scene.motion.snap(10.6)
        design {
            RunScreen(
                run, mode, playing, "All songs", commands, "Moda, Istanbul", fix, voice, 20,
                RunActions(
                    { said += "menu" }, { said += "music" }, { said += "camera" }, { said += "pause" }, { said += "resume" }, { said += "finish" },
                    { said += "$it" }, { said += "record" }, {}, {}, { said += "voice" }, fold = { said += "fold $it" },
                ),
                folded,
            )
        }
    }

    private val commands = SaidCommands()

    @Test
    fun `run screen`() {
        running(fix = "Waiting for location")
        rule.shot("Run")
        listOf("Lock screen", "Home screen", "Record podcast").forEach { label(it).performClick() }
        click("Pause run")
        assertEquals(listOf("Locked", "menu", "record", "pause"), said)
    }

    @Test
    fun `the run keys send commands to the music`() {
        running()
        label("Next song").performClick()
        label("Previous song").performClick()
        label("Pause music").performClick()
        assertEquals(listOf("next", "previous", "toggle"), commands.said)
    }

    @Test
    fun `the scene fades into the panel without an edge`() {
        var folded by mutableStateOf(false)
        design { RunScreen(now, RunMode.Normal, player, "All songs", commands, "Moda, Istanbul", null, null, 20, RunActions(), folded) }
        for (part in listOf(false, true)) {
            rule.runOnUiThread { folded = part }
            rule.waitForIdle()
            val map = rule.onRoot().captureToImage().asAndroidBitmap()
            // At the left edge, but above the towel on the sand the panel is still out of sight.
            val x = map.width / 100
            val rows = (map.height * 73 / 100..map.height * 99 / 100).map { map.getPixel(x, it) }
            val step = rows.zipWithNext().maxOf { (a, b) -> listOf(16, 8, 0).maxOf { kotlin.math.abs((a shr it and 0xFF) - (b shr it and 0xFF)) } }
            assertTrue(step <= 12, "a step of $step")
            // The top of the panel is not a line from edge to edge either, whatever is drawn below it.
            val lines = (map.height * 60 / 100 until map.height * 72 / 100).count { y ->
                (0 until map.width step 7).count { at -> (map.getPixel(at, y) shr 8 and 0xFF) - (map.getPixel(at, y + 1) shr 8 and 0xFF) > 12 } > map.width / 7 / 2
            }
            assertEquals(0, lines)
            // The writing stands on the ground of the place itself.
            val low = map.getPixel(x, map.height * 845 / 1000)
            assertEquals(scene.floor.toArgb().toString(16), low.toString(16))
        }
    }

    @Test
    fun `the panel follows the place`() {
        running()
        for ((place, weather, part) in listOf(
            Triple(Place.Mount, Weather.Snow, DayPart.Day), Triple(Place.City, Weather.Clear, DayPart.Night), Triple(Place.Forest, Weather.Clear, DayPart.Day),
            Triple(Place.Road, Weather.Clear, DayPart.Dusk), Triple(Place.Desert, Weather.Fog, DayPart.Dawn),
        )) {
            rule.runOnUiThread { scene.stage = Stage(place, weather, part) }
            rule.waitForIdle()
            rule.shot("RunAt-$place")
        }
    }

    @Test
    fun `the panel of a run is pulled down and up`() {
        running()
        label("Make the panel small").performTouchInput { swipeDown(centerY, centerY + 300) }
        assertEquals("fold true", said.single())
        label("Make the panel large").performClick()
        assertEquals(listOf("fold true", "fold false"), said)
    }

    @Test
    fun `the keys of a run are round`() {
        var down by mutableStateOf(false)
        var run by mutableStateOf(now)
        design { RunScreen(run, RunMode.Normal, player, "All songs", commands, "Moda, Istanbul", null, null, 20, RunActions(), down) }
        for (paused in listOf(false, true)) for (folded in listOf(false, true)) {
            rule.runOnUiThread { down = folded; run = now.copy(paused = paused) }
            rule.waitForIdle()
            rule.shot("Round-$paused-$folded")
            val names = if (paused) listOf("Pause music", "Continue run", "Hold to finish") else listOf("Previous song", "Pause music", "Next song")
            val (first, main, last) = names.map { label(it).fetchSemanticsNode().boundsInRoot }
            for (key in listOf(first, main, last)) assertEquals(key.width, key.height, 1f, "$names")
            assertEquals(first.width, last.width, 1f)
            assertTrue(main.width > first.width)
            // Large enough to hit while running.
            val wide = rule.onRoot().fetchSemanticsNode().size.width
            assertTrue(first.width >= .175f * wide && main.width >= .22f * wide, "$first $main of $wide")
        }
    }

    @Test
    fun `a pulled down panel leaves the keys in a column at the right`() {
        running(folded = true)
        rule.shot("RunFolded")
        fun place(text: String) = label(text).fetchSemanticsNode().boundsInRoot
        val (next, music, previous) = listOf("Next song", "Pause music", "Previous song").map(::place)
        assertTrue(next.bottom < music.top && music.bottom < previous.top, "$next $music $previous")
        assertTrue(next.left > rule.onRoot().fetchSemanticsNode().size.width * .7f)
        label("Next song").performClick()
        label("Make the panel large").performClick()
        click("Pause run")
        assertEquals(listOf("fold false", "pause"), said)
    }

    @Test
    fun `a break keeps its three keys in the column too`() {
        running(now.copy(paused = true, breakSec = 42), folded = true)
        rule.shot("BreakFolded")
        label("Continue run").performClick()
        label("Pause music").performClick()
        label("Hold to finish").assertIsDisplayed()
        assertEquals(listOf("resume"), said)
        assertEquals(listOf("toggle"), commands.said)
    }

    @Test
    fun `a run tells where it is and has no weather key`() {
        running()
        rule.onNodeWithText("Moda, Istanbul").assertIsDisplayed()
        rule.onNodeWithContentDescription("Choose place, weather and time", substring = true).assertDoesNotExist()
    }

    @Test
    fun `run without music`() {
        running(playing = PlayerUi())
        rule.shot("RunNoMusic")
        label("Add music").performClick()
        assertEquals(listOf("music"), said)
    }

    @Test
    fun `during a break resuming takes one tap and finishing a long press`() {
        running(now.copy(paused = true, breakSec = 42))
        rule.shot("Break")
        label("Continue run").performClick()
        assertEquals(listOf("resume"), said)
        label("Hold to finish").performTouchInput { click() }
        assertEquals(listOf("resume"), said)
    }

    @Test
    fun `podcast panel`() {
        running(voice = PodcastNow(1, 65, false, List(40) { (it % 7) / 7f }))
        rule.shot("PodRecord")
        rule.onNodeWithText("Finish and save").performClick()
        assertEquals(listOf("voice"), said)
    }

    @Test
    fun `full screen and lock`() {
        running(mode = RunMode.Full)
        rule.shot("FullKeys")
        rule.mainClock.advanceTimeBy(HIDE_MS + 500)
        rule.shot("Full")
        // The first touch does not change the music, it only shows the keys.
        label("Show buttons").performClick()
        assertTrue(commands.said.isEmpty())
        label("Next song").assertIsDisplayed()
    }

    @Test
    fun `the run can be paused in full screen`() {
        running(mode = RunMode.Full)
        click("Pause run")
        assertEquals(listOf("pause", "Normal"), said)
    }

    @Test
    fun `the finish key shows during a break while recording a podcast`() {
        running(now.copy(paused = true, breakSec = 5), voice = PodcastNow(1, 65, false, emptyList()))
        label("Hold to finish").assertIsDisplayed()
    }

    @Test
    fun `touches send no commands while locked`() {
        running(mode = RunMode.Locked)
        rule.shot("Lock")
        label("Hold to unlock").performTouchInput { click() }
        rule.onNodeWithContentDescription("Next song").assertDoesNotExist()
        assertTrue(said.isEmpty() && commands.said.isEmpty())
    }

    @Test
    fun `countdown`() {
        design { Countdown(3) { said += "cancel" } }
        rule.shot("Countdown")
        click("Cancel")
        assertEquals(listOf("cancel"), said)
    }

    @Test
    fun `run summary`() {
        phone { SummaryScreen(runs[0], runs, listOf(Breather(1, 600, 70)), {}, { said += "memory" }, { said += "new" }, { said += "home" }) { said += "collage" } }
        rule.shot("Summary")
        click("Home")
        click("Open memory")
        click("New run")
        click("Make a collage")
        assertEquals(listOf("home", "memory", "new", "collage"), said)
    }

    @Test
    fun `three calendar views`() {
        phone { CalendarScreen(runs, media, {}, { said += "run $it" }, {}) { said += "day $it" } }
        rule.shot("Calendar")
        click("Week")
        rule.shot("CalendarWeek")
        click("Year")
        rule.shot("CalendarYear")
    }

    private fun drag(on: String, x: Float) {
        rule.onNodeWithText(on).performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(x / 10, 0f), 40) }; advanceEventTime(300); up() }
        rule.waitForIdle()
    }

    @Test
    fun `the calendar is swiped through and led back to today`() {
        phone { CalendarScreen(runs, media, {}, {}, {}, {}) }
        rule.onNodeWithText("Today").assertDoesNotExist()
        // The future has no runs.
        drag("December 2026", -400f)
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        drag("December 2026", 400f)
        rule.onNodeWithText("November 2026").assertIsDisplayed()
        rule.shot("CalendarPast")
        drag("November 2026", 400f)
        drag("October 2026", -400f)
        rule.onNodeWithText("November 2026").assertIsDisplayed()
        click("Today")
        rule.onNodeWithText("December 2026").assertIsDisplayed()
        rule.onNodeWithText("Today").assertDoesNotExist()
        click("Year")
        drag("2026", 400f)
        rule.onNodeWithText("2025").assertIsDisplayed()
        click("Today")
        rule.onNodeWithText("2026").assertIsDisplayed()
        click("Week")
        rule.onNodeWithText("Today").assertDoesNotExist()
        drag("Weekly goal", 400f)
        rule.onNodeWithText("Today").assertIsDisplayed()
    }

    @Test
    fun `achievements`() {
        phone { MedalsScreen(runs, {}, {}) }
        rule.shot("Awards")
    }

    @Test
    fun `a week without runs has no review to open`() {
        var shown by mutableStateOf(runs)
        phone { MedalsScreen(shown, {}, {}) }
        rule.onNodeWithText("Last week in review").assertIsDisplayed()
        shown = listOf(runs[0], runs[5])
        rule.waitForIdle()
        rule.onNodeWithText("Last week in review").assertDoesNotExist()
        // A run too short to count is no reason either.
        shown = listOf(runs[0], run(20, 24, 40.0).copy(activeSec = 30))
        rule.waitForIdle()
        rule.onNodeWithText("Last week in review").assertDoesNotExist()
    }

    @Test
    fun `the review skips pages with nothing to show`() {
        val week = weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21))
        phone(bare = true) { WeekStoryScreen(week, null, null, emptyList(), 20_000.0, {}, {}, { said += "close" }) }
        repeat(2) { click("Continue") }
        rule.onNodeWithText("This week’s goal", substring = true).assertExists()
        rule.onNodeWithText("Continue").assertDoesNotExist()
        rule.onNodeWithText("Close").performClick()
        assertEquals(listOf("close"), said)
    }

    @Test
    fun `the review is announced once and only with runs`() {
        val facts = runs.map { it.facts }
        val week = LocalDate.of(2026, 12, 21)
        assertTrue(Settings().reviewNews(facts, week))
        val told = Settings(toldWeek = "$week")
        assertEquals(listOf(false, true), listOf(told.reviewNews(facts, week), told.reviewReady(facts, week)))
        val seen = Settings(seenWeek = "$week")
        assertEquals(listOf(false, false), listOf(seen.reviewNews(facts, week), seen.reviewReady(facts, week)))
        // The next week is news again, an empty one is not.
        assertTrue(Settings(toldWeek = "2026-12-14").reviewNews(facts, week))
        assertEquals(false, Settings().reviewNews(facts, LocalDate.of(2026, 12, 7)))
    }

    /** The lower part of the screens was plain black in every weather. */
    @Test
    fun `the lower part of the screen takes the colour of the weather`() {
        phone { HomeScreen(5, sky, HERE, null, null, player, { _, _ -> }, {}) }
        val seen = mutableSetOf<Int>()
        for (part in listOf(DayPart.Day, DayPart.Dusk, DayPart.Night)) for (weather in Weather.entries) {
            scene.stage = scene.stage.copy(weather = weather, part = part)
            rule.waitForIdle()
            val map = rule.onRoot().captureToImage().asAndroidBitmap()
            assertEquals(0xFF000000.toInt(), map.getPixel(map.width / 2, map.height * 14 / 100), "top $part $weather")
            val low = map.getPixel(map.width / 2, map.height * 93 / 100) and 0xFFFFFF
            assertTrue(low != 0, "$part $weather")
            seen += low
            // Every text stays readable on it.
            for (ink in listOf(Kip.Dim, Color.White)) assertTrue(contrast(low, ink.toArgb() and 0xFFFFFF) >= 4.5, "$part $weather ${low.toString(16)}")
            assertTrue(contrast(low, Kip.Accent.toArgb() and 0xFFFFFF) >= 3.0, "accent $part $weather ${low.toString(16)}")
            if (weather in listOf(Weather.Rain, Weather.Snow, Weather.Clear)) rule.shot("Low-$part-$weather")
        }
        assertTrue(seen.size >= 9, "$seen")
    }

    @Test
    fun `an opened screen fades without a step at the home line`() {
        phone { MedalsScreen(emptyList(), {}, {}) }
        val map = rule.onRoot().captureToImage().asAndroidBitmap()
        // Along the free left edge the colour changes only a little from row to row.
        val x = map.width * 125 / 1000
        val rows = (map.height * 60 / 100..map.height * 92 / 100).map { map.getPixel(x, it) and 0xFF }
        assertTrue(rows.zipWithNext().maxOf { (a, b) -> kotlin.math.abs(a - b) } <= 3, "$rows")
        assertTrue(rows.last() > 20, "$rows")
    }

    @Test
    fun `the scenery can follow the map`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Scene, false, {}, {}) }
        label("Place").performClick()
        rule.onNodeWithText("Automatic: chosen by the map in a run.").assertIsDisplayed()
        rule.onNodeWithText("Automatic").performClick()
        rule.waitForIdle()
        assertEquals(Stage(auto = true), scene.stage)
        rule.shot("PlaceAuto")
        rule.onNodeWithText(testContext.resources.getStringArray(dev.kipmusic.R.array.places)[1]).performClick()
        rule.waitForIdle()
        assertEquals(Stage(Place.Road), scene.stage)
    }

    @Test
    fun `a picture fills its round tool`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Scene, false, {}, {}) }
        scene.stage = scene.stage.copy(part = dev.kipmusic.core.DayPart.Day)
        rule.waitForIdle()
        for (name in testContext.resources.getStringArray(dev.kipmusic.R.array.place_weather_time).let { listOf(it[0], it[2]) }) {
            val map = rule.onNodeWithContentDescription(name).captureToImage().asAndroidBitmap()
            val at = map.getPixel(map.width / 2, map.height / 14)
            val off = listOf(16, 8, 0).maxOf { kotlin.math.abs((at shr it and 0xFF) - (0x7CCBF6 shr it and 0xFF)) }
            assertTrue(off < 8, "$name ${at.toUInt().toString(16)}")
        }
        rule.shot("Tools")
    }

    @Test
    fun `home tells the place and the weather of the coming hours`() {
        val from = utc(28, 15) - 300
        val hours = List(30) { SkyHour(from + it * 3600L - 7200, if (it in 5..6) Weather.Rain else Weather.Cloud, 12.0 - it / 3) }
        phone(bare = true) { HomeScreen(5, sky.copy(hours = hours), HERE, null, weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21)), player, { screen, _ -> said += screen.name }, {}) }
        rule.shot("MainHours")
        rule.onNodeWithText("Istanbul").assertIsDisplayed()
        rule.onNodeWithText("Rain from 18:00 to 20:00").assertIsDisplayed()
        // Hours that are over do not show, one day is enough.
        fun left(text: String) = rule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        assertTrue(left("18:00") < left("19:00") && left("23:00") < left("17:00"), "${left("17:00")}")
        rule.onNodeWithText("Istanbul").performClick()
        assertEquals(listOf("Time"), said)
    }

    @Test
    fun `the review is announced`() {
        val week = weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21))
        phone(bare = true) {
            HomeScreen(5, sky, HERE, null, weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21)), player, { screen, _ -> said += screen.name }, { said += "toggle" })
            RecapCard(week, { said += "see" }, { said += "later" })
        }
        rule.shot("Recap-Card")
        rule.onNodeWithText("Here is your week!").assertIsDisplayed()
        // A touch on the card does not reach the home screen below.
        rule.onNodeWithText("Here is your week!").performTouchInput { click() }
        rule.onRoot().performTouchInput { click(percentOffset(.3f, .75f)) }
        click("See the recap")
        click("Later")
        assertEquals(listOf("see", "later"), said)
    }

    @Test
    fun `pages of the week review`() {
        val week = weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21))
        phone(bare = true) { WeekStoryScreen(week, media[2], runs[2], listOf(plays[0] to 3, plays[1] to 1), 20_000.0, {}, {}, { said += "close" }) }
        repeat(5) {
            if (it == 2) rule.waitUntil(5_000) { Thread.sleep(300); rule.waitForIdle(); true }
            rule.shot("Recap-$it")
            if (it < 4) click("Continue")
        }
        label("Close").performClick()
        assertEquals(listOf("close"), said)
    }

    @Test
    fun `water`() {
        val water = listOf(Water(1, utc(28, 9), ZONE, 250), Water(2, utc(28, 12), ZONE, 500), Water(3, utc(27, 12), ZONE, 1500), Water(4, utc(26, 12), ZONE, 2500))
        phone(Settings(style = AppStyle.Phone, firstPerson = true, reminder = WaterReminder(on = true)), bleed = true) { WaterScreen(water, true, { said += "add $it"; 9 }, {}, {}, {}, {}) }
        rule.shot("Water")
        rule.onNodeWithText("Glass", substring = true).performClick()
        rule.waitForIdle()
        assertTrue(said.single().startsWith("add "))
        rule.onNodeWithText("Every 2 hours", substring = true).performClick()
        rule.shot("WaterReminder")
    }

    @Test
    fun `settings pages`() {
        val world = worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH)
        val at = Instant.ofEpochSecond(utc(28, 18))
        var page by mutableStateOf(0)
        phone {
            when (page) {
                0 -> SettingsScreen(true, world, {}, {})
                1 -> UnitsScreen({}, {})
                2 -> TimeScreen(world, at, false, {}, {}, {})
                3 -> LanguageScreen({}, {})
                4 -> GoalsScreen({}, {})
                else -> BackupScreen(BackupState.Idle, false, {}, { said += "restore" }, {})
            }
        }
        listOf("Settings", "Units", "Watch", "Language", "Goals", "Backup").forEachIndexed { i, name ->
            page = i
            rule.waitForIdle()
            rule.shot(name)
        }
        // A restore asks first.
        click("Restore a backup")
        assertTrue(said.isEmpty())
        click("Replace and restore")
        assertEquals(listOf("restore"), said)
    }

    @Test
    fun `about tells the use, the developer and the tools`() {
        val opened = mutableListOf<String>()
        phone { CompositionLocalProvider(LocalUriHandler provides object : UriHandler { override fun openUri(uri: String) { opened += uri } }) { AboutScreen() } }
        rule.waitForIdle()
        rule.shot("About")
        for (text in listOf("What is it for?", "How do I use it?")) rule.onNodeWithText(text).assertExists()
        rule.onNodeWithText("csgn").performScrollTo().performClick()
        rule.onNodeWithText("youtubedl-android").performScrollTo()
        rule.shot("AboutTools")
        rule.onNodeWithText("GPL 3.0", substring = true).assertExists()
        rule.onNodeWithText("yt-dlp").performScrollTo().performClick()
        assertEquals(listOf("https://github.com/csgn", "https://github.com/yt-dlp/yt-dlp"), opened)
    }

    @Test
    fun `the phone in the hand is slim`() {
        phone { Box(Modifier.fillMaxSize().testTag("inside")) }
        val inside = rule.onNodeWithTag("inside").fetchSemanticsNode().boundsInRoot
        val all = rule.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue(inside.width < all.width * .8f, "$inside $all")
        assertEquals(all.center.x, inside.center.x, 1f)
    }

    @Test
    fun `a collage is edited and shared in its full size`() {
        val dir = File(testContext.filesDir, "media").apply { mkdirs() }
        val colors = listOf(0xFF6E97FF, 0xFFFF7A59, 0xFF2FA39A).map { it.toInt() }
        colors.forEachIndexed { i, color -> File(dir, "c$i.png").outputStream().use { Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }.compress(Bitmap.CompressFormat.PNG, 90, it) } }
        val photos = colors.indices.map { Media(10L + it, 1, MediaType.Photo, "c$it.png", utc(28, 7) + 60 * it, ZONE, inMemory = true) }
        val line = routeLine(listOf(41.0 to 29.0, 41.01 to 29.0, 41.01 to 29.01, 41.0 to 29.012))
        val shared = mutableListOf<Bitmap>()
        phone { CollageScreen(runs[0], photos, line, { shared += it }, {}) }
        fun share(): Bitmap { click("Share"); return shared.last() }
        fun Bitmap.has(color: Int): Boolean = (0 until height step 9).any { y -> (0 until width step 9).any { x -> getPixel(x, y) == color } }
        // Reading the photos takes a moment.
        rule.waitUntil(8_000) { rule.waitForIdle(); val now = share(); colors.all { now.has(it) } }
        rule.shot("Collage")
        assertEquals(1080 to 1350, shared.last().let { it.width to it.height })
        fun keep(name: String) = File("build/shots/$name.png").outputStream().use { shared.last().compress(Bitmap.CompressFormat.PNG, 100, it) }
        keep("CollagePost")
        // A photo is taken out, the outline and the line of the run change.
        label("Photo, 07:06").performClick()
        click("Story")
        rule.onNodeWithText("Route line").performScrollTo().performClick()
        label("Background 2").performScrollTo().performClick()
        val story = share()
        assertEquals(1080 to 1920, story.width to story.height)
        assertTrue(!story.has(colors[1]) && story.has(colors[0]) && story.has(colors[2]))
        assertEquals(android.graphics.Color.WHITE, story.getPixel(4, 4))
        keep("CollageStory")
        // The words are the user's own.
        val before = share()
        label("Title").performScrollTo().performTextReplacement("My best morning")
        assertTrue(!share().sameAs(before))
    }

    @Test
    fun `a photo in the collage follows the finger`() {
        val wide = Bitmap.createBitmap(3000, 600, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.RED)
            android.graphics.Canvas(this).drawRect(1500f, 0f, 3000f, 600f, android.graphics.Paint().apply { color = android.graphics.Color.BLUE })
        }
        File(testContext.filesDir, "media").mkdirs()
        File(testContext.filesDir, "media/wide.png").outputStream().use { wide.compress(Bitmap.CompressFormat.PNG, 90, it) }
        val shared = mutableListOf<Bitmap>()
        phone { CollageScreen(runs[0], listOf(Media(20, 1, MediaType.Photo, "wide.png", utc(28, 7), ZONE)), emptyList(), { shared += it }, {}) }
        fun ends(): Pair<Int, Int> { click("Share"); return shared.last().let { it.getPixel(100, 300) to it.getPixel(980, 300) } }
        rule.waitUntil(8_000) { rule.waitForIdle(); ends() == (android.graphics.Color.RED to android.graphics.Color.BLUE) }
        label("Collage preview").performTouchInput { swipe(Offset(width * .1f, height * .25f), Offset(width * .95f, height * .25f)) }
        assertEquals(android.graphics.Color.RED to android.graphics.Color.RED, ends())
    }

    @Test
    fun `a run without photos still makes a collage`() {
        val shared = mutableListOf<Bitmap>()
        phone { CollageScreen(runs[1], emptyList(), emptyList(), { shared += it }, {}) }
        rule.onNodeWithText("No photos on this run.", substring = true).assertExists()
        rule.onNodeWithText("Route line").assertDoesNotExist()
        click("Share")
        File("build/shots/CollageNone.png").outputStream().use { shared.single().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `the picture is offered to other apps`() {
        val offer = testContext.shareIntent(Bitmap.createBitmap(40, 50, Bitmap.Config.ARGB_8888), "kipmusic-1")
        val send = assertNotNull(offer.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
        assertEquals("image/jpeg", send.type)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        val uri = assertNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java))
        assertEquals("dev.kipmusic.share", uri.authority)
        val read = testContext.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it) }
        assertEquals(40 to 50, read.width to read.height)
    }

    @Test
    fun `a black photo has an edge on the black ground`() {
        val file = File(testContext.filesDir, "media/black.jpg").apply { parentFile!!.mkdirs() }
        file.outputStream().use { android.graphics.Bitmap.createBitmap(60, 80, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.BLACK) }.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        phone { GalleryScreen(listOf(media[0].copy(file = "black.jpg")), runs, {}, {}, {}) }
        rule.waitForIdle()
        rule.shot("Gallery-Black")
        rule.onNodeWithText("1 memory, 1 run").assertExists()
        val tile = rule.onNode(androidx.compose.ui.test.hasContentDescription("Photo, ", substring = true)).captureToImage().asAndroidBitmap()
        fun light(x: Int) = android.graphics.Color.luminance(tile.getPixel(x, tile.height / 2))
        assertTrue(light(1) > light(tile.width / 2) + .05f, "edge ${light(1)}, middle ${light(tile.width / 2)}")
    }

    @Test
    fun `the gallery is filtered`() {
        phone { GalleryScreen(media, runs, {}, { said += "photo $it" }, { said += "run $it" }) }
        rule.waitForIdle()
        rule.shot("Gallery")
        rule.onAllNodesWithText("Today").onFirst().performClick()
        assertEquals(listOf("run 1"), said)
        click("Video")
        rule.onNodeWithText("0:14", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Outside a run").assertDoesNotExist()
    }

    @Test
    fun `photo`() {
        val order = galleryOrder(media, runs)
        assertEquals(listOf(2L, 1L, 3L, 4L), order.map { it.id })
        phone(bare = true) { PhotoScreen(media[0], order, runs[0], plays[0], { said += "move $it" }, { said += "memory $it" }, { said += "delete" }, {}, {}) }
        rule.shot("Photo")
        label("Next memory").performClick()
        label("Previous memory").performClick()
        label("Delete photo").performClick()
        label("Show in the run’s memory").performClick()
        assertEquals(listOf("move 3", "move 2", "delete", "memory false"), said)
        rule.onNodeWithText("Playing: Morning Frost, North Line").assertIsDisplayed()
    }

    @Test
    fun `memory and its note`() {
        phone {
            MemoryScreen(
                runs[0], listOf(Breather(1, 600, 70)), media.filter { it.runId == 1L }, episodes.take(1), shows, plays,
                { said += "photo $it" }, { said += "episode $it" }, { said += "note $it" }, { said += "delete" }, { said += "collage" }, {},
            )
        }
        rule.shot("Memory")
        rule.onNodeWithText("When the rain stops").performScrollTo().performClick()
        label("Note").performScrollTo().performTextInput("It went well")
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.shot("MemoryLow")
        assertEquals(listOf("episode 1", "note It went well"), said)
    }

    @Test
    fun `podcast and episode`() {
        var open by mutableStateOf(false)
        phone {
            if (!open) PodcastScreen(shows, episodes, runs, { name, _ -> said += "new $name" }) { said += "open $it" }
            else EpisodeScreen(
                episodes[0], shows[0], runs[0], media[0], EpisodeUi(1, true, 60_000, 754_000, 25, "Morning Frost", "When the rain stops"),
                EpisodeActions({ said += "toggle" }, { said += "seek $it" }, { said += "volume $it" }, { said += "rename $it" }),
            )
        }
        rule.shot("Podcast")
        rule.onNodeWithText("When the rain stops").assertIsDisplayed()
        click("Sunday long run")
        rule.onNodeWithText("When the rain stops").assertDoesNotExist()
        click("Ten kilometres")
        assertEquals(listOf("open 2"), said)
        said.clear()
        open = true
        rule.waitForIdle()
        rule.shot("Episode")
        click("-15 s")
        click("+30 s")
        label("Pause").performClick()
        assertEquals(listOf("seek 45000", "seek 90000", "toggle"), said)
    }

    private class FakeCamera : Shooter {
        override var recordingSec by mutableStateOf<Long?>(null)
        override var shot by mutableStateOf<Shot?>(null)
        override val failed: Int? = null
        override var front by mutableStateOf(true)
        override val veil = Veil()
        val said = mutableListOf<String>()
        @androidx.compose.runtime.Composable override fun Preview(modifier: androidx.compose.ui.Modifier) = Unit
        override fun photo() { shot = Shot(MediaType.Photo, File("0.jpg")) }
        override fun startVideo() { recordingSec = 4 }
        override fun stopVideo() { recordingSec = null; shot = Shot(MediaType.Video, File("1.jpg"), 4) }
        override fun flip() { said += "flip" }
        override fun done(keep: Boolean) { said += "done $keep"; shot = null }
    }

    @Test
    fun `a captured photo enters no memory unasked`() {
        val camera = FakeCamera()
        phone(bare = true) { CameraScreen(camera, true, true, true, media[0], 2, {}, { shot, memory -> said += "keep ${shot.type} $memory" }, {}, {}) }
        rule.shot("Camera")
        label("Take photo").performClick()
        rule.shot("Capture")
        assertTrue(said.isEmpty())
        click("Keep in gallery")
        click("Video")
        label("Start video").performClick()
        label("Stop video").performClick()
        click("Add to memory")
        label("Start video").performClick()
        label("Stop video").performClick()
        click("Delete")
        assertEquals(listOf("keep Photo false", "keep Video true"), said)
        assertEquals(listOf("done true", "done true", "done false"), camera.said)
    }

    @Test
    fun `the last picture stays blurred over the camera until the other lens has a picture`() {
        val camera = FakeCamera()
        phone(bare = true) { CameraScreen(camera, true, false, false, null, 0, {}, { _, _ -> }, {}, {}) }
        fun middle() = rule.onRoot().captureToImage().asAndroidBitmap().let { it.getPixel(it.width / 2, it.height / 3) }
        val bare = middle()
        camera.veil.cover(android.graphics.Bitmap.createBitmap(300, 600, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.RED) })
        assertTrue(camera.veil.picture!!.width <= 40, "the picture is still sharp")
        // The old lens still reports its picture for a moment.
        camera.veil.streams(true)
        rule.waitForIdle()
        assertEquals(android.graphics.Color.RED, middle())
        camera.veil.streams(false)
        camera.veil.streams(true)
        rule.waitForIdle()
        assertEquals(bare, middle())
    }

    @Test
    fun `without camera permission the way is shown`() {
        phone(bare = true) { CameraScreen(FakeCamera(), false, false, false, null, 0, { said += "allow" }, { _, _ -> }, {}, {}) }
        rule.shot("CameraPermission")
        click("Allow")
        assertEquals(listOf("allow"), said)
    }

    @Test
    fun `the character editor in every mode`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Body, true, { said += "save" }, { said += "cancel" }) }
        WardrobeMode.entries.forEach { mode ->
            val name = testContext.resources.getStringArray(dev.kipmusic.R.array.modes)[mode.ordinal]
            if (mode != WardrobeMode.Body) click(name)
            rule.waitForIdle()
            rule.shot("Character-$mode")
        }
        label("Save").performClick()
        click("Cancel")
        assertEquals(listOf("save", "cancel"), said)
    }

    /** Top of the water at the left of the phone's screen, in pixels. */
    private fun surface(): Int {
        rule.waitForIdle()
        val map = rule.onRoot().captureToImage().asAndroidBitmap()
        return (0 until map.height).first { map.getPixel(100, it).let { c -> c and 0xFF > 0x90 && c shr 16 and 0xFF < 0x40 && it > 250 } }
    }

    private var drunk by mutableStateOf(listOf<Water>())
    private fun drinking(goal: Int = 2000) = phone(Settings(style = AppStyle.Phone, firstPerson = true, waterGoal = goal), bleed = true) {
        WaterScreen(drunk, false, { ml -> drunk += Water(drunk.size + 1L, utc(28, 12), ZONE, ml); drunk.size.toLong() }, {}, {}, {}, {})
    }

    @Test
    fun `every drink raises the water, also above the goal`() {
        drinking()
        var last = surface()
        repeat(5) {
            click("Bottle")
            val now = surface()
            assertTrue(last - now > 40, "drink ${it + 1} moved the water from $last to $now")
            last = now
        }
        rule.shot("Water-Over")
    }

    @Test
    fun `the splash plays once and ends`() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalScene provides scene, LocalAnimated provides true, LocalFmt provides Fmt(testContext.resources, Settings(style = AppStyle.Phone, firstPerson = true, waterGoal = 1000), today),
            ) { DesignSize { WaterScreen(drunk, false, { ml -> drunk += Water(drunk.size + 1L, utc(28, 12), ZONE, ml); drunk.size.toLong() }, {}, {}, {}, {}) } }
        }
        fun yellow() = rule.onRoot().captureToImage().asAndroidBitmap().let { map -> (0 until map.height step 3).sumOf { y -> (0 until map.width step 3).count { map.getPixel(it, y) == 0xFFFFD23F.toInt() } } }
        repeat(2) {
            assertEquals(0, yellow())
            rule.onNodeWithText("Bottle").performClick()
            rule.mainClock.advanceTimeBy(900)
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(300)
        }
        rule.shot("Water-Splash")
        assertTrue(yellow() > 20, "no drops")
        rule.mainClock.advanceTimeBy(3_000)
        assertEquals(0, yellow())
    }

    @Test
    fun `reaching the goal is congratulated once it is passed`() {
        drinking()
        repeat(3) { click("Bottle") }
        rule.onNodeWithText("Congratulations!").assertDoesNotExist()
        rule.shot("Water-Before")
        click("Bottle")
        rule.onNodeWithText("Congratulations!").assertIsDisplayed()
        rule.onNodeWithText("Daily goal reached").assertIsDisplayed()
        rule.shot("Water-Goal")
    }

    /** Colour behind the phone, left of it and just above the resting horizon's shore. */
    private fun behind(): Int {
        rule.waitForIdle()
        return rule.onRoot().captureToImage().asAndroidBitmap().getPixel(3, 180)
    }

    @Test
    fun `the phone is held high for a selfie, the view behind it rises to the sky`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Scene, false, {}, {}) }
        val ahead = behind()
        label("Flip camera").performClick()
        val high = behind()
        rule.shot("Selfie-High")
        assertNotEquals(ahead, high, "the view behind the phone stayed the same")
        click(testContext.resources.getStringArray(dev.kipmusic.R.array.modes)[WardrobeMode.Clothes.ordinal])
        assertEquals(high, behind())
        label("Flip camera").performClick()
        assertEquals(ahead, behind())
    }

    @Test
    fun `the real front camera is held high too and the view returns when it closes`() {
        val camera = FakeCamera()
        var open by mutableStateOf(true)
        phone(bare = true) { if (open) CameraScreen(camera, true, false, false, null, 0, {}, { _, _ -> }, {}, {}) }
        val high = behind()
        camera.front = false
        val ahead = behind()
        assertNotEquals(ahead, high)
        camera.front = true
        assertEquals(high, behind())
        open = false
        assertEquals(ahead, behind())
    }

    @Test
    fun `a choice reaches the scene at once`() {
        phone(bare = true) { WardrobeScreen(WardrobeMode.Clothes, false, {}, {}) }
        val before = scene.look[Pick.Top]
        rule.onAllNodesWithText(testContext.resources.getStringArray(dev.kipmusic.R.array.o_Top)[if (before == 0) 1 else 0]).onFirst().performClick()
        rule.waitForIdle()
        assertNotEquals(before, scene.look[Pick.Top])
    }

    /** German has the longest texts. The pictures are checked by eye, the screens must open without errors. */
    @Test
    @org.robolectric.annotation.Config(qualifiers = "de-rDE-w390dp-h844dp-xhdpi")
    fun `screens in german`() {
        var page by mutableStateOf(0)
        val none = RunActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        design {
            when (page) {
                0 -> RunScreen(now, RunMode.Normal, player, "Alle Titel", commands, "Moda, Istanbul", null, PodcastNow(1, 65, true, emptyList()), 20, none)
                1 -> RunScreen(now.copy(paused = true, breakSec = 42), RunMode.Normal, player, "Alle Titel", commands, "Moda, Istanbul", null, null, 20, none)
                else -> PhoneFrame(null, false) {
                    when (page) {
                        2 -> HomeScreen(5, sky, HERE, null, weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21)), player, { _, _ -> }, {})
                        3 -> SetupScreen(Goal(GoalType.Distance, 6000.0), "14°C", music, ListRef.All, KeyTheme.Ready.first(), {}, {}, {}) {}
                        4 -> SummaryScreen(runs[0], runs, listOf(Breather(1, 600, 70)), {}, {}, {}, {}, {})
                        5 -> MedalsScreen(runs, {}, {})
                        6 -> UnitsScreen({}, {})
                        7 -> GoalsScreen({}, {})
                        8 -> WaterScreen(emptyList(), false, { 1 }, {}, {}, {}, {})
                        else -> CalendarScreen(runs, media, {}, {}, {}, {})
                    }
                }
            }
        }
        repeat(10) {
            page = it
            rule.waitForIdle()
            rule.shot("De-$it")
        }
    }
}
