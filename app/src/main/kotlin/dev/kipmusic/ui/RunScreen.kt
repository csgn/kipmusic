package dev.kipmusic.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.kipmusic.R
import dev.kipmusic.core.Weather
import dev.kipmusic.core.ListRef
import dev.kipmusic.core.timeText
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.PodcastNow
import dev.kipmusic.device.RunNow
import dev.kipmusic.ui.scene.Part
import dev.kipmusic.ui.scene.SideView
import dev.kipmusic.ui.scene.panelGround
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

enum class RunMode { Normal, Full, Locked }

/** The work the run screen depends on. */
class RunActions(
    val menu: () -> Unit = {}, val music: () -> Unit = {}, val camera: () -> Unit = {}, val pause: () -> Unit = {},
    val resume: () -> Unit = {}, val finish: () -> Unit = {}, val mode: (RunMode) -> Unit = {}, val record: () -> Unit = {},
    val pauseVoice: () -> Unit = {}, val resumeVoice: () -> Unit = {}, val finishVoice: () -> Unit = {}, val duck: (Int) -> Unit = {}, val locate: () -> Unit = {},
    /** The panel was pulled down (`true`) or up. */
    val fold: (Boolean) -> Unit = {},
)

/** The run in progress from the side camera. [place] is where the run is, [fix] is the text about the location, `null` when all is well. A [folded] panel is pulled down. */
@Composable
fun RunScreen(
    run: RunNow, mode: RunMode, player: PlayerUi, listName: String, commands: PlayerCommands, place: String, fix: String?,
    voice: PodcastNow?, duck: Int, does: RunActions, folded: Boolean = false, map: MapView? = null,
) = CompositionLocalProvider(LocalPillShape provides Kip.KeyShape) {
    RunView(run, mode, player, listName, commands, place, fix, voice, duck, does, folded, map)
}

@Composable
private fun RunView(
    run: RunNow, mode: RunMode, player: PlayerUi, listName: String, commands: PlayerCommands, place: String, fix: String?,
    voice: PodcastNow?, duck: Int, does: RunActions, folded: Boolean, map: MapView?,
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val top = max(12.dp, topBar() + 4.dp)
    val bottom = bottomBar()
    val scene = LocalScene.current
    val size = sizeScale()
    // The phone's own keys lie on the ground of the place too.
    LightKeys(scene.floorInk == Color.Black)
    // The panel below sinks out of sight, the keys of the two layouts fade into each other.
    val full by animateFloatAsState(if (mode == RunMode.Normal) 0f else 1f, if (LocalAnimated.current) tween(420, easing = FastOutSlowInEasing) else snap(), label = "full")
    val tall = maxHeight
    var recording by remember { mutableStateOf(false) }
    // The finish key stays visible during a break.
    LaunchedEffect(voice == null, run.paused) { recording = voice != null && !run.paused }
    var ending by remember(run.paused) { mutableStateOf(false) }
    var mapped by rememberSaveable { mutableStateOf(false) }
    val onMap = if (map != null && run.trail != null) ({ mapped = true }) else null
    val podcast = recording && voice != null
    // The podcast panel needs the room of the large one.
    val fold = rememberFold(folded || podcast, !podcast, does.fold)
    val ground = panelHeight(fold.part) * size + bottom
    val stage = tall - ground
    val keys by animateFloatAsState(if (podcast) 0f else 1f, if (LocalAnimated.current) tween(220) else snap(), label = "keys")
    var touch by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().clipToBounds().pointerInput(Unit) { awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); touch++ } } }) {
        // The runner keeps the same place above a large and a small panel.
        SideView(scene, lerp(room(tall - RUN_PANEL * size - bottom), 200f + (tall.value - 844f), full), Modifier.fillMaxSize())
        // The scenery fades into the panel at any height of it, there is no edge between them.
        Box(Modifier.fillMaxSize().panelGround(scene, ground, full))
        Box(Modifier.fillMaxWidth().height(lerp(stage, tall, full))) {
            Popup(mode == RunMode.Normal, over = false) {
                Box(Modifier.popped(0f)) { Sized { RunOverlay(run, player, listName, place, fix, voice, duck, does, top / size, touch, podcast, { recording = it }, ending || mapped, onMap) } }
            }
        }
        if (full < 1) Sized {
            RunDeck(run, player, commands, does, fold.part, bottom / size, full, keys * (1 - full), top / size + 312.dp, fold) { ending = true }
        }
        Popup(mode.takeIf { it != RunMode.Normal }) { Box(Modifier.popped(0f)) { FullScreen(run, it, player, commands, does, top, bottom) } }
        Popup(ending) { Sized { Sheet(stringResource(R.string.ask_finish_run), { ending = false }, bottom / size) {
            BigPill(stringResource(R.string.finish_run), does.finish)
            BigPill(stringResource(R.string.cancel), { ending = false }, background = Kip.Card3)
        } } }
        if (map != null) Popup(run.takeIf { mapped && it.trail != null && mode == RunMode.Normal }) { Box(Modifier.popped()) { Sized { RunMap(it, map, top / size, bottom / size) { mapped = false } } } }
    }
}

