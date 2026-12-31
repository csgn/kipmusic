package dev.kipmusic.ui

import dev.kipmusic.data.SongTag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import dev.kipmusic.core.*
import dev.kipmusic.core.ListRef
import dev.kipmusic.data.Tag
import dev.kipmusic.data.Sound
import dev.kipmusic.data.Preset
import dev.kipmusic.data.OwnMix
import dev.kipmusic.data.*
import dev.kipmusic.data.Album
import dev.kipmusic.data.AlbumSong
import dev.kipmusic.data.DownloadError
import dev.kipmusic.data.Feed
import dev.kipmusic.data.FeedItem
import dev.kipmusic.data.Found
import dev.kipmusic.data.FoundList
import dev.kipmusic.data.Run
import dev.kipmusic.data.Roads
import dev.kipmusic.device.*
import dev.kipmusic.device.Finding
import dev.kipmusic.device.UpdateNow
import dev.kipmusic.device.UpdateStage
import dev.kipmusic.shot
import dev.kipmusic.song
import dev.kipmusic.testContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.test.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

private const val ZONE = "Europe/Istanbul"
private val Paper: MapView = { Box(Modifier.fillMaxSize().background(Color(0xFFE8E4D8))) }

/** Titles of the user as long as they like. */
private val Endless = listOf("A very long song", "An orchestra", "Ten kilometres", "Sunday long run")
private val Languages = listOf("en", "tr", "de", "es")

/** Every screen in every language and size on phones of three shapes. Each round looks for cut, tiny, pale and covered texts, for small, nameless and covered keys. */
abstract class AuditTest : ScreenTestBase() {
    private fun utc(day: Int, hour: Int, month: Int = 12) = LocalDate.of(2026, month, day).atTime(hour, 5).atZone(ZoneId.of(ZONE)).toEpochSecond()

    private fun run(id: Long, day: Int, meters: Double, hour: Int = 7, place: String = "beach", month: Int = 12) = Run(
        id, utc(day, hour, month), utc(day, hour, month) + 2434, ZONE, meters, (meters * .338).toLong(), (meters * .36).toLong(), (meters * .072).toInt(), place, "clear", 14.0,
        GoalType.Distance, 6000.0, state = RunState.Finished,
    )

