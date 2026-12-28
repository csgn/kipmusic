package dev.kipmusic.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import dev.kipmusic.R
import dev.kipmusic.core.GoalType
import dev.kipmusic.core.timeText
import dev.kipmusic.device.PlayerCommands
import dev.kipmusic.device.PlayerUi
import dev.kipmusic.device.PodcastNow
import dev.kipmusic.device.RunNow
import dev.kipmusic.ui.scene.SideView
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

enum class RunMode { Normal, Full, Locked }

/** The work the run screen depends on. */
class RunActions(
    val menu: () -> Unit = {}, val music: () -> Unit = {}, val scene: () -> Unit = {}, val camera: () -> Unit = {}, val pause: () -> Unit = {},
    val resume: () -> Unit = {}, val finish: () -> Unit = {}, val mode: (RunMode) -> Unit = {}, val record: () -> Unit = {},
    val pauseVoice: () -> Unit = {}, val resumeVoice: () -> Unit = {}, val finishVoice: () -> Unit = {}, val duck: (Int) -> Unit = {}, val locate: () -> Unit = {},
)

/** Height of the black strip at the bottom, without the phone's own bar. */
val RUN_PANEL = 142.dp

/** The run in progress from the side camera. [fix] is the text about the location, `null` when all is well. */
@Composable
fun RunScreen(
    run: RunNow, mode: RunMode, player: PlayerUi, listName: String, commands: PlayerCommands, weather: String, fix: String?,
    voice: PodcastNow?, duck: Int, does: RunActions,
) = CompositionLocalProvider(LocalPillShape provides Kip.KeyShape) {
    RunView(run, mode, player, listName, commands, weather, fix, voice, duck, does)
}

@Composable
private fun RunView(
    run: RunNow, mode: RunMode, player: PlayerUi, listName: String, commands: PlayerCommands, weather: String, fix: String?,
    voice: PodcastNow?, duck: Int, does: RunActions,
) = BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
    val top = max(12.dp, topBar() + 4.dp)
    val bottom = bottomBar()
    val scene = LocalScene.current
    val size = sizeScale()
    if (mode != RunMode.Normal) return@BoxWithConstraints FullScreen(run, mode, player, commands, does, top, bottom, maxHeight)
    val stage = maxHeight - RUN_PANEL * size - bottom
    Column {
        Box(Modifier.fillMaxWidth().height(stage).clip(RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp))) {
            SideView(scene, 150f + (stage.value - 702f), Modifier.fillMaxSize())
            Sized { RunOverlay(run, player, listName, commands, weather, fix, voice, duck, does, top / size) }
        }
        Sized { RunPanel(run, does.pause, Modifier.height(RUN_PANEL)) }
    }
}

/** Slides in from below during the transition too. */
@Composable
fun RunPanel(run: RunNow, onPause: () -> Unit, modifier: Modifier) {
    val fmt = LocalFmt.current
    Column(modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
        val percent = run.percent
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            KipText(goalText(run), 16.sp, 600)
            if (percent != null) KipText(stringResource(R.string.percent, percent), 16.sp, 600)
        }
        if (percent != null) Bar(percent / 100f, back = Color(0xFF2B2E36)) else Box(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            RunNumbers(run, Color.White, Kip.Accent, 25)
            if (run.paused) KipText(
                stringResource(R.string.time_paused), 16.sp, 600, maxLines = 2, align = TextAlign.Center, modifier = Modifier.width(68.dp),
            ) else Column(
                Modifier.size(68.dp, 60.dp).key(shape = Kip.KeyShape, background = Kip.Card2, onClick = onPause),
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Glyph(KipIcons.Pause, 26.dp)
                KipText(stringResource(R.string.pause_run), 14.sp, 600)
            }
        }
    }
}

@Composable
private fun goalText(run: RunNow): String {
    val fmt = LocalFmt.current
    val value = run.goal.value ?: 0.0
    return when (run.goal.type) {
        GoalType.Distance -> "${stringResource(R.string.goal)} ${fmt.distanceUnit(value)}"
        GoalType.Time -> "${stringResource(R.string.goal)} ${(value / 60).roundToInt()} ${stringResource(R.string.minutes)}"
        GoalType.Free -> stringResource(R.string.open_run)
    }
}

