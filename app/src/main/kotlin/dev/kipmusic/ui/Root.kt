package dev.kipmusic.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings.Global
import android.view.ContextThemeWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.kipmusic.Graph
import dev.kipmusic.R
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.Weather
import dev.kipmusic.core.smooth
import dev.kipmusic.core.timeText
import dev.kipmusic.core.playlistLink
import dev.kipmusic.core.webLink
import dev.kipmusic.core.youtubeLink
import dev.kipmusic.data.AppStyle
import dev.kipmusic.data.Backdrop
import dev.kipmusic.data.DownloadState
import dev.kipmusic.data.Run
import dev.kipmusic.data.Settings
import dev.kipmusic.device.DayAlarm
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.RunService
import dev.kipmusic.device.UpdateJob
import dev.kipmusic.device.WaterAlarm
import dev.kipmusic.localeOf
import dev.kipmusic.ui.scene.EyeView
import dev.kipmusic.ui.scene.PANEL_FADE
import dev.kipmusic.ui.scene.SceneClock
import dev.kipmusic.ui.scene.SceneState
import dev.kipmusic.ui.scene.TurnView
import dev.kipmusic.ui.scene.panelGround
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** A request from outside the app. */
sealed interface Asked {
    data object Run : Asked
    data object Water : Asked
    data object Day : Asked
    data object Update : Asked

    /** The home key of the phone. */
    data object Home : Asked

    /** Text shared from another app. */
    data class Add(val text: String) : Asked
}

/** Texts in the chosen language. The activity stays the same, only the resources change. */
private fun Activity.words(language: String): Context = ContextThemeWrapper(this, 0).apply {
    applyOverrideConfiguration(Configuration().apply { fontScale = 0f; setLocale(localeOf(language)) })
}

@Composable
fun Root(graph: Graph, asked: Asked?, onAsked: () -> Unit) {
    val scene = remember { SceneState() }
    var settings by remember { mutableStateOf<Settings?>(null) }
    LaunchedEffect(graph) { scene.kit = graph.scenes.await() }
    LaunchedEffect(graph) {
        graph.store.settings.collect {
            val old = settings
            // Another setting changed while editing the character does not undo what is being tried.
            if (old == null || old.look != it.look || old.theme != it.theme || old.stage != it.stage || old.body != it.body) scene.restore(it.look, it.theme, it.stage, it.body)
            settings = it
        }
    }
    LaunchedEffect(scene) { snapshotFlow { scene.theme }.collect(Kip::apply) }
    val now = settings
    val phone = LocalConfiguration.current
    val base = LocalContext.current
    val animated = now?.animation ?: remember(phone) { Global.getFloat(base.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) != 0f }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        var booted by remember { mutableStateOf(false) }
        CompositionLocalProvider(LocalBooted provides booted) { if (now != null) App(graph, scene, now, animated, asked, onAsked) }
        Boot(now != null && scene.kit != null, animated) { booted = true }
    }
}

@Composable
private fun App(graph: Graph, scene: SceneState, chosen: Settings, animated: Boolean, asked: Asked?, onAsked: () -> Unit) {
    val activity = LocalActivity.current
    val isHome by graph.home.on.collectAsStateWithLifecycle()
    // The home screen of the phone needs the icons, whatever a backup brought back.
    val now = if (isHome) chosen.copy(style = AppStyle.Phone) else chosen
    val phone = LocalConfiguration.current
    val base = LocalContext.current
    val words = remember(now.language, phone, activity) { activity?.words(now.language) ?: base }
    val tools = rememberTools(graph)
    val clock = graph.clock()
    scene.animated = animated
    scene.calm = now.backdrop == Backdrop.Calm
    val downloads by graph.downloads.items.collectAsStateWithLifecycle(emptyList())
    CompositionLocalProvider(
        LocalContext provides words, LocalConfiguration provides words.resources.configuration, LocalResources provides words.resources,
        LocalScene provides scene, LocalAnimated provides animated, LocalFmt provides remember(words, now, clock) { Fmt(words.resources, now, clock) },
        LocalLoading provides remember(downloads) { downloads.bySong() },
    ) {
        // Someone who resets the settings in the middle of a run is not asked before it is over.
        val setup = remember(now.welcomed) { !now.welcomed && graph.run.now.value == null }
        var first by rememberSaveable { mutableStateOf(false) }
        DesignSize {
            if (setup) Welcome(graph, now, tools) { first = it }
            else Stage(graph, now, tools, asked, first, onAsked)
        }
    }
}