@Composable
private fun SideKey(icon: ImageVector, label: String, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.size(size).key(label, if (Kip.BigCorner > 4.dp) CircleShape else RoundedCornerShape(Kip.SmallCorner), Kip.Side, onClick), Alignment.Center,
) { Glyph(icon, size * .47f, readableOn(Kip.Side)) }

@Composable
private fun RunOverlay(
    run: RunNow, player: PlayerUi, listName: String, place: String, fix: String?, voice: PodcastNow?, duck: Int,
    does: RunActions, top: Dp, touch: Int, panel: Boolean, onPanel: (Boolean) -> Unit, ending: Boolean, onMap: (() -> Unit)?,
) = Box(Modifier.fillMaxSize()) {
    val ink = Color(LocalScene.current.skyInk)
    val song = player.song
    val mode by rememberUpdatedState(does.mode)
    val leaving = LocalOpening.current.leaving
    // Left alone, the run fills the screen. A break or an open panel waits for an answer.
    val told = LocalGuide.current.open
    LaunchedEffect(touch, run.paused, panel, ending, leaving, told) {
        if (run.paused || panel || ending || leaving || told) return@LaunchedEffect
        delay(IDLE_MS)
        mode(RunMode.Full)
    }
    val full = stringResource(R.string.full_screen)
    // Touching an empty spot switches to full screen.
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { does.mode(RunMode.Full) }.semantics { contentDescription = full })
    Behind(top + 175.dp)
    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = top)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 52.dp).key(onClick = does.music), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Glyph(KipIcons.Note, 20.dp, ink)
                KipText(if (song == null && listName.isEmpty()) stringResource(R.string.no_list) else listName, 17.sp, 600, ink)
            }
            Row(Modifier.tip(Tip.RunTop), Arrangement.spacedBy(8.dp)) {
                SideKey(KipIcons.Menu, stringResource(R.string.home_screen), 52.dp, does.menu)
                SideKey(KipIcons.Lock, stringResource(R.string.lock_screen), 52.dp, { does.mode(RunMode.Locked) })
            }
        }
        SongTitle(song?.title ?: stringResource(R.string.no_music), 40.sp, ink, modifier = Modifier.padding(top = 4.dp).semantics { heading() })
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), Arrangement.SpaceBetween) {
            KipText(song?.artist ?: stringResource(if (player.list == ListRef.Other) R.string.start_other_song else R.string.running_without_music), 17.sp, 500, ink, modifier = Modifier.weight(1f, false))
            if (song != null && player.durationMs > 0) KipText(leftText(player), 17.sp, 700, ink)
        }
    }
    val side = top + 152.dp
    Column(Modifier.padding(start = 14.dp).offset(y = side), Arrangement.spacedBy(8.dp)) {
        // The keys on the right need their own room.
        if (place.isNotEmpty()) Row(
            // White words are lost in the fog without a veil under them.
            Modifier.padding(start = 4.dp, end = 72.dp).then(if (LocalScene.current.weather == Weather.Fog && ink == Color.White) Modifier.clip(CircleShape).background(Color.Black.copy(alpha = .35f)).padding(horizontal = 8.dp) else Modifier)
                .heightIn(min = 32.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            Glyph(KipIcons.Distance, 20.dp, ink)
            KipText(place, 16.sp, 600, ink)
        }
        NextPill(run, Modifier.padding(end = 72.dp))
        TaskPill(run.road, Modifier.padding(end = 72.dp))
        // Opens whatever is missing, so the run can still be measured from here on.
        if (fix != null) Row(
            Modifier.heightIn(min = 44.dp).key(shape = Kip.KeyShape, background = Kip.Error, onClick = does.locate).padding(horizontal = 14.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            Glyph(KipIcons.Distance, 20.dp, Color.Black)
            KipText(fix, 16.sp, 700, Color.Black, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (run.paused) Breathing(run.breakSec)
    }
    Column(Modifier.align(Alignment.TopEnd).offset(y = side).padding(end = 14.dp).tip(Tip.RunSide), Arrangement.spacedBy(8.dp), Alignment.End) {
        SideKey(KipIcons.Full, full, 44.dp, { does.mode(RunMode.Full) })
        if (onMap != null) SideKey(KipIcons.Map, stringResource(R.string.open_map), 44.dp, onMap)
        SideKey(KipIcons.Camera, stringResource(R.string.photo_or_video), 44.dp, does.camera)
        if (voice == null) SideKey(KipIcons.Mic, stringResource(R.string.record_podcast), 44.dp, does.record)
        else Row(
            Modifier.height(44.dp).key(stringResource(R.string.recording_open, timeText(voice.sec)), Kip.KeyShape, Recording) { onPanel(!panel) }.padding(horizontal = 12.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            Glyph(KipIcons.Mic, 20.dp)
            KipText(timeText(voice.sec), 16.sp, 700)
        }
    }
    Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
        Popup(voice.takeIf { panel }) { Box(Modifier.popped()) { VoicePanel(it, duck, does) { onPanel(false) } } }
    }
}

/** Fades the rain, snow and fog behind the writing at the top. */
@Composable
private fun Behind(height: Dp) {
    val scene = LocalScene.current
    if (scene.weather !in Falling && scene.weather != Weather.Fog) return
    val sky = Color(scene.vals?.color("sky") ?: return)
    Box(Modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(0f to sky.copy(alpha = .92f), .8f to sky.copy(alpha = .8f), 1f to sky.copy(alpha = 0f))))
}

@Composable
private fun leftText(player: PlayerUi) = stringResource(R.string.amount_left, timeText((player.durationMs - player.positionMs).coerceAtLeast(0) / 1000))

/** Shows the weather of the scene as a picture and opens the choice of place, weather and time. */
@Composable
internal fun WeatherKey(weather: String, size: Dp, shape: Shape, onClick: () -> Unit) {
    val scene = LocalScene.current
    // The weather pictures are drawn for this gray and not for the colour of the theme.
    Box(Modifier.size(size).key(stringResource(R.string.edit_scene, weather), shape, Color(0xFF4A4F5B), onClick), Alignment.Center) {
        Part(scene, "i-wx-${scene.weather.name.lowercase()}", ICON_BOX, Modifier.size(size * .86f))
    }
}

private const val PETALS = 6
private const val SMALL_BREATH = .45f

/** Four seconds in, four seconds out: a flower opens and closes with the words beside it. */
@Composable
private fun Breathing(sec: Long) = Row(
    // White words stand on mountains and clouds, a veil under them keeps them readable.
    Modifier.padding(start = 2.dp, top = 4.dp).clip(RoundedCornerShape(30.dp)).background(Color.Black.copy(alpha = if (LocalScene.current.skyInk == 0xFFFFFFFF.toInt()) .35f else 0f)).padding(start = 4.dp, end = 18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    val ink = Color(LocalScene.current.skyInk)
    val inhale = sec % 8 < 4
    val animated = LocalAnimated.current
    val open = remember { Animatable(if (animated) SMALL_BREATH else 1f) }
    LaunchedEffect(inhale, animated) { if (animated) open.animateTo(if (inhale) 1f else SMALL_BREATH, tween(4_000, easing = FastOutSlowInEasing)) else open.snapTo(1f) }
    Canvas(Modifier.size(76.dp)) {
        // Only the drawing reads the breath, the screen is not rebuilt.
        val part = open.value
        val petal = size.minDimension / 4 * (.55f + .45f * part)
        val away = size.minDimension / 4 * part
        for (i in 0 until PETALS) {
            val angle = 2 * PI * i / PETALS + part * PI / 3
            drawCircle(Color.White.copy(alpha = .38f), petal, center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * away)
        }
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        KipText(stringResource(if (inhale) R.string.breathe_in else R.string.breathe_out), 24.sp, 700, ink)
        KipText("${stringResource(R.string.run_break)} ${timeText(sec)}", 16.sp, 600, ink)
    }
}

@Composable
private fun VoicePanel(voice: PodcastNow, duck: Int, does: RunActions, onClose: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(Kip.PanelShape).background(Kip.Card).padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp),
    Arrangement.spacedBy(8.dp),
) {
    Row(Modifier.height(52.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        KipText(timeText(voice.sec), 34.sp, 700, modifier = Modifier.width(92.dp))
        Row(Modifier.weight(1f).height(40.dp).clearAndSetSemantics {}, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            List(14) { voice.levels.getOrElse(voice.levels.size - 14 + it) { 0f } }.forEach { level ->
                Box(Modifier.size(4.dp, (4 + 36 * kotlin.math.sqrt(level.coerceIn(0f, 1f))).dp).clip(CircleShape).background(if (voice.paused) Kip.Edge else Color(0xFFFF6369)))
            }
        }
        IconKey(KipIcons.Down, stringResource(R.string.minimize_panel), onClose)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { VolumeRow(stringResource(R.string.music_volume), duck, does.duck) }
    Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(10.dp)) {
        Pill(
            stringResource(if (voice.paused) R.string.resume else R.string.pause), if (voice.paused) does.resumeVoice else does.pauseVoice,
            Modifier.weight(1f).heightIn(min = 76.dp), Kip.Card3, if (voice.paused) KipIcons.Mic else KipIcons.Pause,
        )
        BigPill(stringResource(R.string.finish_and_save), does.finishVoice, Modifier.weight(1.15f), height = 76.dp)
    }
}

/** Volume in percent. Dragging changes only the screen, releasing changes the record. */
@Composable
fun RowScope.VolumeRow(label: String, value: Int, onChange: (Int) -> Unit) {
    var drag by remember(value) { mutableStateOf<Float?>(null) }
    val shown = drag ?: (value / 100f)
    val percent = stringResource(R.string.percent, (shown * 100).roundToInt())
    Glyph(KipIcons.Note, 22.dp)
    KipText(label, 16.sp, 600)
    Box(Modifier.weight(1f)) { Slider(shown, label, percent, { drag = it }) { onChange((it * 100).roundToInt()) } }
    KipText(percent, 16.sp, 600, align = TextAlign.End, modifier = Modifier.width(46.dp))
}

@Composable
private fun FullScreen(run: RunNow, mode: RunMode, player: PlayerUi, commands: PlayerCommands, does: RunActions, top: Dp, bottom: Dp) {
    val ink = Color(LocalScene.current.skyInk)
    val locked = mode == RunMode.Locked
    var shown by remember(mode) { mutableStateOf(true) }
    var touch by remember { mutableIntStateOf(0) }
    // During a break the keys stay, otherwise the stopped run would look like a running one.
    LaunchedEffect(mode, touch, shown, run.paused) {
        if (run.paused) shown = true
        else if (shown) {
            delay(HIDE_MS)
            shown = false
        }
    }
    val label = stringResource(if (shown) R.string.hide_keys else R.string.show_keys)
    Box(
        Modifier.fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, null) { shown = run.paused || !shown }.semantics { contentDescription = label },
    ) {
        Sized { FullKeys(run, locked, shown, player, commands, does, top / sizeScale(), bottom / sizeScale(), ink) { touch++ } }
    }
}

@Composable
private fun FullKeys(
    run: RunNow, locked: Boolean, shown: Boolean, player: PlayerUi, commands: PlayerCommands, does: RunActions, top: Dp, bottom: Dp, ink: Color, onTouch: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Behind(top + 210.dp)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = top + 72.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()) { RunNumbers(run, ink, ink, 34) }
            NextPill(run)
            TaskPill(run.road, full = true)
            if (run.paused) Box(Modifier.clip(Kip.KeyShape).background(Color.Black).padding(horizontal = 16.dp, vertical = 8.dp)) {
                KipText(stringResource(R.string.time_paused), 18.sp, 700, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
        AnimatedVisibility(shown, enter = fadeIn(tween(if (LocalAnimated.current) 180 else 0)), exit = fadeOut(tween(if (LocalAnimated.current) 180 else 0))) {
            Box(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = top, bottom = bottom + 22.dp)) {
                if (locked) HoldKey(
                    stringResource(R.string.hold_to_unlock), { does.mode(RunMode.Normal) }, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(116.dp),
                    RoundedCornerShape(Kip.BigCorner), Color.Black, Kip.Accent,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(KipIcons.Lock, 30.dp)
                        KipText(stringResource(R.string.hold_to_unlock), 22.sp, 700)
                    }
                } else {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        SideKey(KipIcons.NotFull, stringResource(R.string.exit_full_screen), 60.dp, { does.mode(RunMode.Normal) })
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            SongTitle(player.song?.title ?: stringResource(R.string.no_music), 19.sp, ink)
                            if (player.song != null && player.durationMs > 0) KipText(leftText(player), 16.sp, 500, ink)
                        }
                        SideKey(KipIcons.Lock, stringResource(R.string.lock_screen), 60.dp, { does.mode(RunMode.Locked) })
                    }
                    // The sound bars of the music key need the room between the keys.
                    if (!run.paused) Pill(
                        stringResource(R.string.pause_run), { does.pause(); does.mode(RunMode.Normal) },
                        Modifier.align(Alignment.BottomCenter).padding(bottom = ROW_KEYS + BARS).heightIn(min = 56.dp), Kip.Accent, KipIcons.Hand,
                    )
                }
            }
            // The keys stand where the large panel has them, so they stay in place while it sinks.
            if (!locked) BoxWithConstraints(Modifier.fillMaxSize()) {
                val low = maxHeight - bottom - 14.dp
                RunKeys(run.paused, player, Touching(commands, onTouch), does, 0f, maxWidth, low, low, 0.dp) { does.mode(RunMode.Normal) }
            }
        }
    }
}

