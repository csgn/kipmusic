package dev.kipmusic.ui

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kipmusic.Graph
import dev.kipmusic.R
import dev.kipmusic.core.Goal
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.HeadsetMap
import dev.kipmusic.data.IconLook
import dev.kipmusic.data.Sound
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Reach
import dev.kipmusic.core.progressOf
import dev.kipmusic.core.routeLine
import dev.kipmusic.core.streak
import dev.kipmusic.core.weekOf
import dev.kipmusic.data.Breather
import dev.kipmusic.data.MediaType
import dev.kipmusic.data.Music
import dev.kipmusic.data.Play
import dev.kipmusic.data.Settings
import dev.kipmusic.data.utcNow
import dev.kipmusic.device.DAY_REPORT_HOUR
import dev.kipmusic.device.Finding
import dev.kipmusic.device.RunNow
import dev.kipmusic.device.RunService
import dev.kipmusic.device.Sky
import dev.kipmusic.device.lastPlace
import dev.kipmusic.device.places
import java.io.ByteArrayOutputStream
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The run in the side camera and its keys. */
@Composable
fun RunLayer(
    graph: Graph, settings: Settings, run: RunNow, mode: RunMode, place: String, tools: Tools, jobs: RunJobs, stack: BackStack, onMode: (RunMode) -> Unit,
) {
    val fmt = LocalFmt.current
    val context = LocalContext.current
    val music by graph.songs.music.collectAsStateWithLifecycle(null)
    val (player, commands) = heard(graph, settings)
    val other by graph.other.now.collectAsStateWithLifecycle()
    val voice by graph.podcast.now.collectAsStateWithLifecycle()
    val title = stringResource(R.string.episode_title, fmt.day(fmt.today))
    val show = stringResource(R.string.first_podcast)
    val fix = when {
        !tools.locationOn -> R.string.no_distance_short
        run.lostSec > LOST_SEC && !run.paused -> R.string.waiting_location
        else -> null
    }
    RunScreen(
        run, mode, player, if (player.list == ListRef.Other) stringResource(R.string.other_app) else music?.let { listName(it, player.list) }.orEmpty(), commands, place, fix?.let { stringResource(it) }, voice, settings.duck,
        RunActions(
            locate = { tools.turnOnLocation { RunService.start(context.applicationContext) } },
            menu = { stack.open(Screen.Home) }, music = { if (player.list == ListRef.Other) tools.openMusic(other.app) else stack.open(if (music?.songs.isNullOrEmpty()) Screen.Add else Screen.Library) },
            camera = { stack.open(Screen.Camera) },
            pause = graph.run::pause, resume = graph.run::resume, finish = { jobs.finish() }, mode = onMode,
            record = { tools.requestOrSettings(Manifest.permission.RECORD_AUDIO) { if (it) jobs.record(title, show) } },
            pauseVoice = graph.podcast::pause, resumeVoice = graph.podcast::resume, finishVoice = { graph.scope.launch { jobs.finishVoice() } },
            duck = { value -> graph.scope.launch { graph.store.change { it.copy(duck = value) } } },
            fold = { down -> graph.scope.launch { graph.store.change { it.copy(runFolded = down) } } },
        ),
        settings.runFolded,
    ) { ui -> StreetMap(ui.trail.stops.first(), true, ui) }
}

/** Said when no location arrives for this long. */
private const val LOST_SEC = 15