/** Notifications have to be asked for since this version of Android. */
private const val ASKS_NOTES = 33

@Composable
private fun Welcome(graph: Graph, settings: Settings, tools: Tools, onFinish: (run: Boolean) -> Unit) {
    val context = LocalContext.current
    val scene = LocalScene.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val music by graph.songs.music.collectAsStateWithLifecycle(null)
    val downloads by graph.downloads.items.collectAsStateWithLifecycle(emptyList())
    val runs by graph.runs.runs.collectAsStateWithLifecycle(null)
    SceneLife(graph, editing = true, moving = false, classic = true)
    // The runner sets off on the first page and stands still for the choices.
    LaunchedEffect(step) { scene.speed = if (step == 0) 9.0 else 0.0 }
    fun change(to: (Settings) -> Settings) { graph.scope.launch { graph.store.change(to) } }
    WelcomeScreen(
        step,
        WelcomeNow(
            tools.located, tools.canNotify, music?.songs?.size ?: 0, downloads.any { it.status == DownloadState.Queued || it.status == DownloadState.Running }, tools.backup,
            runs?.isEmpty() == true && music?.songs?.isEmpty() == true,
        ),
        { step = it },
        WelcomeActions(
            change = ::change,
            locate = { tools.requestOrSettings(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION) { graph.scope.launch { graph.surroundings.refresh() } } },
            notify = { if (Build.VERSION.SDK_INT >= ASKS_NOTES) tools.requestOrSettings("android.permission.POST_NOTIFICATIONS") else tools.openSettings() },
            pick = { tools.pickSongs() },
            link = {
                context.copied()?.let(::youtubeLink)?.also { graph.downloads.add(it) } != null
            },
            restore = { tools.readBackup() },
            finish = { run -> onFinish(run); change { it.copy(welcomed = true) } },
        ),
    )
}

/** Local time, changing once a minute. */
@Composable
private fun Graph.clock(): LocalDateTime {
    val world by surroundings.world.collectAsStateWithLifecycle()
    var at by remember { mutableStateOf(Instant.now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                at = Instant.now()
                delay(60_000 - at.toEpochMilli() % 60_000)
            }
        }
    }
    return world.time(at)
}

const val TURN_MS = 2_100

/** Trips to the phone and back in the middle of a run. */
const val QUICK_TURN_MS = 900

/** Without the first person view the app only fades into the run. */
private const val FADE_MS = 450

/** The same at the start of a run, where there is time to look. */
private const val START_FADE_MS = 1_000

/** The run screen comes over the countdown. */
private const val ARRIVE_MS = 700
private const val NOTICE_MS = 3_000L
const val OPEN_MS = 300
private val Bare = setOf(Screen.Home, Screen.Camera, Screen.WeekStory, Screen.Wardrobe, Screen.Photo)