@Composable
private fun RowScope.RunNumbers(run: RunNow, ink: Color, tint: Color, size: Int) {
    val fmt = LocalFmt.current
    val icon = if (size > 30) 32.dp else 26.dp
    Stat(KipIcons.Distance, fmt.units.distance(run.meters), "${stringResource(R.string.distance)} ${fmt.units.distanceName}", Modifier.weight(1f), size.sp, ink, tint, icon)
    Stat(KipIcons.Time, timeText(run.activeSec), stringResource(R.string.time), Modifier.weight(1f), size.sp, ink, tint, icon)
    val rate = stringResource(if (fmt.settings.speed) R.string.speed else R.string.pace)
    Stat(KipIcons.Pace, fmt.units.rateOf(run.kmh), "$rate ${fmt.rateName}", Modifier.weight(1f), size.sp, ink, tint, icon)
}

@Composable
private fun SideKey(icon: ImageVector, label: String, size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.size(size).key(label, RoundedCornerShape(Kip.SmallCorner), Kip.Side, onClick), Alignment.Center,
) { Glyph(icon, size * .47f, readableOn(Kip.Side)) }

@Composable
private fun RunOverlay(
    run: RunNow, player: PlayerUi, listName: String, commands: PlayerCommands, weather: String, fix: String?, voice: PodcastNow?, duck: Int,
    does: RunActions, top: Dp,
) = Box(Modifier.fillMaxSize()) {
    val ink = Color(LocalScene.current.skyInk)
    val song = player.song
    var panel by remember { mutableStateOf(false) }
    // The finish key stays visible during a break.
    LaunchedEffect(voice == null, run.paused) { panel = voice != null && !run.paused }
    var ending by remember(run.paused) { mutableStateOf(false) }
    val full = stringResource(R.string.full_screen)
    // Touching an empty spot switches to full screen.
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { does.mode(RunMode.Full) }.semantics { contentDescription = full })
    Behind(top + 175.dp)
    Column(Modifier.padding(start = 20.dp, end = 16.dp, top = top)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 52.dp).key(onClick = does.music), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Glyph(KipIcons.Note, 20.dp, ink)
                KipText(if (song == null) stringResource(R.string.no_list) else listName, 17.sp, 600, ink)
            }
            SideKey(KipIcons.Menu, stringResource(R.string.home_screen), 52.dp, does.menu)
            SideKey(KipIcons.Lock, stringResource(R.string.lock_screen), 52.dp, { does.mode(RunMode.Locked) })
        }
        KipText(song?.title ?: stringResource(R.string.no_music), 40.sp, 700, ink, modifier = Modifier.padding(top = 4.dp).semantics { heading() })
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), Arrangement.SpaceBetween) {
            KipText(song?.artist ?: stringResource(R.string.running_without_music), 17.sp, 500, ink, modifier = Modifier.weight(1f, false))
            if (song != null) KipText(leftText(player), 17.sp, 700, ink)
        }
    }
    val side = top + 152.dp
    val change = stringResource(R.string.edit_scene, weather)
    Column(Modifier.padding(start = 14.dp).offset(y = side), Arrangement.spacedBy(8.dp)) {
        Box(Modifier.height(44.dp).key(change, RoundedCornerShape(Kip.SmallCorner), Kip.Side, does.scene).padding(horizontal = 16.dp), Alignment.Center) {
            KipText(weather, 16.sp, 600, readableOn(Kip.Side))
        }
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
    Column(Modifier.align(Alignment.TopEnd).offset(y = side).padding(end = 14.dp), Arrangement.spacedBy(8.dp), Alignment.End) {
        SideKey(KipIcons.Full, full, 44.dp, { does.mode(RunMode.Full) })
        SideKey(KipIcons.Camera, stringResource(R.string.photo_or_video), 44.dp, does.camera)
        if (voice == null) SideKey(KipIcons.Mic, stringResource(R.string.record_podcast), 44.dp, does.record)
        else Row(
            Modifier.height(44.dp).key(stringResource(R.string.recording_open, timeText(voice.sec)), Kip.KeyShape, Recording) { panel = !panel }.padding(horizontal = 12.dp),
            Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
        ) {
            Glyph(KipIcons.Mic, 20.dp)
            KipText(timeText(voice.sec), 16.sp, 700)
        }
    }
    Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
        when {
            panel && voice != null -> VoicePanel(voice, duck, does) { panel = false }
            run.paused -> BreakKeys(player, commands::toggle, { ending = true }, does)
            else -> MusicKeys(player, commands, does.music, 92.dp, 108.dp)
        }
    }
    if (ending) Sheet(stringResource(R.string.ask_finish_run), { ending = false }) {
        BigPill(stringResource(R.string.finish_run), does.finish)
        BigPill(stringResource(R.string.cancel), { ending = false }, background = Kip.Card3)
    }
}