const val HIDE_MS = 4_000L

/** An untouched run goes to full screen after this long. */
const val IDLE_MS = 20_000L

/** Pressing a key restarts the time until hiding. */
private class Touching(private val real: PlayerCommands, private val touched: () -> Unit) : PlayerCommands by real {
    override fun toggle() { touched(); real.toggle() }
    override fun next() { touched(); real.next() }
    override fun previous() { touched(); real.previous() }
}

/** Three, two, one. Laid out like the run screen, so the runner does not move. */
@Composable
fun Countdown(left: Int, folded: Boolean = false, onCancel: () -> Unit) = CompositionLocalProvider(LocalPillShape provides Kip.KeyShape) { CountdownView(left, folded, onCancel) }

/** Room over the side drawing when the part above the panel is [stage] tall. The drawing was made for 702. */
private fun room(stage: Dp) = 150f + stage.value - 702f

/** The runner in the scenery as the run screen shows it, without anything over it. */
@Composable
internal fun RunnerAhead(modifier: Modifier) = BoxWithConstraints(Modifier.fillMaxSize()) {
    SideView(LocalScene.current, room(maxHeight - RUN_PANEL * sizeScale() - bottomBar()), Modifier.fillMaxSize().then(modifier))
}

/** A digit of the countdown takes the place of the last one. */
private const val COUNT_MS = 350