    private val runs = listOf(run(1, 28, 7200.0), run(2, 26, 6400.0, 18, "road"), run(3, 24, 10_200.0, 7, "forest"), run(4, 22, 5100.0), run(5, 20, 8000.0, 21, "city"), run(8, 28, 9000.0, month = 11))
    private val hills = List(12) { runs[0].facts.copy(day = LocalDate.of(2026, 12, 28).minusWeeks(it.toLong()), meters = 18_400.0 - 1_100 * it, activeSec = 6_000L - 330 * it) }.filterIndexed { i, _ -> i != 6 }
    private val far = run(9, 28, 142_300.0, place = "desert").copy(weather = "storm")
    private val media by lazy {
        val dir = File(testContext.filesDir, "media").apply { mkdirs() }
        listOf(0xFF6E97FF, 0xFFFFFFFF, 0xFF000000).forEachIndexed { i, color ->
            File(dir, "$i.jpg").outputStream().use { Bitmap.createBitmap(60, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toInt()) }.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        listOf(
            Media(1, 1, MediaType.Photo, "0.jpg", utc(28, 7) + 600, ZONE, inMemory = true), Media(2, 1, MediaType.Video, "1.jpg", utc(28, 7) + 900, ZONE, 14, inMemory = true),
            Media(3, 3, MediaType.Photo, "2.jpg", utc(24, 7) + 600, ZONE, inMemory = true), Media(4, null, MediaType.Photo, "0.jpg", utc(23, 12), ZONE),
        )
    }
    private val songs = listOf(a, song("b", "Long Road", "Sea Collective", 254, favorite = true, id = 2)) + List(12) { song("x$it", "Shoreline $it", "Sea Collective", 200, id = 8L + it) }
    private val long = song("l", "A very long song title that goes on and on without an end in sight", "An orchestra with an equally endless name", 7_322, id = 40)
    private val music = Music(songs, Lists())
    private val player = PlayerUi(a, ListRef.All, true, 84_000, 217_000)
    private val sky = Sky(Weather.Clear, 14.0)
    private val shows = listOf(Show(1, "Running thoughts", 0xFF7A59), Show(2, "Sunday long run with a rather long name", 0x6E97FF))
    private val episodes = listOf(
        Episode(1, 1, 1, "When the rain stops", "a.aac", 754, 25, utc(28, 7) + 300, ZONE, true), Episode(2, 2, 3, "Ten kilometres and what I thought about on the way home", "b.aac", 4_420, 25, utc(24, 7) + 300, ZONE, true),
    )
    private val plays = listOf(Play(1, 1, 1, "Morning Frost", "North Line", utc(28, 7)), Play(2, 1, 2, "Long Road", "Sea Collective", utc(28, 7) + 217))
    private val now = RunNow(1, Goal(GoalType.Distance, 6000.0), 3420.0, 1180, 1200, kmh = 10.4)
    private val onRoad = now.copy(goal = Goal(GoalType.Free, null), road = dev.kipmusic.device.RoadNow(RoadStand.taken()[2].road))
    private val won = RoadStand.past(9, 4, dev.kipmusic.core.RoadKind.Album, listOf(5, 6), false, dev.kipmusic.core.Sample.Shoes)
    private val week = weekOf(runs.map { it.facts }, LocalDate.of(2026, 12, 21))
    private val world = worldOf(null, Dst.Auto, ZoneId.of(ZONE), null, Instant.EPOCH)
    private val commands = SaidCommands()
    private val water = listOf(Water(1, utc(28, 9), ZONE, 250), Water(2, utc(28, 12), ZONE, 500), Water(3, utc(27, 12), ZONE, 1500))

    private class Still(front: Boolean) : Shooter {
        override var recordingSec: Long? = null
        override var shot: Shot? = null
        override val failed: Int? = null
        override var front = front
        override val veil = Veil()
        @Composable override fun Preview(modifier: Modifier) = Unit
        override fun photo() = Unit
        override fun startVideo() = Unit
        override fun stopVideo() = Unit
        override fun flip() = Unit
        override fun done(keep: Boolean) = Unit
    }

    /** [free] cases stand outside the menus. */
    private class Case(val name: String, val free: Boolean = false, val above: (@Composable () -> Unit)? = null, val show: @Composable () -> Unit)

    @Composable
    private fun Running(run: RunNow = now, mode: RunMode = RunMode.Normal, playing: PlayerUi = player, fix: String? = null, voice: PodcastNow? = null, folded: Boolean = false) =
        RunScreen(run, mode, playing, "All songs", commands, "Moda, Istanbul", fix, voice, 20, RunActions(), folded, Paper)

    @Composable
    private fun NewRun(goal: Goal, trail: List<Pair<Double, Double>> = emptyList()) =
        SetupScreen(goal, "14°C", music, ListRef.All, KeyTheme.Ready.first(), {}, {}, {}, trail = trail) {}

    @Composable
    private fun Landscaped(content: @Composable () -> Unit) = Sized {
        androidx.compose.foundation.layout.Box {
            dev.kipmusic.ui.scene.Landscape({ dev.kipmusic.ui.scene.airOf(Weather.Clear, DayPart.Night, DayPart.Night, 0.0, false) }, true, topBar()) { 1f }
            content()
        }
    }

    @Composable
    private fun Welcoming(step: Int, now: WelcomeNow = WelcomeNow()) = WelcomeScreen(step, now, {}, WelcomeActions({}, {}, {}, {}, { false }, {}, {}))

    private val next = dev.kipmusic.device.Release("0.12.0", "", 64_300_000, null, "")
    private val route = (Trail() + (41.0 to 29.0) + (41.01 to 29.0) + (41.012 to 29.012)).noted(1, "Rest here for five minutes and drink water").by(dev.kipmusic.core.Return.Same)

    private val waiting = (0L..5L).map { long.copy(id = 50 + it, file = if (it == 5L) "here" else "online:$it", sourceUrl = "https://youtu.be/$it", title = if (it % 2 == 0L) long.title else "Slow Hill", source = "podcast") }
    private val online = FoundList("https://www.youtube.com/playlist?list=PL0123456789abc", long.title, long.artist, entries = waiting.map { Found(it.sourceUrl!!, it.title, "Sea Collective", it.durationSec, 1_700_000_000) })
    private val casts = Music(
        waiting,
        Lists(
            albums = listOf(Album(1, long.title, 0x6E97FF, "https://list")), albumSongs = waiting.mapIndexed { i, it -> AlbumSong(1, it.id, i) },
            feeds = listOf(Feed(5, "u", long.title, long.artist), Feed(6, "v", "Run talk")),
            feedItems = waiting.mapIndexed { i, it -> FeedItem(it.id, 5, i, 1_700_000_000, if (i == 1) 3_000_000 else 0, i == 2) },
        ),
        waiting,
    )

    @Composable
    private fun Loading(content: @Composable () -> Unit) = CompositionLocalProvider(
        LocalLoading provides listOf(Download(1, "u", DownloadState.Running, 62, songId = 50), Download(2, "u", songId = 51)).bySong(), content = content,
    )

    @Composable
    private fun offer() = startOffer(1_240) {}

    /** The strip of the player stands under every page of the app but these. */
    private fun Case.under(): (@Composable () -> Unit)? = above ?: if (name.startsWith("Home") || name.startsWith("Player") || name.startsWith("Wardrobe") || name in setOf("Story", "Photo", "Camera", "CameraClosed")) null else ({ AboveMenus(player, null, null, commands, {}) {} })

    private val cases: List<Case> = listOf(
        Case("Home") { HomeScreen(5, sky, HERE, null, week, player, week, {}, {}) },
        Case("HomeRun") { HomeScreen(120, null, HERE, now, null, PlayerUi(), week, {}, {}) },
        Case("HomeUpdate") { HomeScreen(5, sky, HERE, null, null, player, week, {}, {}, update = "0.12.0") },
        Case("HomeProgress") { HomeScreen(5, sky, HERE, null, null, player, week, {}, {}, progress = progressOf(hills, LocalDate.of(2026, 12, 28), Reach.Weeks12)) },
        Case("Progress") { ProgressScreen(hills) {} },
        Case("ProgressFar") { ProgressScreen(listOf(far.facts, far.facts.copy(day = LocalDate.of(2026, 10, 8), meters = 9_900.0))) {} },
        Case("ProgressEmpty") { ProgressScreen(emptyList()) {} },
        Case("UpdateIdle") { UpdateScreen("0.11.0", UpdateNow(UpdateStage.Current), false, {}, {}) {} },
        Case("UpdateOffline") { UpdateScreen("0.11.0", UpdateNow(UpdateStage.Offline), false, {}, {}) {} },
        Case("UpdateBusy") { UpdateScreen("0.11.0", UpdateNow(UpdateStage.Found, next), true, {}, {}) {} },
        *listOf(UpdateStage.Found, UpdateStage.Loading, UpdateStage.Loaded, UpdateStage.Asking, UpdateStage.Broken, UpdateStage.Refused).map { stage ->
            Case("Update$stage") { UpdateScreen("0.11.0", UpdateNow(stage, next, 23_400_000), false, {}, {}) {} }
        }.toTypedArray(),
        *listOf(UpdateStage.Loading, UpdateStage.Loaded, UpdateStage.Asking, UpdateStage.Installing, UpdateStage.Broken).map { stage ->
            Case("Strip$stage", above = { UpdateStrip(UpdateNow(stage, next, 23_400_000)) {} }) { MoreScreen {} }
        }.toTypedArray(),
        *listOf(UpdateStage.Loading, UpdateStage.NoSpace, UpdateStage.Asking).map { stage ->
            Case("Both$stage", above = { AboveMenus(player, null, UpdateNow(stage, next, 23_400_000), commands, {}) {} }) { MoreScreen {} }
        }.toTypedArray(),
        Case("StripStart", above = { AboveMenus(PlayerUi(), offer(), null, commands, {}) {} }) { MoreScreen {} },
        Case("HomeStart") { HomeScreen(5, sky, HERE, null, null, PlayerUi(), week, {}, {}, offer = offer()) },
        Case("More") { MoreScreen {} },
        Case("Setup") { NewRun(Goal(GoalType.Distance, 6000.0)) },
        Case("SetupTime") { NewRun(Goal(GoalType.Time, 5400.0)) },
        Case("SetupFree") { NewRun(Goal(GoalType.Free, null)) },
        Case("SetupRoute") { listOf(41.0 to 29.0, 41.01 to 29.0, 41.012 to 29.012).let { NewRun(Goal(GoalType.Distance, trailMeters(it)), it) } },
        Case("Trail") { TrailScreen(Trail(), null, Paper, { _, _ -> null }, {}) {} },
        Case("TrailWaiting") { TrailScreen(Trail() + (41.0 to 29.0) + (41.1 to 29.0), null, Paper, { _, _ -> kotlinx.coroutines.awaitCancellation() }, {}) {} },
        Case("TrailStraight") { TrailScreen(Trail.of("41.0,29.0;41.1,29.0"), null, Paper, { _, _ -> null }, {}) {} },
        Case("TrailBack") { TrailScreen(route, 41.0 to 29.0, Paper, { a, b -> listOf(a, a, b) }, {}) {} },
        Case("TrailPoint") { PointSheet(route.checkpoints[0], {}) {} },
        Case("RunRoute", free = true) { Running(now.copy(trail = route, next = route.checkpoints[0], nextMeters = 450.0)) },
        Case("RunRouteFull", free = true) { Running(now.copy(trail = route, next = route.checkpoints[1], nextMeters = 450.0, reached = route.checkpoints[0]), mode = RunMode.Full) },
        Case("RunMap", free = true) { RunMap(now.copy(trail = route, next = route.checkpoints[0], nextMeters = 450.0), Paper) {} },
        Case("Run", free = true) { Running() },
        Case("RunFix", free = true) { Running(fix = "Waiting for location") },
        Case("RunFolded", free = true) { Running(folded = true) },
        Case("RunBreak", free = true) { Running(now.copy(paused = true, breakSec = 3_642)) },
        Case("RunBreakFolded", free = true) { Running(now.copy(paused = true, breakSec = 42), folded = true) },
        Case("RunSilent", free = true) { Running(playing = PlayerUi()) },
        Case("RunOther", free = true) { Running(playing = PlayerUi(list = ListRef.Other)) },
        Case("RunVoice", free = true) { Running(voice = PodcastNow(1, 65, false, List(40) { (it % 7) / 7f })) },
        Case("RunFar", free = true) { Running(RunNow(1, Goal(GoalType.Free, null), 142_300.0, 48_300, 50_200, kmh = 10.6), playing = PlayerUi(long, ListRef.All, true, 84_000, 7_322_000)) },
        Case("RunFull", free = true) { Running(mode = RunMode.Full) },
        Case("RunLocked", free = true) { Running(mode = RunMode.Locked) },
        Case("Summary") { SummaryScreen(runs[0], runs, listOf(Breather(1, 600, 70)), {}, {}, {}, {}, {}) },
        Case("SummaryFar") { SummaryScreen(far, runs + far, emptyList(), {}, {}, {}, {}, {}) },
        Case("HomeRoad") { HomeScreen(5, sky, HERE, null, null, player, week, {}, {}, roads = Roads(RoadStand.taken())) },
        Case("HomeRoadFork") { HomeScreen(5, sky, HERE, null, null, player, week, {}, {}, roads = Roads(RoadStand.ahead())) },
        Case("Road") { RoadScreen(Roads(RoadStand.ahead()), emptyList(), emptyList(), false, RoadActions()) {} },
        Case("RoadTaken") { RoadScreen(Roads(RoadStand.taken(4), RoadStand.past, RoadStand.runs[2].startUtc), RoadStand.runs, emptyList(), false, RoadActions()) {} },
        Case("RoadWaiting") { RoadScreen(Roads(RoadStand.ahead(4), listOf(won) + RoadStand.past), RoadStand.runs, emptyList(), false, RoadActions()) {} },
        Case("RoadTasks") { TaskSheet(RoadStand.taken()[2]) {} },
        Case("RoadGiveUp") { GiveUpSheet(RoadStand.taken()[2], {}) {} },
        Case("Record") { RecordScreen(recordOf(RoadStand.past[0], RoadStand.runs, emptyList()), listOf(plays[0] to 3, plays[1] to 1), {}, {}) {} },
        Case("Coupons") { CouponsScreen(dev.kipmusic.core.Sample.entries.mapIndexed { i, it -> dev.kipmusic.data.Coupon(i.toLong(), 1, it, 1, if (i % 3 == 0) 1 else null) }, { _, _ -> }) {} },
        Case("CouponsEmpty") { CouponsScreen(emptyList(), { _, _ -> }) {} },
        Case("Opening", free = true) { OpeningScreen(won, null, {}) {} },
        Case("OpeningOver", free = true) { OpeningScreen(RoadStand.past[0], null, {}) {} },
        Case("SummaryRoad") { SummaryScreen(runs[0], runs, emptyList(), {}, {}, {}, {}, {}, won) },
        Case("RunRoad", free = true) { Running(onRoad) },
        Case("RunRoadFolded", free = true) { Running(onRoad, folded = true) },
        Case("RunRoadDone", free = true) { Running(onRoad.copy(road = onRoad.road!!.copy(told = dev.kipmusic.core.TaskKind.NewSound))) },
        Case("RunRoadFull", free = true) { Running(onRoad.copy(road = onRoad.road!!.copy(told = dev.kipmusic.core.TaskKind.NewSound)), mode = RunMode.Full) },
        Case("Library") { LibraryScreen(music, null, player, commands, LibraryActions()) },
        Case("LibraryPick") {
            Column(Modifier.fillMaxSize()) {
                PickHeader(waiting, true, {}, Modifier.fillMaxWidth()) {}
                Column(Modifier.weight(1f)) { songs.take(3).forEachIndexed { i, it -> SongRow(it, music, i == 1, {}, {}, i != 1) {} } }
                PickBar(waiting, LibraryActions(), {}) {}
            }
        },
        *Many.entries.map { what ->
            val some = Lists(listOf(Tag(1, "Tempo"), Tag(2, "Long run")), listOf(SongTag(1, 1)), listOf(Album(1, long.title, 0xFF7A59), Album(2, "Coast road", 0x6E97FF)), listOf(AlbumSong(2, 1, 0)))
            Case("LibraryMany$what") { ManySheet(what, songs, Music(songs, some), LibraryActions(), true, {}, {}) {} }
        }.toTypedArray(),
        Case("LibraryLong") { LibraryScreen(Music(listOf(long), Lists()), 3, PlayerUi(long, ListRef.All, false), commands, LibraryActions()) },
        Case("LibraryEmpty") { LibraryScreen(Music(emptyList(), Lists()), null, PlayerUi(), commands, LibraryActions()) },
        Case("Player") { PlayerScreen(player, "All songs", commands, {}, {}, "Normal", {}, false) {} },
        Case("PlayerLong") { PlayerScreen(PlayerUi(long, ListRef.All, false, 3_700_000, 7_322_000), "All songs", commands, {}, {}, "Normal", {}, false) {} },
        Case("PlayerEmpty") { PlayerScreen(PlayerUi(), "All songs", commands, {}, {}, "Normal", {}, true) {} },
        Case("Sound") { SoundScreen(Sound(Preset.Energy.name, own = listOf(OwnMix(1, "Race day in the mountains", Preset.Bass.gains))).forTag(2, "own:1"), listOf(Tag(1, "hills"), Tag(2, "slow")), Tag(2, "slow"), {}, {}) },
        Case("SoundDraft") { SoundScreen(Sound(Sound.DRAFT, listOf(-10, -4, 0, 6, 10)), emptyList(), null, {}, {}) },
        Case("Headset") { HeadsetScreen(HeadsetMap(), {}, {}) },
        Case("Add") {
            AddScreen(
                listOf(ImportItem.Working("Night Shift.mp3"), ImportItem.Failed("b.mp3", Reason.NoSpace)),
                listOf(Download(1, "https://youtu.be/a", DownloadState.Running, 62, "Night Shift"), Download(3, "https://youtu.be/c", DownloadState.Failed, title = long.title, error = "Connection")), {}, {}, {}, {}, {}, {}, onSongs = {},
            )
        },
        Case("AddEmpty") { AddScreen(emptyList(), emptyList(), {}, {}, {}, {}, {}, {}) },
        *LinkKind.entries.map { Case("Link$it") { LinkScreen(it, "", { null }, {}, {}) {} } }.toTypedArray(),
        Case("LinkShared") { LinkScreen(LinkKind.Song, "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL0123456789abc", { null }, {}, {}) {} },
        Case("LinkWrong") { LinkScreen(LinkKind.Song, "text", { null }, {}, {}) {} },
        Case("OtherApp") { OtherAppScreen(true, OtherMusic(listOf("a" to "Spotify", "b" to "YouTube Music", "c" to "Apple Music")) {}, {}) {} },
        Case("Found") { FoundScreen(Finding.Ready(online), {}, { _, _ -> }, {}, {}) },
        Case("FoundMore") { FoundScreen(Finding.Ready(online.copy(entries = emptyList()), 1), {}, { _, _ -> }, {}, {}) },
        Case("FoundPodcast") { FoundScreen(Finding.Ready(online.copy(url = "https://example.com/feed")), {}, { _, _ -> }, {}, {}) },
        Case("FoundLooking") { FoundScreen(Finding.Looking("u"), {}, { _, _ -> }, {}, {}) },
        Case("FoundFailed") { FoundScreen(Finding.Failed("u", DownloadError.Gone), {}, { _, _ -> }, {}, {}) },
        Case("AlbumOnline") { Loading { ListScreen(ListRef.Album(1), casts, player, commands, LibraryActions()) {} } },
        Case("LibraryOnline") { Loading { LibraryScreen(casts, null, player, commands, LibraryActions()) } },
        Case("Feed") { Loading { FeedScreen(5, casts, player, commands, false, LibraryActions()) {} } },
        Case("PlayerFeed") { PlayerScreen(PlayerUi(casts.episodes[0], ListRef.Feed(5), true, 60_000, 3_000_000), "Run talk", commands, {}, {}, "Normal", {}, false) {} },
        Case("PodcastFeeds") { PodcastScreen(emptyList(), emptyList(), emptyList(), { _, _ -> }, casts) {} },
        Case("Calendar") { CalendarScreen(runs, media, {}, {}, {}, {}) },
        Case("CalendarEmpty") { CalendarScreen(emptyList(), emptyList(), {}, {}, {}, {}) },
        Case("Day") { DayScreen(LocalDate.of(2026, 12, 28), listOf(runs[0]), 750, true, {}, {}, {}) },
        Case("DayFar") { DayScreen(LocalDate.of(2026, 12, 28), listOf(far, runs[0]), 12_750, false, {}, {}, {}) },
        Case("Profile") { ProfileScreen(runs + far, media, {}, {}, {}, {}, {}) {} },
        Case("ProfileEmpty") { ProfileScreen(emptyList(), emptyList(), {}, {}, {}, {}, {}, null) },
        Case("Medals") { MedalsScreen(runs + far, {}, {}) },
        Case("MedalsEmpty") { MedalsScreen(emptyList(), {}, {}) },
        Case("Story") { WeekStoryScreen(week, media[2], runs[2], listOf(plays[0] to 3, plays[1] to 1), 20_000.0, {}, {}, {}) },
        Case("Water") { WaterScreen(water, true, { 9 }, {}, {}, {}, {}) },
        Case("WaterEmpty") { WaterScreen(emptyList(), false, { 9 }, {}, {}, {}, {}) },
        Case("Settings") { SettingsScreen(true, world, {}, {}) },
        Case("DeleteAll") { DeleteAllSheet({}, {}) {} },
        Case("ResetSettings") { ResetSheet({}) {} },
        Case("Icon") { IconScreen(dev.kipmusic.data.IconLook(), {}, {}) },
        Case("Units") { UnitsScreen({}, {}) },
        Case("Time") { TimeScreen(world, Instant.ofEpochSecond(utc(28, 18)), false, {}, {}, {}) },
        Case("Language") { LanguageScreen({}, {}) },
        Case("Goals") { GoalsScreen({}, {}) },
        Case("Backup") { BackupScreen(BackupState.Idle, false, {}, {}, {}) },
        Case("About") { AboutScreen() },
        Case("Gallery") { GalleryScreen(media, runs, {}, {}, {}) },
        Case("GalleryEmpty") { GalleryScreen(emptyList(), runs, {}, {}, {}) },
        Case("Photo") { PhotoScreen(media[0], galleryOrder(media, runs), runs[0], plays[0], {}, {}, {}, {}, {}) },
        Case("Memory") { MemoryScreen(runs[0], listOf(Breather(1, 600, 70)), media.filter { it.runId == 1L }, episodes.take(1), shows, plays, {}, {}, {}, {}, {}, {}) },
        Case("Podcast") { PodcastScreen(shows, episodes, runs, { _, _ -> }) {} },
        Case("PodcastEmpty") { PodcastScreen(emptyList(), emptyList(), emptyList(), { _, _ -> }) {} },
        Case("Episode") { EpisodeScreen(episodes[1], shows[1], runs[0], media[0], EpisodeUi(1, true, 60_000, 754_000, 25, "Morning Frost", "When the rain stops"), EpisodeActions({}, {}, {}, {})) },
        Case("Collage") { CollageScreen(runs[0], media.filter { it.type == MediaType.Photo }, routeLine(listOf(41.0 to 29.0, 41.01 to 29.0, 41.01 to 29.01)), {}, {}) },
        Case("Camera") { CameraScreen(Still(false), true, true, true, media[0], 2, {}, { _, _ -> }, {}, {}) },
        Case("CameraClosed") { CameraScreen(Still(true), false, false, false, null, 0, {}, { _, _ -> }, {}, {}) },
        Case("Greeting1", free = true) { Landscaped { Greeting(1) {} } },
        Case("Greeting2", free = true) { Landscaped { Greeting(2) {} } },
        Case("Welcome0", free = true) { Welcoming(0, WelcomeNow(backup = BackupState.Broken)) },
        Case("Welcome1", free = true) { Welcoming(1) },
        Case("Welcome2", free = true) { Welcoming(2) },
        Case("Welcome3", free = true) { Welcoming(3) },
        Case("Welcome4", free = true) { Welcoming(4) },
        Case("Welcome4Given", free = true) { Welcoming(4, WelcomeNow(true, true, 12, true, empty = false)) },
        Case("Welcome5", free = true) { Welcoming(5) },
        Case("Welcome5Again", free = true) { Welcoming(5, WelcomeNow(true, true, 1_240, empty = false)) },
    ) + Tip.entries.chunked(4).mapIndexed { i, tips ->
        Case("Tips$i") { Page { tips.forEachIndexed { at, tip -> GuideCard(tip, at, 5, {}, {}) {} } } }
    } + WardrobeMode.entries.map { Case("Wardrobe$it") { WardrobeScreen(it, true, {}, {}) } }

    private data class Round(val case: Int, val language: String, val size: ScreenSize, val large: Boolean, val metric: Boolean, val stage: Stage)

    private val found = sortedMapOf<String, Pair<Round, Int>>()
    private var rounds = 0

    protected fun audit(shape: String) {
        val list = buildList {
            for (i in cases.indices) for (language in Languages) for (size in ScreenSize.entries) {
                val k = this.size
                // The bar of the menus takes the most room when everything is large.
                add(Round(i, language, size, size == ScreenSize.Large || k % 2 == 1, k % 3 != 0, Stage(Place.entries[k * 7 % Place.entries.size], Weather.entries[(k * 5 + i) % Weather.entries.size], DayPart.entries[(k + i / 3) % DayPart.entries.size])))
            }
        }
        var round by mutableStateOf(list[0])
        scene.speed = 10.6
        scene.motion.snap(10.6)
        rule.setContent {
            val base = LocalContext.current
            val at = round
            key(at) {
                val conf = Configuration(LocalConfiguration.current).apply { setLocale(Locale.forLanguageTag(at.language)); fontScale = if (at.large) 1.3f else 1f }
                val context: Context = base.createConfigurationContext(conf)
                val settings = Settings(language = at.language, mile = !at.metric, speed = !at.metric, fahrenheit = !at.metric, pound = !at.metric, ounce = !at.metric, h12 = !at.metric, size = at.size, name = "Ada Lovelace")
                val case = cases[at.case]
                CompositionLocalProvider(
                    LocalConfiguration provides conf, LocalResources provides context.resources, LocalDensity provides Density(LocalDensity.current.density, conf.fontScale),
                    LocalScene provides scene, LocalAnimated provides false, LocalFmt provides Fmt(context.resources, settings, today),
                ) {
                    DesignSize { if (case.free) case.show() else AppFrame(Tab.Home, {}, {}, front = case.name.startsWith("Home"), above = case.under()) { case.show() } }
                }
            }
        }
        for (r in list) {
            rule.runOnUiThread { scene.stage = r.stage; round = r }
            rule.waitForIdle()
            look(r)
            if (scrolled()) look(r)
            if (r.size == ScreenSize.Large && r.language != "de" && shape != "tablet") rule.shot("Audit-$shape-${cases[r.case].name}-${r.language}")
            rounds++
        }
        File("build/audit").mkdirs()
        File("build/audit/$shape.txt").writeText("$rounds rounds\n" + found.entries.joinToString("\n") { (k, v) -> "$k | x${v.second} ${v.first.language} ${v.first.size} large=${v.first.large} ${v.first.stage}" })
        assertTrue(found.isEmpty(), found.entries.take(12).joinToString("\n") { (k, v) -> "$k, ${v.first}" })
    }

    /** Goes to the end of what scrolls upright. */
    private fun scrolled(): Boolean {
        val nodes = mutableListOf<SemanticsNode>().also { all(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode(), it) }
        val long = nodes.filter { node -> node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.let { it.maxValue() > it.value() } == true }
        rule.runOnUiThread { for (node in long) node.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, 4_000f) }
        if (long.isNotEmpty()) rule.waitForIdle()
        return long.isNotEmpty()
    }