/** Fades the rain and snow behind the writing at the top. */
@Composable
private fun Behind(height: Dp) {
    val scene = LocalScene.current
    if (scene.weather !in Falling) return
    val sky = Color(scene.vals?.color("sky") ?: return)
    Box(Modifier.fillMaxWidth().height(height).background(Brush.verticalGradient(0f to sky.copy(alpha = .92f), .8f to sky.copy(alpha = .8f), 1f to sky.copy(alpha = 0f))))
}

private val Recording = Color(0xFFC73A3F)

@Composable
private fun leftText(player: PlayerUi) = stringResource(R.string.amount_left, timeText((player.durationMs - player.positionMs).coerceAtLeast(0) / 1000))

@Composable
private fun MusicKeys(player: PlayerUi, commands: PlayerCommands, onAdd: () -> Unit, main: Dp, side: Dp) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val shape = RoundedCornerShape(Kip.BigCorner)
    val has = player.song != null
    val (icon, text) = when {
        !has -> KipIcons.Plus to R.string.add_music
        player.playing -> KipIcons.Pause to R.string.pause_music
        else -> KipIcons.Play to R.string.play_music
    }
    WideKey(icon, stringResource(text), main, Kip.Main) { if (has) commands.toggle() else onAdd() }
    // Without music there is nothing to skip.
    if (has) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for ((key, label, act) in listOf(
            Triple(KipIcons.Previous, R.string.previous_song, commands::previous), Triple(KipIcons.Next, R.string.next_song, commands::next),
        )) Box(Modifier.weight(1f).height(side).key(stringResource(label), shape, Kip.Side) { act() }, Alignment.Center) {
            Glyph(key, 46.dp, readableOn(Kip.Side))
        }
    }
}

@Composable
private fun WideKey(icon: ImageVector, text: String, height: Dp, background: Color, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().height(height).key(shape = RoundedCornerShape(Kip.BigCorner), background = background, onClick = onClick).padding(horizontal = 14.dp),
    Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
) {
    val ink = readableOn(background)
    Glyph(icon, 44.dp, ink)
    KipText(text, 26.sp, 700, ink, maxLines = 2, modifier = Modifier.weight(1f, false))
}

@Composable
private fun BreakKeys(player: PlayerUi, onToggle: () -> Unit, onEnd: () -> Unit, does: RunActions) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val ink = readableOn(Kip.Side)
    val shape = RoundedCornerShape(Kip.BigCorner)
    WideKey(KipIcons.Play, stringResource(R.string.continue_run), 92.dp, Kip.Accent, does.resume)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val label = stringResource(if (player.playing) R.string.pause_music else R.string.play_music)
        Column(
            Modifier.weight(1f).height(108.dp).key(label, shape, Kip.Side) { if (player.song == null) does.music() else onToggle() },
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Glyph(if (player.playing) KipIcons.Pause else KipIcons.Play, 40.dp, ink)
            KipText(stringResource(R.string.music), 17.sp, 700, ink, modifier = Modifier.clearAndSetSemantics {})
        }
        HoldKey(stringResource(R.string.hold_to_finish), does.finish, Modifier.weight(1f).height(108.dp), shape, Kip.Side, Recording, onEnd) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Glyph(KipIcons.Stop, 36.dp, ink)
                KipText(stringResource(R.string.finish), 17.sp, 700, ink)
            }
        }
    }
}

