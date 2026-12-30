package dev.kipmusic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.kipmusic.R
import dev.kipmusic.core.DayPart
import dev.kipmusic.core.Look
import dev.kipmusic.core.Weather
import dev.kipmusic.data.Backdrop
import dev.kipmusic.data.ScreenSize
import dev.kipmusic.data.Settings
import dev.kipmusic.localeOf
import dev.kipmusic.ui.scene.Air
import dev.kipmusic.ui.scene.Landscape
import dev.kipmusic.ui.scene.LocalAir
import dev.kipmusic.ui.scene.RunnerView
import dev.kipmusic.ui.scene.airOf
import kotlinx.coroutines.delay

/** What the phone has given the app so far. [empty] is `true` while there is neither a run nor a song. */
data class WelcomeNow(
    val located: Boolean = false, val notified: Boolean = false, val songs: Int = 0, val adding: Boolean = false, val backup: BackupState = BackupState.Idle, val empty: Boolean = true,
)

class WelcomeActions(
    val change: ((Settings) -> Settings) -> Unit,
    val locate: () -> Unit,
    val notify: () -> Unit,
    val pick: () -> Unit,
    /** Adds the copied link. `false` without one. */
    val link: () -> Boolean,
    val restore: () -> Unit,
    /** With `true` the first run follows. */
    val finish: (Boolean) -> Unit,
)

/** The step after the four stops. */
const val WELCOME_END = 5
private const val STOPS = 4
private val Coral = Color(0xFFFF7A59)

/** It is night at the beginning and full day at the last stop. */
private fun skyOf(step: Float, calm: Boolean): Air {
    val at = (step / 2).coerceIn(0f, 2f)
    return if (at <= 1) airOf(Weather.Clear, DayPart.Night, DayPart.Dawn, at.toDouble(), calm) else airOf(Weather.Clear, DayPart.Dawn, DayPart.Day, at - 1.0, calm)
}