/** The eye view with the phone in hand, or the side camera with the run. The transition between them is seamless. */
@Composable
private fun Stage(graph: Graph, settings: Settings, tools: Tools, asked: Asked?, toRun: Boolean, onAsked: () -> Unit) {
    val scene = LocalScene.current
    val context = LocalContext.current
    val stack = rememberSaveable(saver = BackStack.Saver) { BackStack(listOfNotNull(Route(Screen.Setup).takeIf { toRun })) }
    val run by graph.run.now.collectAsStateWithLifecycle()
    val (player, commands) = heard(graph, settings)
    val music by graph.songs.music.collectAsStateWithLifecycle(null)
    val offer = playOffer(graph, tools, player, music)
    val named by graph.surroundings.name.collectAsStateWithLifecycle()
    val world by graph.surroundings.world.collectAsStateWithLifecycle()
    val sky by graph.surroundings.sky.collectAsStateWithLifecycle()
    var starting by remember { mutableStateOf<Starting?>(null) }
    var left by remember { mutableStateOf(3) }
    var mode by rememberSaveable { mutableStateOf(RunMode.Normal) }
    var shared by rememberSaveable { mutableStateOf("") }
    var unfinished by remember { mutableStateOf<Run?>(null) }
    val outside = starting != null || (stack.current.screen == Screen.Run && run != null)
    val turn = remember { Animatable(if (outside) 1f else 0f) }
    val animated = LocalAnimated.current
    LaunchedEffect(outside) {
        val to = if (outside) 1f else 0f
        val time = when {
            !settings.held -> if (starting != null) START_FADE_MS else FADE_MS
            starting == null && run != null -> QUICK_TURN_MS
            else -> TURN_MS
        }
        if (animated) turn.animateTo(to, tween((time * settings.turnPace.time).toInt(), easing = LinearEasing)) else turn.snapTo(to)
        if (!outside) mode = RunMode.Normal
    }

    // From 0 to 1 while the run screen replaces the countdown.
    val arrive = remember { Animatable(1f) }
    LaunchedEffect(starting == null) {
        if (starting != null) arrive.snapTo(0f)
        else if (animated && arrive.value < 1f) arrive.animateTo(1f, tween(ARRIVE_MS, easing = FastOutSlowInEasing))
        else arrive.snapTo(1f)
    }

    // Only the classic style has this page.
    LaunchedEffect(settings.classic) { if (!settings.classic) stack.drop(Screen.More) }
    SceneLife(graph, stack.current.screen == Screen.Wardrobe, starting != null || turn.isRunning, settings.classic)
    LaunchedEffect(Unit) { unfinished = graph.run.unfinished() }
    LaunchedEffect(asked) {
        when (asked) {
            null -> return@LaunchedEffect
            Asked.Run -> if (run != null) stack.openOnly(Screen.Run)
            Asked.Water -> stack.openOnly(Screen.Water)
            Asked.Day -> stack.openOnly(Screen.Day)
            Asked.Update -> stack.openOnly(Screen.Update)
            // A run is not left by it.
            Asked.Home -> if (run == null && starting == null) stack.open(Screen.Home)
            is Asked.Add -> {
                stack.open(Screen.Add)
                val list = playlistLink(asked.text)
                val feed = webLink(asked.text)
                when {
                    asked.text.isBlank() -> Unit
                    // A song may name its playlist too, which of them is meant is asked.
                    youtubeLink(asked.text) != null || list == null && feed == null -> { shared = asked.text; stack.open(Screen.Link, SHARED) }
                    else -> { graph.finder.look(list ?: feed!!); stack.open(Screen.Found, if (list == null) AS_PODCAST else 0) }
                }
            }
        }
        onAsked()
    }
    // The run screen is left once the run is over.
    LaunchedEffect(stack.current, run == null, starting == null) {
        if (stack.current.screen == Screen.Run && run == null && starting == null) stack.back()
    }
    val water by graph.water.all.collectAsStateWithLifecycle(null)
    LaunchedEffect(settings.reminder, settings.waterGoal, water) { if (water != null) WaterAlarm.schedule(context.applicationContext) }
    LaunchedEffect(settings.dayReport, settings.seenDay, settings.toldDay) { DayAlarm.schedule(context.applicationContext) }

    LaunchedEffect(settings.updates) {
        UpdateJob.plan(context.applicationContext, settings.updates)
    }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, settings.updates) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            graph.updates.seen = true
            try {
                graph.updates.look()
                awaitCancellation()
            } finally {
                graph.updates.seen = false
            }
        }
    }
    val update by graph.updates.now.collectAsStateWithLifecycle()

    // The screen being left stays on the phone while it drops out of view.
    val kept = remember { arrayOf(stack.framed) }
    if (!outside) kept[0] = stack.framed
    val framed = kept[0]

    val fmt = LocalFmt.current
    val weather = settings.stage.weather?.let(fmt::weather) ?: skyText(sky) ?: stringResource(R.string.weather_unknown)
    val does = remember(graph, context) { RunJobs(graph, context, stack) }

    starting?.let { start ->
        LaunchedEffect(start) {
            left = 3
            graph.run.starting.value = true
            try {
                // The service can only be started while the screen is on. It opens now, so the phone can go into a pocket during the countdown.
                RunService.start(context.applicationContext)
                // Drawing stops when the screen turns off. Counting starts even if the transition has not ended.
                withTimeoutOrNull((TURN_MS * settings.turnPace.time).toLong() + 400) { snapshotFlow { turn.value }.first { it >= 1f } }
                repeat(3) { delay(1_000); left-- }
                // The goal may have changed right before the start.
                does.start(start.list, graph.store.settings.first())
            } finally {
                graph.run.starting.value = false
            }
            stack.openOnly(Screen.Run)
            starting = null
        }
    }
    val isHome by graph.home.on.collectAsStateWithLifecycle()
    val locked by graph.home.locked.collectAsStateWithLifecycle()
    var leaving by remember { mutableStateOf(false) }
    BackHandler(stack.current.screen != Screen.Home || starting != null || isHome || run != null) {
        when {
            starting != null -> starting = null
            outside && mode == RunMode.Locked -> Unit
            outside && mode == RunMode.Full -> mode = RunMode.Normal
            stack.back() -> Unit
            // A run goes on behind home.
            run != null -> stack.openOnly(Screen.Run)
            // There is nothing behind the home screen of the phone.
            else -> leaving = true
        }
    }

    val guide = remember { Guide() }
    CompositionLocalProvider(LocalGuide provides guide) { Box(Modifier.fillMaxSize().background(Color.Black)) {
        // The turn moves only the drawing, the screen is rebuilt only at its start and end.
        val start by remember { derivedStateOf { turn.value <= 0f } }
        val end by remember { derivedStateOf { turn.value >= 1f } }
        val arriving by remember { derivedStateOf { arrive.value < 1f } }
        val shownRun = run
        when {
            end && (starting != null || shownRun != null) -> {
                if (starting != null || arriving) Box(Modifier.leaving(starting == null)) {
                    Countdown(left.coerceAtLeast(1), settings.runFolded) { starting = null }
                }
                if (starting == null && shownRun != null) Box(Modifier.graphicsLayer { alpha = arrive.value }) {
                    RunLayer(graph, settings, shownRun, mode, named ?: worldName(world, settings), tools, does, stack) { mode = it }
                }
            }
            else -> {
                val bottom = bottomBar()
                val small = RUN_PANEL * sizeScale()
                val held = settings.held
                if (start && held) EyeView(scene, Modifier.fillMaxSize().cached())
                else if (!start) TurnView(scene, { if (held) turn.value else 1f }, Modifier.fillMaxSize().then(if (held) Modifier else Modifier.settling { turn.value }), (bottom + small - RUN_PANEL).value)
                val ground = @Composable {
                    val fold = if (settings.runFolded) 1f else 0f
                    val tall = panelHeight(fold) * sizeScale() + bottom
                    val deck = maxOf(tall + PANEL_FADE, DECK * sizeScale() + bottom)
                    val panel = Modifier.fillMaxSize().leaving(true).graphicsLayer {
                        // Without a phone to drop it rises behind the app as that fades.
                        val from = if (held) .7 else .25
                        translationY = deck.toPx() * (1 - smooth((turn.value - from) / (1 - from)).toFloat())
                    }
                    Box(panel.panelGround(scene, tall)) {
                        if (shownRun != null && starting == null) CompositionLocalProvider(LocalPillShape provides Kip.KeyShape) {
                            Sized { RunDeck(shownRun, player, commands, RunActions(), fold, bottom / sizeScale(), clear = topBar() / sizeScale() + 316.dp) }
                        }
                    }
                }
                if (!start && !held) ground()
                Box(
                    when {
                        start -> Modifier.fillMaxSize()
                        held -> Modifier.fillMaxSize().dropped { turn.value }.ignoring(outside)
                        else -> Modifier.fillMaxSize().receding { turn.value }.ignoring(outside)
                    },
                ) {
                    val screen = framed.screen
                    val shown: @Composable (@Composable (Route, (Screen, Offset?) -> Unit) -> Unit) -> Unit = { if (settings.classic) Turned(framed, stack.below.takeIf { below -> framed == stack.current && (below?.screen == Screen.Home || below?.screen !in Bare) }, it) else Apps(framed, it) }
                    // The first pages of the menus lie side by side.
                    val menu = stack.tab.takeIf { settings.classic && it.screen == screen && framed == stack.current }
                    val swipe = rememberSwipe(menu)
                    fun turnTo(tab: Tab) = stack.openOnly(if (tab == Tab.Run && run != null) Screen.Run else tab.screen)
                    fun beside(by: Int): (() -> Unit)? = menu?.let { Tab.entries.getOrNull(it.ordinal + by) }?.let { { turnTo(it) } }
                    PhoneFrame(
                        if (screen in Bare) null else ({ stack.open(Screen.Home) }), screen == Screen.Water,
                        stack.tab.takeIf { screen == Screen.Home || screen !in Bare }, ::turnTo,
                        if (screen in NoBack) ({ stack.back() }) else null, front = screen == Screen.Home,
                        // Nobody updates in the middle of a run.
                        above = {
                            // Home has its own card and the player its own keys.
                            val quiet = screen == Screen.Home || screen == Screen.Player
                            AboveMenus(
                                if (quiet) PlayerUi() else player, if (quiet) null else offer, update.takeIf { it.underway && run == null && screen != Screen.Update }, commands,
                                { if (player.list == ListRef.Other) tools.openMusic(graph.other.now.value.app) else stack.open(Screen.Player) },
                            ) { stack.open(Screen.Update) }
                        },
                    ) {
                        Box(Modifier.fillMaxSize().swiped(swipe, beside(1), beside(-1)).moved(swipe)) { shown { route, onOpen ->
                            if (locked && route.screen !in OverLock) LockedScreen({ stack.back() }) { tools.unlock {} }
                            else Page(route, graph, settings, tools, stack, run, sky, weather, shared, onOpen, does) { starting = it }
                        } }
                        Popup(leaving && isHome) {
                            LeaveHomeSheet({ leaving = false }) { tools.unlock { leaving = false; tools.leaveHome() } }
                        }
                        Popup(unfinished) { old ->
                            Unfinished(old, { unfinished = null; does.carryOn(old) }) { unfinished = null; does.save(old) }
                        }
                    }
                }
                if (!start && held) ground()
            }
        }
        val screen = stack.current.screen
        // The guide waits for a screen that has come to rest and can be used.
        val rests = LocalBooted.current && starting == null && !arriving && !locked && unfinished == null && if (outside) end && mode == RunMode.Normal else start
        GuideLayer(guide, screen, settings.tips && screen.name !in settings.toured && rests) { all ->
            graph.scope.launch { graph.store.change { if (all) it.copy(tips = false) else it.copy(toured = it.toured + screen.name) } }
        }
        NoticeText(does, end && shownRun != null)
    } }
}