/** Four seconds in, four seconds out. */
@Composable
private fun Breathing(sec: Long) = Box(Modifier.size(128.dp).clip(CircleShape).background(Kip.Card2), Alignment.Center) {
    val size = if (!LocalAnimated.current) 1f else rememberInfiniteTransition("breath").animateFloat(
        .72f, 1f, infiniteRepeatable(tween(4_000), RepeatMode.Reverse), "breath",
    ).value
    Box(Modifier.padding(5.dp).fillMaxSize().scale(size).border(6.dp, Kip.Accent, CircleShape))
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
        KipText(stringResource(if (sec % 8 < 4) R.string.breathe_in else R.string.breathe_out), 16.sp, 700)
        KipText("${stringResource(R.string.run_break)} ${timeText(sec)}", 14.sp, 600)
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
private fun FullScreen(run: RunNow, mode: RunMode, player: PlayerUi, commands: PlayerCommands, does: RunActions, top: Dp, bottom: Dp, height: Dp) {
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
        SideView(LocalScene.current, 200f + (height.value - 844f), Modifier.fillMaxSize())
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
                            KipText(player.song?.title ?: stringResource(R.string.no_music), 19.sp, 700, ink)
                            if (player.song != null) KipText(leftText(player), 16.sp, 500, ink)
                        }
                        SideKey(KipIcons.Lock, stringResource(R.string.lock_screen), 60.dp, { does.mode(RunMode.Locked) })
                    }
                    Column(Modifier.align(Alignment.BottomCenter), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                        if (run.paused) WideKey(KipIcons.Play, stringResource(R.string.continue_run), 92.dp, Kip.Accent, does.resume)
                        else Pill(stringResource(R.string.pause_run), { does.pause(); does.mode(RunMode.Normal) }, Modifier.heightIn(min = 60.dp), Kip.Side, KipIcons.Pause)
                        MusicKeys(player, Touching(commands, onTouch), does.music, 116.dp, 124.dp)
                    }
                }
            }
        }
    }
}

const val HIDE_MS = 4_000L

/** Pressing a key restarts the time until hiding. */
private class Touching(private val real: PlayerCommands, private val touched: () -> Unit) : PlayerCommands by real {
    override fun toggle() { touched(); real.toggle() }
    override fun next() { touched(); real.next() }
    override fun previous() { touched(); real.previous() }
}

/** Three, two, one. Laid out like the run screen, so the runner does not move. */
@Composable
fun Countdown(left: Int, onCancel: () -> Unit) = CompositionLocalProvider(LocalPillShape provides Kip.KeyShape) { CountdownView(left, onCancel) }

/** Top of the runner's head in the side drawing. */
private const val HEAD = 105f

@Composable
private fun CountdownView(left: Int, onCancel: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
    val top = topBar()
    val bottom = bottomBar()
    val scene = LocalScene.current
    val label = stringResource(R.string.countdown, left)
    val size = sizeScale()
    val stage = maxHeight - RUN_PANEL * size - bottom
    Box(Modifier.fillMaxWidth().height(stage).clip(RoundedCornerShape(bottomStart = 44.dp, bottomEnd = 44.dp))) {
        val offset = 150f + (stage.value - 702f)
        SideView(scene, offset, Modifier.fillMaxSize())
        // On a short screen the runner stands higher, the digit shrinks to stay above the head.
        val digit = ((HEAD + offset - top.value - 16f) / 1.02f / LocalDensity.current.fontScale).coerceIn(60f, 230f)
        Box(
            Modifier.fillMaxWidth().padding(top = top).clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Assertive },
            Alignment.Center,
        ) { KipText(left.toString(), digit.sp, 700, Color(scene.skyInk)) }
    }
    Sized {
        Pill(
            stringResource(R.string.cancel), onCancel,
            Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = bottom / size + 24.dp).fillMaxWidth().height(92.dp), Kip.Card2, size = 22.sp,
        )
    }
}