/** The first opening of the app: who runs, how they look, a few settings, and what the phone has to allow. Every choice holds even if it is left early. */
@Composable
fun WelcomeScreen(step: Int, now: WelcomeNow, onStep: (Int) -> Unit, does: WelcomeActions) = Sized {
    val scene = LocalScene.current
    val s = LocalFmt.current.settings
    val animated = LocalAnimated.current
    var name by rememberSaveable { mutableStateOf(s.name) }
    // The greeting comes once and only before the first page. A turned screen does not start it again.
    var beat by rememberSaveable { mutableIntStateOf(if (animated && step == 0) 0 else BEATS.size) }
    var arriving by remember { mutableStateOf(beat < BEATS.size) }
    // The character is changed in the scene first and written down at each turn of the road.
    fun save() {
        val (look, body) = scene.look to scene.body
        val said = name.trim()
        does.change { it.copy(name = said, look = look, heightCm = body.heightCm, weightKg = body.weightKg, age = body.age, sex = body.sex) }
    }
    val keep by rememberUpdatedState(::save)
    LifecycleResumeEffect(Unit) { onPauseOrDispose { keep() } }
    fun go(to: Int) { save(); arriving = false; onStep(to) }
    BackHandler(step > 0) { go(step - 1) }

    val booted = LocalBooted.current
    LaunchedEffect(booted) { if (booted) while (beat < BEATS.size) { delay(BEATS[beat]); beat = (beat + 1).coerceAtMost(BEATS.size) } }
    val greeting = beat < BEATS.size

    val calm = s.backdrop == Backdrop.Calm
    val road by animateFloatAsState(step.toFloat(), if (animated) tween(900) else snap(), label = "road")
    val air = remember(step, calm) { skyOf(step.toFloat(), calm) }
    val keyboard = keyboard()
    val bottom = bottomBar()
    val typing = keyboard > bottom
    LightKeys(false)
    // There are words where the sun and the moon stand, on the first and the last page only a title.
    val light by animateFloatAsState(if (step in 1..STOPS) .08f else if (greeting) 1f else .3f, if (animated) tween(900) else snap(), label = "light")
    Landscape({ skyOf(road, calm) }, true, topBar()) { light }
    if (greeting) return@Sized Greeting(beat) { beat = BEATS.size }
    CompositionLocalProvider(LocalMenus provides true, LocalAir provides air) {
        Column(Modifier.fillMaxSize().then(if (step == 0) Modifier.testTag("welcome") else Modifier).padding(top = topBar(), bottom = max(keyboard, bottom))) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (step > 0) IconKey(KipIcons.Back, stringResource(R.string.back), { go(step - 1) }, background = Color(0x99080D16))
                Road({ road }, step, Modifier.weight(1f))
                if (step in 1..STOPS) Pill(stringResource(R.string.skip), { go(step + 1) }, background = Color(0x99080D16), size = 16.sp)
            }
            key(step) {
                val seen = remember { Animatable(if (animated) 0f else 1f) }
                LaunchedEffect(Unit) { seen.animateTo(1f, tween(260)) }
                Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = seen.value }) {
                    when (step) {
                        0 -> Hello(now, does, arriving)
                        1 -> Meet(name) { name = it.take(NAME_MAX) }
                        2 -> Character()
                        3 -> Quick(does.change)
                        4 -> Permissions(now, does)
                        else -> Ready(name.trim(), now)
                    }
                }
            }
            // Nobody moves on while writing.
            if (!typing) Column(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
                when (step) {
                    0 -> BigPill(stringResource(R.string.welcome_start), { go(1) }, Modifier.arrive(4, arriving), height = 62.dp)
                    WELCOME_END -> {
                        BigPill(stringResource(if (now.empty) R.string.first_run_start else R.string.new_run), { does.finish(true) }, height = 62.dp, icon = KipIcons.Runner)
                        BigPill(stringResource(R.string.to_first_page), { does.finish(false) }, background = Kip.Card2, height = 54.dp)
                    }
                    else -> BigPill(stringResource(R.string.go_on), { go(step + 1) }, height = 62.dp)
                }
            }
        }
    }
}

/** How long the night sky, the hello and the name of the app stand alone. */
private val BEATS = longArrayOf(700, 2_400, 3_200)

/** Before anything is asked: the note runs through the night, says hello and tells where one is. A touch leads on. */
@Composable
fun Greeting(beat: Int, onSkip: () -> Unit) {
    val animated = LocalAnimated.current
    val step = remember { Animatable(0f) }
    val way = remember { Animatable(if (animated) 0f else .5f) }
    LaunchedEffect(animated) { if (animated) step.animateTo(1f, infiniteRepeatable(tween(480, easing = LinearEasing))) }
    LaunchedEffect(animated) { if (animated) way.animateTo(1f, tween(BEATS.sum().toInt(), easing = LinearEasing)) }
    BoxWithConstraints(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(R.string.go_on), onClick = onSkip)) {
        // From right to left, the way the runner faces, over the near hill.
        RunningNote({ step.value }, { 1f }, Modifier.align(Alignment.BottomStart).padding(bottom = 36.dp).size(170.dp).graphicsLayer {
            val wide = constraints.maxWidth
            translationX = wide - (wide + size.width) * way.value
        })
        AnimatedContent(
            beat,
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = topBar() + 190.dp).semantics { liveRegion = LiveRegionMode.Polite },
            transitionSpec = { (fadeIn(tween(700, 250)) + slideInVertically(tween(900, 250)) { it / 4 }) togetherWith fadeOut(tween(300)) using SizeTransform(clip = false) },
            label = "greeting",
        ) {
            when (it) {
                0 -> Box(Modifier.fillMaxWidth().height(1.dp))
                1 -> KipText(stringResource(R.string.hello), 68.sp, 700, maxLines = 2)
                else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KipText(stringResource(R.string.welcome_title), 46.sp, 700, maxLines = 4)
                    KipText(stringResource(R.string.welcome_sub), 20.sp, 500, maxLines = 4)
                }
            }
        }
    }
}