/** Top of the runner's head in the side drawing. */
private const val HEAD = 151f

/** The ground under the feet in the same drawing. */
private const val FEET = 303f

@Composable
private fun CountdownView(left: Int, folded: Boolean, onCancel: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val animated = LocalAnimated.current
    val enter = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(COUNT_MS, easing = FastOutSlowInEasing)) }
    val top = topBar()
    val bottom = bottomBar()
    val scene = LocalScene.current
    val label = counted(R.plurals.countdown, left)
    val size = sizeScale()
    val stage = maxHeight - RUN_PANEL * size - bottom
    val offset = room(stage)
    SideView(scene, offset, Modifier.fillMaxSize())
    Box(Modifier.fillMaxSize().panelGround(scene, panelHeight(if (folded) 1f else 0f) * size + bottom))
    Box(Modifier.fillMaxWidth().height(stage)) {
        // On a short screen the runner stands higher, the digit shrinks to stay above the head.
        val head = FEET - (FEET - HEAD) * scene.body.tall.toFloat()
        val digit = ((head + offset - top.value - 16f) / 1.02f / LocalDensity.current.fontScale).coerceIn(60f, 230f)
        Box(
            Modifier.fillMaxWidth().padding(top = top).clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Assertive }
                .graphicsLayer { alpha = enter.value; scaleX = 1.3f - .3f * enter.value; scaleY = scaleX },
            Alignment.Center,
        ) {
            // The next digit grows out of the one that leaves.
            val time = if (animated) COUNT_MS else 0
            AnimatedContent(left, transitionSpec = {
                (fadeIn(tween(time)) + scaleIn(tween(time), .6f)) togetherWith (fadeOut(tween(time)) + scaleOut(tween(time), 1.4f)) using null
            }, contentAlignment = Alignment.Center, label = "digit") { KipText(it.toString(), digit.sp, 700, Color(scene.skyInk)) }
        }
    }
    Sized {
        Pill(
            stringResource(R.string.cancel), onCancel,
            Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = bottom / size + 24.dp).fillMaxWidth().height(92.dp)
                .graphicsLayer { alpha = enter.value; translationY = 60.dp.toPx() * (1 - enter.value) }, Kip.Card2, size = 22.sp,
        )
    }
}