/** The app goes away from the eye and fades, as if the camera pulled back. [turn] is the whole transition. */
private fun Modifier.receding(turn: () -> Float): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
    val gone = smooth(turn() / .8).toFloat()
    alpha = 1f - gone
    scaleX = 1f - .1f * gone
    scaleY = scaleX
    clip = true
    shape = RoundedCornerShape((40 * smooth(turn() / .3).toFloat()).dp)
}

/** The scenery comes to rest with the same pull. */
private fun Modifier.settling(turn: () -> Float): Modifier = graphicsLayer {
    val near = 1f - smooth(turn().toDouble()).toFloat()
    scaleX = 1f + .15f * near
    scaleY = scaleX
}

/** A run waiting for the countdown. */
class Starting(val list: ListRef?)

/** Links the scene to the time, the weather and the speed of the run. */
@Composable
private fun SceneLife(graph: Graph, editing: Boolean, moving: Boolean, classic: Boolean) {
    val scene = LocalScene.current
    val run by graph.run.now.collectAsStateWithLifecycle()
    val sky by graph.surroundings.sky.collectAsStateWithLifecycle()
    val world by graph.surroundings.world.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(sky) { scene.liveWeather = sky?.weather }
    LaunchedEffect(owner, world) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = Instant.now()
                scene.sun = world.sun(now)
                scene.hour = world.hour(now)
                delay(10_000)
            }
        }
    }
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                graph.surroundings.refresh()
                delay(300_000)
            }
        }
    }
    val going = run?.paused == false
    val kmh = run?.kmh
    // The classic style has its own weather behind the screens, the scene is seen only on a run.
    val falls = scene.weather in Falling && (!classic || run != null)
    val live = going || editing || moving || falls
    LaunchedEffect(going, kmh, editing) {
        // With an unknown speed the runner does not stop but runs at a medium pace.
        if (!editing) scene.speed = if (going) kmh ?: 9.0 else 0.0
        if (!live) scene.motion.snap(scene.speed)
    }
    SceneClock(scene, live)
}