/** The parts of the first page come one after another. */
@Composable
private fun Modifier.arrive(order: Int, on: Boolean): Modifier {
    val here = remember { Animatable(if (on) 0f else 1f) }
    LaunchedEffect(on) { if (on) { delay(order * 130L); here.animateTo(1f, tween(500)) } else here.snapTo(1f) }
    return graphicsLayer {
        alpha = here.value
        translationY = (1 - here.value) * 24.dp.toPx()
    }
}

/** The way through the setup: four stops, a flag at its end and the runner somewhere on it. */
@Composable
private fun Road(at: () -> Float, step: Int, modifier: Modifier) {
    val said = stringResource(R.string.stop_n, step.coerceIn(1, STOPS))
    val accent = Kip.Accent
    BoxWithConstraints(modifier.height(44.dp).clearAndSetSemantics { if (step in 1..STOPS) contentDescription = said }, Alignment.CenterStart) {
        val face = 34.dp
        val way = maxWidth - face - 8.dp
        Canvas(Modifier.fillMaxSize()) {
            val y = size.height / 2
            val from = face.toPx() / 2
            val long = way.toPx()
            val thick = 18.dp.toPx()
            val part = (at() / WELCOME_END).coerceIn(0f, 1f)
            drawLine(Color(0xB3080D16), Offset(from, y), Offset(from + long, y), thick, StrokeCap.Round)
            drawLine(
                Color.White.copy(alpha = .55f), Offset(from, y), Offset(from + long, y), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx())),
            )
            if (part > 0) drawLine(accent, Offset(from, y), Offset(from + long * part, y), thick - 6.dp.toPx(), StrokeCap.Round)
            for (i in 1..STOPS) drawCircle(Color.White, 4.dp.toPx(), Offset(from + long * i / WELCOME_END, y))
            val foot = Offset(from + long, y + 4.dp.toPx())
            drawLine(Color.White, foot, foot - Offset(0f, 22.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
            drawPath(Path().apply {
                moveTo(foot.x, foot.y - 22.dp.toPx()); lineTo(foot.x - 14.dp.toPx(), foot.y - 17.dp.toPx()); lineTo(foot.x, foot.y - 12.dp.toPx()); close()
            }, Coral)
        }
        Face(Modifier.offset { androidx.compose.ui.unit.IntOffset((way.toPx() * (at() / WELCOME_END).coerceIn(0f, 1f)).toInt(), 0) }.size(face).border(2.5.dp, Color.White, CircleShape))
    }
}

@Composable
private fun Stop(title: String, text: String?, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp),
) {
    Head(title, text)
    content()
}

@Composable
private fun Head(title: String, text: String?) = Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), Arrangement.spacedBy(4.dp)) {
    KipText(title, 32.sp, 700, maxLines = 3, modifier = Modifier.semantics { heading() })
    if (text != null) KipText(text, 17.sp, 500, maxLines = 4)
}

/** The runner before the sky of the chosen place. */
@Composable
private fun Picture(modifier: Modifier) = RunnerView(LocalScene.current, modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)))