/** The screen open between the menus. */
@Composable
fun Page(
    route: Route, graph: Graph, settings: Settings, tools: Tools, stack: BackStack, run: RunNow?, sky: Sky?, weather: String, shared: String,
    jobs: RunJobs, onStart: (Starting) -> Unit,
) = Box(Modifier.fillMaxSize()) {
    val scene = LocalScene.current
    val fmt = LocalFmt.current
    val context = LocalContext.current
    val runs by graph.runs.runs.collectAsStateWithLifecycle(null)
    val media by graph.media.all.collectAsStateWithLifecycle(null)
    val music by graph.songs.music.collectAsStateWithLifecycle(null)
    val player by graph.player.ui.collectAsStateWithLifecycle()
    val shows by graph.podcasts.shows.collectAsStateWithLifecycle(emptyList())
    val episodes by graph.podcasts.episodes.collectAsStateWithLifecycle(null)
    val world by graph.surroundings.world.collectAsStateWithLifecycle()
    val back: () -> Unit = { stack.back() }
    val change: ((Settings) -> Settings) -> Unit = { graph.scope.launch { graph.store.change(it) } }
    val allRuns = runs.orEmpty()
    val allMedia = media.orEmpty()
    val collages by graph.media.collages.collectAsStateWithLifecycle(null)
    fun open(screen: Screen, id: Long = 0) = stack.open(screen, id)
    fun newRun() = if (run != null) stack.openOnly(Screen.Run) else open(Screen.Setup)
    val roads by graph.roads.all.collectAsStateWithLifecycle(null)
    val lastWeek = fmt.thisWeek.minusWeeks(1)

    when (route.screen) {
        Screen.Home, Screen.Run -> {
            val days = remember(runs) { allRuns.filter { it.counts }.map { it.day } }
            val facts = remember(runs) { allRuns.map { it.facts } }
            val ready = settings.reviewReady(facts, lastWeek)
            val (heard, keys) = heard(graph, settings)
            val offer = playOffer(graph, tools, heard, music)
            val streak = streak(days, fmt.today, settings.maxRest)
            val progress = remember(facts, fmt.today) { progressOf(facts, fmt.today, Reach.Weeks12, !settings.sundayFirst).takeIf { it.count > 0 } }
            val recap = if (ready) weekOf(facts, lastWeek) else null
            val onSong = if (heard.list == ListRef.Other) ({ tools.openMusic(graph.other.now.value.app) }) else null
            val dayKcal = (settings.body.dayKcal + allRuns.filter { it.day == fmt.today }.sumOf { it.kcal }).takeIf { fmt.now.hour >= DAY_REPORT_HOUR && settings.seenDay != fmt.today.toString() }
            val update by graph.updates.now.collectAsStateWithLifecycle()
            HomeScreen(streak, sky, world, run, recap, heard, weekOf(facts, fmt.thisWeek), { if (it == Screen.Run) stack.openOnly(it) else open(it) }, keys::toggle, onSong, dayKcal, update.release?.version?.takeIf { !update.underway }, offer, progress, roads)
            Popup(settings.reviewNews(facts, lastWeek) && run == null && route.screen == Screen.Home && LocalBooted.current) {
                val told = { change { it.copy(toldWeek = lastWeek.toString()) } }
                RecapCard(weekOf(facts, lastWeek), { told(); open(Screen.WeekStory) }, told)
            }
        }
        Screen.Setup -> {
            // No new run is started while one is in progress.
            if (run != null && stack.current == route) LaunchedEffect(Unit) { stack.openOnly(Screen.Run) }
            music?.let { all ->
                val apps = remember(tools.seen) { tools.musicApps() }
                SetupScreen(
                    settings.goal, weather, all, if (settings.otherApp) ListRef.Other else player.list.takeIf { player.song != null } ?: ListRef.All.takeIf { all.songs.isNotEmpty() }, settings.theme,
                    { goal -> change { it.copy(goal = goal) } },
                    { open(Screen.Wardrobe, WardrobeMode.Scene.ordinal.toLong()) }, { open(Screen.Wardrobe, WardrobeMode.Theme.ordinal.toLong()) },
                    if (tools.locationOn) null else ({ tools.turnOnLocation {} }),
                    OtherMusic(apps, tools::openMusic),
                    settings.trail.line, { open(Screen.Trail) },
                ) { list ->
                    val wanted = buildList {
                        add(Manifest.permission.ACCESS_FINE_LOCATION)
                        add(Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (android.os.Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    // The run starts even without the permission, only the distance is not measured.
                    tools.request(*wanted.toTypedArray()) { onStart(Starting(list)) }
                }
            }
        }
        Screen.Trail -> {
            val about = remember { context.lastPlace() }
            val here by remember(tools.locationOn) { context.places() }.collectAsStateWithLifecycle(null)
            val world by graph.surroundings.world.collectAsStateWithLifecycle()
            TrailScreen(
                settings.trail, here?.at, { StreetMap(about ?: (world.lat to world.lon), about != null, it) }, graph.streets::between, back,
                if (tools.locationOn) null else ({ tools.turnOnLocation {} }), here?.exact == true,
            ) { trail ->
                change { it.copy(trail = trail, goal = Goal(GoalType.Distance, trail.meters)) }
                back()
            }
        }
        Screen.Summary -> Found(allRuns.find { it.id == route.id }, runs != null, back) { one ->
            val breathers by produceState(emptyList<Breather>(), one.id) { value = graph.runs.breathers(one.id) }
            val won = roads?.past?.find { !it.opened && one.id in it.runs }
            SummaryScreen(one, allRuns, breathers, { open(Screen.Medals) }, { stack.replace(Screen.Memory, one.id) }, { stack.replace(Screen.Setup) }, { stack.open(Screen.Home) }, { open(Screen.Collage, one.id) }, won) { won?.let { open(Screen.Opening, it.id) } }
        }
        Screen.Library -> {
            val undoable by graph.songs.undoable.collectAsStateWithLifecycle()
            LibraryScreen(music, undoable, player, graph.player, libraryActions(graph, stack), graph.songs.undoCount)
        }
        Screen.Album, Screen.Mood -> {
            val ref = if (route.screen == Screen.Album) ListRef.Album(route.id) else ListRef.Mood(route.id)
            Found(music?.takeIf { it.nameOf(ref) != null }, music != null, back) { ListScreen(ref, it, player, graph.player, libraryActions(graph, stack), back) }
        }
        Screen.Player -> {
            val sound by graph.store.sound.collectAsStateWithLifecycle(Sound())
            val heard = player.song?.let { sound.tagOf(music?.tagsOf(it.id).orEmpty()) }
            PlayerScreen(player, music?.let { listName(it, player.list) }.orEmpty(), graph.player, { player.list.let { if (it is ListRef.Feed) open(Screen.Feed, it.id) else open(Screen.Library) } }, { open(Screen.Headset) }, sound.nameOf(heard?.let { sound.byTag[it] } ?: sound.chosen), { open(Screen.Sound) }, music?.songs.isNullOrEmpty(), { stack.back() }) { open(Screen.Add) }
        }
        Screen.Sound -> {
            val sound by graph.store.sound.collectAsStateWithLifecycle(Sound())
            val heard = player.song?.let { sound.tagOf(music?.tagsOf(it.id).orEmpty()) }
            SoundScreen(sound, music?.lists?.tags.orEmpty(), music?.lists?.tags?.find { it.id == heard }, { graph.scope.launch { graph.store.changeSound(it) } }, back)
        }
        Screen.Add -> {
            val items by graph.importer.items.collectAsStateWithLifecycle()
            val downloads by graph.downloads.items.collectAsStateWithLifecycle(emptyList())
            AddScreen(
                items, downloads, graph.downloads::retry, graph.downloads::remove, tools.pickSongs, { open(Screen.Link, it.ordinal.toLong()) }, { open(Screen.OtherApp) }, back,
                if (run != null && !music?.songs.isNullOrEmpty()) ({ stack.replace(Screen.Library) }) else null, graph.downloads::stopWaiting,
            )
        }
        Screen.Link -> {
            val kind = LinkKind.entries.getOrNull(route.id.toInt()) ?: LinkKind.Song
            // The page of the link is done, the next back key leads to where it was opened.
            LinkScreen(
                kind, if (route.id == SHARED) shared else "", context::copied, { graph.downloads.add(it); back(); open(Screen.Add) },
                { url -> graph.finder.look(url); stack.replace(Screen.Found, if (kind == LinkKind.Podcast) AS_PODCAST else 0) }, back,
            )
        }
        Screen.OtherApp -> OtherAppScreen(settings.otherApp, OtherMusic(remember(tools.seen) { tools.musicApps() }, tools::openMusic), { on -> change { it.copy(otherApp = on) } }, back)
        Screen.Found -> {
            val finding by graph.finder.now.collectAsStateWithLifecycle()
            // After the app was closed by the phone there is nothing left to show.
            if (finding == Finding.Nothing) LaunchedEffect(Unit) { if (stack.current == route) back() }
            val color = ListColors[((music?.lists?.albums?.size ?: 0) + (music?.lists?.feeds?.size ?: 0)) % ListColors.size]
            // Leaving at once keeps a second touch from adding it twice.
            FoundScreen(
                finding, { (finding as? Finding.Failed)?.let { graph.finder.look(it.url, it.album) } },
                { ready, chosen ->
                    graph.finder.forget()
                    back()
                    graph.scope.launch { val album = graph.finder.addAlbum(ready, chosen, color); if (ready.album == null) stack.open(Screen.Album, album) }
                },
                { list ->
                    graph.finder.forget()
                    back()
                    graph.scope.launch { stack.open(Screen.Feed, graph.finder.follow(list, color)) }
                },
             { graph.finder.forget(); back() }, route.id == AS_PODCAST)
        }
        Screen.Feed -> Found(music?.takeIf { all -> all.lists.feeds.any { it.id == route.id } }, music != null, back) {
            val looking by graph.finder.refreshing.collectAsStateWithLifecycle()
            LaunchedEffect(route.id) { graph.finder.refresh(route.id, asked = false) }
            FeedScreen(route.id, it, player, graph.player, route.id in looking, libraryActions(graph, stack), back)
        }
        Screen.Headset -> {
            val map by graph.store.headset.collectAsStateWithLifecycle(HeadsetMap())
            HeadsetScreen(map, { graph.scope.launch { graph.store.setHeadset(it) } }, back)
        }
        Screen.Calendar -> CalendarScreen(allRuns, allMedia, ::newRun, { open(Screen.Memory, it) }, { open(Screen.Goals) }) { open(Screen.Day, it.toEpochDay()) }
        Screen.Progress -> if (runs != null) ProgressScreen(remember(runs) { allRuns.map { it.facts } }, back)
        Screen.Road -> {
            LaunchedEffect(Unit) { graph.scope.launch { graph.roads.offer() } }
            // A road taken or left in the middle of a run counts from here on.
            fun turn(block: suspend () -> Unit) { graph.scope.launch { block(); graph.run.rejoin() } }
            roads?.takeIf { runs != null && media != null }?.let { now ->
                RoadScreen(
                    now, allRuns, allMedia, run != null,
                    RoadActions(
                        { turn { graph.roads.choose(it) } }, { turn { graph.roads.giveUp(it) } },
                        // The road is the goal then.
                        { if (run == null) change { it.copy(goal = Goal(GoalType.Free, null)) }; newRun() },
                        { open(Screen.Opening, it) }, { open(Screen.Record, it) }, { open(Screen.Coupons) }, { open(Screen.Memory, it) },
                    ), back,
                )
            }
        }
        Screen.Record -> Found(roads?.past?.find { it.id == route.id }, roads != null && runs != null, back) { one ->
            val record = remember(one, runs, media) { recordOf(one, allRuns, allMedia) }
            val songs by produceState(emptyList<Pair<Play, Int>>(), record.runs) { value = graph.runs.favoritesOf(record.runs.map { it.id }, 5) }
            RecordScreen(record, songs, { open(Screen.Memory, it) }, { open(Screen.Coupons) }, back)
        }
        Screen.Opening -> Found(roads?.past?.find { it.id == route.id }, roads != null, back) { one ->
            // It becomes an opened one at the first touch, but the screen goes on.
            val won = remember(one.id) { one }
            val sound = remember(one.id) { OpeningPlayer(context, one.coupons.size, graph.scope) }
            OpeningScreen(won, sound, { graph.scope.launch { graph.roads.open(one.id) } }) { stack.replace(Screen.Coupons) }
        }
        Screen.Coupons -> roads?.let { now -> CouponsScreen(now.coupons, { id, on -> graph.scope.launch { graph.roads.use(id, on) } }, back) }
        Screen.Day -> {
            // Without a day it is the report of today.
            val day = if (route.id == 0L) fmt.today else java.time.LocalDate.ofEpochDay(route.id)
            val water by graph.water.all.collectAsStateWithLifecycle(emptyList())
            if (day == fmt.today && fmt.now.hour >= DAY_REPORT_HOUR) LaunchedEffect(day) { change { it.copy(seenDay = day.toString()) } }
            DayScreen(day, allRuns.filter { it.day == day }, water.filter { dev.kipmusic.core.localOf(it.utc, it.zoneId).toLocalDate() == day }.sumOf { it.ml }, settings.dayReport && tools.canNotify, { on ->
                change { it.copy(dayReport = on) }
                if (on && !tools.canNotify) { if (android.os.Build.VERSION.SDK_INT >= 33) tools.requestOrSettings(Manifest.permission.POST_NOTIFICATIONS) else tools.openSettings() }
            }, { open(Screen.Wardrobe, WardrobeMode.Body.ordinal.toLong()) }, back)
        }
        Screen.Medals -> MedalsScreen(allRuns, { open(Screen.WeekStory) }) { open(Screen.Goals) }
        // A review left open into a week without runs closes.
        Screen.WeekStory -> if (runs != null && !allRuns.map { it.facts }.ranIn(lastWeek)) LaunchedEffect(Unit) { back() } else if (runs != null) {
            LaunchedEffect(lastWeek) { graph.store.change { it.copy(seenWeek = lastWeek.toString()) } }
            val from = lastWeek.atStartOfDay(world.zone).toEpochSecond()
            val to = fmt.thisWeek.atStartOfDay(world.zone).toEpochSecond()
            val songs by produceState(emptyList<Pair<Play, Int>>(), from) { value = graph.runs.favorites(from, to, 3) }
            val photo = allMedia.filter { it.inMemory && it.type == MediaType.Photo && it.day >= lastWeek && it.day < fmt.thisWeek }.maxByOrNull { it.takenUtc }
            val unit = fmt.units.distance.meters
            WeekStoryScreen(
                weekOf(allRuns.map { it.facts }, lastWeek), photo, allRuns.find { it.id == photo?.runId }, songs, settings.weekMeters,
                { by -> change { it.copy(weekMeters = stepMeters(it.weekMeters, by, unit, 1.0, 1.0..300.0)) } },
                { photo?.runId?.let { open(Screen.Memory, it) } }, back,
            )
        }
        Screen.Water -> {
            val water by graph.water.all.collectAsStateWithLifecycle(emptyList())
            WaterScreen(
                water, !tools.canNotify, { ml -> graph.scope.async { graph.water.add(ml, utcNow(), world.zone.id) }.await() }, { graph.scope.launch { graph.water.delete(it) } },
                { next ->
                    change { it.copy(reminder = next) }
                    if (next.on && !settings.reminder.on && !tools.canNotify && android.os.Build.VERSION.SDK_INT >= 33) tools.request(Manifest.permission.POST_NOTIFICATIONS)
                },
                { goal -> change { it.copy(waterGoal = goal) } },
            ) { if (android.os.Build.VERSION.SDK_INT >= 33) tools.requestOrSettings(Manifest.permission.POST_NOTIFICATIONS) else tools.openSettings() }
        }
        Screen.Settings -> SettingsScreen(
            LocalAnimated.current, world, change, { open(it) },
            { graph.scope.launch { graph.store.reset(); graph.icon.choose(IconLook()); graph.surroundings.refresh() } }, tools::deleteAll,
        )
        Screen.Units -> UnitsScreen(change, back)
        Screen.Icon -> IconScreen(graph.icon.look.collectAsStateWithLifecycle().value, graph.icon::choose, back)
        Screen.Time -> TimeScreen(
            world, Instant.now(), tools.located,
            {
                tools.requestOrSettings(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION) {
                    graph.scope.launch { graph.surroundings.refresh() }
                }
            },
            { edit -> graph.scope.launch { graph.store.change(edit); graph.surroundings.refresh() } }, back,
        )
        Screen.Language -> LanguageScreen(change, back)
        Screen.About -> AboutScreen()
        Screen.Update -> {
            val now by graph.updates.now.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { graph.scope.launch { graph.updates.check() } }
            UpdateScreen(graph.updates.version, now, run != null || graph.busy, change, { graph.scope.launch { graph.updates.check() } }) { graph.scope.launch { graph.updates.install() } }
        }
        Screen.More -> MoreScreen(::open)
        Screen.Profile -> if (runs != null) ProfileScreen(
            allRuns, collages.orEmpty(), { name -> change { it.copy(name = name) } }, { open(Screen.Wardrobe, WardrobeMode.Body.ordinal.toLong()) }, { open(Screen.Medals) }, { open(Screen.Memory, it) },
            { open(Screen.Photo, it) }, allRuns.firstOrNull { it.counts }?.let { { open(Screen.Collage, it.id) } },
        )
        Screen.Goals -> GoalsScreen(change, back)
        Screen.Backup -> {
            // The result of finished work does not show when the page is opened again.
            DisposableEffect(Unit) { onDispose { if (tools.backup != BackupState.Writing && tools.backup != BackupState.Reading) tools.backup = BackupState.Idle } }
            BackupScreen(tools.backup, run != null, tools.writeBackup, tools.readBackup, back)
        }
        Screen.Gallery -> GalleryScreen(allMedia, allRuns, { open(Screen.Camera) }, { open(Screen.Photo, it) }) { open(Screen.Memory, it) }
        Screen.Photo -> Found((allMedia + collages.orEmpty()).find { it.id == route.id }, media != null && collages != null, back) { one ->
            val all = if (one.type == MediaType.Collage) collages.orEmpty() else galleryOrder(allMedia, allRuns)
            val plays by produceState(emptyList<Play>(), one.runId) { one.runId?.let { id -> graph.runs.plays(id).collect { value = it } } }
            PhotoScreen(
                one, all, allRuns.find { it.id == one.runId }, plays.filter { it.startUtc <= one.takenUtc }.maxByOrNull { it.startUtc },
                { stack.replace(Screen.Photo, it) }, { on -> graph.scope.launch { graph.media.setInMemory(one.id, on) } },
                { graph.media.delete(one.id); stack.back() }, { one.runId?.let { open(Screen.Memory, it) } }, back,
            )
        }
        Screen.Memory -> Found(allRuns.find { it.id == route.id }, runs != null, back) { one ->
            val breathers by produceState(emptyList<Breather>(), one.id) { value = graph.runs.breathers(one.id) }
            val plays by produceState(emptyList<Play>(), one.id) { graph.runs.plays(one.id).collect { value = it } }
            MemoryScreen(
                one, breathers, allMedia.filter { it.runId == one.id }, episodes.orEmpty().filter { it.runId == one.id }, shows, plays,
                { open(Screen.Photo, it) }, { open(Screen.Episode, it) }, { note -> graph.scope.launch { graph.runs.setNote(one.id, note) } },
                { graph.runs.delete(one.id); stack.back() }, { open(Screen.Collage, one.id) }, back,
            )
        }
        Screen.Collage -> Found(allRuns.find { it.id == route.id }, runs != null && media != null, back) { one ->
            val line by produceState(emptyList<Pair<Float, Float>>(), one.id) { value = routeLine(graph.runs.points(one.id).map { it.lat to it.lon }) }
            CollageScreen(
                one, allMedia.filter { it.runId == one.id && it.type == MediaType.Photo }, line,
                { picture ->
                    graph.scope.launch {
                        val jpeg = withContext(Dispatchers.Default) { ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray() }
                        // A full phone does not keep it, but it is shared all the same.
                        runCatching { graph.media.addCollage(one.id, jpeg, utcNow(), world.zone.id) }
                        tools.share(picture, "kipmusic-${one.day}")
                    }
                },
                back,
            )
        }
        Screen.Camera -> {
            val allowed = tools.may(Manifest.permission.CAMERA)
            val ask = { tools.requestOrSettings(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO) }
            LaunchedEffect(Unit) { if (!allowed) tools.request(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO) }
            val voice by graph.podcast.now.collectAsStateWithLifecycle()
            // The microphone is not shared with the video while a podcast is recorded.
            val camera = rememberCamera(allowed, graph.media.dir, voice == null && tools.may(Manifest.permission.RECORD_AUDIO))
            val mine = if (run == null) allMedia else allMedia.filter { it.runId == run.id }
            CameraScreen(
                camera, allowed, run != null, run != null && !run.paused, mine.maxByOrNull { it.takenUtc }, if (run == null) 0 else mine.size, ask,
                { shot, memory -> jobs.keep(shot, memory) }, { open(Screen.Gallery) }, back,
            )
        }
        Screen.Podcast -> PodcastScreen(shows, episodes.orEmpty(), allRuns, { name, color -> graph.scope.launch { graph.podcasts.addShow(name, color) } }, music ?: Music(), { open(Screen.Feed, it) }, { open(Screen.Link, LinkKind.Podcast.ordinal.toLong()) }) { open(Screen.Episode, it) }
        Screen.Episode -> Found(episodes?.find { it.id == route.id }, episodes != null, back) { one ->
            LaunchedEffect(one.id) { graph.episodes.open(one) }
            // A playing episode goes on after leaving the screen, a stopped one is released.
            DisposableEffect(one.id) { onDispose { if (graph.episodes.now.value?.playing != true) graph.episodes.close() } }
            val now by graph.episodes.now.collectAsStateWithLifecycle()
            EpisodeScreen(
                one, shows.find { it.id == one.showId }, allRuns.find { it.id == one.runId }, allMedia.firstOrNull { it.runId == one.runId && it.runId != null && it.inMemory },
                now?.takeIf { it.id == one.id },
                EpisodeActions(
                    graph.episodes::toggle, graph.episodes::seekTo,
                    { volume -> graph.episodes.setVolume(volume); graph.scope.launch { graph.podcasts.setVolume(one.id, volume) } },
                    { name -> graph.scope.launch { graph.podcasts.rename(one.id, name) } },
                    { graph.episodes.close(); graph.podcasts.delete(one.id); stack.back() }, { one.runId?.let { open(Screen.Memory, it) } }, back,
                ),
            )
        }
        Screen.Wardrobe -> {
            val asked by graph.surroundings.asked.collectAsStateWithLifecycle()
            val saving = remember { booleanArrayOf(false) }
            val before = androidx.compose.runtime.rememberUpdatedState(settings)
            DisposableEffect(Unit) { onDispose { if (!saving[0]) scene.restore(before.value.look, before.value.theme, before.value.stage, before.value.body) } }
            WardrobeScreen(WardrobeMode.entries.getOrElse(route.id.toInt()) { WardrobeMode.Body }, asked && sky == null, {
                saving[0] = true
                val (look, theme, stage) = Triple(scene.look, scene.theme, scene.stage)
                val body = scene.body
                change { it.copy(look = look, theme = theme, stage = stage, heightCm = body.heightCm, weightKg = body.weightKg, age = body.age, sex = body.sex) }
                back()
            }, back)
        }
    }
    if (route.screen != Screen.Home) Undo(graph, Modifier.align(Alignment.BottomCenter))
}

/** The screen closes if the record was deleted. A freshly written record may arrive a moment later. */
@Composable
private fun <T : Any> Found(value: T?, loaded: Boolean, onMissing: () -> Unit, content: @Composable (T) -> Unit) {
    if (value != null) return content(value)
    LaunchedEffect(loaded) {
        if (!loaded) return@LaunchedEffect
        delay(1_500)
        onMissing()
    }
}

/** Deleting a photo, an episode or a run can be undone from any screen. */
@Composable
private fun Undo(graph: Graph, modifier: Modifier) {
    val media by graph.media.undoable.collectAsStateWithLifecycle()
    val episode by graph.podcasts.undoable.collectAsStateWithLifecycle()
    val run by graph.runs.undoable.collectAsStateWithLifecycle()
    val below = modifier.padding(bottom = 6.dp)
    Popup(media) { UndoBar(stringResource(R.string.media_deleted), { graph.media.undoDelete(it) }, below) }
    Popup(episode.takeIf { media == null }) { UndoBar(stringResource(R.string.episode_deleted), { graph.podcasts.undoDelete(it) }, below) }
    Popup(run.takeIf { media == null && episode == null }) { UndoBar(stringResource(R.string.run_deleted), { graph.runs.undoDelete(it) }, below) }
}

private fun libraryActions(graph: Graph, stack: BackStack): LibraryActions {
    fun go(block: suspend () -> Unit) { graph.scope.launch { block() } }
    val songs = graph.songs
    return LibraryActions(
        { stack.open(Screen.Add) },
        {
            when (it) {
                is ListRef.Album -> stack.open(Screen.Album, it.id)
                is ListRef.Mood -> stack.open(Screen.Mood, it.id)
                else -> Unit
            }
        },
        { songs.delete(it) }, songs::undoDelete, { id, on -> go { songs.setFavorite(id, on) } }, { song, tag, on -> go { songs.setTag(song, tag, on) } },
        { all, name -> go { songs.setTag(all, songs.addTag(name), true) } }, { all, album, on -> go { songs.setInAlbum(all, album, on) } }, { all, album -> go { songs.moveTo(all, album) } },
        { name, color, all, move -> go { songs.addAlbum(name, color).let { if (move) songs.moveTo(all, it) else songs.setInAlbum(all, it, true) } } },
        { name, color, tags -> go { songs.addMood(name, color, tags) } },
        { ref, all -> go { if (ref is ListRef.Album) songs.deleteAlbum(ref.id, all) else if (ref is ListRef.Mood) songs.deleteMood(ref.id) else if (ref is ListRef.Feed) songs.unfollow(ref.id) } },
        graph.downloads::addAll, graph.downloads::stopWaiting, { go { songs.dropFile(it) } },
        { ref ->
            if (ref is ListRef.Feed) graph.finder.refresh(ref.id, asked = true)
            else if (ref is ListRef.Album) go { songs.music.first().lists.albums.find { it.id == ref.id }?.sourceUrl?.let { url -> graph.finder.look(url, ref.id); stack.open(Screen.Found, ref.id) } }
        },
    )
}