val Falling = setOf(Weather.Rain, Weather.Storm, Weather.Snow)

/** Home stays below, an opened screen grows from the touched icon and shrinks back into it. */
@Composable
private fun Apps(route: Route, page: @Composable (Route, (Screen, Offset?) -> Unit) -> Unit) {
    val saved = rememberSaveableStateHolder()
    val open = remember { Animatable(if (route.screen == Screen.Home) 0f else 1f) }
    var from by remember { mutableStateOf<Offset?>(null) }
    var last by remember { mutableStateOf(route.takeIf { it.screen != Screen.Home }) }
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    if (route.screen != Screen.Home) last = route
    val home = route.screen == Screen.Home
    val animated = LocalAnimated.current
    LaunchedEffect(home) {
        val to = if (home) 0f else 1f
        if (animated) open.animateTo(to, tween(OPEN_MS, easing = FastOutSlowInEasing)) else open.snapTo(to)
        if (home) { last = null; from = null }
    }
    val note by rememberUpdatedState<(Screen, Offset?) -> Unit> { _, at -> from = at }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned {
            val box = it.boundsInRoot()
            val at = from
            origin = if (at == null || box.isEmpty) TransformOrigin.Center
            else TransformOrigin(((at.x - box.left) / box.width).coerceIn(0f, 1f), ((at.y - box.top) / box.height).coerceIn(0f, 1f))
        },
    ) {
        val covered by remember { derivedStateOf { open.value >= 1f } }
        if (home || !covered) saved.SaveableStateProvider("home") { page(Route(Screen.Home), note) }
        val top = last
        if (top != null) Box(
            Modifier.fillMaxSize().graphicsLayer {
                val v = open.value
                if (v >= 1f) return@graphicsLayer
                compositingStrategy = CompositingStrategy.Offscreen
                transformOrigin = origin
                scaleX = .16f + .84f * v
                scaleY = .16f + .84f * v
                alpha = (v * 6f).coerceAtMost(1f)
                clip = true
                shape = RectangleShape
            }.ground().ignoring(home),
        ) { saved.SaveableStateProvider("${top.screen} ${top.id}") { page(top, note) } }
    }
}