@Composable
private fun Hello(now: WelcomeNow, does: WelcomeActions, arriving: Boolean) = Stop(stringResource(R.string.welcome_title), stringResource(R.string.welcome_text)) {
    val s = LocalFmt.current.settings
    Picture(Modifier.arrive(1, arriving).height(300.dp))
    // Two in a line, so the names keep their size.
    Column(Modifier.arrive(2, arriving).padding(top = 6.dp), Arrangement.spacedBy(6.dp)) {
        KipText(stringResource(R.string.language), 16.sp, 700, modifier = Modifier.padding(start = 4.dp))
        val chosen = s.language.ifEmpty { localeOf("").language }
        for (line in Settings.Languages.chunked(2)) Segments(line.map { it to languageName(it) }, chosen, { one -> does.change { it.copy(language = one) } }, Modifier.fillMaxWidth())
    }
    // A backup would replace what is there.
    if (now.empty) {
        val reading = now.backup == BackupState.Reading
        Box(Modifier.arrive(3, arriving)) {
            LinkRow(stringResource(if (reading) R.string.reading_backup else R.string.restore_backup), "", { if (!reading) does.restore() })
        }
        if (now.backup == BackupState.Broken) Said(stringResource(R.string.backup_broken))
    }
}

/** An answer to what was just touched. */
@Composable
private fun Said(text: String) = Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Kip.Error).padding(horizontal = 16.dp, vertical = 10.dp)) {
    KipText(text, 15.sp, 600, readableOn(Kip.Error), 4, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun Meet(name: String, onName: (String) -> Unit) = Stop(stringResource(R.string.meet), stringResource(R.string.meet_text)) {
    val scene = LocalScene.current
    val label = stringResource(R.string.your_name)
    Card {
        Field(name, onName, label, Modifier.fillMaxWidth(), label)
        Measures(scene.body, LocalFmt.current.settings.pound) { scene.body = it; scene.look = scene.look.of(it.sex) }
    }
}

private val Dressing = listOf(WardrobeMode.Face, WardrobeMode.Clothes, WardrobeMode.Extras)

@Composable
private fun Character() {
    val scene = LocalScene.current
    val names = LocalResources.current.getStringArray(R.array.modes)
    var mode by rememberSaveable { mutableStateOf(WardrobeMode.Face) }
    Column(Modifier.fillMaxSize().padding(top = 2.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            KipText(stringResource(R.string.choose_character), 26.sp, 700, maxLines = 2, modifier = Modifier.weight(1f).semantics { heading() })
            Pill(stringResource(R.string.surprise), { scene.look = surprise(scene.look) }, background = Kip.Card2, size = 15.sp)
        }
        DressingRoom(mode, Modifier.weight(1f)) { Segments(Dressing.map { it to names[it.ordinal] }, mode, { mode = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp)) }
    }
}

@Composable
private fun Quick(change: ((Settings) -> Settings) -> Unit) = Stop(stringResource(R.string.quick_settings), stringResource(R.string.quick_text)) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    Rows {
        UnitRow(stringResource(R.string.distance), listOf(false to "km", true to "mi"), s.mile) { v -> change { it.copy(mile = v) } }
        UnitRow(
            stringResource(R.string.size),
            listOf(ScreenSize.Small to stringResource(R.string.small), ScreenSize.Medium to stringResource(R.string.medium), ScreenSize.Large to stringResource(R.string.large)), s.size,
        ) { v -> change { it.copy(size = v) } }
        UnitRow(stringResource(R.string.backdrop), listOf(Backdrop.Vivid to stringResource(R.string.vivid), Backdrop.Calm to stringResource(R.string.calm)), s.backdrop) { v -> change { it.copy(backdrop = v) } }
    }
    val unit = fmt.units.distance.meters
    Card(gap = 2.dp) {
        val far = s.weekMeters / unit
        StepRow(stringResource(R.string.weekly_distance), fmt.units.distance(s.weekMeters).substringBefore('.').substringBefore(','), fmt.units.distanceName, far > 1, far < 300) { by ->
            change { it.copy(weekMeters = stepMeters(it.weekMeters, by, unit, 1.0, 1.0..300.0)) }
        }
        StepRow(stringResource(R.string.run_count), s.weekRuns.toString(), "", s.weekRuns > 1, s.weekRuns < 14) { by -> change { it.copy(weekRuns = (it.weekRuns + by).coerceIn(1, 14)) } }
    }
    Rows { TipsRow(s, change) }
}

/** Turned on again, the guide starts with the first screen. */
@Composable
internal fun TipsRow(s: Settings, change: ((Settings) -> Settings) -> Unit) =
    ToggleRow(stringResource(R.string.guide), stringResource(if (s.tips) R.string.guide_on else R.string.guide_off), s.tips) { on -> change { it.copy(tips = on, toured = emptySet()) } }

@Composable
private fun Rows(content: @Composable ColumnScope.() -> Unit) = CompositionLocalProvider(LocalRowShape provides RoundedCornerShape(6.dp)) {
    Column(Modifier.clip(RoundedCornerShape(26.dp)), Arrangement.spacedBy(2.dp), content = content)
}

@Composable
private fun Permissions(now: WelcomeNow, does: WelcomeActions) = Stop(stringResource(R.string.allow_title), stringResource(R.string.allow_text)) {
    var nothing by remember { mutableStateOf(false) }
    val allow = stringResource(R.string.allow)
    Rows {
        GiveRow(KipIcons.Distance, stringResource(R.string.need_location), stringResource(R.string.need_location_text), allow, now.located, does.locate)
        GiveRow(KipIcons.Bell, stringResource(R.string.need_notes), stringResource(R.string.need_notes_text), allow, now.notified, does.notify)
    }
    Rows {
        GiveRow(
            KipIcons.Note, stringResource(R.string.own_music), if (now.songs > 0) counted(R.plurals.n_songs, now.songs) else stringResource(R.string.own_music_text), stringResource(R.string.choose), false, does.pick,
        )
        GiveRow(
            KipIcons.Plus, stringResource(R.string.link_music), stringResource(if (now.adding) R.string.use_download else R.string.link_music_text), stringResource(R.string.paste), false,
        ) { nothing = !does.link() }
    }
    if (nothing && !now.adding) Said(stringResource(R.string.no_copied_link))
}

@Composable
private fun GiveRow(icon: ImageVector, name: String, text: String, key: String, given: Boolean, onGive: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(LocalRowShape.current).background(Kip.Card2).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Glyph(icon, 26.dp, Kip.Accent)
    Column(Modifier.weight(1f)) {
        KipText(name, 17.sp, 600, maxLines = 2)
        KipText(text, 14.sp, color = Kip.Dim, maxLines = 4)
    }
    if (given) Box(Modifier.size(44.dp).clip(CircleShape).background(Kip.Accent), Alignment.Center) { Glyph(KipIcons.Check, 24.dp, readableOn(Kip.Accent)) }
    else Pill(key, onGive, Modifier.semantics { contentDescription = "$key: $name" }, Color.White, size = 16.sp)
}

@Composable
private fun Ready(name: String, now: WelcomeNow) = Stop(if (name.isEmpty()) stringResource(R.string.all_set) else stringResource(R.string.all_set_name, name), null) {
    val fmt = LocalFmt.current
    val s = fmt.settings
    Picture(Modifier.height(300.dp))
    Card(gap = 12.dp) {
        Line(KipIcons.Target, stringResource(R.string.weekly_goal), "${fmt.distanceUnit(s.weekMeters)}, ${s.weekRuns} ${stringResource(R.string.runs_word)}")
        Line(KipIcons.Distance, stringResource(R.string.need_location), stringResource(if (now.located) R.string.on else R.string.off))
        Line(KipIcons.Note, stringResource(R.string.music), counted(R.plurals.n_songs, now.songs))
    }
}

@Composable
private fun Line(icon: ImageVector, name: String, value: String) = Row(Modifier.fillMaxWidth().semantics(true) {}, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Glyph(icon, 22.dp, Kip.Accent)
    KipText(name, 16.sp, 600, maxLines = 2, modifier = Modifier.weight(1f))
    KipText(value, 16.sp, 700, maxLines = 2, modifier = Modifier.weight(1f, false))
}