    private fun say(round: Round, kind: String, what: String) {
        val key = "$kind | ${cases[round.case].name} | $what"
        found[key] = (found[key]?.first ?: round) to (found[key]?.second ?: 0) + 1
    }

    private fun all(node: SemanticsNode, into: MutableList<SemanticsNode>) { if (!node.layoutInfo.isPlaced) return; into += node; node.children.forEach { all(it, into) } }

    private fun SemanticsNode.full() = Rect(positionInRoot, Offset(positionInRoot.x + size.width, positionInRoot.y + size.height))
    private fun SemanticsNode.name() = (config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "")
    private fun SemanticsNode.above() = generateSequence(parent) { it.parent }

    private fun look(round: Round) {
        val root = rule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        val nodes = mutableListOf<SemanticsNode>().also { all(root, it) }
        val screen = root.boundsInRoot
        // A tablet shows an upright phone of 430 in the middle.
        val wide = min(screen.width, 430 * root.layoutInfo.density.density)
        val dp = wide / 390f
        fun dead(node: SemanticsNode) = (sequenceOf(node) + node.above()).any { it.config.getOrNull(SemanticsProperties.Disabled) != null }
        fun strip(node: SemanticsNode) = node.above().any { it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null || it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }
        val texts = nodes.filter { it.config.getOrNull(SemanticsProperties.Text) != null && it.boundsInRoot.width > 1 && it.boundsInRoot.height > 1 }
        val picture = if (round.language == "en" || round.language == "de") rule.onRoot().captureToImage().asAndroidBitmap() else null
        for (node in texts) {
            val layouts = mutableListOf<TextLayoutResult>()
            node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
            val layout = layouts.firstOrNull() ?: continue
            val words = node.name().take(70)
            if (words.isBlank()) continue
            if (layout.didOverflowWidth || (0 until layout.lineCount).any(layout::isLineEllipsized)) if (Endless.none(words::startsWith)) say(round, "cut", words)
            val height = with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toPx() } / dp
            if (height < 8.5f && Endless.none(words::startsWith) && "©" !in words) say(round, "tiny", "$words ${"%.1f".format(height)}")
            val box = node.full()
            if (box.left < screen.left - 1 || box.right > screen.right + 1) if (!strip(node)) say(round, "outside", words)
            if (picture != null && !dead(node) && !strip(node) && node.boundsInRoot.height > node.size.height - 1) pale(round, node, layout, words, picture)
        }
        // Texts of one layer that lie on each other.
        for (i in texts.indices) for (j in 0 until i) {
            val (one, two) = texts[i].boundsInRoot to texts[j].boundsInRoot
            val both = one.intersect(two)
            if (both.width > 3 * dp && both.height > 5 * dp) say(round, "texts meet", "${texts[j].name().take(30)} / ${texts[i].name().take(30)}")
        }
        val keys = nodes.filter { it.config.getOrNull(SemanticsActions.OnClick) != null && it.boundsInRoot.width > 1 && it.boundsInRoot.height > 1 }
        for (key in keys) {
            val inside = mutableListOf<SemanticsNode>().also { all(key, it) }
            val name = inside.joinToString(" ") { it.name() }.trim().take(50)
            if (name.isBlank()) say(round, "nameless key", key.full().toString())
            val touch = key.touchBoundsInRoot
            val own = key.layoutInfo.density.density
            // The touch area stays large when the picture of a key is pressed flat, so its own size counts too.
            if (key.size.height < 32 * own && "©" !in name) say(round, "flat key", "$name ${(key.size.width / own).toInt()}x${(key.size.height / own).toInt()}")
            val whole = key.boundsInRoot.height >= key.size.height - 1 && key.boundsInRoot.width >= key.size.width - 1
            if (whole && (touch.width < 43.5f * own || touch.height < 43.5f * own)) say(round, "small key", "$name ${(touch.width / own).toInt()}x${(touch.height / own).toInt()}")
        }
        for (i in keys.indices) for (j in 0 until i) {
            val (one, two) = keys[i] to keys[j]
            if (one.above().any { it.id == two.id } || two.above().any { it.id == one.id }) continue
            val both = one.boundsInRoot.intersect(two.boundsInRoot)
            if (max(one.size.height, two.size.height) < screen.height * .4f && both.width > 4 * dp && both.height > 4 * dp) say(round, "keys meet", "${two.name().ifBlank { "?" }.take(30)} / ${one.name().ifBlank { "?" }.take(30)}")
        }
    }

    private fun light(argb: Int): Double {
        fun part(shift: Int): Double { val v = (argb shr shift and 0xFF) / 255.0; return if (v <= .03928) v / 12.92 else Math.pow((v + .055) / 1.055, 2.4) }
        return .2126 * part(16) + .7152 * part(8) + .0722 * part(0)
    }

    /** The commonest colour around the letters against the farthest one. */
    private fun pale(round: Round, node: SemanticsNode, layout: TextLayoutResult, words: String, picture: Bitmap) {
        val box = node.boundsInRoot
        if (box.width < 6 || box.height < 6) return
        val seen = HashMap<Int, Int>()
        for (y in box.top.toInt().coerceAtLeast(0) until min(box.bottom.toInt(), picture.height) step 2) for (x in box.left.toInt().coerceAtLeast(0) until min(box.right.toInt(), picture.width)) seen.merge(picture.getPixel(x, y), 1, Int::plus)
        val back = seen.maxByOrNull { it.value }?.key ?: return
        val far = seen.keys.maxOf { val (p, q) = light(it) to light(back); (max(p, q) + .05) / (min(p, q) + .05) }
        if (far < 3.0) say(round, "pale", "$words ${"%.1f".format(far)} on ${Integer.toHexString(back)}")
    }
}

class AuditPhoneTest : AuditTest() {
    @Test
    fun `every screen on a phone`() = audit("phone")
}

class AuditShortTest : AuditTest() {
    @Test
    @Config(qualifiers = "en-rUS-w360dp-h640dp-xhdpi")
    fun `every screen on a short phone`() = audit("short")
}

class AuditTabletTest : AuditTest() {
    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1280dp-hdpi")
    fun `every screen on a tablet`() = audit("tablet")
}