/** Over the scenery: above the keys during a run, above the phone otherwise. */
@Composable
private fun BoxScope.NoticeText(jobs: RunJobs, running: Boolean) {
    LaunchedEffect(jobs.notice) {
        if (jobs.notice == null) return@LaunchedEffect
        delay(NOTICE_MS)
        jobs.notice = null
    }
    val place = if (running) Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBar() + 384.dp * sizeScale()) else Modifier.align(Alignment.TopCenter).padding(top = topBar() + 28.dp)
    Popup(jobs.notice, over = false) { notice -> Sized {
        Box(place.popped(if (running) 60f else -60f).padding(horizontal = 20.dp).clip(CircleShape).background(Color.Black).padding(horizontal = 18.dp, vertical = 10.dp)) {
            KipText(stringResource(notice.text), 16.sp, 600, maxLines = 2, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    } }
}

@Composable
private fun Unfinished(run: Run, onCarryOn: () -> Unit, onSave: () -> Unit) {
    val fmt = LocalFmt.current
    Sheet(stringResource(R.string.unfinished_run), {}) {
        KipText("${fmt.dayOrToday(run.day)}, ${fmt.clock(run.local)}", 16.sp, color = Kip.Dim)
        KipText(stringResource(R.string.unfinished_intro, fmt.distanceUnit(run.distanceM), timeText(run.activeSec)), 17.sp, maxLines = 5)
        BigPill(stringResource(R.string.resume), onCarryOn, Modifier.padding(top = 6.dp))
        BigPill(stringResource(R.string.save), onSave, background = Kip.Card3)
    }
}

